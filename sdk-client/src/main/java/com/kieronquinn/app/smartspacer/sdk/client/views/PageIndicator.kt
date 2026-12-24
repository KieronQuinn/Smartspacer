package com.kieronquinn.app.smartspacer.sdk.client.views

import android.content.Context
import android.util.AttributeSet
import com.kieronquinn.app.smartspacer.sdk.client.utils.getAttrColor
import com.kieronquinn.app.smartspacer.sdk.client.views.indicator.PageIndicatorDotsWithArrows

class PageIndicator @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : PageIndicatorDotsWithArrows(context, attrs, defStyleAttr) {

    private val defaultTintColour by lazy {
        context.getAttrColor(android.R.attr.textColorPrimary)
    }

    private var _tintColour: Int? = null

    private val tintColour
        get() = _tintColour ?: defaultTintColour

    private var currentPageIndex = -1
    private var numPages = 0

    fun setNumPages(numPages: Int) {
        this.numPages = numPages
        setMarkersCount(numPages)
        val initialPage = if (currentPageIndex in 0 until numPages) currentPageIndex else 0
        currentPageIndex = initialPage
        setActiveMarker(initialPage)
        if (numPages > 1) {
            val totalScroll = (numPages - 1) * 1000
            val currentScroll = initialPage * 1000
            setScroll(currentScroll, totalScroll)
        } else {
            setScroll(0, 0)
        }
        _tintColour?.let { setPaintColor(it) }
    }

    fun setPageOffset(position: Int, positionOffset: Float) {
        if (currentPageIndex != position) {
            currentPageIndex = position
            setActiveMarker(position)
        }
        if (numPages > 1) {
            val totalScroll = (numPages - 1) * 1000
            val currentScroll = ((position + positionOffset) * 1000).toInt()
            setScroll(currentScroll, totalScroll)
        } else {
            setScroll(0, 0)
        }
    }

    /**
     *  Sets the tint colour of the dots. This will automatically reload the dots with the colour
     *  applied.
     */
    fun setTintColour(tintColour: Int) {
        _tintColour = tintColour
        updateTintColour()
    }

    private fun updateTintColour() {
        setPaintColor(this.tintColour)
    }

    init {
        updateTintColour()
    }

}
