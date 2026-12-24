package com.kieronquinn.app.smartspacer.service

import android.annotation.SuppressLint
import android.app.IActivityManager
import android.app.IApplicationThread
import android.content.Intent
import android.os.IBinder
import android.os.Process
import com.kieronquinn.app.smartspacer.ISmartspacerSuiService
import com.kieronquinn.app.smartspacer.flow.IFlowCallback
import com.kieronquinn.app.smartspacer.flow.IFlowSubscription
import com.kieronquinn.app.smartspacer.model.ipc.ProcessObserverEvent
import com.kieronquinn.app.smartspacer.service.SmartspacerShizukuService.Companion.PACKAGE_SHELL
import com.kieronquinn.app.smartspacer.utils.extensions.broadcastIntentWithFeatureCompat
import com.kieronquinn.app.smartspacer.utils.extensions.connectToIpc
import com.kieronquinn.app.smartspacer.utils.extensions.foregroundProcess
import com.kieronquinn.app.smartspacer.utils.extensions.getIdentifier
import com.kieronquinn.app.smartspacer.utils.extensions.packageHasPermission
import com.kieronquinn.app.smartspacer.utils.extensions.prepareToLeaveProcess
import com.topjohnwu.superuser.internal.Utils
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.map
import rikka.shizuku.SystemServiceHelper
import kotlin.system.exitProcess

@Suppress("DEPRECATION")
@SuppressLint("WrongConstant", "RestrictedApi")
class SmartspacerSuiService: ISmartspacerSuiService.Stub() {

    companion object {
        private const val PERMISSION_CAPTURE_AUDIO_HOTWORD =
            "android.permission.CAPTURE_AUDIO_HOTWORD"
    }

    private val canUseRoot = Process.myUid() == Process.ROOT_UID
    private val context = Utils.getContext()
    private val scope = MainScope()

    private val activityManager by lazy {
        val stub = SystemServiceHelper.getSystemService("activity")
        IActivityManager.Stub.asInterface(stub)
    }

    override fun ping(): Boolean {
        return true
    }

    override fun isCompatible(): Boolean {
        //Either root or Shell having CAPTURE_AUDIO_HOTWORD are required to access the receiver
        return canUseRoot || context.packageManager.packageHasPermission(
            PACKAGE_SHELL, PERMISSION_CAPTURE_AUDIO_HOTWORD
        )
    }

    override fun sendPrivilegedBroadcast(
        applicationThread: IBinder,
        attributionTag: String?,
        intent: Intent
    ) {
        val identifier = Process.myUserHandle().getIdentifier()
        val thread = IApplicationThread.Stub.asInterface(applicationThread)
        intent.prepareToLeaveProcess(context)
        activityManager.broadcastIntentWithFeatureCompat(
            thread, attributionTag, intent, null, identifier
        )
    }

    override fun processObserver(callback: IFlowCallback): IFlowSubscription {
        return activityManager.foregroundProcess().map {
            ProcessObserverEvent(it)
        }.connectToIpc(callback, scope)
    }

    override fun isRoot() = canUseRoot

    override fun startActivityPrivileged(intent: Intent) {
        activityManager.startActivity(
            null,
            "android",
            intent,
            intent.resolveType(context),
            null,
            null,
            0,
            intent.flags,
            null,
            null
        )
    }

    override fun destroy() {
        scope.cancel()
        exitProcess(0)
    }

}