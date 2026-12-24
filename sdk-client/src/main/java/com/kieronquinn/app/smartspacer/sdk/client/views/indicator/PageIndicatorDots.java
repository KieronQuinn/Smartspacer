/*
 * Copyright (C) 2016 The Android Open Source Project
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

package com.kieronquinn.app.smartspacer.sdk.client.views.indicator;

import static com.kieronquinn.app.smartspacer.sdk.client.views.indicator.PageIndicatorDotsMath.DOT_ALPHA_FRACTION;
import static com.kieronquinn.app.smartspacer.sdk.client.views.indicator.PageIndicatorDotsMath.ENTER_ANIMATION_DURATION;
import static com.kieronquinn.app.smartspacer.sdk.client.views.indicator.PageIndicatorDotsMath.ENTER_ANIMATION_OVERSHOOT_TENSION;
import static com.kieronquinn.app.smartspacer.sdk.client.views.indicator.PageIndicatorDotsMath.ENTER_ANIMATION_STAGGERED_DELAY;
import static com.kieronquinn.app.smartspacer.sdk.client.views.indicator.PageIndicatorDotsMath.ENTER_ANIMATION_START_DELAY;
import static com.kieronquinn.app.smartspacer.sdk.client.views.indicator.PageIndicatorDotsMath.calculateBounceAdjustment;
import static com.kieronquinn.app.smartspacer.sdk.client.views.indicator.PageIndicatorDotsMath.calculateBounceLeftAdjustment;
import static com.kieronquinn.app.smartspacer.sdk.client.views.indicator.PageIndicatorDotsMath.calculateBounceRightAdjustment;
import static com.kieronquinn.app.smartspacer.sdk.client.views.indicator.PageIndicatorDotsMath.calculateDotAlpha;
import static com.kieronquinn.app.smartspacer.sdk.client.views.indicator.PageIndicatorDotsMath.calculateDotWidth;
import static com.kieronquinn.app.smartspacer.sdk.client.views.indicator.PageIndicatorDotsMath.calculateProgress;
import static com.kieronquinn.app.smartspacer.sdk.client.views.indicator.PageIndicatorDotsMath.calculateScaleAdjustment;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.animation.ValueAnimator.AnimatorUpdateListener;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Paint.Style;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.util.FloatProperty;
import android.util.IntProperty;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewOutlineProvider;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.Nullable;
import androidx.annotation.RestrictTo;
import androidx.annotation.VisibleForTesting;

import com.kieronquinn.app.smartspacer.sdk.client.R;
import com.kieronquinn.app.smartspacer.sdk.client.utils.Extensions_ContextKt;

/**
 * {@link PageIndicator} which shows dots per page. The active page is shown with the current
 * accent color.
 * <p>
 * TODO(b/402258632): Split PageIndicatorDots into 2 different classes: FolderPageIndicator &
 * WorkspacePageIndicator. A lot of the functionality in this class is only used by one UI purpose.
 */
@RestrictTo(RestrictTo.Scope.LIBRARY)
public class PageIndicatorDots extends View implements Insettable, PageIndicator {
    private static final long ANIMATION_DURATION = 200;
    private static final int PAGINATION_FADE_DELAY = ViewConfiguration.getScrollDefaultDelay();
    private static final int PAGINATION_FADE_IN_DURATION = 83;
    private static final int PAGINATION_FADE_OUT_DURATION = 167;
    private static final int HEIGHT_MULTIPLIER = 4;
    private static final int PAGE_INDICATOR_ALPHA = 255;
    private static final int DOT_ALPHA = 128;
    private static final int VISIBLE_ALPHA = 255;
    private static final int INVISIBLE_ALPHA = 0;
    private final Paint mPaginationPaint;

    // This is used to optimize the onDraw method by not constructing a new RectF each draw.
    private static final RectF sTempRect = new RectF();
    private static final RectF sLastActiveRect = new RectF();

