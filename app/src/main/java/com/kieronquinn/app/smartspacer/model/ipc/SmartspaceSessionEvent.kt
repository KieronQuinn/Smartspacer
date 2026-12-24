package com.kieronquinn.app.smartspacer.model.ipc

import android.app.smartspace.SmartspaceTarget
import android.content.pm.ParceledListSlice
import com.kieronquinn.app.smartspacer.sdk.model.UiSurface
import kotlinx.parcelize.Parcelize

@Parcelize
data class SmartspaceSessionEvent(
    override val surface: UiSurface,
    override val items: ParceledListSlice<SmartspaceTarget>
): SessionEvent<SmartspaceTarget, UiSurface>(surface, items) {
    val targets: List<SmartspaceTarget>
        get() = items.list
}
