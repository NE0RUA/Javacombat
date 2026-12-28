package cn.hie.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.Choreographer
import android.view.animation.PathInterpolator
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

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

    /** Enables GPU velocity-coupled directional motion blur + backdrop depth blur on API 31+. */
    var motionBlurEnabled: Boolean = true

    /** true = High-tension S-curve + iOS 27 speed-streak blur; false = Classic analytical spring curve. */
    var useSCurveStyle: Boolean = true

    /** Global animation speed multiplier (0.5f..2.0f, default 1.0f). Higher = faster. */
    var speedFactor: Float = 1.0f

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

    // High-tension S-curve timelines for iOS 27 Dynamic Island-style whip open / close
    private val sCurveOpen = PathInterpolator(0.68f, 0f, 0.16f, 1f)
    private val sCurveClose = PathInterpolator(0.72f, 0f, 0.20f, 1f)
    private val morphFromRect = RectF()
    private val morphToRect = RectF()
    private var morphFromRadius = 0f
    private var morphToRadius = 0f
    private var morphElapsedSec = 0f
    private var morphDurationSec = 0.40f
    private var morphProgress = 0f
    private var morphVelocityNorm = 0f // live dp/dt normalized (peaks ~3.2x at S-curve whip inflection)
    private var collapseInitVx = 0f
    private var collapseInitVy = 0f

    // API 31+ reusable hardware RenderNodes for directional motion blur & backdrop depth-of-field
    private val morphCardNode: RenderNode? = if (Build.VERSION.SDK_INT >= 31) RenderNode("hie_morph_card") else null
    private val backdropBlurNode: RenderNode? = if (Build.VERSION.SDK_INT >= 31) RenderNode("hie_morph_backdrop") else null
    private var lastCardBlurRx = -1f
    private var lastCardBlurRy = -1f
    private var lastBackdropBlur = -1f

    private fun clearBlurNodes() {
        if (Build.VERSION.SDK_INT >= 31) {
            if (lastCardBlurRx != 0f || lastCardBlurRy != 0f) {
                morphCardNode?.setRenderEffect(null)
                lastCardBlurRx = 0f
                lastCardBlurRy = 0f
            }
            if (lastBackdropBlur != 0f) {
                backdropBlurNode?.setRenderEffect(null)
                lastBackdropBlur = 0f
            }
        }
    }

    /**
     * Computes iOS 27 Dynamic Island-style anisotropic speed-streak blur radii (rx, ry in px)
     * directly from the S-curve's live velocity spike `dp/dt` and dominant flight direction.
     * Accentuates the primary motion axis (up to 24dp streak) while keeping the orthogonal axis
     * tight so the animation feels razor-fast rather than muddy.
     */
    private fun computeVelocityBlur(pClamp: Float, suppressed: Boolean): Pair<Float, Float> {
        if (!motionBlurEnabled || suppressed || Build.VERSION.SDK_INT < 31) return 0f to 0f
        if (!useSCurveStyle) {
            // Classic gentle velocity-coupled blur for the original spring curve
            val envelope = (4f * pClamp * (1f - pClamp)).coerceIn(0f, 1f)
            val speedXdp = (abs(springRect.velocityX) + springRect.scaleVelocityX * 0.45f) / density
            val speedYdp = (abs(springRect.velocityY) + springRect.scaleVelocityY * 0.45f) / density
            val rawRxDp = ((speedXdp / 420f) * (0.4f + 0.6f * envelope)).coerceAtMost(7.5f)
            val rawRyDp = ((speedYdp / 420f) * (0.4f + 0.6f * envelope)).coerceAtMost(7.5f)
            val qRx = if (rawRxDp < 0.35f) 0f else ((rawRxDp / 0.25f).toInt() * 0.25f) * density
            val qRy = if (rawRyDp < 0.35f) 0f else ((rawRyDp / 0.25f).toInt() * 0.25f) * density
            return qRx to qRy
        }
        val endFade = min(pClamp / 0.06f, (1f - pClamp) / 0.12f).coerceIn(0f, 1f)
        val vBurst = ((morphVelocityNorm / 2.65f).coerceIn(0f, 1.25f)).pow(1.25f) * endFade
        if (vBurst < 0.03f) return 0f to 0f

        val dx = abs(morphToRect.centerX() - morphFromRect.centerX()) + abs(morphToRect.width() - morphFromRect.width()) * 0.42f
        val dy = abs(morphToRect.centerY() - morphFromRect.centerY()) + abs(morphToRect.height() - morphFromRect.height()) * 0.48f
        val mag = max(dx, dy).coerceAtLeast(1f)
        var wx = (dx / mag).coerceIn(0.18f, 1f)
        var wy = (dy / mag).coerceIn(0.18f, 1f)
        // Sharpen anisotropy (Dynamic Island directional streak ratio ~1.0 : 0.22)
        if (wy >= wx) {
            wx = (wx * 0.32f).coerceIn(0.14f, 0.42f)
        } else {
            wy = (wy * 0.32f).coerceIn(0.14f, 0.42f)
        }

        val peakDp = 24.0f
        val rawRxDp = (peakDp * vBurst * wx).coerceAtMost(24.0f)
        val rawRyDp = (peakDp * vBurst * wy).coerceAtMost(24.0f)
        val step = 1.0f
        val qRx = if (rawRxDp < 0.4f) 0f else ((rawRxDp / step).toInt() * step) * density
        val qRy = if (rawRyDp < 0.4f) 0f else ((rawRyDp / step).toInt() * step) * density
        return qRx to qRy
    }

    private fun drawWithMotionBlur(
        canvas: Canvas,
        w: Int,
        h: Int,
        rxPx: Float,
        ryPx: Float,
        content: (Canvas) -> Unit,
    ) {
        if (Build.VERSION.SDK_INT >= 31 && canvas.isHardwareAccelerated && morphCardNode != null && (rxPx > 0.6f || ryPx > 0.6f)) {
            // Half-res RenderNode blur cuts GPU pixel fill-rate by 4x with visually identical streak blur
            val ds = 0.5f
            val rw = (w * ds).toInt().coerceAtLeast(1)
            val rh = (h * ds).toInt().coerceAtLeast(1)
            val node = morphCardNode
            node.setPosition(0, 0, rw, rh)
            val sRx = (rxPx * ds).coerceAtLeast(0.5f)
            val sRy = (ryPx * ds).coerceAtLeast(0.5f)
            if (sRx != lastCardBlurRx || sRy != lastCardBlurRy) {
                node.setRenderEffect(RenderEffect.createBlurEffect(sRx, sRy, Shader.TileMode.CLAMP))
                lastCardBlurRx = sRx
                lastCardBlurRy = sRy
            }
            val rc = node.beginRecording(rw, rh)
            rc.scale(ds, ds)
            content(rc)
            node.endRecording()
            val sc = canvas.save()
            canvas.scale(1f / ds, 1f / ds)
            canvas.drawRenderNode(node)
            canvas.restoreToCount(sc)
        } else {
            content(canvas)
        }
    }

    private fun drawBackdropWithDepthBlur(
        canvas: Canvas,
        w: Int,
        h: Int,
        blurDp: Float,
        content: (Canvas) -> Unit,
    ) {
        val qBlurDp = if (!motionBlurEnabled || blurDp < 0.8f) 0f else (blurDp.toInt().toFloat()).coerceAtMost(14f)
        if (Build.VERSION.SDK_INT >= 31 && canvas.isHardwareAccelerated && backdropBlurNode != null && qBlurDp > 0f) {
            val ds = 0.45f
            val rw = (w * ds).toInt().coerceAtLeast(1)
            val rh = (h * ds).toInt().coerceAtLeast(1)
            val node = backdropBlurNode
            node.setPosition(0, 0, rw, rh)
            val blurPx = (qBlurDp * density * ds).coerceAtLeast(0.5f)
            if (blurPx != lastBackdropBlur) {
                node.setRenderEffect(RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP))
                lastBackdropBlur = blurPx
            }
            val rc = node.beginRecording(rw, rh)
            rc.scale(ds, ds)
            content(rc)
            node.endRecording()
            val sc = canvas.save()
            canvas.scale(1f / ds, 1f / ds)
            canvas.drawRenderNode(node)
            canvas.restoreToCount(sc)
        } else {
            content(canvas)
        }
    }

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
        if (wasExpanding) {
            springRect.currentRect(morphFromRect)
            morphFromRadius = springRect.currentRadius
        } else {
            morphFromRect.set(origin.rect)
            morphFromRadius = origin.cornerRadiusPx
            springRect.snap(origin.rect, origin.cornerRadiusPx)
            progressSpring.snap(0f)
        }
        morphToRect.set(fullRect)
        morphToRadius = screenCornerRadiusPx
        morphElapsedSec = 0f
        morphDurationSec = (0.42f / speedFactor.coerceIn(0.5f, 2.0f)).coerceIn(0.16f, 0.90f)
        morphProgress = 0f
        morphVelocityNorm = 0f
        collapseInitVx = 0f
        collapseInitVy = 0f
        if (!useSCurveStyle) {
            springRect.retarget(fullRect, screenCornerRadiusPx, HieSpring.ONE_SHOT_EXPAND, preserveVelocity = wasExpanding)
            progressSpring.retarget(1f, preserveVelocity = wasExpanding, nextSpring = HieSpring.ONE_SHOT_EXPAND)
        }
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
        morphFromRect.set(beginRect)
        morphFromRadius = startRadius
        morphToRect.set(origin.rect)
        morphToRadius = origin.cornerRadiusPx
        morphElapsedSec = 0f
        morphDurationSec = (0.38f / speedFactor.coerceIn(0.5f, 2.0f)).coerceIn(0.15f, 0.85f)
        morphProgress = 0f
        morphVelocityNorm = 0f
        collapseInitVx = (initVx * 0.055f).coerceIn(-90f * density, 90f * density)
        collapseInitVy = (initVy * 0.065f).coerceIn(-90f * density, 90f * density)
        springRect.snap(beginRect, startRadius)
        progressSpring.snap(0f)
        if (!useSCurveStyle) {
            springRect.retarget(
                rect = origin.rect,
                cornerRadiusPx = origin.cornerRadiusPx,
                spring = HieSpring.ONE_SHOT_COLLAPSE,
                vx = (initVx * 0.16f).coerceIn(-800f * density, 800f * density),
                vy = (initVy * 0.25f).coerceIn(-800f * density, 800f * density),
                preserveVelocity = true,
            )
            progressSpring.retarget(1f, preserveVelocity = false, nextSpring = HieSpring.ONE_SHOT_COLLAPSE)
        }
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
                    morphDurationSec = min(morphDurationSec, morphElapsedSec + 0.12f)
                    host.invalidate()
                }
            }
            Mode.COLLAPSING -> {
                morphToRect.offset(0f, -dyPx.toFloat())
                springRect.shiftY(-dyPx.toFloat())
                if (!collapseInterruptedByScroll) {
                    collapseInterruptedByScroll = true
                    morphDurationSec = min(morphDurationSec, morphElapsedSec + 0.12f)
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
        clearBlurNodes()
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

        val stillMoving = if ((mode == Mode.EXPANDING || mode == Mode.COLLAPSING) && useSCurveStyle) {
            morphElapsedSec += dt
            val t = (morphElapsedSec / morphDurationSec.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
            val curve = if (mode == Mode.EXPANDING) sCurveOpen else sCurveClose
            val p = curve.getInterpolation(t)
            val eps = 0.015f
            val pPrev = curve.getInterpolation((t - eps).coerceIn(0f, 1f))
            val pNext = curve.getInterpolation((t + eps).coerceIn(0f, 1f))
            morphVelocityNorm = ((pNext - pPrev) / (2f * eps)).coerceAtLeast(0f)
            morphProgress = p

            val leadDecay = if (mode == Mode.COLLAPSING) (1f - p) * p * 3.2f else 0f
            val l = morphFromRect.left + (morphToRect.left - morphFromRect.left) * p + collapseInitVx * leadDecay
            val tp = morphFromRect.top + (morphToRect.top - morphFromRect.top) * p + collapseInitVy * leadDecay
            val r = morphFromRect.right + (morphToRect.right - morphFromRect.right) * p + collapseInitVx * leadDecay
            val b = morphFromRect.bottom + (morphToRect.bottom - morphFromRect.bottom) * p + collapseInitVy * leadDecay
            val rad = (morphFromRadius + (morphToRadius - morphFromRadius) * p).coerceAtLeast(0f)
            drawRect.set(l, tp, r.coerceAtLeast(l + 1f), b.coerceAtLeast(tp + 1f))
            springRect.snap(drawRect, rad)
            progressSpring.snap(p)
            t < 1f
        } else {
            morphVelocityNorm = 0f
            val scaledDt = (dt * speedFactor.coerceIn(0.5f, 2.0f)).coerceIn(0.001f, 0.050f)
            val rm = springRect.step(scaledDt)
            val pm = if (mode == Mode.EXPANDING || mode == Mode.COLLAPSING) {
                progressSpring.step(scaledDt, posEps = 0.003f, velEps = 0.02f)
            } else false
            rm || pm
        }

        host.invalidate()

        if (!stillMoving) {
            stopLoop()
            val finishedMode = mode
            mode = Mode.IDLE
            edgeDragProgress = 0f
            expandInterruptedByScroll = false
            collapseInterruptedByScroll = false
            clearBlurNodes()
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
        // Subtle iOS 27 Dynamic Island kinetic stretch along flight axis at peak S-curve velocity
        if (useSCurveStyle && (mode == Mode.EXPANDING || mode == Mode.COLLAPSING) && !expandInterruptedByScroll && !collapseInterruptedByScroll) {
            val stretchAmt = ((morphVelocityNorm / 3.0f).coerceIn(0f, 1f) * sin(pClamp * kotlin.math.PI).toFloat() * 0.036f)
            if (stretchAmt > 0.001f) {
                val cx = drawRect.centerX()
                val cy = drawRect.centerY()
                val dx = abs(morphToRect.centerX() - morphFromRect.centerX())
                val dy = abs(morphToRect.centerY() - morphFromRect.centerY()) + abs(morphToRect.height() - morphFromRect.height()) * 0.35f
                val sx = if (dy >= dx) (1f - stretchAmt * 0.45f) else (1f + stretchAmt)
                val sy = if (dy >= dx) (1f + stretchAmt) else (1f - stretchAmt * 0.45f)
                val hw = drawRect.width() * 0.5f * sx
                val hh = drawRect.height() * 0.5f * sy
                drawRect.set(cx - hw, cy - hh, cx + hw, cy + hh)
            }
        }

        when (mode) {
            Mode.IDLE -> drawChildFn(canvas, pageHost)

            Mode.EXPANDING -> {
                val wi = host.width
                val hi = host.height
                // 1. Receding backdrop (previous screen scales down 1.0 -> 0.935 with progressive depth blur & soft dim)
                backgroundDrawable?.draw(canvas)
                backdropBmp?.let { bmp ->
                    if (!bmp.isRecycled) {
                        val bgBlurDp = if (expandInterruptedByScroll) 0f else ((if (useSCurveStyle) 14.0f else 8.0f) * pClamp)
                        drawBackdropWithDepthBlur(canvas, wi, hi, bgBlurDp) { bc ->
                            val bgScale = 1f - (1f - HiePalette.RECEDE_SCALE) * pClamp
                            val bgRad = HiePalette.CARD_RADIUS_DP * density * pClamp
                            val sc = bc.save()
                            bc.scale(bgScale, bgScale, w / 2f, h / 2f)
                            bgClipPath.reset()
                            bgClipPath.addRoundRect(0f, 0f, w, h, bgRad, bgRad, Path.Direction.CW)
                            bc.clipPath(bgClipPath)
                            srcRect.set(0f, 0f, w, h)
                            bmpPaint.alpha = 255
                            bc.drawBitmap(bmp, null, srcRect, bmpPaint)
                            bc.restoreToCount(sc)
                        }
                    }
                }
                dimPaint.color = palette.morphScrimColor
                dimPaint.alpha = (Color.alpha(palette.morphScrimColor) * pClamp).toInt().coerceIn(0, 255)
                canvas.drawRect(0f, 0f, w, h, dimPaint)

                // 2. Morphing foreground container expanding from origin rect -> full screen with velocity-coupled motion blur
                val (blurRx, blurRy) = computeVelocityBlur(pClamp, expandInterruptedByScroll)
                val scOuter = canvas.save()
                clipPath.reset()
                clipPath.addRoundRect(drawRect, curRadius, curRadius, Path.Direction.CW)
                canvas.clipPath(clipPath)

                // Underlying surface fill prevents flash during crossfade
                fillPaint.color = palette.bgBottom
                canvas.drawRect(drawRect, fillPaint)

                drawWithMotionBlur(canvas, wi, hi, blurRx, blurRy) { mc ->
                    // Destination live view scales 0.90 -> 1.0 (locks to 1.0 immediately if user scrolls mid-flight)
                    val destAlpha = if (expandInterruptedByScroll) 1f else HieCurves.smoothstep(0.08f, 0.52f, pClamp)
                    val destScale = if (expandInterruptedByScroll) 1f else (0.90f + 0.10f * pClamp)
                    val lc = if (destAlpha < 0.995f) {
                        mc.saveLayerAlpha(drawRect, (destAlpha * 255f).toInt().coerceIn(0, 255))
                    } else {
                        mc.save()
                    }
                    mc.scale(destScale, destScale, drawRect.centerX(), drawRect.centerY())
                    drawChildFn(mc, pageHost)
                    mc.restoreToCount(lc)

                    // Source card snapshot fades out gracefully during initial lift (hidden immediately if user scrolls)
                    if (!expandInterruptedByScroll) activeOrigin?.snapshot?.let { snap ->
                        if (!snap.isRecycled) {
                            val srcAlpha = 1f - HieCurves.smoothstep(0.0f, 0.44f, pClamp)
                            if (srcAlpha > 0.01f) {
                                bmpPaint.alpha = (srcAlpha * 255f).toInt().coerceIn(0, 255)
                                mc.drawBitmap(snap, null, drawRect, bmpPaint)
                                bmpPaint.alpha = 255
                            }
                        }
                    }
                }
                canvas.restoreToCount(scOuter)

                // Luminous Soft-Glass specular rim while rounded
                if (curRadius > 1f) {
                    rimPaint.color = palette.morphRimColor
                    rimPaint.alpha = (Color.alpha(palette.morphRimColor) * (1f - pClamp * 0.7f)).toInt().coerceIn(0, 255)
                    canvas.drawRoundRect(drawRect, curRadius, curRadius, rimPaint)
                }
            }

            Mode.COLLAPSING -> {
                val wi = host.width
                val hi = host.height
                // 1. Live underlying destination screen emerging smoothly from depth blur -> sharp focus
                val emergeScale = if (collapseInterruptedByScroll) 1f else (HiePalette.RECEDE_SCALE + (1f - HiePalette.RECEDE_SCALE) * pClamp)
                val bgBlurDp = if (collapseInterruptedByScroll) 0f else ((if (useSCurveStyle) 13.0f else 7.5f) * (1f - pClamp))
                drawBackdropWithDepthBlur(canvas, wi, hi, bgBlurDp) { bc ->
                    val scBg = bc.save()
                    bc.scale(emergeScale, emergeScale, w / 2f, h / 2f)
                    backgroundDrawable?.draw(bc)
                    drawChildFn(bc, pageHost)
                    bc.restoreToCount(scBg)
                }

                dimPaint.color = palette.morphScrimColor
                dimPaint.alpha = (Color.alpha(palette.morphScrimColor) * (1f - pClamp)).toInt().coerceIn(0, 255)
                canvas.drawRect(0f, 0f, w, h, dimPaint)

                // 2. Collapsing foreground container flying straight back into origin card rect with directional motion blur
                val (blurRx, blurRy) = computeVelocityBlur(pClamp, collapseInterruptedByScroll)
                val scOuter = canvas.save()
                clipPath.reset()
                clipPath.addRoundRect(drawRect, curRadius, curRadius, Path.Direction.CW)
                canvas.clipPath(clipPath)

                fillPaint.color = activeOrigin?.fillColor ?: palette.surface
                canvas.drawRect(drawRect, fillPaint)

                drawWithMotionBlur(canvas, wi, hi, blurRx, blurRy) { mc ->
                    outgoingBmp?.let { bmp ->
                        if (!bmp.isRecycled) {
                            val outAlpha = 1f - HieCurves.smoothstep(0.55f, 0.96f, pClamp)
                            if (outAlpha > 0.01f) {
                                bmpPaint.alpha = (outAlpha * 255f).toInt().coerceIn(0, 255)
                                mc.drawBitmap(bmp, null, drawRect, bmpPaint)
                                bmpPaint.alpha = 255
                            }
                        }
                    }
                    activeOrigin?.snapshot?.let { snap ->
                        if (!snap.isRecycled) {
                            val inAlpha = HieCurves.smoothstep(0.42f, 0.88f, pClamp)
                            if (inAlpha > 0.01f) {
                                bmpPaint.alpha = (inAlpha * 255f).toInt().coerceIn(0, 255)
                                mc.drawBitmap(snap, null, drawRect, bmpPaint)
                                bmpPaint.alpha = 255
                            }
                        }
                    }
                }
                canvas.restoreToCount(scOuter)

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
