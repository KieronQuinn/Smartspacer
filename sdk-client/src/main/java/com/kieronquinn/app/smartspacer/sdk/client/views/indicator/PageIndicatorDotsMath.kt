/*
 * Copyright (C) 2026 The Android Open Source Project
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

import kotlin.math.abs
import kotlin.math.max

/** Shared math utilities for PageIndicatorDots (View and Compose versions). */
internal object PageIndicatorDotsMath {

    /** The fraction of alpha for non-active dots. Matches (int)(255 * 0.5) / 255f. */
    const val DOT_ALPHA_FRACTION = 127f / 255f

    /** The start delay for the entry animation in milliseconds. */
    const val ENTER_ANIMATION_START_DELAY = 300

    /** The staggered delay between each dot's entry animation in milliseconds. */
    const val ENTER_ANIMATION_STAGGERED_DELAY = 150

    /** The duration of the entry animation for each dot in milliseconds. */
    const val ENTER_ANIMATION_DURATION = 400

    /** The overshoot tension for the entry animation. */
    const val ENTER_ANIMATION_OVERSHOOT_TENSION = 4.9f

    /** Calculates the progress of the dot transition. */
    @JvmStatic
    fun calculateProgress(
        currentPosition: Float,
        previousPosition: Float,
        finalPosition: Float,
    ): Float {
        return abs(currentPosition - previousPosition) /
                max(1f, abs(finalPosition - previousPosition))
    }

    /** Calculates the bounce adjustment for the overshoot phase. */
    @JvmStatic
    fun calculateBounceAdjustment(progress: Float, diameter: Float): Float {
        return max(progress - 1f, 0f) * diameter
    }

    /** Calculates the extra width for a dot based on its index and the animation progress. */
    @JvmStatic
    fun calculateDotWidth(
        index: Int,
        previousPosition: Float,
        finalPosition: Float,
        progress: Float,
        diameter: Float,
    ): Float {
        val widthAdjustment =
            if (index.toFloat() == previousPosition) {
                1f - progress
            } else if (index.toFloat() == finalPosition) {
                progress
            } else {
                0f
            }
        return diameter + (diameter * widthAdjustment)
    }

    /** Calculates the dot alpha based on its index and the animation progress. */
    @JvmStatic
    fun calculateDotAlpha(
        index: Int,
        previousPosition: Float,
        finalPosition: Float,
        progress: Float,
        maxAlpha: Float,
        nonActiveAlpha: Float,
    ): Float {
        val alphaAdjustment = progress.coerceAtMost(1f) * (maxAlpha - nonActiveAlpha)
        return if (index.toFloat() == previousPosition) {
            maxAlpha - alphaAdjustment
        } else if (index.toFloat() == finalPosition) {
            nonActiveAlpha + alphaAdjustment
        } else {
            nonActiveAlpha
        }
    }

    /** Calculates the left bounce adjustment for a dot. */
    @JvmStatic
    fun calculateBounceLeftAdjustment(
        index: Int,
        previousPosition: Float,
        finalPosition: Float,
        bounceAdjustment: Float,
    ): Float {
        if (bounceAdjustment <= 0) return 0f
        val i = index.toFloat()
        return when {
            // Target dot moving Left-to-Right
            i == finalPosition && previousPosition < finalPosition -> -bounceAdjustment
            // Passed-over dots moving Right-to-Left
            i > finalPosition && i <= previousPosition && previousPosition > finalPosition ->
                bounceAdjustment
            else -> 0f
        }
    }

    /** Calculates the right bounce adjustment for a dot. */
    @JvmStatic
    fun calculateBounceRightAdjustment(
        index: Int,
        previousPosition: Float,
        finalPosition: Float,
        bounceAdjustment: Float,
    ): Float {
        if (bounceAdjustment <= 0) return 0f
        val i = index.toFloat()
        return when {
            // Target dot moving Right-to-Left
            i == finalPosition && previousPosition > finalPosition -> bounceAdjustment
            // Passed-over dots moving Left-to-Right
            i >= previousPosition && i < finalPosition && previousPosition < finalPosition ->
                -bounceAdjustment
            else -> 0f
        }
    }

    /** Calculates the adjustment for a dimension (width or height) when scaling from the center. */
    @JvmStatic
    fun calculateScaleAdjustment(dimension: Float, factor: Float): Float {
        return dimension * (factor - 1f) / 2f
    }
}
