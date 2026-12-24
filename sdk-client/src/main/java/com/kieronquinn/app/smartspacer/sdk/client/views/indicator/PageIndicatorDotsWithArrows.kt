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

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Rect
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.annotation.RestrictTo
import com.kieronquinn.app.smartspacer.sdk.client.R
import com.kieronquinn.app.smartspacer.sdk.client.utils.isDesktopFormFactor

@RestrictTo(RestrictTo.Scope.LIBRARY)
open class PageIndicatorDotsWithArrows
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) :
    FrameLayout(context, attrs, defStyleAttr), PageIndicator, Insettable {

    private var leftArrow: PaginationArrow
    private var rightArrow: PaginationArrow
    private var pageIndicator: PageIndicator
    private var pageIndicatorContentContainer: LinearLayout
    private var markersCount: Int = 0
    private var activePage: Int = 0
    private var showArrowsForLongClick = false

    init {
        LayoutInflater.from(context).inflate(R.layout.smartspace_page_indicator_dots_with_arrows, this, true)
        pageIndicatorContentContainer = findViewById(R.id.page_indicator_content_container)
        leftArrow = pageIndicatorContentContainer.findViewById(R.id.left_indicator_arrow)
        rightArrow = pageIndicatorContentContainer.findViewById(R.id.right_indicator_arrow)
        pageIndicator = pageIndicatorContentContainer.findViewById(R.id.page_indicator_dots)

        val spacing =
            resources.getDimensionPixelSize(R.dimen.smartspace_page_indicator_dots_horizontal_padding)
        (pageIndicator as View).apply { setPadding(spacing, paddingTop, spacing, paddingBottom) }
    }

    override fun setScroll(currentScroll: Int, totalScroll: Int) =
        pageIndicator.setScroll(currentScroll, totalScroll)

    override fun setActiveMarker(activePage: Int) {
        pageIndicator.setActiveMarker(activePage)
        this.activePage = activePage
        updateArrowVisibility()
    }

    override fun setMarkersCount(numMarkers: Int) {
        pageIndicator.setMarkersCount(numMarkers)
        markersCount = numMarkers
        updateArrowVisibility()
        updateBackgroundVisibility()
    }

    private fun updateArrowVisibility() {
        // if the markersCount is only 1 or less there is no reason to show the arrows
        setArrowsVisible(markersCount > 1 && (context.isDesktopFormFactor || showArrowsForLongClick))

        // This logic handles when the counter is on the corners when can't scroll anymore
        if (context.isDesktopFormFactor || showArrowsForLongClick) {
            leftArrow.isEnabled = 0 != activePage
            rightArrow.isEnabled = markersCount != activePage + 1
        }
    }

    override fun setArrowClickListener(listener: PageIndicatorArrowClickListener?) {
        leftArrow.setOnClickListener { listener?.onArrowClick(Direction.START) }
        rightArrow.setOnClickListener { listener?.onArrowClick(Direction.END) }
    }

    private fun setArrowsVisible(visible: Boolean) {
        val visibility = if (visible) VISIBLE else GONE
        leftArrow.visibility = visibility
        rightArrow.visibility = visibility
    }

    private fun updateBackgroundVisibility() {
        pageIndicatorContentContainer.background.alpha =
            if (markersCount > 1 && (context.isDesktopFormFactor || showArrowsForLongClick)) 255
            else 0
    }

    /**
     * We need to override setInsets to prevent InsettableFrameLayout from applying different
     * margins on the pagination.
     */
    override fun setInsets(insets: Rect?) {}

    override fun setPauseScroll(pause: Boolean, isTwoPanels: Boolean) =
        pageIndicator.setPauseScroll(pause, isTwoPanels)

    override fun setShouldAutoHide(shouldAutoHide: Boolean) =
        pageIndicator.setShouldAutoHide(shouldAutoHide)

    override fun pauseAnimations() = pageIndicator.pauseAnimations()

    override fun skipAnimationsToEnd() = pageIndicator.skipAnimationsToEnd()

    override fun setPaintColor(color: Int) {
        pageIndicator.setPaintColor(color)
        leftArrow.foregroundTintList = ColorStateList.valueOf(color)
        rightArrow.foregroundTintList = ColorStateList.valueOf(color)
    }

    init {
        setOnLongClickListener {
            if (context.isDesktopFormFactor) return@setOnLongClickListener false
            showArrowsForLongClick = !showArrowsForLongClick
            updateArrowVisibility()
            updateBackgroundVisibility()
            true
        }
    }

}
