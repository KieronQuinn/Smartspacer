package com.kieronquinn.app.smartspacer.model.ipc

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class TaskObserverEvent(
    val packages: List<String>
): Parcelable
