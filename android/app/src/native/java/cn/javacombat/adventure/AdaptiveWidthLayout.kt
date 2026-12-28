package cn.javacombat.adventure

import android.animation.ValueAnimator
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Adaptive Width Scaling Engine:
 * Measures a single child at its true natural width; if it overflows the narrow mobile viewport,
 * smoothly scales it down (down to `minScale`) with iOS non-linear damping (`EASE_IOS`) and
 * adjusts measured height proportionally so zero content clips and zero awkward dead space appears.
 */
internal class AdaptiveWidthLayout(
    context: Context,
    private val minScale: Float = 0.62f,
    private val motion: Boolean = true,
    private val centerHorizontally: Boolean = false,
    private val animateInitial: Boolean = false,
) : ViewGroup(context) {

    private var currentScale = 1f
    private var targetScale = 1f
    private var hasMeasuredOnce = false
    private var naturalW = 0
    private var naturalH = 0
    private var scaleAnim: ValueAnimator? = null
    private var pendingScale: Float? = null

    init {
        clipChildren = false
        clipToPadding = false
    }

    private fun applyScaleToChild(child: View, s: Float) {
        child.pivotX = 0f
        child.pivotY = 0f
        child.scaleX = s
        child.scaleY = s
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val widthMode = MeasureSpec.getMode(widthMeasureSpec)
        val rawAvailW = MeasureSpec.getSize(widthMeasureSpec)
        val availW = if (widthMode == MeasureSpec.UNSPECIFIED || rawAvailW <= 0) {
            (resources.displayMetrics.widthPixels - paddingLeft - paddingRight).coerceAtLeast(1)
        } else {
            (rawAvailW - paddingLeft - paddingRight).coerceAtLeast(1)
        }

        if (childCount == 0) {
            setMeasuredDimension(resolveSize(paddingLeft + paddingRight, widthMeasureSpec), resolveSize(paddingTop + paddingBottom, heightMeasureSpec))
            return
        }
        val child = getChildAt(0)
        if (child.visibility == GONE) {
            setMeasuredDimension(resolveSize(paddingLeft + paddingRight, widthMeasureSpec), resolveSize(paddingTop + paddingBottom, heightMeasureSpec))
            return
        }

        val unspec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        child.measure(unspec, unspec)
        naturalW = child.measuredWidth.coerceAtLeast(1)
        naturalH = child.measuredHeight.coerceAtLeast(1)

        // If natural content fits inside available width and requests full-width fill, expand to availW cleanly
        if (naturalW <= availW && child.layoutParams?.width == ViewGroup.LayoutParams.MATCH_PARENT) {
            child.measure(MeasureSpec.makeMeasureSpec(availW, MeasureSpec.EXACTLY), unspec)
            naturalW = child.measuredWidth.coerceAtLeast(1)
            naturalH = child.measuredHeight.coerceAtLeast(1)
        }

        val desiredScale = if (naturalW > availW) {
            (availW.toFloat() / naturalW.toFloat()).coerceIn(minScale, 1f)
        } else 1f

        if (!hasMeasuredOnce) {
            hasMeasuredOnce = true
            if (animateInitial && motion && desiredScale < 0.99f) {
                currentScale = (desiredScale * 0.92f).coerceAtLeast(minScale)
                targetScale = desiredScale
                pendingScale = desiredScale
                post {
                    pendingScale?.let { target ->
                        pendingScale = null
                        animateScaleTo(target)
                    }
                }
            } else {
                currentScale = desiredScale
                targetScale = desiredScale
            }
        } else if (abs(desiredScale - targetScale) > 0.008f && pendingScale != desiredScale) {
            pendingScale = desiredScale
            post {
                val target = pendingScale ?: return@post
                pendingScale = null
                animateScaleTo(target)
            }
        }

        applyScaleToChild(child, currentScale)

        val scaledW = (naturalW * currentScale).roundToInt()
        val scaledH = (naturalH * currentScale).roundToInt().coerceAtLeast(1)

        val measuredW = when (widthMode) {
            MeasureSpec.EXACTLY -> rawAvailW
            else -> min(availW, scaledW) + paddingLeft + paddingRight
        }
        val measuredH = scaledH + paddingTop + paddingBottom
        setMeasuredDimension(measuredW, resolveSize(measuredH, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        if (childCount == 0) return
        val child = getChildAt(0)
        if (child.visibility == GONE) return
        val availW = (r - l - paddingLeft - paddingRight).coerceAtLeast(1)
        val scaledW = naturalW * currentScale
        val childLeft = if (centerHorizontally && scaledW < availW) {
            paddingLeft + ((availW - scaledW) / 2f).toInt()
        } else {
            paddingLeft
        }
        child.layout(childLeft, paddingTop, childLeft + child.measuredWidth, paddingTop + child.measuredHeight)
    }

    private fun animateScaleTo(newTarget: Float) {
        scaleAnim?.cancel()
        targetScale = newTarget
        val child = if (childCount > 0) getChildAt(0) else null
        if (!motion || child == null || abs(newTarget - currentScale) < 0.005f) {
            currentScale = newTarget
            child?.let { applyScaleToChild(it, currentScale) }
            requestLayout()
            return
        }
        val start = currentScale
        scaleAnim = ValueAnimator.ofFloat(start, newTarget).apply {
            duration = 320L
            interpolator = MotionCurves.EASE_IOS
            addUpdateListener { anim ->
                currentScale = anim.animatedValue as Float
                if (childCount > 0) applyScaleToChild(getChildAt(0), currentScale)
                requestLayout()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        scaleAnim?.cancel()
        scaleAnim = null
        pendingScale = null
        super.onDetachedFromWindow()
    }
}

/**
 * Wraps any View in `AdaptiveWidthLayout`, optionally placing it inside a horizontal scroll host
 * so ultra-wide lines scale cleanly to `minScale` AND still pan smoothly if wider than `availW / minScale`.
 */
internal fun View.wrapAdaptiveWidth(
    minScale: Float = 0.62f,
    motion: Boolean = true,
    center: Boolean = false,
    scrollFallback: Boolean = false,
    animateInitial: Boolean = false,
): View {
    val adaptive = AdaptiveWidthLayout(
        context = context,
        minScale = minScale,
        motion = motion,
        centerHorizontally = center,
        animateInitial = animateInitial,
    ).apply {
        addView(
            this@wrapAdaptiveWidth,
            this@wrapAdaptiveWidth.layoutParams ?: ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
    }
    return if (scrollFallback) {
        HorizontalScrollView(context).apply {
            isFillViewport = true
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(
                adaptive,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
    } else adaptive
}
