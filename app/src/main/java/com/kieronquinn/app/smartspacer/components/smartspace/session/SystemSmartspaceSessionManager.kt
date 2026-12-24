package com.kieronquinn.app.smartspacer.components.smartspace.session

import android.app.smartspace.ISmartspaceManager
import android.app.smartspace.SmartspaceSessionId
import android.content.Context
import android.content.Intent
import android.content.pm.ParceledListSlice
import android.os.IBinder
import com.kieronquinn.app.smartspacer.model.ipc.SmartspaceSessionEvent
import com.kieronquinn.app.smartspacer.sdk.model.UiSurface
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import rikka.shizuku.SystemServiceHelper

/**
 *  Communicates with the stock Smartspace service via a session which survives after Smartspacer's
 *  service overrides it. This breaks some functionality (like sending events back to the service),
 *  but is the only way of working since direct binding was patched.
 */
class SystemSmartspaceSessionManager(private val context: Context): SmartspaceSessionManager() {

    private val system by lazy {
        val proxy = SystemServiceHelper.getSystemService("smartspace")
        ISmartspaceManager.Stub.asInterface(proxy)
    }

    private val smartspaceManager by lazy {
        context.getSystemService("smartspace") as android.app.smartspace.SmartspaceManager
    }

    override fun smartspaceSessions(
        applicationThread: IBinder,
        intent: Intent
    ): Flow<SmartspaceSessionEvent> = channelFlow {
        val sessions = UiSurface.entries.map { surface ->
            val config = createConfig(context, surface)
            smartspaceManager.createSmartspaceSession(config).apply {
                addOnTargetsAvailableListener(
                    executor
                ) {
                    val event = SmartspaceSessionEvent(surface, ParceledListSlice(it))
                    trySend(event)
                }
            }
        }
        awaitClose {
            sessions.forEach {
                it.close()
            }
        }
    }

    override fun destroySmartspaceSession(
        applicationThread: IBinder,
        intent: Intent,
        sessionId: SmartspaceSessionId
    ) {
        system.destroySmartspaceSession(sessionId)
    }

    override fun close() {
        // No-op
    }

}