package com.kieronquinn.app.smartspacer.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kieronquinn.app.smartspacer.repositories.AppWidgetRepository
import com.kieronquinn.app.smartspacer.service.SmartspacerBackgroundService
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class PackageReplacedReceiver: BroadcastReceiver(), KoinComponent {

    private val appWidgetRepository by inject<AppWidgetRepository>()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        SmartspacerBackgroundService.startServiceIfNeeded(context)
        appWidgetRepository.forceUpdateAllWidgets()
    }

}