    private static final FloatProperty<PageIndicatorDots> CURRENT_POSITION =
            new FloatProperty<PageIndicatorDots>("current_position") {
                @Override
                public Float get(PageIndicatorDots obj) {
                    return obj.mCurrentPosition;
                }

                @Override
                public void setValue(PageIndicatorDots obj, float pos) {
                    obj.mCurrentPosition = pos;
                    obj.invalidate();
                    obj.invalidateOutline();
                }
            };

    private static final IntProperty<PageIndicatorDots> PAGINATION_ALPHA =
            new IntProperty<PageIndicatorDots>("pagination_alpha") {
                @Override
                public Integer get(PageIndicatorDots obj) {
                    return obj.mPaginationPaint.getAlpha();
                }

                @Override
                public void setValue(PageIndicatorDots obj, int alpha) {
                    obj.mPaginationPaint.setAlpha(alpha);
                    obj.invalidate();
                }
            };

    private final Handler mDelayedPaginationFadeHandler = new Handler(Looper.getMainLooper());
    private final float mDotRadius;
    private final float mGapWidth;
    private final float mCircleGap;
    private final boolean mIsRtl;

    private int mNumPages;
    private int mActivePage;
    private int mTotalScroll;
    private boolean mShouldAutoHide;
    private boolean mIsMoveAnimationQueued;
    private int mToAlpha;

    /**
     * The current position of the active dot including the animation progress.
     * For ex:
     * 0.0  => Active dot is at position 0
     * 0.33 => Active dot is at position 0 and is moving towards 1
     * 0.50 => Active dot is at position [0, 1]
     * 0.77 => Active dot has left position 0 and is collapsing towards position 1
     * 1.0  => Active dot is at position 1
     */
    private float mCurrentPosition;
    private int mLastPosition;
    private float mFinalPosition;
    private boolean mIsScrollPaused;
    @VisibleForTesting
    boolean mIsTwoPanels;
    private ObjectAnimator mAnimator;
    private @Nullable ObjectAnimator mAlphaAnimator;

    private float[] mEntryAnimationRadiusFactors;

    private final Runnable mHidePaginationRunnable =
            () -> animatePaginationToAlpha(INVISIBLE_ALPHA);

    public PageIndicatorDots(Context context) {
        this(context, null);
    }

    public PageIndicatorDots(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public PageIndicatorDots(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);

        mPaginationPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaginationPaint.setStyle(Style.FILL);
        int dotColor = Extensions_ContextKt.getAttrColor(context, R.attr.pageIndicatorDotColor);
        if (dotColor == 0) {
            dotColor = Extensions_ContextKt.getAttrColor(context, R.attr.pageIndicatorColor);
        }
        if (dotColor == 0) {
            dotColor = Extensions_ContextKt.getAttrColor(context, android.R.attr.textColorPrimary);
        }
        mPaginationPaint.setColor(dotColor);
        mDotRadius = getResources().getDimension(R.dimen.smartspace_page_indicator_dot_size) / 2;
        mGapWidth = getResources().getDimension(R.dimen.smartspace_page_indicator_gap_width);
        mCircleGap = mDotRadius * 2 + mGapWidth;
        setOutlineProvider(new MyOutlineProver());
        mIsRtl = Extensions_ContextKt.isRtl(context);
    }

