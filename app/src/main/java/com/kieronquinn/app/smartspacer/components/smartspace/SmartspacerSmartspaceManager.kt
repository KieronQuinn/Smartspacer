package com.kieronquinn.app.smartspacer.components.smartspace

import android.app.smartspace.SmartspaceSessionId
import android.content.Context
import android.content.Intent
import com.kieronquinn.app.smartspacer.model.ipc.SmartspaceSessionEvent
import com.kieronquinn.app.smartspacer.repositories.ShizukuServiceRepository
import com.kieronquinn.app.smartspacer.utils.extensions.getDefaultSmartspaceComponent
import com.kieronquinn.app.smartspacer.utils.extensions.getIApplicationThread
import com.kieronquinn.app.smartspacer.utils.extensions.smartspaceSessions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 *  Replacement for [android.app.smartspace.SmartspaceManager] that runs via Shizuku and uses flows
 *  to auto-close the session. Also includes a dedicated [destroySmartspaceSession] outside of the
 *  session to clear stale sessions.
 */
class SmartspacerSmartspaceManager(context: Context): KoinComponent {

    private val shizuku by inject<ShizukuServiceRepository>()

    private val serviceIntent = context.getDefaultSmartspaceComponent()?.let {
        Intent("android.service.smartspace.SmartspaceService").apply {
            component = it
        }
    }

    private val applicationThread by lazy {
        context.getIApplicationThread().asBinder()
    }

    val isAvailable = serviceIntent != null

    suspend fun createSmartspaceSessions(): Flow<SmartspaceSessionEvent> {
        val intent = serviceIntent ?: return emptyFlow()
        return shizuku.runWithService {
            it.smartspaceSessions(applicationThread, intent)
        }.unwrap() ?: emptyFlow()
    }

    suspend fun destroySmartspaceSession(sessionId: SmartspaceSessionId) {
        shizuku.runWithService {
            it.destroySmartspaceSession(applicationThread, serviceIntent, sessionId)
        }
    }

}