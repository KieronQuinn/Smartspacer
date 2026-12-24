package com.kieronquinn.app.smartspacer.repositories

import android.content.Context
import com.kieronquinn.app.smartspacer.components.smartspace.requirements.RecentTaskRequirement
import com.kieronquinn.app.smartspacer.sdk.provider.SmartspacerRequirementProvider
import com.kieronquinn.app.smartspacer.utils.extensions.taskObserver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

interface RecentTasksRepository {

    val recentTaskPackages: StateFlow<List<String>>

}

class RecentTasksRepositoryImpl(
    private val context: Context,
    shizuku: ShizukuServiceRepository,
    private val scope: CoroutineScope = MainScope()
): RecentTasksRepository {

    override val recentTaskPackages = shizuku.shizukuService.flatMapLatest { service ->
        if(service == null) return@flatMapLatest flowOf(emptyList())
        service.taskObserver().map { it.packages }
    }.flowOn(Dispatchers.IO).stateIn(scope, SharingStarted.Eagerly, emptyList())

    private fun setupListener() = scope.launch {
        yield()
        recentTaskPackages.collect {
            SmartspacerRequirementProvider.notifyChange(context, RecentTaskRequirement::class.java)
        }
    }

    init {
        setupListener()
    }

}