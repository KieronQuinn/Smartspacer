package com.kieronquinn.app.smartspacer.model.ipc

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class ProcessObserverEvent(val packageName: String): Parcelable
