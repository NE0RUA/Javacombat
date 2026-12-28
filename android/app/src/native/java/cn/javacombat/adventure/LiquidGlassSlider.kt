package cn.javacombat.adventure

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.SystemClock
import android.view.Choreographer
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * iOS 26 Liquid Glass interactive capsule slider:
 * - Prominent tactile capsule thumb (34×22dp rest → 46×30dp + velocity jelly stretch while dragging)
 * - Optical refractive track magnification seen through the translucent glass lens during drag
 * - Specular top-left highlight crescent, subtle chromatic prism bottom rim, crisp luminous border
 * - Spring-rising floating Soft-Glass value pill positioned safely inside the top headroom
 * - Zero idle CPU (Choreographer stops cleanly when springs settle)
 */
internal class LiquidGlassSlider(
    context: Context,
    private val minVal: Int,
    private val maxVal: Int,
    initialVal: Int,
    private val step: Int = 1,
    private val dark: Boolean = false,
    private val motion: Boolean = true,
    private val haptic: Boolean = true,
    private val showTicks: Boolean = false,
    private val showFloatingBubble: Boolean = true,
    private val valueFormatter: (Int) -> String = { it.toString() },
    private val accentProvider: (Int) -> Int = { Palette.of(dark).accent },
    private val onValueChanged: (Int) -> Unit,
) : View(context), Choreographer.FrameCallback {

    private val density = resources.displayMetrics.density
    private val p = Palette.of(dark)
    private fun dpf(v: Float) = v * density

    private val safeStep = step.coerceAtLeast(1)
    private val rangeSpan = (maxVal - minVal).coerceAtLeast(safeStep)
    private var currentValue = snapValue(initialVal)

    // Spring-animated normalized fraction & press/drag state
    private var targetFraction = fractionForValue(currentValue)
    private var visualFraction = targetFraction
    private var fractionVel = 0f

    private var pressProgress = 0f
    private var pressVel = 0f
    private var targetPress = 0f

    private var dragStretch = 0f
    private var isDragging = false
    private var lastMoveX = 0f
    private var lastMoveTime = 0L
    private var lastTickSfxMs = 0L

    private var loopActive = false
    private var lastNanos = 0L

    // Track geometry (computed in onDraw/touch)
    private val sidePad = dpf(24f)
    private fun trackLeft() = sidePad
    private fun trackRight() = (width - sidePad).coerceAtLeast(sidePad + 10f)
    private fun trackW() = (trackRight() - trackLeft()).coerceAtLeast(1f)
    private fun trackCenterY(): Float = if (showFloatingBubble) dpf(48f) else height / 2f

    // Reusable paints & geometry (zero GC in onDraw)
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trackRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val activePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lensFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lensSheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lensRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val lensPrismPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val bubbleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bubbleRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val bubbleTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textSize = dpf(11.5f)
        textAlign = Paint.Align.CENTER
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val trackRect = RectF()
    private val activeRect = RectF()
    private val thumbRect = RectF()
    private val bubbleRect = RectF()
    private val sheenRect = RectF()
    private val thumbClip = Path()

    init {
        isClickable = true
        isFocusable = true
        contentDescription = valueFormatter(currentValue)
    }

    private fun snapValue(v: Int): Int {
        val clamped = v.coerceIn(minVal, maxVal)
        val steps = ((clamped - minVal).toFloat() / safeStep).roundToInt()
        return (minVal + steps * safeStep).coerceIn(minVal, maxVal)
    }

    private fun fractionForValue(v: Int): Float =
        ((v - minVal).toFloat() / rangeSpan.toFloat()).coerceIn(0f, 1f)

    private fun valueForFraction(f: Float): Int {
        val raw = minVal + f.coerceIn(0f, 1f) * rangeSpan
        return snapValue(raw.roundToInt())
    }

    fun getValue(): Int = currentValue

    fun setValue(v: Int, animate: Boolean = false) {
        val snapped = snapValue(v)
        val nextFrac = fractionForValue(snapped)
        if (currentValue == snapped && abs(targetFraction - nextFrac) < 0.001f) return
        currentValue = snapped
        targetFraction = nextFrac
        contentDescription = valueFormatter(currentValue)
        if (animate && motion) {
            ensureLoop()
        } else {
            visualFraction = nextFrac
            fractionVel = 0f
            invalidate()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredH = dpf(if (showFloatingBubble) 72f else 54f).roundToInt()
        val w = resolveSize(dpf(200f).roundToInt(), widthMeasureSpec)
        val h = resolveSize(desiredH, heightMeasureSpec)
        setMeasuredDimension(w, h)
    }

    private fun ensureLoop() {
        if (!loopActive) {
            loopActive = true
            lastNanos = 0L
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun stopLoop() {
        if (loopActive) {
            loopActive = false
            Choreographer.getInstance().removeFrameCallback(this)
        }
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        super.onDetachedFromWindow()
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!loopActive) return
        val dt = if (lastNanos == 0L) 1f / 60f
        else ((frameTimeNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
        lastNanos = frameTimeNanos

        // Smooth position spring (direct 1:1 tracking while dragging, silky spring settle after release)
        val kPos = if (isDragging) 1400f else 420f
        val zPos = if (isDragging) 0.90f else 0.78f
        val cPos = 2f * zPos * sqrt(kPos)
        val aPos = (targetFraction - visualFraction) * kPos - fractionVel * cPos
        fractionVel += aPos * dt
        visualFraction += fractionVel * dt

        // Press swell spring (iOS 26 gel morph)
        val kPress = 480f
        val cPress = 2f * 0.68f * sqrt(kPress)
        val aPress = (targetPress - pressProgress) * kPress - pressVel * cPress
        pressVel += aPress * dt
        pressProgress = (pressProgress + pressVel * dt).coerceIn(0f, 1.18f)

        if (!isDragging) {
            dragStretch *= 0.80f
            if (abs(dragStretch) < 0.05f) dragStretch = 0f
        }

        invalidate()

        val settled = !isDragging &&
            abs(targetFraction - visualFraction) < 0.0015f &&
            abs(fractionVel) < 0.01f &&
            abs(targetPress - pressProgress) < 0.004f &&
            abs(pressVel) < 0.02f &&
            dragStretch == 0f

        if (settled) {
            visualFraction = targetFraction
            fractionVel = 0f
            pressProgress = targetPress
            pressVel = 0f
            dragStretch = 0f
            invalidate()
            stopLoop()
        } else {
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun fireDetentFeedback(stepped: Boolean) {
        if (haptic) {
            val code = if (stepped && Build.VERSION.SDK_INT >= 27) HapticFeedbackConstants.TEXT_HANDLE_MOVE
            else HapticFeedbackConstants.CLOCK_TICK
            performHapticFeedback(code)
        }
        if (stepped) {
            val now = SystemClock.uptimeMillis()
            if (now - lastTickSfxMs >= 45L) {
                lastTickSfxMs = now
                SoundFx.play(Sfx.TICK, 0.38f)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled || width <= 0) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                isDragging = true
                targetPress = 1f
                lastMoveX = event.x
                lastMoveTime = event.eventTime
                val f = ((event.x - trackLeft()) / trackW()).coerceIn(0f, 1f)
                targetFraction = f
                val nextVal = valueForFraction(f)
                val changed = nextVal != currentValue
                currentValue = nextVal
                contentDescription = valueFormatter(currentValue)
                fireDetentFeedback(changed)
                if (changed) onValueChanged(currentValue)
                if (motion) ensureLoop() else {
                    visualFraction = fractionForValue(currentValue)
                    pressProgress = 0.85f
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isDragging) return false
                val f = ((event.x - trackLeft()) / trackW()).coerceIn(0f, 1f)
                val dtMs = (event.eventTime - lastMoveTime).coerceAtLeast(1L)
                val instVx = (event.x - lastMoveX) / dtMs * 1000f
                dragStretch = (instVx * 0.0045f).coerceIn(-dpf(6f), dpf(6f))
                lastMoveX = event.x
                lastMoveTime = event.eventTime

                targetFraction = f
                // Blend directly for zero-latency finger tracking
                visualFraction = visualFraction * 0.25f + f * 0.75f
                val nextVal = valueForFraction(f)
                if (nextVal != currentValue) {
                    currentValue = nextVal
                    contentDescription = valueFormatter(currentValue)
                    fireDetentFeedback(true)
                    onValueChanged(currentValue)
                }
                if (motion) ensureLoop() else invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!isDragging) return false
                isDragging = false
                targetPress = 0f
                dragStretch = 0f
                targetFraction = fractionForValue(currentValue)
                if (motion) ensureLoop() else {
                    visualFraction = targetFraction
                    pressProgress = 0f
                    invalidate()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return

        val press = pressProgress.coerceIn(0f, 1.15f)
        val press01 = press.coerceIn(0f, 1f)
        val cy = trackCenterY()
        val tL = trackLeft()
        val tR = trackRight()
        val tW = trackW()
        val accent = accentProvider(currentValue)
        val accentBright = lerpColor(accent, 0xFF64D2FF.toInt(), 0.26f)

        // 1. Track groove (swells slightly 8dp -> 10.5dp on press)
        val trackH = dpf(8f + 2.5f * press01)
        val trackR = trackH / 2f
        trackRect.set(tL, cy - trackH / 2f, tR, cy + trackH / 2f)
        trackPaint.color = if (dark) 0x2BFFFFFF else 0x1E14325C
        canvas.drawRoundRect(trackRect, trackR, trackR, trackPaint)

        trackRimPaint.strokeWidth = dpf(0.9f)
        trackRimPaint.color = if (dark) 0x20FFFFFF else 0x1814325C
        canvas.drawRoundRect(trackRect, trackR, trackR, trackRimPaint)

        // 2. Active luminous gradient fill bar
        val thumbCx = tL + tW * visualFraction.coerceIn(0f, 1f)
        activeRect.set(tL, cy - trackH / 2f, max(tL + trackH, thumbCx), cy + trackH / 2f)
        activePaint.shader = LinearGradient(
            activeRect.left, cy, activeRect.right, cy,
            accentBright, accent,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(activeRect, trackR, trackR, activePaint)
        activePaint.shader = null

        // 3. Optional discrete step tick dots
        if (showTicks) {
            val steps = rangeSpan / safeStep
            if (steps in 1..12) {
                for (i in 0..steps) {
                    val tx = tL + tW * (i.toFloat() / steps.toFloat())
                    val filled = tx <= thumbCx
                    tickPaint.color = when {
                        filled -> 0xB8FFFFFF.toInt()
                        dark -> 0x55FFFFFF
                        else -> 0x5514325C
                    }
                    canvas.drawCircle(tx, cy, dpf(if (i == 0 || i == steps) 2.2f else 1.8f), tickPaint)
                }
            }
        }

        // 4. iOS 26 Liquid Glass Capsule Thumb (34×22dp rest → 46×30dp pressed + velocity stretch)
        val thumbW = dpf(34f + 12f * press) + abs(dragStretch) * 0.9f
        val thumbH = dpf(22f + 8f * press) - abs(dragStretch) * 0.14f
        val halfW = thumbW / 2f
        val halfH = thumbH / 2f
        val shiftX = dragStretch * 0.25f
        thumbRect.set(thumbCx - halfW + shiftX, cy - halfH, thumbCx + halfW + shiftX, cy + halfH)
        val pr = halfH

        // Subtle ambient halo tint behind capsule while dragging (shadow-free luminous glow)
        if (press01 > 0.02f) {
            glowPaint.color = ((0x32 * press01).toInt() shl 24) or (accent and 0x00FFFFFF)
            canvas.drawRoundRect(
                thumbRect.left - dpf(4f), thumbRect.top - dpf(3f),
                thumbRect.right + dpf(4f), thumbRect.bottom + dpf(3f),
                pr + dpf(3f), pr + dpf(3f), glowPaint,
            )
        }

        // Refractive magnified slice of the track INSIDE the glass capsule while dragging
        thumbClip.reset()
        thumbClip.addRoundRect(thumbRect, pr, pr, Path.Direction.CW)
        val sc = canvas.save()
        canvas.clipPath(thumbClip)

        if (press01 > 0.04f) {
            val magY = 1f + 0.18f * press01
            val magX = 1f + 0.08f * press01
            canvas.save()
            canvas.scale(magX, magY, thumbCx, cy)
            trackPaint.color = if (dark) 0x35FFFFFF else 0x2614325C
            canvas.drawRoundRect(trackRect, trackR, trackR, trackPaint)
            activePaint.shader = LinearGradient(
                activeRect.left, cy, activeRect.right, cy,
                accentBright, accent,
                Shader.TileMode.CLAMP,
            )
            canvas.drawRoundRect(activeRect, trackR, trackR, activePaint)
            activePaint.shader = null
            canvas.restore()
        }

        // Crystal translucent glass fill (rest: crisp white capsule; drag: clear liquid glass)
        val fillColor = when {
            !dark -> lerpColor(0xF5FFFFFF.toInt(), 0x52FFFFFF, press01)
            else -> lerpColor(0xEBF1F7FF.toInt(), 0x3AFFFFFF, press01)
        }
        lensFillPaint.color = fillColor
        canvas.drawRect(thumbRect, lensFillPaint)

        // Top-left specular curved glass highlight crescent
        sheenRect.set(thumbRect.left + dpf(3f), thumbRect.top + dpf(1.6f), thumbRect.right - dpf(3f), cy)
        lensSheenPaint.shader = LinearGradient(
            thumbRect.left, thumbRect.top, thumbRect.left, cy,
            intArrayOf(0xD8FFFFFF.toInt(), 0x18FFFFFF),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(sheenRect, pr * 0.65f, pr * 0.65f, lensSheenPaint)
        lensSheenPaint.shader = null

        // Subtle chromatic prism dispersion rim along bottom glass edge while pressed
        if (press01 > 0.05f) {
            lensPrismPaint.strokeWidth = dpf(1.5f)
            lensPrismPaint.shader = LinearGradient(
                thumbRect.left, thumbRect.bottom, thumbRect.right, thumbRect.bottom,
                intArrayOf(
                    ((0x70 * press01).toInt() shl 24) or 0x0064D2FF,
                    ((0x50 * press01).toInt() shl 24) or 0x00FFFFFF,
                    ((0x68 * press01).toInt() shl 24) or 0x00C084FC,
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawLine(
                thumbRect.left + pr * 0.6f, thumbRect.bottom - dpf(1.2f),
                thumbRect.right - pr * 0.6f, thumbRect.bottom - dpf(1.2f),
                lensPrismPaint,
            )
            lensPrismPaint.shader = null
        }

        // Rest center accent grip dot fades smoothly as capsule turns into clear glass lens
        if (press01 < 0.9f) {
            val dotAlpha = ((1f - press01) * 0.72f * 255f).toInt().coerceIn(0, 255)
            tickPaint.color = (dotAlpha shl 24) or (accent and 0x00FFFFFF)
            canvas.drawRoundRect(
                thumbCx - dpf(6f) + shiftX, cy - dpf(1.5f),
                thumbCx + dpf(6f) + shiftX, cy + dpf(1.5f),
                dpf(99f), dpf(99f), tickPaint,
            )
        }
        canvas.restoreToCount(sc)

        // Crisp luminous specular outer rim
        lensRimPaint.strokeWidth = dpf(1.35f)
        lensRimPaint.shader = LinearGradient(
            0f, thumbRect.top, 0f, thumbRect.bottom,
            intArrayOf(
                0xFFFFFFFF.toInt(),
                if (dark) 0x55FFFFFF else 0x559AB4D6,
                ((0x90 * (0.45f + 0.55f * press01)).toInt() shl 24) or (accent and 0x00FFFFFF),
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(thumbRect, pr, pr, lensRimPaint)
        lensRimPaint.shader = null

        // 5. Spring-rising floating Soft-Glass value pill above the thumb
        if (showFloatingBubble && press01 > 0.02f) {
            val label = valueFormatter(currentValue)
            val tw = bubbleTextPaint.measureText(label)
            val bPadH = dpf(10f)
            val bw = max(dpf(42f), tw + bPadH * 2f)
            val bh = dpf(24f)
            val bcx = thumbCx.coerceIn(bw / 2f + dpf(4f), width - bw / 2f - dpf(4f))
            val bcy = cy - dpf(26f) - dpf(6f) * press01
            val bScale = 0.72f + 0.28f * press01

            canvas.save()
            canvas.translate(bcx, bcy)
            canvas.scale(bScale, bScale)
            bubbleRect.set(-bw / 2f, -bh / 2f, bw / 2f, bh / 2f)

            val bBgAlpha = (press01 * (if (dark) 0xEA else 0xF5)).toInt().coerceIn(0, 255)
            bubbleFillPaint.color = (bBgAlpha shl 24) or ((if (dark) 0x16243D else 0xFFFFFF) and 0x00FFFFFF)
            canvas.drawRoundRect(bubbleRect, bh / 2f, bh / 2f, bubbleFillPaint)

            bubbleRimPaint.strokeWidth = dpf(1.1f)
            bubbleRimPaint.color = ((press01 * 0xAA).toInt() shl 24) or (accent and 0x00FFFFFF)
            canvas.drawRoundRect(bubbleRect, bh / 2f, bh / 2f, bubbleRimPaint)

            val fm = bubbleTextPaint.fontMetrics
            val baseline = -(fm.ascent + fm.descent) / 2f
            bubbleTextPaint.color = ((press01 * 255f).toInt() shl 24) or ((if (dark) 0xFFFFFF else accent) and 0x00FFFFFF)
            canvas.drawText(label, 0f, baseline, bubbleTextPaint)
            canvas.restore()
        }
    }
}
