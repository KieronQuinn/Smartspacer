

package com.kieronquinn.app.smartspacer.service

import android.annotation.SuppressLint
import android.app.IActivityManager
import android.app.IActivityTaskManager
import android.app.PendingIntent
import android.app.prediction.AppPredictionContext
import android.app.prediction.AppPredictionManager
import android.app.smartspace.SmartspaceSessionId
import android.content.AttributionSource
import android.content.ComponentName
import android.content.Context
import android.content.IContentProvider
import android.content.Intent
import android.content.pm.ILauncherApps
import android.content.pm.ParceledListSlice
import android.content.pm.ShortcutInfo
import android.graphics.drawable.Icon
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.net.wifi.IWifiManager
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.IUserManager
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.UserHandle
import android.system.Os
import android.util.Log
import com.kieronquinn.app.smartspacer.BuildConfig
import com.kieronquinn.app.smartspacer.ISmartspacerShizukuService
import com.kieronquinn.app.smartspacer.Smartspacer.Companion.PACKAGE_KEYGUARD
import com.kieronquinn.app.smartspacer.components.smartspace.session.SmartspaceSessionManager
import com.kieronquinn.app.smartspacer.flow.IFlowCallback
import com.kieronquinn.app.smartspacer.flow.IFlowSubscription
import com.kieronquinn.app.smartspacer.model.appshortcuts.AppShortcutIcon
import com.kieronquinn.app.smartspacer.model.appshortcuts.ShortcutQueryWrapper
import com.kieronquinn.app.smartspacer.model.ipc.CrashListenerEvent
import com.kieronquinn.app.smartspacer.model.ipc.PredictorSessionEvent
import com.kieronquinn.app.smartspacer.model.ipc.ProcessObserverEvent
import com.kieronquinn.app.smartspacer.model.ipc.TaskObserverEvent
import com.kieronquinn.app.smartspacer.repositories.CompatibilityRepository.CompatibilityReport.Companion.PACKAGE_PIXEL_LAUNCHER
import com.kieronquinn.app.smartspacer.repositories.PredictionRepository.PredictionSurface
import com.kieronquinn.app.smartspacer.utils.context.ShellContext
import com.kieronquinn.app.smartspacer.utils.extensions.connectToIpc
import com.kieronquinn.app.smartspacer.utils.extensions.foregroundProcess
import com.kieronquinn.app.smartspacer.utils.extensions.getIdentifier
import com.kieronquinn.app.smartspacer.utils.extensions.getIntent
import com.kieronquinn.app.smartspacer.utils.extensions.getPrivilegedConfiguredNetworks
import com.kieronquinn.app.smartspacer.utils.extensions.getUser
import com.kieronquinn.app.smartspacer.utils.extensions.processDied
import com.kieronquinn.app.smartspacer.utils.extensions.runWithClearedIdentity
import com.kieronquinn.app.smartspacer.utils.extensions.taskPackages
import com.kieronquinn.app.smartspacer.utils.extensions.toggleTorch
import com.topjohnwu.superuser.internal.Utils
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import rikka.shizuku.SystemServiceHelper
import java.util.concurrent.Executors
import kotlin.system.exitProcess

@Suppress("DEPRECATION")
@SuppressLint("WrongConstant", "RestrictedApi")
class SmartspacerShizukuService: ISmartspacerShizukuService.Stub() {

    companion object {
        //5 crashes in 10 seconds will trigger safe mode if required
        private const val CRASH_COUNT = 5
        private const val CRASH_BUFFER = 10_000L
        const val PACKAGE_SHELL = "com.android.shell"

        const val ROOT_UID = Process.ROOT_UID
        const val SHELL_UID = Process.SHELL_UID
        const val ROOT_PACKAGE = "android"
        const val SHELL_PACKAGE = "com.android.shell"
        private const val PACKAGE_ASI = "com.google.android.as"
    }

    private val canUseRoot = Process.myUid() == ROOT_UID

    init {
        //Switch to shell if needed, we can still spawn runtimes as root though
        if(canUseRoot){
            Os.setuid(SHELL_UID)
        }
    }

    private val context = Utils.getContext()
    private val shellContext = ShellContext(context, false)
    private val scope = MainScope()
    private var lastSmartspaceService: ComponentName? = null

    private val packageManager by lazy {
        context.packageManager
    }

