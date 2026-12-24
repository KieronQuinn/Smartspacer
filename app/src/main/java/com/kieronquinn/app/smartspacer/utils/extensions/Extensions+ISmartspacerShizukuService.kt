package com.kieronquinn.app.smartspacer.utils.extensions

import android.content.Intent
import android.os.Bundle
import android.os.IBinder
import com.kieronquinn.app.smartspacer.ISmartspacerShizukuService
import com.kieronquinn.app.smartspacer.model.ipc.CrashListenerEvent
import com.kieronquinn.app.smartspacer.model.ipc.PredictorSessionEvent
import com.kieronquinn.app.smartspacer.model.ipc.ProcessObserverEvent
import com.kieronquinn.app.smartspacer.model.ipc.SmartspaceSessionEvent
import com.kieronquinn.app.smartspacer.model.ipc.TaskObserverEvent
import com.kieronquinn.app.smartspacer.repositories.PredictionRepository.PredictionSurface

fun ISmartspacerShizukuService.predictorSession(
    surface: PredictionSurface,
    extras: Bundle = Bundle.EMPTY
) = ipcCallbackFlow<PredictorSessionEvent> {
    predictorSession(surface.name, extras, it)
}

fun ISmartspacerShizukuService.smartspaceSessions(
    applicationThread: IBinder,
    serviceIntent: Intent
) = ipcCallbackFlow<SmartspaceSessionEvent> {
    smartspaceSessions(applicationThread, serviceIntent, it)
}

fun ISmartspacerShizukuService.taskObserver() = ipcCallbackFlow<TaskObserverEvent> {
    taskObserver(it)
}

fun ISmartspacerShizukuService.processObserver() = ipcCallbackFlow<ProcessObserverEvent> {
    processObserver(it)
}

fun ISmartspacerShizukuService.crashListener() = ipcCallbackFlow<CrashListenerEvent> {
    crashListener(it)
}