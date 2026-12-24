package com.kieronquinn.app.smartspacer.utils.extensions

import android.annotation.SuppressLint
import android.app.Activity
import android.app.IActivityManager
import android.app.IApplicationThread
import android.app.IProcessObserver
import android.app.IServiceConnection
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.UserHandle
import android.util.Log
import androidx.core.os.BuildCompat.isAtLeastT
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.concurrent.ConcurrentHashMap

fun IActivityManager.processDied() = callbackFlow {
    val processNameMap = ConcurrentHashMap<Int, String>()

    try {
        runningAppProcesses?.forEach { info ->
            processNameMap[info.pid] = info.processName
        }
    } catch (e: Exception) {
        // Process lookup failed, will fall back to assuming all deaths are for the main process
    }

    val observer = object: IProcessObserver.Stub() {
        override fun onProcessDied(pid: Int, uid: Int) {
            val processName = processNameMap.remove(pid)
            trySend(uid to processName)
        }

        override fun onForegroundActivitiesChanged(
            pid: Int,
            uid: Int,
            foregroundActivities: Boolean
        ) {
            //No-op
        }

        override fun onForegroundServicesChanged(pid: Int, uid: Int, serviceTypes: Int) {
            //No-op
        }

        override fun onProcessStarted(
            pid: Int,
            processUid: Int,
            packageUid: Int,
            packageName: String?,
            processName: String?
        ) {
            if (processName != null) {
                processNameMap[pid] = processName
            }
        }
    }
    registerProcessObserver(observer)
    awaitClose {
        unregisterProcessObserver(observer)
    }
}



/**
 *  Finds a given PID in the running apps and returns its process name, which seems to be the
 *  package name.
 */
fun IActivityManager.getPackageNameForPid(pid: Int): String? {
    val rawName = runningAppProcesses.find { it.pid == pid }?.processName
    return if (rawName?.contains(":") == true) {
        rawName.substring(0, rawName.indexOf(":"))
    } else rawName
}

fun IActivityManager.foregroundProcess() = callbackFlow {
    val processObserver = object: IProcessObserver.Stub() {
        override fun onForegroundActivitiesChanged(
            pid: Int,
            uid: Int,
            foregroundActivities: Boolean
        ) {
            if (!foregroundActivities) return
            val packageName = getPackageNameForPid(pid) ?: return
            trySend(packageName)
        }

        override fun onProcessDied(pid: Int, uid: Int) {
            //No-op
        }

        override fun onForegroundServicesChanged(pid: Int, uid: Int, serviceTypes: Int) {
            //No-op
        }

        override fun onProcessStarted(
            pid: Int,
            processUid: Int,
            packageUid: Int,
            packageName: String?,
            processName: String?
        ) {
            //No-op
        }
    }
    registerProcessObserver(processObserver)
    awaitClose {
        unregisterProcessObserver(processObserver)
    }
}.distinctUntilChanged()

/**
 *  Handles differences between calls on Android 11 and 12+
 */
@SuppressLint("UnsafeOptInUsageError")
fun IActivityManager.broadcastIntentWithFeatureCompat(
    thread: IApplicationThread,
    attributionTag: String?,
    intent: Intent,
    intentType: String?,
    identifier: Int
) {
    val options = arrayOf(
        IActivityManager::broadcastIntentOptionA,
        IActivityManager::broadcastIntentOptionB,
        IActivityManager::broadcastIntentOptionC,
        IActivityManager::broadcastIntentOptionD,
    )
    options.firstOrNull {
        it.invoke(this, thread, attributionTag, intent, intentType, identifier) == null
    } ?: throw NoSuchMethodError("Failed to find broadcastIntentWithFeature method")
}

private fun IActivityManager.broadcastIntentOptionA(
    thread: IApplicationThread,
    attributionTag: String?,
    intent: Intent,
    intentType: String?,
    identifier: Int
): Throwable? {
    return try {
        broadcastIntentWithFeature(
            thread,
            attributionTag,
            intent,
            intentType,
            null,
            Activity.RESULT_OK,
            null,
            null,
            null,
            null,
            null,
            -1,
            null,
            false,
            false,
            identifier
        )
        null
    }catch (e: NoSuchMethodError){
        e
    }
}

