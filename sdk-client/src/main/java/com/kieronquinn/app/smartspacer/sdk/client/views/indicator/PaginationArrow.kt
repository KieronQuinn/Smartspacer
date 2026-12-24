/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.kieronquinn.app.smartspacer.sdk.client.views.indicator

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.widget.ImageButton
import androidx.annotation.RestrictTo
import androidx.core.content.ContextCompat
import com.kieronquinn.app.smartspacer.sdk.client.R
import com.kieronquinn.app.smartspacer.sdk.client.utils.getAttrColor
import kotlin.math.abs


/**
 * Handles logic for the pagination arrow. The foreground and background images and the pressed /
 * hovered state UX.
 */
@RestrictTo(RestrictTo.Scope.LIBRARY)
@SuppressLint("AppCompatCustomView")
class PaginationArrow(context: Context, attrs: AttributeSet) : ImageButton(context, attrs) {
    private val bgCircle =
        GradientDrawable()
            .apply {
                shape = GradientDrawable.OVAL
                setColor(
                    context.getAttrColor(R.attr.pageIndicatorArrowBgColor)
                )
            }
            .let {
                val inset =
                    abs(resources.getDimensionPixelSize(R.dimen.smartspace_page_indicator_arrow_margin_compensation))
                InsetDrawable(it, inset)
            }

    init {
        foreground = ContextCompat.getDrawable(context, R.drawable.ic_smartspacer_page_indicator_arrow)
        val states = StateListDrawable()

        // Focused state
        val focusRingSize = dpToPx(FOCUS_RING_SIZE_DP)
        val focusRing =
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setSize(focusRingSize, focusRingSize)
                setStroke(
                    dpToPx(FOCUS_RING_STROKE_WIDTH_DP),
                    context.getAttrColor(R.attr.pageIndicatorFocusOutlineColor),
                )
            }
        val focusLayer =
            LayerDrawable(arrayOf(focusRing)).apply {
                setLayerGravity(0, Gravity.CENTER)
            }
        states.addState(
            intArrayOf(android.R.attr.state_focused, android.R.attr.state_enabled),
            focusLayer,
        )

        // Pressed state
        val pressedDrawable = bgCircle?.constantState?.newDrawable()?.mutate()
        pressedDrawable?.alpha = BACKGROUND_PRESSED_OPACITY
        states.addState(
            intArrayOf(android.R.attr.state_pressed, android.R.attr.state_enabled),
            pressedDrawable,
        )

        // Hovered state
        val hoveredDrawable = bgCircle?.constantState?.newDrawable()?.mutate()
        hoveredDrawable?.alpha = BACKGROUND_HOVERED_OPACITY
        states.addState(
            intArrayOf(android.R.attr.state_hovered, android.R.attr.state_enabled),
            hoveredDrawable,
        )

        // Default state
        states.addState(intArrayOf(), null)

        background = states
    }

    fun dpToPx(dp: Float): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        alpha = if (enabled) FULLY_OPAQUE else DISABLED_ARROW_OPACITY
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean {
        when (event?.action) {
            MotionEvent.ACTION_DOWN -> {
                background = bgCircle
                background.alpha = BACKGROUND_PRESSED_OPACITY
            }

            MotionEvent.ACTION_UP -> background = null
        }
        return super.onTouchEvent(event)
    }

    override fun onHoverEvent(event: MotionEvent?): Boolean {
        when (event?.action) {
            MotionEvent.ACTION_HOVER_ENTER -> {
                background = bgCircle
                background.alpha = BACKGROUND_HOVERED_OPACITY
            }

            MotionEvent.ACTION_HOVER_EXIT -> background = null
        }
        return super.onHoverEvent(event)
    }

    companion object {
        const val FULLY_OPAQUE = 1f
        const val DISABLED_ARROW_OPACITY = .38f

        // alpha ints are 0 - 255; the former being transparent and the latter being fully opaque
        internal const val BACKGROUND_HOVERED_OPACITY = 28 // 11%
        internal const val BACKGROUND_PRESSED_OPACITY = 38 // 15%

        private const val FOCUS_RING_SIZE_DP = 32f
        private const val FOCUS_RING_STROKE_WIDTH_DP = 3f
    }
}
