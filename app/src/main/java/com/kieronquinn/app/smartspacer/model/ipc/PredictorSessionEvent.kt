package com.kieronquinn.app.smartspacer.model.ipc

import android.app.prediction.AppTarget
import android.content.pm.ParceledListSlice
import com.kieronquinn.app.smartspacer.repositories.PredictionRepository.PredictionSurface
import kotlinx.parcelize.Parcelize

@Parcelize
data class PredictorSessionEvent(
    override val surface: PredictionSurface,
    override val items: ParceledListSlice<AppTarget>
): SessionEvent<AppTarget, PredictionSurface>(surface, items) {
    val targets: List<AppTarget>
        get() = items.list
}
