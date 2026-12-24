package com.kieronquinn.app.smartspacer.utils.extensions

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.kieronquinn.app.smartspacer.ISmartspacerSuiService
import com.kieronquinn.app.smartspacer.model.ipc.ProcessObserverEvent

/**
 *  Sends a broadcast of [intent] as root.
 */
@SuppressLint("NewApi") //Exists, just hidden
fun ISmartspacerSuiService.sendBroadcast(context: Context, intent: Intent) {
    val applicationThread = context.getIApplicationThread()
    val attributionTag = ContextCompat.getAttributionTag(context)
    return sendPrivilegedBroadcast(applicationThread.asBinder(), attributionTag, intent)
}

fun ISmartspacerSuiService.processObserver() = ipcCallbackFlow<ProcessObserverEvent> {
    processObserver(it)
}