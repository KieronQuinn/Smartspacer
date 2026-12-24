package com.kieronquinn.app.smartspacer.repositories

import android.app.prediction.AppTarget
import android.app.prediction.AppTargetId
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Bundle
import android.os.Process
import com.kieronquinn.app.smartspacer.components.smartspace.requirements.AppPredictionRequirement
import com.kieronquinn.app.smartspacer.components.smartspace.requirements.AppPredictionRequirement.AppPredictionRequirementData
import com.kieronquinn.app.smartspacer.model.database.RequirementDataType
import com.kieronquinn.app.smartspacer.model.ipc.PredictorSessionEvent
import com.kieronquinn.app.smartspacer.repositories.PredictionRepository.PredictionSurface
import com.kieronquinn.app.smartspacer.sdk.provider.SmartspacerRequirementProvider
import com.kieronquinn.app.smartspacer.utils.extensions.getAppPredictionComponent
import com.kieronquinn.app.smartspacer.utils.extensions.predictorSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import org.jetbrains.annotations.VisibleForTesting

interface PredictionRepository {

    companion object {
        const val EXTRA_ADDED_WIDGETS = "added_app_widgets"

        fun AppWidgetProviderInfo.toAppTarget(): AppTarget {
            return AppTarget.Builder(
                AppTargetId("widget:${provider.packageName}"),
                provider.packageName,
                Process.myUserHandle()
            ).setClassName(provider.className).build()
        }
    }

    val appPredictions: StateFlow<List<String>>
    val appPredictionRequirements: Flow<List<AppPredictionRequirementData>?>

    fun isSupported(): Boolean
    fun getWidgetPredictions(extras: Bundle): Flow<PredictorSessionEvent>

    enum class PredictionSurface(val surface: String, val limit: Int) {
        HOME("home", 5), WIDGETS("widgets", 20)
    }

}

class PredictionRepositoryImpl(
    private val context: Context,
    private val shizuku: ShizukuServiceRepository,
    dataRepository: DataRepository,
    private val scope: CoroutineScope = MainScope()
): PredictionRepository {

    private val appPredictionComponent = context.getAppPredictionComponent()

    override val appPredictions = shizuku.shizukuService.flatMapLatest { service ->
        if (service == null) return@flatMapLatest flowOf(emptyList())
        service.predictorSession(PredictionSurface.HOME).map {
            it.targets.sortedBy { target -> target.rank }.map { target -> target.packageName }
        }
    }.flowOn(Dispatchers.IO).stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val appPredictionRequirements = dataRepository.getRequirementData(
        RequirementDataType.APP_PREDICTION, AppPredictionRequirementData::class.java
    ).flowOn(Dispatchers.IO).stateIn(scope, SharingStarted.Eagerly, null)

    override fun getWidgetPredictions(extras: Bundle) = shizuku.shizukuService.flatMapLatest {
        val service = it ?: return@flatMapLatest emptyFlow()
        service.predictorSession(PredictionSurface.WIDGETS, extras)
    }

    override fun isSupported(): Boolean {
        return shizuku.isReady.value && appPredictionComponent != null
    }

    @VisibleForTesting
    fun setupListener() = scope.launch {
        yield()
        var lastPredictions = emptyList<String>()
        combine(appPredictions, appPredictionRequirements) { predictions, requirements ->
            val affectedApps = setOf(*(lastPredictions + predictions).toTypedArray())
            lastPredictions = predictions
            requirements?.forEach { requirement ->
                if(affectedApps.contains(requirement.packageName)){
                    notifyRequirement(requirement.id)
                }
            }
        }.collect()
    }

    private fun notifyRequirement(id: String) {
        SmartspacerRequirementProvider.notifyChange(context, AppPredictionRequirement::class.java, id)
    }

    init {
        setupListener()
    }

}