    @Override
    public void setScroll(int currentScroll, int totalScroll) {
        if (currentScroll == 0 && totalScroll == 0) {
            CURRENT_POSITION.set(this, (float) mActivePage);
            return;
        }

        if (mNumPages <= 1) {
            return;
        }

        // Skip scroll update during binding. We will update it when binding completes.
        if (mIsScrollPaused) {
            return;
        }

        if (mShouldAutoHide) {
            animatePaginationToAlpha(VISIBLE_ALPHA);
        }

        if (mIsRtl) {
            currentScroll = totalScroll - currentScroll;
        }

        mTotalScroll = totalScroll;

        float scrollPerPage = (float) totalScroll / (mNumPages - 1);
        float position = currentScroll / scrollPerPage;

        if (mIsMoveAnimationQueued) {
            mCurrentPosition = position;
            // For jump animations, wait until we have scrolled to within 1 page away from the
            // final destination to start the animation. This has the effect of a smooth delay.
            if (Math.abs(mActivePage - position) <= 1) {
                animateToPosition(mActivePage);
            }
        } else if (mAnimator == null) {
            // mLastPosition is used to determine which dots should be growing / shrinking.
            // Update it when the scroll moves pages. Fling animations also update mLastPosition
            if (Math.abs(mLastPosition - position) > 1) {
                mLastPosition = Math.round(position);
            }
            mFinalPosition = mLastPosition + (position > mLastPosition ? 1 : -1);

            // Just show current position if slow scroll. Otherwise, fling animation is going
            CURRENT_POSITION.set(this, position);
        }

        float delta = Math.abs((int) position - position);
        if (mShouldAutoHide && !mIsMoveAnimationQueued && (delta < 0.1 || delta > 0.9)) {
            hideAfterDelay();
        }
    }

    @Override
    public void setShouldAutoHide(boolean shouldAutoHide) {
        mShouldAutoHide = shouldAutoHide;
        if (shouldAutoHide && mPaginationPaint.getAlpha() > INVISIBLE_ALPHA) {
            hideAfterDelay();
        } else if (!shouldAutoHide) {
            mDelayedPaginationFadeHandler.removeCallbacksAndMessages(null);
        }
    }

    @Override
    public void setPaintColor(int color) {
        mPaginationPaint.setColor(color);
        invalidate();
    }

    private void hideAfterDelay() {
        mDelayedPaginationFadeHandler.removeCallbacksAndMessages(null);
        mDelayedPaginationFadeHandler.postDelayed(mHidePaginationRunnable, PAGINATION_FADE_DELAY);
    }

