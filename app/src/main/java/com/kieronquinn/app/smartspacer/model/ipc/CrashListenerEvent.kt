package com.kieronquinn.app.smartspacer.model.ipc

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
sealed class CrashListenerEvent: Parcelable {
    data class OnPackageCrashed(val packageName: String): CrashListenerEvent()
    data object OnAsiStopped: CrashListenerEvent()
}