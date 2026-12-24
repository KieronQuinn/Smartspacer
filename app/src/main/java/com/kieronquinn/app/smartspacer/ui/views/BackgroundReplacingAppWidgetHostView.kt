package com.kieronquinn.app.smartspacer.ui.views

import android.content.Context
import android.graphics.Outline
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.RemoteViewsHidden
import com.kieronquinn.app.smartspacer.repositories.ExpandedRepository
import com.kieronquinn.app.smartspacer.repositories.SmartspacerSettingsRepository.ExpandedMonetWidgetBackground
import com.kieronquinn.app.smartspacer.utils.appwidget.RoundedCornerEnforcement
import com.kieronquinn.app.smartspacer.utils.extensions.getBackgroundForBlur
import com.kieronquinn.app.smartspacer.utils.extensions.isColorDark
import com.kieronquinn.monetcompat.core.MonetCompat
import org.koin.core.component.inject

open class BackgroundReplacingAppWidgetHostView: RoundedCornersEnforcingAppWidgetHostView {

    constructor(context: Context): super(context)
    constructor(
        context: Context, interactionHandler: RemoteViewsHidden.InteractionHandler
    ): super(context, interactionHandler)
    constructor(
        context: Context, onClickHandler: RemoteViewsHidden.OnClickHandler
    ): super(context, onClickHandler)

    private val monet = MonetCompat.getInstance()
    private val expandedRepository by inject<ExpandedRepository>()

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        replaceBackground()
    }

    private fun replaceBackground() {
        val background: View? = RoundedCornerEnforcement.findBackground(
            this
        )
        val backgroundColour = background?.getBackgroundColour()
        val monetBackground = expandedRepository.widgetUseMonetBackground
        if (backgroundColour != null && monetBackground != ExpandedMonetWidgetBackground.DISABLED) {
            val isColourDark = backgroundColour.isColorDark()
            val tintColor = when (monetBackground) {
                ExpandedMonetWidgetBackground.OPAQUE -> {
                    monet.getBackgroundColor(context, isColourDark)
                }
                ExpandedMonetWidgetBackground.SEMI_TRANSPARENT -> {
                    monet.getBackgroundForBlur(context, isColourDark)
                }
            }
            val roundedDrawable = GradientDrawable().apply {
                setColor(tintColor)
                cornerRadius = mEnforcedCornerRadius
            }
            background.background = roundedDrawable
            background.clipToOutline = true
            background.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View?, outline: Outline) {
                    outline.setRoundRect(
                        0,
                        0,
                        view?.width ?: 0,
                        view?.height ?: 0,
                        mEnforcedCornerRadius
                    )
                }
            }
        }
    }

    private fun View.getBackgroundColour(): Int? {
        return when (val background = this.background) {
            is ColorDrawable -> background.color
            is GradientDrawable -> background.color?.defaultColor
            else -> null
        }
    }

}