    private val smartspaceSessionManagerLock = Any()
    private var smartspaceSessionManager: SmartspaceSessionManager? = null

    private val launcherApps by lazy {
        val proxy = SystemServiceHelper.getSystemService("launcherapps")
        ILauncherApps.Stub.asInterface(proxy)
    }

    private val activityTaskManager by lazy {
        val proxy = SystemServiceHelper.getSystemService("activity_task")
        IActivityTaskManager.Stub.asInterface(proxy)
    }

    private val activityManager by lazy {
        val stub = SystemServiceHelper.getSystemService("activity")
        IActivityManager.Stub.asInterface(stub)
    }

    private val userManager by lazy {
        val proxy = SystemServiceHelper.getSystemService("user")
        IUserManager.Stub.asInterface(proxy)
    }

    private val appPredictionManager by lazy {
        context.getSystemService("app_prediction") as? AppPredictionManager
    }

    private val wifiManager by lazy {
        val proxy = SystemServiceHelper.getSystemService("wifi")
        IWifiManager.Stub.asInterface(proxy)
    }

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    private val executor = Executors.newSingleThreadExecutor()
    private var suppressCrash = false
    private val lastCrashTimestamps = HashMap<String, HashSet<Long>>()
    private val crashEvents = MutableSharedFlow<CrashListenerEvent>()

    private fun getUserHandle(): UserHandle {
        return context.getUser()
    }

    private fun getUserId(): Int {
        return getUserHandle().getIdentifier()
    }