private fun IActivityManager.broadcastIntentOptionB(
    thread: IApplicationThread,
    attributionTag: String?,
    intent: Intent,
    intentType: String?,
    identifier: Int
): Throwable? {
    return try {
        broadcastIntentWithFeature(
            thread,
            attributionTag,
            intent,
            intentType,
            null,
            Activity.RESULT_OK,
            null,
            null,
            null,
            null,
            -1,
            null,
            false,
            false,
            identifier
        )
        null
    }catch (e: NoSuchMethodError){
        e
    }
}

private fun IActivityManager.broadcastIntentOptionC(
    thread: IApplicationThread,
    attributionTag: String?,
    intent: Intent,
    intentType: String?,
    identifier: Int
): Throwable? {
    return try {
        broadcastIntentWithFeature(
            thread,
            attributionTag,
            intent,
            intentType,
            null,
            Activity.RESULT_OK,
            null,
            null,
            null,
            -1,
            null,
            false,
            false,
            identifier
        )
        null
    }catch (e: NoSuchMethodError){
        e
    }
}

private fun IActivityManager.broadcastIntentOptionD(
    thread: IApplicationThread,
    attributionTag: String?,
    intent: Intent,
    intentType: String?,
    identifier: Int
): Throwable? {
    return try {
        broadcastIntent(
            thread,
            intent,
            intentType,
            null,
            Activity.RESULT_OK,
            null,
            null,
            null,
            -1,
            null,
            false,
            false,
            identifier
        )
        null
    }catch (e: NoSuchMethodError){
        e
    }
}

fun IActivityManager.bindServiceInstanceCompat(
    context: Context,
    serviceConnection: IServiceConnection,
    thread: IApplicationThread?,
    token: IBinder?,
    intent: Intent,
    flags: Int,
    packageNameOverride: String? = null,
    throwSecurityException: Boolean = false
): Int {
    try {
        val packageName = packageNameOverride
            ?: Context::class.java.getMethod("getOpPackageName").invoke(context) as String
        val userHandle = Context::class.java.getMethod("getUser").invoke(context) as UserHandle
        val identifier =
            UserHandle::class.java.getMethod("getIdentifier").invoke(userHandle) as Int
        Intent::class.java.getMethod("prepareToLeaveProcess", Context::class.java)
            .invoke(intent, context)
        return bindServiceInstanceCompat(
            thread,
            token,
            intent,
            null,
            serviceConnection,
            flags,
            null,
            packageName,
            identifier
        )
    } catch (e: Exception) {
        Log.e("ServiceBind", "Error binding service", e)
        if (throwSecurityException && e is SecurityException) {
            throw e
        }
        return 0
    }
}

@SuppressLint("UnsafeOptInUsageError")
private fun IActivityManager.bindServiceInstanceCompat(
    caller: IApplicationThread?,
    token: IBinder?,
    service: Intent?,
    resolvedType: String?,
    connection: IServiceConnection?,
    flags: Int,
    instanceName: String?,
    callingPackage: String?,
    userId: Int
): Int {
    return when {
        isAtLeastU() -> {
            bindServiceInstance(
                caller,
                token,
                service,
                resolvedType,
                connection,
                flags.toLong(),
                instanceName,
                callingPackage,
                userId
            )
        }
        isAtLeastT() -> {
            bindServiceInstance(
                caller,
                token,
                service,
                resolvedType,
                connection,
                flags,
                instanceName,
                callingPackage,
                userId
            )
        }
        else -> {
            bindIsolatedService(
                caller,
                token,
                service,
                resolvedType,
                connection,
                flags,
                instanceName,
                callingPackage,
                userId
            )
        }
    }
}

/**
 *  Check if we can bind a service while spoofing a package name. This was patched in Android 17
 *  finally, the check that is now in place throws a [SecurityException] BEFORE checking the service
 *  exists, so we can use this to quickly know if the device has the patch or not.
 */
fun IActivityManager.canSpoofBind(context: Context, applicationThread: IBinder): Boolean {
    return try {
        bindServiceInstanceCompat(
            context,
            noOpServiceConnection(),
            IApplicationThread.Stub.asInterface(applicationThread),
            null,
            Intent(),
            Context.BIND_AUTO_CREATE,
            "com.android.systemui",
            true
        )
        true
    } catch (e: SecurityException) {
        false
    }
}

private fun noOpServiceConnection() = object : IServiceConnection.Stub() {
    override fun connected(name: ComponentName?, service: IBinder?, dead: Boolean) {
        // No-op
    }
}