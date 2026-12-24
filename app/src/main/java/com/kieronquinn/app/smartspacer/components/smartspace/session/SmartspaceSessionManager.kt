package com.kieronquinn.app.smartspacer.components.smartspace.session

import android.app.IActivityManager
import android.app.smartspace.SmartspaceConfig
import android.app.smartspace.SmartspaceSessionId
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.SystemProperties
import com.kieronquinn.app.smartspacer.model.ipc.SmartspaceSessionEvent
import com.kieronquinn.app.smartspacer.sdk.model.UiSurface
import com.kieronquinn.app.smartspacer.utils.extensions.canSpoofBind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import org.koin.core.component.KoinComponent
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

abstract class SmartspaceSessionManager: KoinComponent {

    companion object {
        private const val PROP_FORCE_SYSTEM_SMARTSPACE = "debug.smartspacer.force_system_smartspace"

        fun get(
            context: Context,
            scope: CoroutineScope,
            activityManager: IActivityManager,
            applicationThread: IBinder,
            onAsiStopped: () -> Unit
        ): SmartspaceSessionManager {
            return if (!activityManager.canSpoofBind(context, applicationThread) ||
                SystemProperties.getBoolean(PROP_FORCE_SYSTEM_SMARTSPACE, false)) {
                SystemSmartspaceSessionManager(context)
            } else {
                SmartspacerSmartspaceSessionManager(
                    context,
                    scope,
                    activityManager,
                    onAsiStopped
                )
            }
        }
    }

    protected val executor: ExecutorService = Executors.newSingleThreadExecutor()

    abstract fun smartspaceSessions(
        applicationThread: IBinder,
        intent: Intent
    ): Flow<SmartspaceSessionEvent>

    abstract fun destroySmartspaceSession(
        applicationThread: IBinder,
        intent: Intent,
        sessionId: SmartspaceSessionId
    )

    abstract fun close()

    protected fun createConfig(context: Context, surface: UiSurface): SmartspaceConfig {
        return SmartspaceConfig.Builder(context, surface.surface)
            .setSmartspaceTargetCount(5)
            .build()
    }

}