package com.kieronquinn.app.smartspacer.sdk.client.views.remoteviews

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.graphics.Color
import com.kieronquinn.app.smartspacer.sdk.client.databinding.SmartspacePageRemoteviewsBinding
import com.kieronquinn.app.smartspacer.sdk.client.utils.setOnClick
import com.kieronquinn.app.smartspacer.sdk.client.utils.wrap
import com.kieronquinn.app.smartspacer.sdk.client.views.base.SmartspacerBasePageView
import com.kieronquinn.app.smartspacer.sdk.model.SmartspaceTarget
import com.kieronquinn.app.smartspacer.sdk.utils.copy

class SmartspacerRemoteViewsPageView(
    context: Context
): SmartspacerBasePageView<SmartspacePageRemoteviewsBinding>(
    context,
    SmartspacePageRemoteviewsBinding::inflate
) {

    private var appWidgetHostViewCreator = { context: Context ->
        AppWidgetHostView(context)
    }

    override suspend fun setTarget(
        target: SmartspaceTarget,
        interactionListener: SmartspaceTargetInteractionListener?,
        tintColour: Int,
        applyShadow: Boolean,
        isAod: Boolean
    ) = with(binding.root) {
        removeAllViews()
        val widgetContext = context.applicationContext
        val host = appWidgetHostViewCreator(widgetContext).apply {
            setAppWidget(-1, target.widget)
            updateAppWidget(
                target.remoteViews?.copy()
                    ?.wrap(widgetContext, tintColour == Color.BLACK)
            )
            layoutParams = LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.MATCH_PARENT
            )
            isClickable = true
            isFocusable = true
            setOnClick(target, target.headerAction, interactionListener)
        }
        addView(host)
    }

    fun setAppWidgetHostViewCreator(creator: (Context) -> AppWidgetHostView) {
        appWidgetHostViewCreator = creator
    }

}