    private val attributionSource by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AttributionSource.Builder(Process.SHELL_UID)
                .setPackageName(PACKAGE_SHELL)
                .build()
        } else {
            throw RuntimeException("Requires Android 12")
        }
    }

    override fun ping() = true

    override fun isRoot() = canUseRoot

    override fun setSmartspaceService(
        component: ComponentName,
        userId: Int,
        killSystemUi: Boolean,
        killPackages: List<String>
    ) {
        val componentName = component.flattenToString()
        lastSmartspaceService = component
        runCommand("cmd smartspace set temporary-service $userId $componentName 30000")
        if(killSystemUi || killPackages.isNotEmpty()) {
            killPackages(killSystemUi, killPackages)
        }
    }

    private fun setLastSmartspaceService(userId: Int) {
        lastSmartspaceService?.let {
            setSmartspaceService(
                it,
                userId,
                false,
                emptyList()
            )
        }
    }

    override fun clearSmartspaceService(
        userId: Int,
        killSystemUi: Boolean,
        killPackages: List<String>
    ) {
        runCommand("cmd smartspace set temporary-service $userId")
        if(killSystemUi || killPackages.isNotEmpty()) {
            killPackages(killSystemUi, killPackages)
        }
    }

    override fun smartspaceSessions(
        applicationThread: IBinder,
        intent: Intent,
        callback: IFlowCallback
    ): IFlowSubscription {
        return getSmartspaceSessionManager(applicationThread)
            .smartspaceSessions(applicationThread, intent)
            .connectToIpc(callback, scope)
    }

    override fun destroySmartspaceSession(
        applicationThread: IBinder,
        intent: Intent,
        sessionId: SmartspaceSessionId
    ) {
        getSmartspaceSessionManager(applicationThread)
            .destroySmartspaceSession(applicationThread, intent, sessionId)
    }

    private fun predictionSession(
        surface: PredictionSurface,
        extras: Bundle
    ): Flow<PredictorSessionEvent> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return emptyFlow()
        }
        return channelFlow {
            val appPredictionContext = AppPredictionContext.Builder(context)
                .setUiSurface(surface.surface)
                .setExtras(extras)
                .setPredictedTargetCount(surface.limit)
                .build()
            val session = appPredictionManager?.createAppPredictionSession(
                appPredictionContext
            )?.also {
                it.registerPredictionUpdates(executor) { targets ->
                    trySend(PredictorSessionEvent(
                        surface, ParceledListSlice(targets)
                    ))
                }
                it.requestPredictionUpdate()
            }
            awaitClose {
                session?.destroy()
            }
        }
    }

    override fun predictorSession(
        surface: String,
        extras: Bundle,
        listener: IFlowCallback
    ): IFlowSubscription {
        return predictionSession(PredictionSurface.valueOf(surface), extras)
            .connectToIpc(listener, scope)
    }

    override fun toggleTorch() = runWithClearedIdentity {
        scope.launch {
            cameraManager.toggleTorch()
        }
        Unit
    }

    override fun getShortcuts(query: ShortcutQueryWrapper): ParceledListSlice<ShortcutInfo> {
        val token = clearCallingIdentity()
        val shortcuts = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            launcherApps.getShortcuts(
                PACKAGE_SHELL,
                query.toSystemShortcutQueryWrapper(),
                getUserHandle()
            ) as ParceledListSlice<ShortcutInfo>
        } else {
            launcherApps.getShortcuts(
                PACKAGE_SHELL,
                0,
                null,
                null,
                null,
                query.queryFlags,
                getUserHandle()
            )
        }
        restoreCallingIdentity(token)
        return shortcuts
    }

    override fun getAppShortcutIcon(packageName: String, shortcutId: String): AppShortcutIcon? {
        val token = clearCallingIdentity()
        //Occasionally the shortcut can be removed at exactly the wrong time, since we can't lock
        //the same way as the system, so return a null icon in that case.
        val result = try {
            val iconResId =
                launcherApps.getShortcutIconResId(PACKAGE_SHELL, packageName, shortcutId, getUserId())
            val iconUri =
                launcherApps.getShortcutIconUri(PACKAGE_SHELL, packageName, shortcutId, getUserId())
            val iconFd =
                launcherApps.getShortcutIconFd(PACKAGE_SHELL, packageName, shortcutId, getUserId())
            val icon = when {
                //Prioritise uri over res ID
                iconUri != null -> {
                    Icon.createWithContentUri(iconUri)
                }
                iconResId != 0 -> {
                    Icon.createWithResource(packageName, iconResId)
                }
                else -> null
            }
            AppShortcutIcon(icon = icon, descriptor = iconFd)
        }catch (e: NullPointerException){
            null
        }
        restoreCallingIdentity(token)
        return result
    }

    override fun startShortcut(packageName: String, shortcutId: String) {
        scope.launch {
            val token = clearCallingIdentity()
            allowBackgroundStarts()
            delay(250)
            launcherApps.startShortcut(
                PACKAGE_SHELL,
                packageName,
                null,
                shortcutId,
                null,
                null,
                getUserId()
            )
            delay(250)
            resetBackgroundStarts()
            restoreCallingIdentity(token)
        }
    }

    override fun getUserName(): String? {
        return try {
            userManager.userName
        }catch (e: SecurityException){
            null //Blocked on some devices
        }
    }

    private fun allowBackgroundStarts() {
        runCommand("cmd device_config put activity_manager default_background_activity_starts_enabled true")
    }

    private fun resetBackgroundStarts() {
        runCommand("cmd device_config put activity_manager default_background_activity_starts_enabled false")
    }

    override fun destroy() {
        scope.cancel()
        exitProcess(0)
    }

    private fun killPackages(
        systemUI: Boolean,
        packages: List<String>
    ) {
        suppressCrash = true
        if(systemUI) {
            if (canUseRoot) {
                runCommand("pkill systemui")
            } else {
                runCommand("am crash $PACKAGE_KEYGUARD")
            }
        }
        packages.forEach {
            runCommand("am force-stop $it")
        }
        scope.launch {
            delay(500L)
            suppressCrash = false
        }
    }

    private fun runCommand(vararg commands: String) {
        Runtime.getRuntime().let { runtime ->
            commands.forEach { runtime.exec(it) }
        }
    }

    override fun crashListener(listener: IFlowCallback): IFlowSubscription {
        return crashEvents.connectToIpc(listener, scope)
    }

    override fun taskObserver(callback: IFlowCallback): IFlowSubscription {
        return activityTaskManager.taskPackages(getUserId()).map {
            TaskObserverEvent(it)
        }.connectToIpc(callback, scope)
    }

    override fun resolvePendingIntent(pendingIntent: PendingIntent?): Intent? {
        if(pendingIntent == null) return null
        return pendingIntent.getIntent()
    }

    private fun getSmartspaceSessionManager(
        applicationThread: IBinder
    ): SmartspaceSessionManager {
        return synchronized (smartspaceSessionManagerLock) {
            smartspaceSessionManager ?: SmartspaceSessionManager.get(
                context,
                scope,
                activityManager,
                applicationThread,
                ::onAsiStopped
            ).also {
                smartspaceSessionManager = it
            }
        }
    }

    private fun setupCrashListener() = scope.launch {
        activityManager.processDied().collect { (uid, process) ->
            if (suppressCrash) return@collect
            val userId = UserHandle.getUserHandleForUid(uid).getIdentifier()
            val packages = packageManager.getPackagesForUid(uid) ?: return@collect
            packages.forEach { pkg ->
                onPackageDied(pkg, process, userId)
            }
        }
    }

    private fun onAsiStopped() {
        scope.launch {
            crashEvents.emit(CrashListenerEvent.OnAsiStopped)
        }
    }

    @Synchronized
    private fun onPackageDied(packageName: String, processName: String?, userId: Int) {
        if (userId != getUserId()) return
        // If process name is provided, ignore non-main process dying
        if (processName != null && processName != packageName) return
        when (packageName) {
            PACKAGE_ASI -> {
                onAsiStopped()
            }
            PACKAGE_PIXEL_LAUNCHER if (!suppressCrash) -> {
                // If the Pixel Launcher stops, it binds the wrong service, so quietly fix that
                setLastSmartspaceService(userId)
            }
            PACKAGE_KEYGUARD if (!suppressCrash) -> {
                // If SystemUI stops, it binds the wrong service, so quietly fix that
                setLastSmartspaceService(userId)
            }
        }
        val timestamps = lastCrashTimestamps[packageName] ?: HashSet()
        val now = System.currentTimeMillis()
        timestamps.removeIf {
            now - it > CRASH_BUFFER
        }
        timestamps.add(now)
        if (timestamps.size >= CRASH_COUNT) {
            scope.launch {
                crashEvents.tryEmit(CrashListenerEvent.OnPackageCrashed(packageName))
            }
        }
        lastCrashTimestamps[packageName] = timestamps
    }

    init {
        setupCrashListener()
        //Allow restricted settings automatically to help users who are using enhanced mode
        grantRestrictedSettings()
        //Hide the stop button in the Task Manager to prevent users from killing the service by mistake
        undoHideStopButtonInTaskManager()
    }

    override fun grantRestrictedSettings() {
        runCommand("cmd appops set ${BuildConfig.APPLICATION_ID} ACCESS_RESTRICTED_SETTINGS allow")
    }

    private fun undoHideStopButtonInTaskManager() {
        //Breaks battery optimisation toggle on some devices, undo earlier change if needed
        runCommand("cmd appops set ${BuildConfig.APPLICATION_ID} SYSTEM_EXEMPT_FROM_POWER_RESTRICTIONS deny")
    }

    override fun enableBluetooth() {
        runCommand("cmd bluetooth_manager enable")
    }

    override fun getSavedWiFiNetworks(): ParceledListSlice<*> {
        return wifiManager.getPrivilegedConfiguredNetworks(shellContext)
    }

    override fun processObserver(callback: IFlowCallback): IFlowSubscription {
        return activityManager.foregroundProcess().map {
            ProcessObserverEvent(it)
        }.connectToIpc(callback, scope)
    }

    override fun proxyContentProviderGetType(uri: Uri): String? {
        return runWithProxyProvider(uri) { getType(uri) }
    }

    override fun proxyContentProviderGetStreamTypes(
        uri: Uri,
        mimeTypeFilter: String
    ): Array<String>? {
        return runWithProxyProvider(uri) { getStreamTypes(uri, mimeTypeFilter) }
    }

    override fun proxyContentProviderOpenFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        return runWithProxyProvider(uri) {
            try {
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                        openFile(attributionSource, uri, mode, null)
                    }
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                        openFile(
                            PACKAGE_SHELL,
                            shellContext.attributionTag,
                            uri,
                            mode,
                            null,
                            Binder()
                        )
                    }
                    else -> {
                        openFile(PACKAGE_SHELL, uri, mode, null, Binder())
                    }
                }
            }catch (e: Throwable) {
                Log.e("Smartspacer", "Failed to proxy openFile", e)
                null
            }
        }
    }

    private fun <T> runWithProxyProvider(uri: Uri, block: IContentProvider.() -> T?): T? {
        return runWithClearedIdentity {
            val token = Binder()
            try {
                val provider = activityManager.getContentProviderExternal(
                    uri.authority,
                    getUserId(),
                    token,
                    "proxy"
                )?.provider
                provider?.let { block(it) }
            } finally {
                activityManager.removeContentProviderExternalAsUser(
                    uri.authority,
                    token,
                    getUserId()
                )
            }
        }
    }

}