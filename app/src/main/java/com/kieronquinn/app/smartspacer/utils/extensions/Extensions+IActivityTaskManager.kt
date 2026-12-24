package com.kieronquinn.app.smartspacer.utils.extensions

import android.app.ActivityManager
import android.app.IActivityTaskManager
import android.content.pm.ParceledListSlice
import com.kieronquinn.app.smartspacer.utils.task.TaskListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

fun IActivityTaskManager.taskPackages(userId: Int) = callbackFlow {
    val listener = TaskListener {
        trySend(getCurrentTasks(userId))
    }
    trySend(getCurrentTasks(userId))
    registerTaskStackListener(listener)
    awaitClose {
        unregisterTaskStackListener(listener)
    }
}.flowOn(Dispatchers.IO).debounce(250L).distinctUntilChanged()

private fun IActivityTaskManager.getCurrentTasks(userId: Int): List<String> {
    val tasks = getRecentTasks(
        Int.MAX_VALUE, 0, userId
    ) as ParceledListSlice<ActivityManager.RecentTaskInfo>
    return tasks.list.mapNotNull {
        it.topActivity?.packageName ?: it.baseActivity?.packageName ?: it.origActivity?.packageName
    }.distinct()
}