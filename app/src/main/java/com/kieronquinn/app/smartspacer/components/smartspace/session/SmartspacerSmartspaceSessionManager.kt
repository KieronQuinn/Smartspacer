package com.kieronquinn.app.smartspacer.components.smartspace.session

import android.app.IActivityManager
import android.app.IApplicationThread
import android.app.IServiceConnection
import android.app.smartspace.SmartspaceSessionId
import android.app.smartspace.SmartspaceTarget
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ParceledListSlice
import android.os.DeadObjectException
import android.os.IBinder
import android.service.smartspace.ISmartspaceService
import com.kieronquinn.app.smartspacer.components.smartspace.session.SmartspaceSession.OnTargetsAvailableListener
import com.kieronquinn.app.smartspacer.model.ipc.SmartspaceSessionEvent
import com.kieronquinn.app.smartspacer.sdk.model.UiSurface
import com.kieronquinn.app.smartspacer.utils.extensions.bindServiceInstanceCompat
import com.kieronquinn.app.smartspacer.utils.extensions.getMainThreadHandler
import com.kieronquinn.app.smartspacer.utils.extensions.getServiceDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

/**
 *  Directly binds to the Smartspace service rather than relying on the system. More reliable than
 *  going via the system, but relies on an Android exploit that has been patched on newer versions.
 */
class SmartspacerSmartspaceSessionManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val activityManager: IActivityManager,
    private val onAsiStopped: () -> Unit
): SmartspaceSessionManager() {

    companion object {
        private const val BIND_TIMEOUT = 2500L
    }

    private val bindLock = Mutex()
    private var serviceConnection: IServiceConnection? = null
    private var binderService: IBinder? = null
    private var service: ISmartspaceService? = null
    private var serviceDeferred: CompletableDeferred<ISmartspaceService>? = null
    private val handler = context.getMainThreadHandler()

    private val deathRecipient = IBinder.DeathRecipient {
        serviceConnection = null
        binderService = null
        service = null
        serviceDeferred = null
        onAsiStopped()
    }

    private val serviceConnectionCallback = object: ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            service.linkToDeath(deathRecipient, 0)
            val connection = ISmartspaceService.Stub.asInterface(service)
            binderService = service
            this@SmartspacerSmartspaceSessionManager.service = connection
            serviceDeferred?.complete(connection)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            binderService = null
            serviceConnection = null
            serviceDeferred = null
        }
    }

    /**
     *  We can't use the normal suspend coroutine setup here since [bindService] must be called on
     *  the same thread as the caller, so instead we call [bindService] and await its bind
     */
    private fun ensureServiceBound(
        applicationThread: IBinder,
        serviceIntent: Intent
    ) {
        if (service != null && binderService?.isBinderAlive == true) return
        if (serviceConnection != null) return // Bind already in progress

        serviceDeferred = CompletableDeferred()
        val dispatcher = context.getServiceDispatcher(serviceConnectionCallback, handler, 0)
        this.serviceConnection = dispatcher
        bindService(dispatcher.asBinder(), applicationThread, serviceIntent)
    }

    private suspend fun getService(): ISmartspaceService? {
        service?.let {
            if (binderService?.isBinderAlive == true) return it
        }
        val deferred = serviceDeferred ?: return null
        return withTimeoutOrNull(BIND_TIMEOUT.milliseconds) {
            deferred.await()
        }
    }

    private suspend fun <T> runWithServiceLocked(
        block: ISmartspaceService.() -> T
    ): T? = bindLock.withLock {
        val currentService = getService() ?: return null
        try {
            block(currentService)
        } catch (e: DeadObjectException) {
            service = null
            binderService = null
            serviceConnection = null
            serviceDeferred = null
            null
        }
    }

    override fun smartspaceSessions(
        applicationThread: IBinder,
        intent: Intent
    ): Flow<SmartspaceSessionEvent> {
        ensureServiceBound(applicationThread, intent)
        return channelFlow {
            val sessions = runWithServiceLocked {
                UiSurface.entries.map { surface ->
                    val config = createConfig(context, surface)
                    SmartspaceSession(this, context, config).apply {
                        addOnTargetsAvailableListener(
                            executor,
                            object : OnTargetsAvailableListener {
                                override fun onTargetsAvailable(targets: List<SmartspaceTarget?>) {
                                    val targets = ParceledListSlice(targets.filterNotNull())
                                    trySend(SmartspaceSessionEvent(surface, targets))
                                }
                            }
                        )
                    }
                }
            }
            awaitClose {
                sessions?.forEach {
                    it.close()
                }
            }
        }
    }

    override fun destroySmartspaceSession(
        applicationThread: IBinder,
        intent: Intent,
        sessionId: SmartspaceSessionId
    ) {
        ensureServiceBound(applicationThread, intent)
        scope.launch {
            runWithServiceLocked {
                onDestroySmartspaceSession(sessionId)
            }
        }
    }

    override fun close() {
        binderService?.let {
            unbindService(it)
            service = null
            binderService = null
            serviceConnection = null
            serviceDeferred = null
        }
    }

    private fun bindService(
        serviceConnection: IBinder,
        applicationThread: IBinder,
        serviceIntent: Intent
    ): Int {
        return activityManager.bindServiceInstanceCompat(
            context,
            IServiceConnection.Stub.asInterface(serviceConnection),
            IApplicationThread.Stub.asInterface(applicationThread),
            null,
            serviceIntent,
            Context.BIND_AUTO_CREATE,
            "com.android.systemui"
        )
    }

    private fun unbindService(serviceConnection: IBinder) {
        activityManager.unbindService(
            IServiceConnection.Stub.asInterface(serviceConnection)
        )
    }
}