    private void animatePaginationToAlpha(int alpha) {
        if (alpha == mToAlpha) {
            // Ignore the new animation if it is going to the same alpha as the current animation.
            return;
        }

        if (mAlphaAnimator != null) {
            mAlphaAnimator.cancel();
        }
        mAlphaAnimator = ObjectAnimator.ofInt(this, PAGINATION_ALPHA,
                alpha);
        // If we are animating to decrease the alpha, then it's a fade out animation
        // whereas if we are animating to increase the alpha, it's a fade in animation.
        mAlphaAnimator.setDuration(alpha < mToAlpha
                ? PAGINATION_FADE_OUT_DURATION
                : PAGINATION_FADE_IN_DURATION);
        mAlphaAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                mAlphaAnimator = null;
            }
        });
        mAlphaAnimator.start();
        mToAlpha = alpha;
    }

    /**
     * Pauses all currently running animations.
     */
    @Override
    public void pauseAnimations() {
        if (mAlphaAnimator != null) {
            mAlphaAnimator.pause();
        }
    }

    /**
     * Force-ends all currently running or paused animations.
     */
    @Override
    public void skipAnimationsToEnd() {
        if (mAlphaAnimator != null) {
            mAlphaAnimator.end();
        }
    }

    private void animateToPosition(float position) {
        mFinalPosition = position;
        if (mAnimator == null && Float.compare(mCurrentPosition, position) != 0) {
            mAnimator = ObjectAnimator.ofFloat(this, CURRENT_POSITION, position);
            mAnimator.addListener(new AnimationCycleListener());
            mAnimator.setDuration(ANIMATION_DURATION);
            // If user performs fling with only 11% of the distance to go, we don't want the
            // animation to be 150 ms long so we tether it to the scroll distance remaining.
            // Large jump scrolls can be more than 1, so we cap the animation time.
            float remainingScroll = Math.min(1, Math.abs(position - mCurrentPosition));
            mAnimator.setDuration((long) (ANIMATION_DURATION * remainingScroll));
            mAnimator.setInterpolator(new OvershootInterpolator());
            mIsMoveAnimationQueued = false;
            mAnimator.start();
        }
    }

    @Override
    public void stopAllAnimations() {
        if (mAnimator != null) {
            mAnimator.cancel();
            mAnimator = null;
        }
        mFinalPosition = mActivePage;
        CURRENT_POSITION.set(this, mFinalPosition);
    }

    /**
     * Sets up the page indicator to play the entry animation.
     * {@link #playEntryAnimation()} must be called after this.
     */
    @Override
    public void prepareEntryAnimation() {
        mEntryAnimationRadiusFactors = new float[mNumPages];
        invalidate();
    }

    // TODO(b/394355070): Verify Folder Entry Animation works correctly with visual updates
    @Override
    public void playEntryAnimation() {
        int count = mEntryAnimationRadiusFactors.length;
        if (count == 0) {
            mEntryAnimationRadiusFactors = null;
            invalidate();
            return;
        }

        Interpolator interpolator = new OvershootInterpolator(ENTER_ANIMATION_OVERSHOOT_TENSION);
        AnimatorSet animSet = new AnimatorSet();
        for (int i = 0; i < count; i++) {
            ValueAnimator anim = ValueAnimator.ofFloat(0, 1).setDuration(ENTER_ANIMATION_DURATION);
            final int index = i;
            anim.addUpdateListener(new AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    mEntryAnimationRadiusFactors[index] = (Float) animation.getAnimatedValue();
                    invalidate();
                }
            });
            anim.setInterpolator(interpolator);
            anim.setStartDelay(ENTER_ANIMATION_START_DELAY + ENTER_ANIMATION_STAGGERED_DELAY * i);
            animSet.play(anim);
        }

        animSet.addListener(new AnimatorListenerAdapter() {

            @Override
            public void onAnimationEnd(Animator animation) {
                mEntryAnimationRadiusFactors = null;
                invalidateOutline();
                invalidate();
            }
        });
        animSet.start();
    }

    /**
     * Performs a move-bounce animation upon fling. Flings happen in between 2 positions. Either we
     * are coming from the right one, and going to the left, or vice versa. Ex. 3.7 current pos with
     * left swipe means last=3, target=4. Slow scroll page-changes also update mLastPosition.
     */
    @Override
    public void setActiveMarker(int activePage) {
        // In unfolded foldables, every page has two CellLayouts, so we need to halve the active
        // page for it to be accurate.
        if (mIsTwoPanels) {
            activePage = activePage / 2;
        }

        if (mActivePage != activePage) {
            mLastPosition = mActivePage;
            mActivePage = activePage;

            // If the animation is a local snap, then immediately perform it. Otherwise, delay
            // snap animation until current scroll is within 1 page of the target page.
            if (Math.abs(mActivePage - mCurrentPosition) <= 1) {
                animateToPosition(activePage);
            } else {
                mFinalPosition = activePage;
                mIsMoveAnimationQueued = true;
            }
     }
    }

    @Override
    public void setMarkersCount(int numMarkers) {
        mNumPages = numMarkers;

        // If the last page gets removed we want to go to the previous page.
        if (mNumPages > 0 && mNumPages == mActivePage) {
            mActivePage--;
            CURRENT_POSITION.set(this, (float) mActivePage);
        }

        requestLayout();
    }

    @Override
    public void setPauseScroll(boolean pause, boolean isTwoPanels) {
        mIsTwoPanels = isTwoPanels;

        // Reapply correct current position which was skipped during setScroll.
        if (mIsScrollPaused && !pause) {
            CURRENT_POSITION.set(this, (float) mActivePage);
        }

        mIsScrollPaused = pause;
    }

    /**
     * Returns the expected width of the page indicator.
     */
    public static float getExpectedWidth(int numPages, float dotRadius, float gapWidth) {
        if (numPages < 2) return 4 * dotRadius;
        return ((numPages - 1) * gapWidth) + ((1 + numPages) * dotRadius * 2);
    }

    /**
     * Returns the expected height of the page indicator.
     */
    public static float getExpectedHeight(float dotRadius) {
        return HEIGHT_MULTIPLIER * dotRadius;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // Add extra spacing of mDotRadius on all sides so than entry animation could be run
        int width = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY ?
                MeasureSpec.getSize(widthMeasureSpec) :
                (int) getExpectedWidth(mNumPages, mDotRadius, mGapWidth) + getPaddingLeft()
                        + getPaddingRight();
        int height = MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(heightMeasureSpec)
                : (int) getExpectedHeight(mDotRadius) + getPaddingTop() + getPaddingBottom();
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mNumPages < 2) {
            return;
        }

        if (mShouldAutoHide && mTotalScroll == 0) {
            mPaginationPaint.setAlpha(INVISIBLE_ALPHA);
            return;
        }

        float circleGap = mCircleGap;
        float x = ((float) getWidth() / 2) - (mCircleGap * ((float) mNumPages - 1) / 2);
        float y = getHeight() / 2;

        // Save the current alpha value, so we can reset to it again after drawing the dots
        int alpha = mPaginationPaint.getAlpha();

        if (mEntryAnimationRadiusFactors != null) {
            x -= mDotRadius;
            if (mIsRtl) {
                x = getWidth() - x;
                circleGap = -circleGap;
            }
            sTempRect.top = y - mDotRadius;
            sTempRect.bottom = y + mDotRadius;

            for (int i = 0; i < mEntryAnimationRadiusFactors.length; i++) {
                if (i == mActivePage) {
                    if (mIsRtl) {
                        sTempRect.left = x - (mDotRadius * 3);
                        sTempRect.right = x + mDotRadius;
                        x += circleGap - (mDotRadius * 2);
                    } else {
                        sTempRect.left = x - mDotRadius;
                        sTempRect.right = x + (mDotRadius * 3);
                        x += circleGap + (mDotRadius * 2);
                    }
                    scale(sTempRect, mEntryAnimationRadiusFactors[i]);
                    float scaledRadius = mDotRadius * mEntryAnimationRadiusFactors[i];
                    mPaginationPaint.setAlpha(PAGE_INDICATOR_ALPHA);
                    canvas.drawRoundRect(sTempRect, scaledRadius, scaledRadius,
                            mPaginationPaint);
                } else {
                    mPaginationPaint.setAlpha(DOT_ALPHA);
                    canvas.drawCircle(x, y, mDotRadius * mEntryAnimationRadiusFactors[i],
                            mPaginationPaint);
                    x += circleGap;
                }
            }
        } else {

            int nonActiveAlpha = (int) (alpha * DOT_ALPHA_FRACTION);

            float diameter = 2 * mDotRadius;
            sTempRect.top = y - mDotRadius;
            sTempRect.bottom = y + mDotRadius;
            sTempRect.left = x - diameter;

            float currentPosition = mCurrentPosition;
            float lastPosition = mLastPosition;
            float finalPosition = mFinalPosition;

            if (mIsRtl) {
                currentPosition = mNumPages - currentPosition - 1;
                lastPosition = mNumPages - lastPosition - 1;
                finalPosition = mNumPages - finalPosition - 1;
            }

            // Calculate the progress of the animation. The numerator is the distance from the
            // start while the denominator is the total distance from start to end. Progress can
            // be greater than 1 if performing a snap animation. In the case that the last and
            // final positions are equivalent, we divide by 1 rather than 0 to avoid NaN, which
            // screws up the math and has the effect of turning page indicator dots invisible.
            float progress = calculateProgress(currentPosition, lastPosition, finalPosition);
            float bounceAdjustment = calculateBounceAdjustment(progress, diameter);

            // Here we draw the dots, one at a time from the left-most dot to the right-most dot
            // 1.0 => 000000 000000111111 000000
            // 1.3 => 000000 0000001111 11000000
            // 1.6 => 000000 00000011 1111000000
            // 2.0 => 000000 000000 111111000000
            for (int i = 0; i < mNumPages; i++) {
                // Adjust alpha and width based on the progress of the animation. Smaller dots
                // will also be more transparent, and larger dots more opaque.
                mPaginationPaint.setAlpha((int) calculateDotAlpha(
                        /* index= */ i,
                        /* previousPosition= */ lastPosition,
                        /* finalPosition= */ finalPosition,
                        /* progress= */ progress,
                        /* maxAlpha= */ (float) alpha,
                        /* nonActiveAlpha= */ (float) nonActiveAlpha));
                sTempRect.right = sTempRect.left + calculateDotWidth(
                        /* index= */ i,
                        /* previousPosition= */ lastPosition,
                        /* finalPosition= */ finalPosition,
                        /* progress= */ progress,
                        /* diameter= */ diameter);

                // Save x position before adjusting right edge for bounce animation. This keeps
                // the dots in the same centered locations, avoiding an accordion appearance.
                x = sTempRect.right + mGapWidth;

                sTempRect.left += calculateBounceLeftAdjustment(
                        /* index= */ i,
                        /* previousPosition= */ lastPosition,
                        /* finalPosition= */ finalPosition,
                        /* bounceAdjustment= */ bounceAdjustment);
                sTempRect.right += calculateBounceRightAdjustment(
                        /* index= */ i,
                        /* previousPosition= */ lastPosition,
                        /* finalPosition= */ finalPosition,
                        /* bounceAdjustment= */ bounceAdjustment);

                if (Math.round(mCurrentPosition) == i) {
                    sLastActiveRect.set(sTempRect);
                    if (mCurrentPosition == 0) {
                        // The outline is calculated before onDraw is called. If the user has
                        // paginated, closed the folder, and opened the folder again, the
                        // first drawn outline will use stale bounds.
                        // Invalidation is cheap, and is only needed when scroll is 0.
                        invalidateOutline();
                    }
                }
                canvas.drawRoundRect(sTempRect, mDotRadius, mDotRadius, mPaginationPaint);

                sTempRect.left = x;
            }
        }
        // Reset the alpha so it doesn't become progressively more transparent each onDraw call
        mPaginationPaint.setAlpha(alpha);
    }

    private static void scale(RectF rect, float factor) {
        float horizontalAdjustment = calculateScaleAdjustment(rect.width(), factor);
        float verticalAdjustment = calculateScaleAdjustment(rect.height(), factor);

        rect.top -= verticalAdjustment;
        rect.bottom += verticalAdjustment;

        rect.left -= horizontalAdjustment;
        rect.right += horizontalAdjustment;
    }

    @VisibleForTesting
    int getActivePage() {
        return mActivePage;
    }

    @VisibleForTesting
    int getNumPages() {
        return mNumPages;
    }

    @VisibleForTesting
    float getCurrentPosition() {
        return mCurrentPosition;
    }

    private class MyOutlineProver extends ViewOutlineProvider {

        @Override
        public void getOutline(View view, Outline outline) {
            if (mEntryAnimationRadiusFactors == null) {
                RectF activeRect = sLastActiveRect;
                outline.setRoundRect(
                        (int) activeRect.left,
                        (int) activeRect.top,
                        (int) activeRect.right,
                        (int) activeRect.bottom,
                        mDotRadius
                );
            }
        }
    }

    /**
     * Listener for keep running the animation until the final state is reached.
     */
    private class AnimationCycleListener extends AnimatorListenerAdapter {

        private boolean mCancelled = false;

        @Override
        public void onAnimationCancel(Animator animation) {
            mCancelled = true;
        }

        @Override
        public void onAnimationEnd(Animator animation) {
            if (!mCancelled) {
                if (mShouldAutoHide) {
                    hideAfterDelay();
                }
                mAnimator = null;
                animateToPosition(mFinalPosition);
            }
        }
    }

    /**
     * We need to override setInsets to prevent InsettableFrameLayout from applying different
     * margins on the pagination.
     */
    @Override
    public void setInsets(Rect insets) {
    }
}
