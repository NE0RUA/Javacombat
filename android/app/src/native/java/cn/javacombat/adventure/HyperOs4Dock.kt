package cn.javacombat.adventure

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.os.Build
import android.util.TypedValue
import android.view.*
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * HyperOS 4 style liquid-glass floating bottom navigation dock with:
 * - Translucent frosted tint, specular rim stroke & luminous sliding capsule
 * - Real 1:1 horizontal finger-tracking drag with rubber-band edge resistance
 * - Asymmetric leading/trailing damped spring jelly-stretch physics
 * - Live overlap tint/scale morphing & detent haptics
 * - Zero CPU usage when idle (Choreographer loop runs strictly during motion)
 */
internal class HyperOs4Dock(
    context: Context,
    private val onSelect: (Int) -> Unit,
    private val onReselect: (Int) -> Unit,
) : FrameLayout(context), Choreographer.FrameCallback {

    private val labels = listOf("学习", "闯关", "编程", "复习", "我的")
    private val tabCount = labels.size
    private val density = resources.displayMetrics.density
    private val lastColors = IntArray(tabCount)
    private val lastScales = FloatArray(tabCount) { -1f }
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private val outerPad = 5f * density
    private val pillInsetV = 4f * density
    private val glyphs = mutableListOf<Glyph>()
    private val texts = mutableListOf<TextView>()
    private val itemsRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(outerPad.toInt(), 0, outerPad.toInt(), 0)
    }

    // Visual & style state
    private var isDark = false
    private var effects = true
    private var motion = true
    private var haptic = true
    private var sound = true
    private var selectedTab = 0
    private var dockVisible = true
    var verticalMode = false
        private set
    private var visAnimator: ValueAnimator? = null

    // Exposed geometry & live touch bloom for GlassFrame's AGSL optical lens pass
    val indicatorRectLocal = RectF()
    var lensProgress = 0f
        private set
    var touchLocalX = -1f
        private set
    var touchLocalY = -1f
        private set
    var touchBloom = 0f
        private set
    var onVisualChanged: (() -> Unit)? = null

    // Spring state
    private var pillLeft = 0f
    private var pillRight = 0f
    private var velLeft = 0f
    private var velRight = 0f
    private var targetLeft = 0f
    private var targetRight = 0f
    private var pressScale = 1f
    private var pressScaleVel = 0f
    private var targetPressScale = 1f
    private var dragStretch = 0f
    private var initializedSlots = false
    private var frameLoopActive = false
    private var lastFrameNanos = 0L

    // Touch & drag tracking
    private var tracker: VelocityTracker? = null
    private var downX = 0f
    private var downY = 0f
    private var isDragging = false
    private var isPointerDown = false
    private var lastHoverSlot = -1
    private var dragHalfWidth = 0f
    private var lastMoveX = 0f
    private var lastMoveTime = 0L

    // Reusable drawing objects (zero GC in draw)
    private val dockRect = RectF()
    private val pillDrawRect = RectF()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val pillFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pillRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private var cachedW = 0
    private var cachedH = 0
    private var cachedDark: Boolean? = null
    private var sheenShader: LinearGradient? = null
    private var rimShader: LinearGradient? = null
    private var pillRimShader: LinearGradient? = null

    init {
        setWillNotDraw(false)
        clipChildren = false
        clipToPadding = false
        elevation = 0f
        outlineProvider = null
        isClickable = true
        isFocusable = true

        for (i in labels.indices) {
            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isClickable = false
                isFocusable = false
                importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
                contentDescription = labels[i]
            }
            val g = Glyph(context, i, 0xFF135FD7.toInt())
            val tv = TextView(context).apply {
                text = labels[i]
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(0, (2f * density).roundToInt(), 0, 0)
            }
            col.addView(g, LinearLayout.LayoutParams((22f * density).roundToInt(), (22f * density).roundToInt()))
            col.addView(tv, LinearLayout.LayoutParams(W, W))
            itemsRow.addView(col, LinearLayout.LayoutParams(0, F, 1f))
            glyphs.add(g)
            texts.add(tv)
        }
        addView(itemsRow, LayoutParams(F, F))
        refreshShaders()
        applyTabVisuals()
    }

    private fun slotWidth(): Float = (((if (verticalMode) height else width) - outerPad * 2f) / tabCount).coerceAtLeast(1f)

    private fun slotLeft(index: Int): Float = outerPad + index * slotWidth()

    private fun slotRight(index: Int): Float = slotLeft(index) + slotWidth()

    private fun refreshShaders() {
        val w = width.coerceAtLeast(1).toFloat()
        val h = height.coerceAtLeast(1).toFloat()
        cachedW = width
        cachedH = height
        cachedDark = isDark
        sheenShader = if (isDark) {
            LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(0x28FFFFFF, 0x05FFFFFF, 0x10FFFFFF),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
        } else {
            LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(0x5AFFFFFF, 0x10FFFFFF, 0x20FFFFFF),
                floatArrayOf(0f, 0.50f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        // Diagonal dual-cap Fresnel specular rim (HIE v1.3.0, zero drop shadow)
        rimShader = if (isDark) {
            LinearGradient(
                0f, 0f, w, h,
                intArrayOf(0x6AFFFFFF, 0x1AFFFFFF, 0x12FFFFFF, 0x42FFFFFF),
                floatArrayOf(0f, 0.34f, 0.68f, 1f),
                Shader.TileMode.CLAMP,
            )
        } else {
            LinearGradient(
                0f, 0f, w, h,
                intArrayOf(0xECFFFFFF.toInt(), 0x52FFFFFF, 0x36FFFFFF, 0x9CB8D8FF.toInt()),
                floatArrayOf(0f, 0.34f, 0.68f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        pillRimShader = if (isDark) {
            LinearGradient(
                0f, pillInsetV, 0f, (h - pillInsetV).coerceAtLeast(pillInsetV + 1f),
                intArrayOf(0x80FFFFFF.toInt(), 0x18FFFFFF, 0x42FFFFFF),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        } else {
            LinearGradient(
                0f, pillInsetV, 0f, (h - pillInsetV).coerceAtLeast(pillInsetV + 1f),
                intArrayOf(0xFFFFFFFF.toInt(), 0x55FFFFFF, 0x382169ED),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        refreshShaders()
        val l = slotLeft(selectedTab)
        val r = slotRight(selectedTab)
        if (!initializedSlots) {
            pillLeft = l
            pillRight = r
            targetLeft = l
            targetRight = r
            initializedSlots = true
        } else if (!isDragging) {
            targetLeft = l
            targetRight = r
            pillLeft = l
            pillRight = r
        }
        updateIndicatorRect()
        applyTabVisuals()
    }

    fun updateStyle(dark: Boolean, effects: Boolean, motion: Boolean, haptic: Boolean, sound: Boolean) {
        val styleChanged = isDark != dark || this.effects != effects
        isDark = dark
        this.effects = effects
        this.motion = motion
        this.haptic = haptic
        this.sound = sound
        isSoundEffectsEnabled = sound
        if (styleChanged && height > 0) refreshShaders()
        applyTabVisuals()
        invalidate()
        onVisualChanged?.invoke()
    }

    fun setVertical(vertical: Boolean) {
        if (verticalMode == vertical) return
        verticalMode = vertical
        itemsRow.orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        if (vertical) {
            itemsRow.setPadding(0, outerPad.toInt(), 0, outerPad.toInt())
        } else {
            itemsRow.setPadding(outerPad.toInt(), 0, outerPad.toInt(), 0)
        }
        for (i in 0 until itemsRow.childCount) {
            val child = itemsRow.getChildAt(i)
            child.layoutParams = if (vertical) {
                LinearLayout.LayoutParams(F, 0, 1f)
            } else {
                LinearLayout.LayoutParams(0, F, 1f)
            }
        }
        translationX = 0f
        translationY = 0f
        initializedSlots = false
        refreshShaders()
        requestLayout()
        invalidate()
        onVisualChanged?.invoke()
    }

    fun setSelectedTab(index: Int, animate: Boolean) {
        val clamped = index.coerceIn(0, tabCount - 1)
        val changed = selectedTab != clamped
        selectedTab = clamped
        if (!initializedSlots || width <= 0) {
            applyTabVisuals()
            return
        }
        val tl = slotLeft(clamped)
        val tr = slotRight(clamped)
        targetLeft = tl
        targetRight = tr
        if (!isDragging) {
            if (animate && motion && changed) {
                startFrameLoop()
            } else if (!animate || !motion) {
                pillLeft = tl
                pillRight = tr
                velLeft = 0f
                velRight = 0f
                dragStretch = 0f
                updateIndicatorRect()
                applyTabVisuals()
                invalidate()
                onVisualChanged?.invoke()
            }
        }
    }

    fun setDockVisible(visible: Boolean, animate: Boolean) {
        if (dockVisible == visible && (visibility == VISIBLE) == visible && visAnimator?.isRunning != true) return
        dockVisible = visible
        visAnimator?.cancel()
        val hideDist = ((if (verticalMode) width else height).takeIf { it > 0 }?.toFloat() ?: (62f * density)) + 26f * density
        val endAlpha = if (visible) 1f else 0f
        val endScale = if (visible) 1f else 0.90f
        val endTx = if (verticalMode && !visible) -hideDist else 0f
        val endTy = if (!verticalMode && !visible) hideDist else 0f

        if (visible && visibility != VISIBLE) visibility = VISIBLE

        if (!animate || !motion) {
            alpha = endAlpha
            scaleX = endScale
            scaleY = endScale
            translationX = endTx
            translationY = endTy
            visibility = if (visible) VISIBLE else GONE
            onVisualChanged?.invoke()
            return
        }

        val a0 = alpha
        val s0 = scaleX
        val tx0 = translationX
        val ty0 = translationY
        visAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (visible) 260L else 200L
            interpolator = PathInterpolator(0.32f, 0.72f, 0f, 1f)
            addUpdateListener {
                val p = it.animatedValue as Float
                alpha = a0 + (endAlpha - a0) * p
                val s = s0 + (endScale - s0) * p
                scaleX = s
                scaleY = s
                translationX = tx0 + (endTx - tx0) * p
                translationY = ty0 + (endTy - ty0) * p
                onVisualChanged?.invoke()
                if (p >= 1f && !visible) visibility = GONE
            }
            start()
        }
    }

    private fun startFrameLoop() {
        if (!frameLoopActive) {
            frameLoopActive = true
            lastFrameNanos = 0L
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun stopFrameLoop() {
        if (frameLoopActive) {
            frameLoopActive = false
            Choreographer.getInstance().removeFrameCallback(this)
        }
    }

    override fun onDetachedFromWindow() {
        stopFrameLoop()
        visAnimator?.cancel()
        tracker?.recycle()
        tracker = null
        super.onDetachedFromWindow()
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!frameLoopActive) return
        val dt = if (lastFrameNanos == 0L) 1f / 60f
        else ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
        lastFrameNanos = frameTimeNanos

        // Asymmetric leading/trailing springs emulate liquid-glass jelly stretch
        val movingRight = targetLeft >= pillLeft
        val kLeft = if (isDragging) 950f else if (movingRight) 290f else 560f
        val kRight = if (isDragging) 950f else if (movingRight) 560f else 290f
        val zeta = if (isDragging) 0.88f else 0.74f

        val cLeft = 2f * zeta * sqrt(kLeft)
        val cRight = 2f * zeta * sqrt(kRight)

        val aLeft = (targetLeft - pillLeft) * kLeft - velLeft * cLeft
        val aRight = (targetRight - pillRight) * kRight - velRight * cRight
        velLeft += aLeft * dt
        velRight += aRight * dt
        pillLeft += velLeft * dt
        pillRight += velRight * dt

        // Press swell spring
        val kScale = 440f
        val cScale = 2f * 0.70f * sqrt(kScale)
        val aScale = (targetPressScale - pressScale) * kScale - pressScaleVel * cScale
        pressScaleVel += aScale * dt
        pressScale += pressScaleVel * dt

        // Smooth decay of horizontal velocity stretch
        if (!isDragging) dragStretch *= 0.84f

        updateIndicatorRect()
        applyTabVisuals()
        invalidate()
        onVisualChanged?.invoke()

        val settled = !isDragging &&
            abs(targetLeft - pillLeft) < 0.35f &&
            abs(targetRight - pillRight) < 0.35f &&
            abs(velLeft) < 3f &&
            abs(velRight) < 3f &&
            abs(targetPressScale - pressScale) < 0.002f &&
            abs(pressScaleVel) < 0.02f

        if (settled) {
            pillLeft = targetLeft
            pillRight = targetRight
            velLeft = 0f
            velRight = 0f
            pressScale = targetPressScale
            pressScaleVel = 0f
            dragStretch = 0f
            updateIndicatorRect()
            applyTabVisuals()
            invalidate()
            onVisualChanged?.invoke()
            stopFrameLoop()
        } else {
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun updateIndicatorRect() {
        if (verticalMode) {
            val w = width.toFloat()
            val cx = w / 2f
            val baseLeft = pillInsetV
            val baseRight = (w - pillInsetV).coerceAtLeast(baseLeft + 2f)
            val halfW = (baseRight - baseLeft) / 2f * pressScale
            val cy = (pillLeft + pillRight) / 2f
            val halfH = ((pillRight - pillLeft) / 2f * (1f + (pressScale - 1f) * 0.75f)) + abs(dragStretch) * 0.45f
            val clampMin = 2f * density
            val clampMax = (height - 2f * density).coerceAtLeast(clampMin + 10f)
            indicatorRectLocal.set(
                (cx - halfW).coerceAtLeast(1f),
                (cy - halfH).coerceAtLeast(clampMin),
                (cx + halfW).coerceAtMost(w - 1f),
                (cy + halfH).coerceAtMost(clampMax),
            )
            lensProgress = ((pressScale - 1f) / 0.10f).coerceIn(0f, 1f)
            touchBloom = (if (isPointerDown) 1f else lensProgress).coerceIn(0f, 1f)
            if (touchBloom <= 0.01f && !isPointerDown) {
                touchLocalX = -1f
                touchLocalY = -1f
            }
            return
        }
        val h = height.toFloat()
        val cy = h / 2f
        val baseTop = pillInsetV
        val baseBot = (h - pillInsetV).coerceAtLeast(baseTop + 2f)
        val halfH = (baseBot - baseTop) / 2f * pressScale
        val cx = (pillLeft + pillRight) / 2f
        val halfW = ((pillRight - pillLeft) / 2f * (1f + (pressScale - 1f) * 0.75f)) + abs(dragStretch) * 0.45f
        val clampMin = 2f * density
        val clampMax = (width - 2f * density).coerceAtLeast(clampMin + 10f)
        indicatorRectLocal.set(
            (cx - halfW).coerceAtLeast(clampMin),
            (cy - halfH).coerceAtLeast(1f),
            (cx + halfW).coerceAtMost(clampMax),
            (cy + halfH).coerceAtMost(h - 1f),
        )
        lensProgress = ((pressScale - 1f) / 0.10f).coerceIn(0f, 1f)
        touchBloom = (if (isPointerDown) 1f else lensProgress).coerceIn(0f, 1f)
        if (touchBloom <= 0.01f && !isPointerDown) {
            touchLocalX = -1f
            touchLocalY = -1f
        }
    }

    private fun applyTabVisuals() {
        val selectedColor = if (isDark) 0xFF6BB0FF.toInt() else 0xFF135FD7.toInt()
        val unselectedColor = if (isDark) 0xCCEEF5FF.toInt() else 0xCC3B506B.toInt()
        val sw = slotWidth()
        val pL = if (verticalMode) indicatorRectLocal.top else indicatorRectLocal.left
        val pR = if (verticalMode) indicatorRectLocal.bottom else indicatorRectLocal.right
        val hasRect = initializedSlots && pR > pL

        for (i in 0 until tabCount) {
            val sL = slotLeft(i)
            val sR = slotRight(i)
            val weight = if (!hasRect) {
                if (i == selectedTab) 1f else 0f
            } else {
                val overlap = (minOf(pR, sR) - maxOf(pL, sL)).coerceAtLeast(0f)
                (overlap / sw).coerceIn(0f, 1f)
            }
            val color = lerpColor(unselectedColor, selectedColor, weight)
            if (lastColors[i] != color) {
                lastColors[i] = color
                glyphs[i].setTint(color)
                texts[i].setTextColor(color)
            }
            val gScale = 1f + 0.11f * weight
            if (abs(lastScales[i] - gScale) > 0.002f) {
                lastScales[i] = gScale
                glyphs[i].scaleX = gScale
                glyphs[i].scaleY = gScale
                val tScale = 1f + 0.04f * weight
                texts[i].scaleX = tScale
                texts[i].scaleY = tScale
            }
        }
    }

    private fun slotAtX(x: Float): Int {
        val idx = ((x - outerPad) / slotWidth()).toInt()
        return idx.coerceIn(0, tabCount - 1)
    }

    private fun tickHaptic(detent: Boolean) {
        if (detent && sound) SoundFx.play(Sfx.TICK, 0.55f)
        if (!haptic) return
        val code = if (detent && Build.VERSION.SDK_INT >= 27) HapticFeedbackConstants.TEXT_HANDLE_MOVE
        else HapticFeedbackConstants.CLOCK_TICK
        performHapticFeedback(code)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!dockVisible || width <= 0 || height <= 0) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                tracker?.recycle()
                tracker = VelocityTracker.obtain().apply { addMovement(event) }
                downX = event.x
                downY = event.y
                touchLocalX = event.x
                touchLocalY = event.y
                val downPos = if (verticalMode) event.y else event.x
                lastMoveX = downPos
                lastMoveTime = event.eventTime
                isPointerDown = true
                isDragging = false
                dragHalfWidth = slotWidth() / 2f
                val hit = slotAtX(downPos)
                lastHoverSlot = hit
                targetPressScale = 1.10f
                targetLeft = slotLeft(hit)
                targetRight = slotRight(hit)
                tickHaptic(false)
                if (motion) startFrameLoop() else {
                    pillLeft = targetLeft
                    pillRight = targetRight
                    pressScale = 1.07f
                    updateIndicatorRect()
                    applyTabVisuals()
                    invalidate()
                    onVisualChanged?.invoke()
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(event)
                touchLocalX = event.x
                touchLocalY = event.y
                val dx = event.x - downX
                val dy = event.y - downY
                if (!isDragging && hypot(dx, dy) > touchSlop * 0.45f) {
                    isDragging = true
                }
                if (isDragging) {
                    val axisLen = (if (verticalMode) height else width).toFloat()
                    val minCx = outerPad + dragHalfWidth
                    val maxCx = axisLen - outerPad - dragHalfWidth
                    val rawCx = if (verticalMode) event.y else event.x
                    // Elastic rubber-band edge resistance beyond outermost slots
                    val clampedCx = when {
                        rawCx < minCx -> minCx - (minCx - rawCx) * 0.22f
                        rawCx > maxCx -> maxCx + (rawCx - maxCx) * 0.22f
                        else -> rawCx
                    }
                    val dtMs = (event.eventTime - lastMoveTime).coerceAtLeast(1L)
                    val instVx = (rawCx - lastMoveX) / dtMs * 1000f
                    dragStretch = (instVx * 0.008f).coerceIn(-10f * density, 10f * density)
                    lastMoveX = rawCx
                    lastMoveTime = event.eventTime

                    targetLeft = clampedCx - dragHalfWidth
                    targetRight = clampedCx + dragHalfWidth
                    // Keep direct 1:1 tracking feel while spring smooths micro-jitter
                    pillLeft = pillLeft * 0.30f + targetLeft * 0.70f
                    pillRight = pillRight * 0.30f + targetRight * 0.70f

                    val hover = slotAtX(rawCx)
                    if (hover != lastHoverSlot) {
                        lastHoverSlot = hover
                        tickHaptic(true)
                    }
                    updateIndicatorRect()
                    applyTabVisuals()
                    invalidate()
                    onVisualChanged?.invoke()
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                tracker?.addMovement(event)
                tracker?.computeCurrentVelocity(1000)
                val vx = if (verticalMode) (tracker?.yVelocity ?: 0f) else (tracker?.xVelocity ?: 0f)
                tracker?.recycle()
                tracker = null

                val targetIdx = if (isDragging) {
                    val projectedCx = ((pillLeft + pillRight) / 2f) + vx * 0.032f
                    slotAtX(projectedCx)
                } else {
                    slotAtX(if (verticalMode) event.y else event.x)
                }

                isPointerDown = false
                isDragging = false
                targetPressScale = 1f
                targetLeft = slotLeft(targetIdx)
                targetRight = slotRight(targetIdx)
                dragStretch = 0f

                if (motion) startFrameLoop() else {
                    pillLeft = targetLeft
                    pillRight = targetRight
                    pressScale = 1f
                    updateIndicatorRect()
                    applyTabVisuals()
                    invalidate()
                    onVisualChanged?.invoke()
                }

                if (sound) SoundFx.play(Sfx.CLICK)
                if (targetIdx == selectedTab) {
                    onReselect(targetIdx)
                } else {
                    selectedTab = targetIdx
                    onSelect(targetIdx)
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                tracker?.recycle()
                tracker = null
                isPointerDown = false
                isDragging = false
                targetPressScale = 1f
                targetLeft = slotLeft(selectedTab)
                targetRight = slotRight(selectedTab)
                dragStretch = 0f
                if (motion) startFrameLoop() else {
                    pillLeft = targetLeft
                    pillRight = targetRight
                    pressScale = 1f
                    updateIndicatorRect()
                    applyTabVisuals()
                    invalidate()
                    onVisualChanged?.invoke()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return
        if (cachedW != width || cachedH != height || cachedDark != isDark) refreshShaders()

        val w = width.toFloat()
        val h = height.toFloat()
        val radius = minOf(w, h) / 2f
        val strokeW = 1.1f * density
        val inset = strokeW / 2f
        dockRect.set(inset, inset, w - inset, h - inset)

        val liveBlur = effects && Build.VERSION.SDK_INT >= 31

        // 1. Outer translucent HyperOS 4 frosted tint + specular sheen
        fillPaint.color = when {
            liveBlur && isDark -> 0x66141C2B
            liveBlur && !isDark -> 0x74FFFFFF
            isDark -> 0xF0182438.toInt()
            else -> 0xF4FFFFFF.toInt()
        }
        canvas.drawRoundRect(dockRect, radius, radius, fillPaint)

        if (liveBlur) {
            sheenPaint.shader = sheenShader
            canvas.drawRoundRect(dockRect, radius, radius, sheenPaint)
        }

        // 2. Active sliding iOS 26 Liquid Glass capsule behind icons/labels (shadow-free)
        if (initializedSlots && indicatorRectLocal.right > indicatorRectLocal.left) {
            pillDrawRect.set(indicatorRectLocal)
            val pr = minOf(pillDrawRect.width(), pillDrawRect.height()) / 2f
            val lp = lensProgress

            pillFillPaint.color = when {
                isDark -> lerpColor(0x2EFFFFFF, 0x1EFFFFFF, lp)
                else -> lerpColor(0xC6FFFFFF.toInt(), 0x5CFFFFFF, lp)
            }
            canvas.drawRoundRect(pillDrawRect, pr, pr, pillFillPaint)

            // Glossy top-left Liquid Glass specular crescent
            val insetH = 2.5f * density
            val topBot = pillDrawRect.top + pillDrawRect.height() * 0.50f
            sheenPaint.shader = LinearGradient(
                0f, pillDrawRect.top, 0f, topBot,
                intArrayOf(if (isDark) 0x58FFFFFF else 0xC8FFFFFF.toInt(), 0x00FFFFFF),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRoundRect(
                pillDrawRect.left + insetH, pillDrawRect.top + 1.2f * density,
                pillDrawRect.right - insetH, topBot,
                pr * 0.72f, pr * 0.72f, sheenPaint,
            )
            sheenPaint.shader = null

            // Subtle chromatic prism dispersion glint when dragged
            if (lp > 0.08f) {
                val pAlpha = (lp * 0x7A).toInt().coerceIn(0, 255)
                pillRimPaint.strokeWidth = 1.4f * density
                pillRimPaint.shader = LinearGradient(
                    pillDrawRect.left, pillDrawRect.bottom, pillDrawRect.right, pillDrawRect.bottom,
                    intArrayOf(
                        (pAlpha shl 24) or 0x0064D2FF,
                        ((pAlpha / 2) shl 24) or 0x00FFFFFF,
                        (pAlpha shl 24) or 0x00C084FC,
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawLine(
                    pillDrawRect.left + pr * 0.55f, pillDrawRect.bottom - 1.1f * density,
                    pillDrawRect.right - pr * 0.55f, pillDrawRect.bottom - 1.1f * density,
                    pillRimPaint,
                )
            }

            pillRimPaint.strokeWidth = (1.0f + 0.35f * lp) * density
            pillRimPaint.shader = pillRimShader
            canvas.drawRoundRect(pillDrawRect, pr, pr, pillRimPaint)
            pillRimPaint.shader = null
        }

        // 3. Outer specular rim highlight
        rimPaint.strokeWidth = strokeW
        rimPaint.shader = rimShader
        canvas.drawRoundRect(dockRect, radius, radius, rimPaint)

        // 4. Crisp unblurred icons & labels on top
        super.dispatchDraw(canvas)
    }
}
