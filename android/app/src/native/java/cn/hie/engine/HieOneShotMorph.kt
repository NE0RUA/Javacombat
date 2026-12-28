package cn.hie.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.Choreographer
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Snapshot metadata of the clicked source card/button for One-Shot ("一镜到底")
 * shared-element container morphs and reverse spring collapses.
 */
class HieMorphOrigin(
    val rect: RectF,
    val cornerRadiusPx: Float,
    val fillColor: Int,
    val snapshot: Bitmap?,
) {
    private var recycled = false

    fun recycle() {
        if (!recycled) {
            recycled = true
            snapshot?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    companion object {
        fun capture(
            source: View,
            host: View,
            cornerRadiusDp: Float = HiePalette.CARD_RADIUS_DP,
            fillColor: Int = Color.WHITE,
        ): HieMorphOrigin? {
            if (!source.isAttachedToWindow || !host.isAttachedToWindow) return null
            val sw = source.width
            val sh = source.height
            if (sw < 16 || sh < 16 || host.width <= 0 || host.height <= 0) return null

            // Walk untransformed layout offsets to `host` so transient press-spring scaleX/scaleY
            // (e.g. 0.96f around pivotX=width/2) never shifts `left` rightward while width stays full `sw`.
            var accX = 0f
            var accY = 0f
            var cur: View? = source
            var reachedHost = false
            while (cur != null && cur !== host) {
                accX += cur.left.toFloat()
                accY += cur.top.toFloat()
                val parentView = cur.parent as? View
                if (parentView != null) {
                    accX -= parentView.scrollX.toFloat()
                    accY -= parentView.scrollY.toFloat()
                }
                cur = parentView
                if (cur === host) {
                    reachedHost = true
                    break
                }
            }
            val left: Float
            val top: Float
            if (reachedHost) {
                left = accX
                top = accY
            } else {
                val srcLoc = IntArray(2)
                val hostLoc = IntArray(2)
                source.getLocationInWindow(srcLoc)
                host.getLocationInWindow(hostLoc)
                // Compensate for source's own scale around pivot if fallback is used
                val dxScale = source.pivotX * (1f - source.scaleX)
                val dyScale = source.pivotY * (1f - source.scaleY)
                left = (srcLoc[0] - hostLoc[0]).toFloat() - dxScale - source.translationX
                top = (srcLoc[1] - hostLoc[1]).toFloat() - dyScale - source.translationY
            }
            val rect = RectF(left, top, left + sw, top + sh)
            if (rect.right <= 0f || rect.bottom <= 0f || rect.left >= host.width || rect.top >= host.height) {
                return null
            }

            val density = host.resources.displayMetrics.density
            val maxDim = 640f
            val snapScale = min(1f, maxDim / max(sw, sh).toFloat()).coerceAtLeast(0.25f)
            val bmp = runCatching {
                val bw = (sw * snapScale).toInt().coerceAtLeast(1)
                val bh = (sh * snapScale).toInt().coerceAtLeast(1)
                Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { target ->
                    val c = Canvas(target)
                    c.scale(snapScale, snapScale)
                    source.draw(c)
                }
            }.getOrNull()

            return HieMorphOrigin(
                rect = rect,
                cornerRadiusPx = cornerRadiusDp * density,
                fillColor = fillColor,
                snapshot = bmp,
            )
        }
    }
}

/**
 * Hardware-friendly One-Shot ("一镜到底") Container-Transform & Interactive Edge-Back Controller.
 *
 * - Uses analytical [SpringRect] + coupled progress spring driven by [Choreographer]
 * - Zero CPU usage when idle
 * - Fully interruptible with live velocity handoff
 * - Compatible down to minSdk 26 (zero API 31+ RenderNode dependency inside morph pass)
 */
class HieOneShotMorphController(
    private val host: View,
) : Choreographer.FrameCallback {

    enum class Mode {
        IDLE,
        EXPANDING,
        COLLAPSING,
        EDGE_DRAGGING,
        EDGE_CANCELING,
    }

    var mode: Mode = Mode.IDLE
        private set

    val isActive: Boolean
        get() = mode != Mode.IDLE

    val isExpanding: Boolean
        get() = mode == Mode.EXPANDING

    val isInterruptibleByEdgeBack: Boolean
        get() = mode == Mode.IDLE || mode == Mode.EXPANDING || mode == Mode.EDGE_CANCELING

    /**
     * Set to true (or use [withSuppressedScrollTracking]) while programmatically restoring
     * `scrollTo(0, savedY)` on Back navigation so the synthetic scroll delta never shifts a
     * collapsing card off its target slot.
     */
    var suppressScrollTracking: Boolean = false

    inline fun <T> withSuppressedScrollTracking(block: () -> T): T {
        val prev = suppressScrollTracking
        suppressScrollTracking = true
        return try {
            block()
        } finally {
            suppressScrollTracking = prev
        }
    }

    /**
     * Physical display corner radius (auto-populated by [HieProgressiveBlurFrame] on API 31+ via
     * [HieGeometryKit.resolveScreenCornerRadiusPx]) so full-screen morphs match the OLED curvature.
     */
    var screenCornerRadiusPx: Float = 0f

    var onSettle: (() -> Unit)? = null

    private val density = host.resources.displayMetrics.density
    private val springRect = SpringRect()
    private val progressSpring = Spring1D(0f, HieSpring.ONE_SHOT_EXPAND)
    private val drawRect = RectF()
    private val fullRect = RectF()
    private val srcRect = RectF()
    private val clipPath = Path()
    private val bgClipPath = Path()

    private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.25f * density
    }

    private var activeOrigin: HieMorphOrigin? = null
    private var backdropBmp: Bitmap? = null
    private var outgoingBmp: Bitmap? = null
    private var darkTheme = false
    private var frameLoopActive = false
    private var lastFrameNanos = 0L
    private var collapseCallback: (() -> Unit)? = null
    private var edgeDragProgress = 0f
    private var expandInterruptedByScroll = false
    private var collapseInterruptedByScroll = false

    private fun startLoop() {
        if (!frameLoopActive) {
            frameLoopActive = true
            lastFrameNanos = 0L
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun stopLoop() {
        if (frameLoopActive) {
            frameLoopActive = false
            Choreographer.getInstance().removeFrameCallback(this)
        }
    }

    private fun recycleTransientBitmaps(recycleOrigin: Boolean) {
        backdropBmp?.let { if (!it.isRecycled) it.recycle() }
        backdropBmp = null
        outgoingBmp?.let { if (!it.isRecycled) it.recycle() }
        outgoingBmp = null
        if (recycleOrigin) {
            activeOrigin?.recycle()
            activeOrigin = null
        }
    }

    fun startExpand(
        origin: HieMorphOrigin,
        backdrop: Bitmap?,
        dark: Boolean,
    ) {
        val w = host.width.toFloat().coerceAtLeast(1f)
        val h = host.height.toFloat().coerceAtLeast(1f)
        fullRect.set(0f, 0f, w, h)
        darkTheme = dark

        val wasExpanding = mode == Mode.EXPANDING
        if (mode == Mode.COLLAPSING) {
            val cb = collapseCallback
            collapseCallback = null
            cb?.invoke()
        }
        expandInterruptedByScroll = false
        collapseInterruptedByScroll = false
        backdropBmp?.let { if (!it.isRecycled && it !== backdrop) it.recycle() }
        outgoingBmp?.let { if (!it.isRecycled) it.recycle() }
        outgoingBmp = null
        backdropBmp = backdrop
        activeOrigin = origin

        // Only inherit mid-air geometry if re-interrupting an active expand;
        // when interrupting a previous card's collapse, start cleanly from the newly tapped card's rect!
        if (!wasExpanding) {
            springRect.snap(origin.rect, origin.cornerRadiusPx)
            progressSpring.snap(0f)
        }
        springRect.retarget(fullRect, screenCornerRadiusPx, HieSpring.ONE_SHOT_EXPAND, preserveVelocity = wasExpanding)
        progressSpring.retarget(1f, preserveVelocity = wasExpanding, nextSpring = HieSpring.ONE_SHOT_EXPAND)
        mode = Mode.EXPANDING
        startLoop()
        host.invalidate()
    }

    fun startCollapse(
        origin: HieMorphOrigin,
        outgoingPage: Bitmap?,
        startRect: RectF? = null,
        startRadius: Float = 0f,
        initVx: Float = 0f,
        initVy: Float = 0f,
        dark: Boolean,
        onFinished: () -> Unit,
    ) {
        val w = host.width.toFloat().coerceAtLeast(1f)
        val h = host.height.toFloat().coerceAtLeast(1f)
        fullRect.set(0f, 0f, w, h)
        darkTheme = dark

        // Cancel any previous pending collapse cleanly
        val prevCb = collapseCallback
        collapseCallback = null
        prevCb?.invoke()

        expandInterruptedByScroll = false
        collapseInterruptedByScroll = false
        backdropBmp?.let { if (!it.isRecycled) it.recycle() }
        backdropBmp = null
        outgoingBmp?.let { if (!it.isRecycled && it !== outgoingPage) it.recycle() }
        outgoingBmp = outgoingPage
        activeOrigin = origin
        collapseCallback = onFinished

        val beginRect = startRect ?: fullRect
        springRect.snap(beginRect, startRadius)
        progressSpring.snap(0f)
        springRect.retarget(
            rect = origin.rect,
            cornerRadiusPx = origin.cornerRadiusPx,
            spring = HieSpring.ONE_SHOT_COLLAPSE,
            vx = (initVx * 0.16f).coerceIn(-800f * density, 800f * density),
            vy = (initVy * 0.25f).coerceIn(-800f * density, 800f * density),
            preserveVelocity = true,
        )
        progressSpring.retarget(1f, preserveVelocity = false, nextSpring = HieSpring.ONE_SHOT_COLLAPSE)
        mode = Mode.COLLAPSING
        startLoop()
        host.invalidate()
    }

    fun beginEdgeDrag(dark: Boolean) {
        val w = host.width.toFloat().coerceAtLeast(1f)
        val h = host.height.toFloat().coerceAtLeast(1f)
        fullRect.set(0f, 0f, w, h)
        darkTheme = dark
        if (mode == Mode.COLLAPSING) return
        val interruptingInFlight = mode == Mode.EXPANDING || mode == Mode.EDGE_CANCELING
        stopLoop()
        if (interruptingInFlight) {
            // Seamlessly hand the mid-air expanding or canceling page straight to the user's edge-back finger
            backdropBmp?.let { if (!it.isRecycled) it.recycle() }
            backdropBmp = null
            expandInterruptedByScroll = false
        } else {
            springRect.snap(fullRect, 0f)
        }
        edgeDragProgress = 0f
        mode = Mode.EDGE_DRAGGING
        host.invalidate()
    }

    /**
     * Called when the live ScrollView scrolls while a One-Shot morph is still in flight:
     * - During EXPANDING: smoothly accelerates settle to full-screen at 1:1 scale so scrolling never feels misaligned.
     * - During COLLAPSING: shifts the collapsing card's vertical trajectory by -dyPx so it stays locked to its scrolled slot.
     */
    fun onContentScroll(dyPx: Int) {
        if (suppressScrollTracking || dyPx == 0 || mode == Mode.IDLE) return
        when (mode) {
            Mode.EXPANDING -> {
                if (!expandInterruptedByScroll) {
                    expandInterruptedByScroll = true
                    springRect.retarget(fullRect, screenCornerRadiusPx, HieSpring.ONE_SHOT_FAST_SETTLE, preserveVelocity = true)
                    progressSpring.retarget(1f, preserveVelocity = true, nextSpring = HieSpring.ONE_SHOT_FAST_SETTLE)
                    host.invalidate()
                }
            }
            Mode.COLLAPSING -> {
                springRect.shiftY(-dyPx.toFloat())
                if (!collapseInterruptedByScroll) {
                    collapseInterruptedByScroll = true
                    progressSpring.retarget(1f, preserveVelocity = true, nextSpring = HieSpring.ONE_SHOT_FAST_SETTLE)
                }
                host.invalidate()
            }
            else -> {}
        }
    }

    fun updateEdgeDrag(dxPx: Float, dyPx: Float) {
        if (mode != Mode.EDGE_DRAGGING) return
        val w = host.width.toFloat().coerceAtLeast(1f)
        val h = host.height.toFloat().coerceAtLeast(1f)
        val p = (dxPx.coerceAtLeast(0f) / (w * 0.85f)).coerceIn(0f, 1f)
        edgeDragProgress = p
        val scale = (1f - 0.16f * p).coerceIn(0.82f, 1f)
        val dw = w * scale
        val dh = h * scale
        val baseLeft = (w - dw) * 0.5f + max(0f, dxPx) * 0.46f
        val baseTop = (h - dh) * 0.5f + HieCurves.rubberBand(dyPx, h * 0.5f, 0.32f)
        val radius = (30f * density * min(1f, p * 2.4f)).coerceAtLeast(0f)
        drawRect.set(baseLeft, baseTop, baseLeft + dw, baseTop + dh)
        springRect.snap(drawRect, radius)
        host.invalidate()
    }

    fun finishEdgeDrag(
        vxPxPerSec: Float,
        vyPxPerSec: Float,
        cancelled: Boolean = false,
        onCommitBack: (currentRect: RectF, currentRadius: Float, vx: Float, vy: Float) -> Unit,
    ) {
        if (mode != Mode.EDGE_DRAGGING) return
        val w = host.width.toFloat().coerceAtLeast(1f)
        val thresholdPx = 700f * density
        if (!cancelled && (edgeDragProgress >= 0.30f || vxPxPerSec >= thresholdPx)) {
            springRect.currentRect(drawRect)
            val rad = springRect.currentRadius
            val rectCopy = RectF(drawRect)
            mode = Mode.IDLE
            onCommitBack(rectCopy, rad, vxPxPerSec, vyPxPerSec)
        } else {
            val h = host.height.toFloat().coerceAtLeast(1f)
            fullRect.set(0f, 0f, w, h)
            springRect.retarget(
                rect = fullRect,
                cornerRadiusPx = screenCornerRadiusPx,
                spring = HieSpring.SNAPPY,
                vx = vxPxPerSec * 0.2f,
                vy = vyPxPerSec * 0.2f,
                preserveVelocity = true,
            )
            mode = Mode.EDGE_CANCELING
            startLoop()
            host.invalidate()
        }
    }

    fun cancelAndRecycle() {
        stopLoop()
        val cb = collapseCallback
        collapseCallback = null
        mode = Mode.IDLE
        edgeDragProgress = 0f
        expandInterruptedByScroll = false
        collapseInterruptedByScroll = false
        recycleTransientBitmaps(recycleOrigin = false)
        activeOrigin = null
        cb?.invoke()
        onSettle?.invoke()
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!frameLoopActive) return
        val dt = if (lastFrameNanos == 0L) 1f / 60f
        else ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.040f)
        lastFrameNanos = frameTimeNanos

        val rectMoving = springRect.step(dt)
        val progMoving = if (mode == Mode.EXPANDING || mode == Mode.COLLAPSING) {
            progressSpring.step(dt, posEps = 0.003f, velEps = 0.02f)
        } else false

        host.invalidate()

        if (!rectMoving && !progMoving) {
            stopLoop()
            val finishedMode = mode
            mode = Mode.IDLE
            edgeDragProgress = 0f
            expandInterruptedByScroll = false
            collapseInterruptedByScroll = false
            recycleTransientBitmaps(recycleOrigin = finishedMode == Mode.COLLAPSING)
            if (finishedMode == Mode.COLLAPSING) {
                val cb = collapseCallback
                collapseCallback = null
                cb?.invoke()
            }
            onSettle?.invoke()
            host.invalidate()
        } else {
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun drawFrame(
        canvas: Canvas,
        pageHost: View,
        drawChildFn: (Canvas, View) -> Unit,
        backgroundDrawable: Drawable?,
    ) {
        val w = host.width.toFloat()
        val h = host.height.toFloat()
        if (w <= 0f || h <= 0f) return
        val palette = HiePalette.of(darkTheme)
        springRect.currentRect(drawRect)
        val curRadius = springRect.currentRadius
        val p = progressSpring.value.coerceIn(0f, 1.08f)
        val pClamp = p.coerceIn(0f, 1f)

        when (mode) {
            Mode.IDLE -> drawChildFn(canvas, pageHost)

            Mode.EXPANDING -> {
                // 1. Receding backdrop (previous screen scales down 1.0 -> 0.935 with soft dim)
                backgroundDrawable?.draw(canvas)
                backdropBmp?.let { bmp ->
                    if (!bmp.isRecycled) {
                        val bgScale = 1f - (1f - HiePalette.RECEDE_SCALE) * pClamp
                        val bgRad = HiePalette.CARD_RADIUS_DP * density * pClamp
                        val sc = canvas.save()
                        canvas.scale(bgScale, bgScale, w / 2f, h / 2f)
                        bgClipPath.reset()
                        bgClipPath.addRoundRect(0f, 0f, w, h, bgRad, bgRad, Path.Direction.CW)
                        canvas.clipPath(bgClipPath)
                        srcRect.set(0f, 0f, w, h)
                        bmpPaint.alpha = 255
                        canvas.drawBitmap(bmp, null, srcRect, bmpPaint)
                        canvas.restoreToCount(sc)
                    }
                }
                dimPaint.color = palette.morphScrimColor
                dimPaint.alpha = (Color.alpha(palette.morphScrimColor) * pClamp).toInt().coerceIn(0, 255)
                canvas.drawRect(0f, 0f, w, h, dimPaint)

                // 2. Morphing foreground container expanding from origin rect -> full screen
                val sc = canvas.save()
                clipPath.reset()
                clipPath.addRoundRect(drawRect, curRadius, curRadius, Path.Direction.CW)
                canvas.clipPath(clipPath)

                // Underlying surface fill prevents flash during crossfade
                fillPaint.color = palette.bgBottom
                canvas.drawRect(drawRect, fillPaint)

                // Destination live view scales 0.90 -> 1.0 (locks to 1.0 immediately if user scrolls mid-flight)
                val destAlpha = if (expandInterruptedByScroll) 1f else HieCurves.smoothstep(0.08f, 0.52f, pClamp)
                val destScale = if (expandInterruptedByScroll) 1f else (0.90f + 0.10f * pClamp)
                val lc = if (destAlpha < 0.995f) {
                    canvas.saveLayerAlpha(drawRect, (destAlpha * 255f).toInt().coerceIn(0, 255))
                } else {
                    canvas.save()
                }
                canvas.scale(destScale, destScale, drawRect.centerX(), drawRect.centerY())
                drawChildFn(canvas, pageHost)
                canvas.restoreToCount(lc)

                // Source card snapshot fades out gracefully during initial lift (hidden immediately if user scrolls)
                if (!expandInterruptedByScroll) activeOrigin?.snapshot?.let { snap ->
                    if (!snap.isRecycled) {
                        val srcAlpha = 1f - HieCurves.smoothstep(0.0f, 0.44f, pClamp)
                        if (srcAlpha > 0.01f) {
                            bmpPaint.alpha = (srcAlpha * 255f).toInt().coerceIn(0, 255)
                            canvas.drawBitmap(snap, null, drawRect, bmpPaint)
                            bmpPaint.alpha = 255
                        }
                    }
                }
                canvas.restoreToCount(sc)

                // Luminous Soft-Glass specular rim while rounded
                if (curRadius > 1f) {
                    rimPaint.color = palette.morphRimColor
                    rimPaint.alpha = (Color.alpha(palette.morphRimColor) * (1f - pClamp * 0.7f)).toInt().coerceIn(0, 255)
                    canvas.drawRoundRect(drawRect, curRadius, curRadius, rimPaint)
                }
            }

            Mode.COLLAPSING -> {
                // 1. Live underlying destination screen emerging smoothly (locks 1:1 when user scrolls mid-collapse)
                val emergeScale = if (collapseInterruptedByScroll) 1f else (HiePalette.RECEDE_SCALE + (1f - HiePalette.RECEDE_SCALE) * pClamp)
                val scBg = canvas.save()
                canvas.scale(emergeScale, emergeScale, w / 2f, h / 2f)
                backgroundDrawable?.draw(canvas)
                drawChildFn(canvas, pageHost)
                canvas.restoreToCount(scBg)

                dimPaint.color = palette.morphScrimColor
                dimPaint.alpha = (Color.alpha(palette.morphScrimColor) * (1f - pClamp)).toInt().coerceIn(0, 255)
                canvas.drawRect(0f, 0f, w, h, dimPaint)

                // 2. Collapsing foreground container flying straight back into origin card rect
                val sc = canvas.save()
                clipPath.reset()
                clipPath.addRoundRect(drawRect, curRadius, curRadius, Path.Direction.CW)
                canvas.clipPath(clipPath)

                fillPaint.color = activeOrigin?.fillColor ?: palette.surface
                canvas.drawRect(drawRect, fillPaint)

                outgoingBmp?.let { bmp ->
                    if (!bmp.isRecycled) {
                        val outAlpha = 1f - HieCurves.smoothstep(0.55f, 0.96f, pClamp)
                        if (outAlpha > 0.01f) {
                            bmpPaint.alpha = (outAlpha * 255f).toInt().coerceIn(0, 255)
                            canvas.drawBitmap(bmp, null, drawRect, bmpPaint)
                            bmpPaint.alpha = 255
                        }
                    }
                }
                activeOrigin?.snapshot?.let { snap ->
                    if (!snap.isRecycled) {
                        val inAlpha = HieCurves.smoothstep(0.42f, 0.88f, pClamp)
                        if (inAlpha > 0.01f) {
                            bmpPaint.alpha = (inAlpha * 255f).toInt().coerceIn(0, 255)
                            canvas.drawBitmap(snap, null, drawRect, bmpPaint)
                            bmpPaint.alpha = 255
                        }
                    }
                }
                canvas.restoreToCount(sc)

                if (curRadius > 1f) {
                    rimPaint.color = palette.morphRimColor
                    rimPaint.alpha = (Color.alpha(palette.morphRimColor) * (0.4f + 0.6f * (1f - pClamp))).toInt().coerceIn(0, 255)
                    canvas.drawRoundRect(drawRect, curRadius, curRadius, rimPaint)
                }
            }

            Mode.EDGE_DRAGGING, Mode.EDGE_CANCELING -> {
                val pVis = if (mode == Mode.EDGE_DRAGGING) edgeDragProgress
                else ((w - drawRect.width()) / (w * 0.16f)).coerceIn(0f, 1f)

                backgroundDrawable?.draw(canvas)
                dimPaint.color = palette.morphScrimColor
                dimPaint.alpha = (Color.alpha(palette.morphScrimColor) * (1f - pVis * 0.65f)).toInt().coerceIn(0, 255)
                canvas.drawRect(0f, 0f, w, h, dimPaint)

                val scaleX = (drawRect.width() / w).coerceIn(0.5f, 1f)
                val scaleY = (drawRect.height() / h).coerceIn(0.5f, 1f)
                val sc = canvas.save()
                clipPath.reset()
                clipPath.addRoundRect(drawRect, curRadius, curRadius, Path.Direction.CW)
                canvas.clipPath(clipPath)
                canvas.translate(drawRect.left, drawRect.top)
                canvas.scale(scaleX, scaleY)
                drawChildFn(canvas, pageHost)
                canvas.restoreToCount(sc)

                if (curRadius > 1f) {
                    rimPaint.color = palette.morphRimColor
                    rimPaint.alpha = (Color.alpha(palette.morphRimColor) * min(1f, pVis * 2f)).toInt().coerceIn(0, 255)
                    canvas.drawRoundRect(drawRect, curRadius, curRadius, rimPaint)
                }
            }
        }
    }
}
