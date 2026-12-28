package cn.javacombat.adventure

import android.content.Context
import android.graphics.*
import android.os.Build
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ScrollView
import android.view.WindowInsets
import cn.hie.engine.HieGeometryKit
import cn.hie.engine.HieLiquidGlassShader
import cn.hie.engine.HieOneShotMorphController
import kotlin.math.abs

/**
 * Hardware-accelerated progressive Gaussian blur host (Android 12+ / API 31+)
 * combined with HIE One-Shot ("一镜到底") Container-Transform & Predictive Edge Swipe-Back:
 * 1. Dual-tier progressive blur (10dp soft + 22dp deep) on BOTH top & bottom viewport edges.
 * 2. Top blur expands smoothly with scrollY; bottom blur shrinks seamlessly with dock auto-hide.
 * 3. Floating dock uses live frosted RenderNode blur + cached optical lens pass, ZERO drop shadows.
 * 4. Delegates active card->page / page->card morphs & edge-back drags to [morphController].
 */
internal class GlassFrame(ctx: Context) : FrameLayout(ctx) {
    var safeTop = 0
    var safeBottom = 0
    var motionEnabled = true
    var effectsEnabled = true
        set(value) {
            if (field != value) {
                field = value
                morphController.motionBlurEnabled = value
                backdropDirty = true
                invalidate()
            }
        }
    var darkTheme = false
        set(value) {
            if (field != value) {
                field = value
                backdropDirty = true
                invalidate()
            }
        }

    var activeScrollView: ScrollView? = null
    var pageHost: View? = null
        set(value) {
            if (field !== value) {
                field?.removeOnLayoutChangeListener(hostLayoutListener)
                field = value
                field?.addOnLayoutChangeListener(hostLayoutListener)
                backdropDirty = true
            }
        }
    var dockView: HyperOs4Dock? = null
    var transitionLayer: View? = null
    var overlayLayer: View? = null

    var liquidRefractionEnabled = true
        set(value) {
            if (field != value) {
                field = value
                backdropDirty = true
                invalidate()
            }
        }

    var canEdgeBack: () -> Boolean = { false }
    var onCommitEdgeBack: ((RectF, Float, Float, Float) -> Unit)? = null

    val morphController = HieOneShotMorphController(this).also {
        it.onSettle = {
            backdropDirty = true
            invalidate()
        }
    }

    val isSuppressingScrollTracking: Boolean
        get() = morphController.suppressScrollTracking

    inline fun <T> withSuppressedScrollTracking(block: () -> T): T =
        morphController.withSuppressedScrollTracking(block)

    private val touchSlop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val edgeZonePx = 34f * ctx.resources.displayMetrics.density
    private var edgeArmed = false
    private var edgeDragging = false
    private var edgeDownX = 0f
    private var edgeDownY = 0f
    private var edgeTracker: VelocityTracker? = null

    private fun hasHorizontalClaimant(v: View?, x: Float, y: Float): Boolean {
        if (v == null || v.visibility != View.VISIBLE) return false
        if (v is LiquidGlassSlider || v is EditText) return true
        if (v is HorizontalScrollView && (v.canScrollHorizontally(-1) || v.canScrollHorizontally(1))) return true
        if (v is ViewGroup) {
            val sx = x + v.scrollX
            val sy = y + v.scrollY
            for (i in v.childCount - 1 downTo 0) {
                val c = v.getChildAt(i)
                if (c.visibility == View.VISIBLE &&
                    sx >= c.left && sx <= c.right &&
                    sy >= c.top && sy <= c.bottom
                ) {
                    if (hasHorizontalClaimant(c, sx - c.left, sy - c.top)) return true
                }
            }
        }
        return false
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!motionEnabled || !canEdgeBack() || (morphController.isActive && !morphController.isInterruptibleByEdgeBack)) {
            edgeArmed = false
            return super.onInterceptTouchEvent(ev)
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                edgeDragging = false
                edgeDownX = ev.x
                edgeDownY = ev.y
                edgeArmed = ev.x <= edgeZonePx && !hasHorizontalClaimant(pageHost, ev.x, ev.y)
                if (edgeArmed) {
                    edgeTracker?.recycle()
                    edgeTracker = VelocityTracker.obtain().also { it.addMovement(ev) }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (edgeArmed && !edgeDragging) {
                    edgeTracker?.addMovement(ev)
                    val dx = ev.x - edgeDownX
                    val dy = ev.y - edgeDownY
                    if (dx > touchSlop * 1.4f && dx > abs(dy) * 1.6f) {
                        edgeDragging = true
                        morphController.beginEdgeDrag(darkTheme)
                        morphController.updateEdgeDrag(dx, dy)
                        parent?.requestDisallowInterceptTouchEvent(true)
                        return true
                    } else if (abs(dy) > touchSlop * 1.4f || dx < -touchSlop) {
                        edgeArmed = false
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                edgeArmed = false
                edgeDragging = false
                edgeTracker?.recycle()
                edgeTracker = null
            }
        }
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!edgeDragging) return super.onTouchEvent(ev)
        edgeTracker?.addMovement(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                morphController.updateEdgeDrag(ev.x - edgeDownX, ev.y - edgeDownY)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val tracker = edgeTracker
                tracker?.computeCurrentVelocity(1000)
                val vx = tracker?.xVelocity ?: 0f
                val vy = tracker?.yVelocity ?: 0f
                edgeTracker?.recycle()
                edgeTracker = null
                edgeArmed = false
                edgeDragging = false
                val cancelled = ev.actionMasked == MotionEvent.ACTION_CANCEL || onCommitEdgeBack == null
                morphController.finishEdgeDrag(vx, vy, cancelled) { rect, rad, vxx, vyy ->
                    onCommitEdgeBack?.invoke(rect, rad, vxx, vyy)
                }
            }
        }
        return true
    }

    override fun onDetachedFromWindow() {
        morphController.cancelAndRecycle()
        edgeTracker?.recycle()
        edgeTracker = null
        super.onDetachedFromWindow()
    }

    private val hostLayoutListener = OnLayoutChangeListener { _, l, t, r, b, ol, ot, or, ob ->
        if (l != ol || t != ot || r != or || b != ob) {
            invalidateBackdrop()
        }
    }

    private var backdropDirty = true
    private var lastTopStripH = 0
    private var lastBotStripH = 0
    private var lastDockLeft = -1
    private var lastDockTop = -1
    private var lastDockW = 0
    private var lastDockH = 0

    fun invalidateBackdrop() {
        backdropDirty = true
        invalidate()
    }

    private val scale = 0.40f
    private val density = resources.displayMetrics.density

    private val softEdgeEffect = if (Build.VERSION.SDK_INT >= 31) {
        val blur = RenderEffect.createBlurEffect(10f * density, 10f * density, Shader.TileMode.CLAMP)
        val sat = ColorMatrix().apply { setSaturation(1.28f) }
        RenderEffect.createChainEffect(RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(sat)), blur)
    } else null

    private val strongEdgeLightEffect = if (Build.VERSION.SDK_INT >= 31) {
        val blur = RenderEffect.createBlurEffect(22f * density, 22f * density, Shader.TileMode.CLAMP)
        // Brighten slightly + boost vibrancy so blurred light-mode edges feel airy & milky-clean
        val cm = ColorMatrix().apply {
            setSaturation(1.32f)
            postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1.04f, 0f, 0f, 0f, 10f,
                        0f, 1.04f, 0f, 0f, 10f,
                        0f, 0f, 1.04f, 0f, 12f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
        RenderEffect.createChainEffect(RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm)), blur)
    } else null

    private val strongEdgeDarkEffect = if (Build.VERSION.SDK_INT >= 31) {
        val blur = RenderEffect.createBlurEffect(22f * density, 22f * density, Shader.TileMode.CLAMP)
        val sat = ColorMatrix().apply { setSaturation(1.32f) }
        RenderEffect.createChainEffect(RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(sat)), blur)
    } else null

    private val dockBlurEffect = if (Build.VERSION.SDK_INT >= 31) {
        val blur = RenderEffect.createBlurEffect(16f * density, 16f * density, Shader.TileMode.CLAMP)
        val sat = ColorMatrix().apply { setSaturation(1.44f) }
        val vibrancy = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(sat))
        RenderEffect.createChainEffect(vibrancy, blur)
    } else null

    private val lensBlurEffect = if (Build.VERSION.SDK_INT >= 31) {
        val blur = RenderEffect.createBlurEffect(5.5f * density, 5.5f * density, Shader.TileMode.CLAMP)
        val sat = ColorMatrix().apply { setSaturation(1.56f) }
        val vibrancy = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(sat))
        RenderEffect.createChainEffect(vibrancy, blur)
    } else null

    // Android 13+ (API 33+) true AGSL SDF optical refraction + touch-follow specular bloom
    private val agslLensEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        HieLiquidGlassShader.LensEffect()
    } else null

    // Dual-tier progressive top nodes (single hierarchy capture into topSrcNode)
    private val topSrcNode = if (Build.VERSION.SDK_INT >= 31) RenderNode("jc_top_src") else null
    private val topSoftNode = if (Build.VERSION.SDK_INT >= 31) {
        RenderNode("jc_top_soft").apply { softEdgeEffect?.let { setRenderEffect(it) } }
    } else null
    private val topStrongNode = if (Build.VERSION.SDK_INT >= 31) {
        RenderNode("jc_top_strong").apply { strongEdgeLightEffect?.let { setRenderEffect(it) } }
    } else null

    // Dual-tier progressive bottom nodes (single hierarchy capture into botSrcNode)
    private val botSrcNode = if (Build.VERSION.SDK_INT >= 31) RenderNode("jc_bot_src") else null
    private val botSoftNode = if (Build.VERSION.SDK_INT >= 31) {
        RenderNode("jc_bot_soft").apply { softEdgeEffect?.let { setRenderEffect(it) } }
    } else null
    private val botStrongNode = if (Build.VERSION.SDK_INT >= 31) {
        RenderNode("jc_bot_strong").apply { strongEdgeLightEffect?.let { setRenderEffect(it) } }
    } else null

    // Cached single-source dock nodes (eliminates per-frame view re-recording during dragging!)
    private val dockSrcNode = if (Build.VERSION.SDK_INT >= 31) RenderNode("jc_dock_src") else null
    private val dockNode = if (Build.VERSION.SDK_INT >= 31) {
        RenderNode("jc_dock_blur").apply { dockBlurEffect?.let { setRenderEffect(it) } }
    } else null
    private val lensNode = if (Build.VERSION.SDK_INT >= 31) {
        RenderNode("jc_dock_lens").apply { lensBlurEffect?.let { setRenderEffect(it) } }
    } else null

    private var appliedStrongDark: Boolean? = null

    private val maskPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val mistPaint = Paint()

    // Smooth cubic opaque-edge progressive vertical masks (zero dirty ghosting band)
    private val fadeOutDown = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(Color.WHITE, 0xF0FFFFFF.toInt(), 0x96FFFFFF.toInt(), 0x1AFFFFFF, 0x00FFFFFF),
        floatArrayOf(0f, 0.36f, 0.64f, 0.88f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val fadeOutDownFast = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(Color.WHITE, 0xEBFFFFFF.toInt(), 0x66FFFFFF, 0x00FFFFFF),
        floatArrayOf(0f, 0.42f, 0.72f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val fadeInDown = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x00FFFFFF, 0x1AFFFFFF, 0x96FFFFFF.toInt(), 0xF0FFFFFF.toInt(), Color.WHITE),
        floatArrayOf(0f, 0.12f, 0.36f, 0.64f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val fadeInDownDeep = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x00FFFFFF, 0x66FFFFFF, 0xEBFFFFFF.toInt(), Color.WHITE),
        floatArrayOf(0f, 0.28f, 0.58f, 1f),
        Shader.TileMode.CLAMP,
    )

    private val matrix = Matrix()
    private val dockClipPath = Path()
    private val lensClipPath = Path()
    private val dockRect = RectF()
    private val pillWorldRect = RectF()

    private var cachedMistDark: Boolean? = null
    private var cachedTopMistH = -1f
    private var cachedBotMistH = -1f
    private var topMistShader: LinearGradient? = null
    private var botMistShader: LinearGradient? = null

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        morphController.screenCornerRadiusPx = HieGeometryKit.resolveScreenCornerRadiusPx(this)
        backdropDirty = true
        cachedTopMistH = -1f
        cachedBotMistH = -1f
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        val result = super.onApplyWindowInsets(insets)
        val screenR = HieGeometryKit.resolveScreenCornerRadiusPx(this)
        if (screenR > 0f) morphController.screenCornerRadiusPx = screenR
        return result
    }

    private fun ensureStrongEffectTheme() {
        if (Build.VERSION.SDK_INT >= 31 && appliedStrongDark != darkTheme) {
            appliedStrongDark = darkTheme
            val eff = if (darkTheme) strongEdgeDarkEffect else strongEdgeLightEffect
            topStrongNode?.setRenderEffect(eff)
            botStrongNode?.setRenderEffect(eff)
        }
    }

    private fun ensureMistShaders(topH: Float, botH: Float) {
        if (cachedMistDark != darkTheme || cachedTopMistH != topH) {
            cachedTopMistH = topH
            topMistShader = LinearGradient(
                0f, 0f, 0f, topH.coerceAtLeast(1f),
                if (darkTheme) intArrayOf(0xEB0B1526.toInt(), 0xB50D182C.toInt(), 0x380F1C32, 0x000F1C32)
                else intArrayOf(0xE8E4F0FF.toInt(), 0xB8EAF3FF.toInt(), 0x38EEF6FF, 0x00EEF6FF),
                floatArrayOf(0f, 0.42f, 0.76f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        if (cachedMistDark != darkTheme || cachedBotMistH != botH) {
            cachedBotMistH = botH
            botMistShader = LinearGradient(
                0f, height - botH, 0f, height.toFloat(),
                if (darkTheme) intArrayOf(0x000A1322, 0x400B1424, 0xC00A1322.toInt(), 0xEE09111F.toInt())
                else intArrayOf(0x00F3F8FF, 0x42F0F6FF, 0xC2EEF5FF.toInt(), 0xEEF1F7FF.toInt()),
                floatArrayOf(0f, 0.28f, 0.68f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        cachedMistDark = darkTheme
    }

    override fun dispatchDraw(canvas: Canvas) {
        val host = pageHost
        val dock = dockView
        val hw = Build.VERSION.SDK_INT >= 31 && canvas.isHardwareAccelerated && effectsEnabled

        if (host == null) {
            super.dispatchDraw(canvas)
            return
        }

        val morphActive = morphController.isActive

        // 1. Full scrollable page layer (or live HIE One-Shot morph frame — keeping blur passes active below)
        if (morphActive) {
            morphController.drawFrame(canvas, host, { c, v -> drawChild(c, v, drawingTime) }, background)
        } else {
            drawChild(canvas, host, drawingTime)
            transitionLayer?.let { tl ->
                if (tl.visibility == View.VISIBLE) drawChild(canvas, tl, drawingTime)
            }
        }

        val wF = width.toFloat()
        val hF = height.toFloat()
        val dockActive = dock != null && dock.visibility == View.VISIBLE && dock.alpha > 0.01f && dock.width > 0 && dock.height > 0

        val isLandscapeFrame = width > height
        val scrollY = activeScrollView?.scrollY ?: 0
        val scrollFrac = (scrollY / (44f * density)).coerceIn(0f, 1f)
        val topBase = if (isLandscapeFrame) 12f else 22f
        val topExtra = if (isLandscapeFrame) 20f else 42f
        val topMaxRatio = if (isLandscapeFrame) 0.18f else 0.36f
        val topStripH = if (safeTop > 0 || scrollFrac > 0f) {
            (safeTop + ((topBase + topExtra * scrollFrac) * density).toInt()).coerceIn(0, (height * topMaxRatio).toInt().coerceAtLeast(1))
        } else 0
        val dockFactor = if (dock != null && dock.visibility == View.VISIBLE) dock.alpha.coerceIn(0f, 1f) else 0f
        val minBotH = safeBottom + ((if (isLandscapeFrame) 12f else 22f) * density).toInt()
        val fullDockBotH = if (dock != null && dock.height > 0 && !dock.verticalMode) {
            (height - dock.top) + ((if (isLandscapeFrame) 24f else 44f) * density).toInt()
        } else minBotH
        val botStripH = (minBotH + ((fullDockBotH - minBotH) * dockFactor).toInt())
            .coerceIn(0, (height * (if (isLandscapeFrame) 0.26f else 0.36f)).toInt().coerceAtLeast(1))

        if (hw && width > 0 && height > 0) {
            try {
            ensureStrongEffectTheme()
            ensureMistShaders(topStripH.toFloat(), botStripH.toFloat())

            // 2. Dual-tier progressive TOP blur (single capture into topSrcNode)
            val tSrc = topSrcNode
            val tSoft = topSoftNode
            val tStrong = topStrongNode
            if (tSrc != null && tSoft != null && tStrong != null && topStripH > 0) {
                val rw = (width * scale).toInt().coerceAtLeast(1)
                val rh = (topStripH * scale).toInt().coerceAtLeast(1)
                val strongRh = (rh * 0.72f).toInt().coerceAtLeast(1)
                if (morphActive || backdropDirty || topStripH != lastTopStripH) {
                    tSrc.setPosition(0, 0, rw, rh)
                    val rec = tSrc.beginRecording(rw, rh)
                    try {
                        rec.scale(scale, scale)
                        background?.draw(rec)
                        if (morphActive) {
                            morphController.drawFrame(rec, host, { c, v -> drawChild(c, v, drawingTime) }, background)
                        } else {
                            drawChild(rec, host, drawingTime)
                        }
                    } finally {
                        tSrc.endRecording()
                    }
                    tSoft.setPosition(0, 0, rw, rh)
                    tSoft.beginRecording(rw, rh).also { r ->
                        r.drawRenderNode(tSrc)
                    }.also { tSoft.endRecording() }

                    tStrong.setPosition(0, 0, rw, strongRh)
                    tStrong.beginRecording(rw, strongRh).also { r ->
                        r.drawRenderNode(tSrc)
                    }.also { tStrong.endRecording() }

                    lastTopStripH = topStripH
                }

                val tHF = topStripH.toFloat()
                // Tier 1: Soft wide progressive blur
                val c1 = canvas.saveLayer(0f, 0f, wF, tHF, null)
                canvas.save()
                canvas.scale(1f / scale, 1f / scale)
                canvas.drawRenderNode(tSoft)
                canvas.restore()
                matrix.setScale(1f, tHF)
                fadeOutDown.setLocalMatrix(matrix)
                maskPaint.shader = fadeOutDown
                canvas.drawRect(0f, 0f, wF, tHF, maskPaint)
                canvas.restoreToCount(c1)

                // Tier 2: Deep blur near top edge/status bar (exact sub-pixel match)
                val topStrongH = strongRh / scale
                val c2 = canvas.saveLayer(0f, 0f, wF, topStrongH, null)
                canvas.save()
                canvas.scale(1f / scale, 1f / scale)
                canvas.drawRenderNode(tStrong)
                canvas.restore()
                matrix.setScale(1f, topStrongH)
                fadeOutDownFast.setLocalMatrix(matrix)
                maskPaint.shader = fadeOutDownFast
                canvas.drawRect(0f, 0f, wF, topStrongH, maskPaint)
                canvas.restoreToCount(c2)

                // Luminous Xiaomi Soft-Glass top mist
                mistPaint.shader = topMistShader
                canvas.drawRect(0f, 0f, wF, tHF, mistPaint)
            }

            // 3. Dual-tier progressive BOTTOM blur melting content beneath floating dock
            val bSrc = botSrcNode
            val bSoft = botSoftNode
            val bStrong = botStrongNode
            if (bSrc != null && bSoft != null && bStrong != null && botStripH > 0) {
                val rw = (width * scale).toInt().coerceAtLeast(1)
                val rh = (botStripH * scale).toInt().coerceAtLeast(1)
                val strongRh = (rh * 0.72f).toInt().coerceAtLeast(1)
                val bTop = (height - botStripH).toFloat()
                if (morphActive || backdropDirty || botStripH != lastBotStripH) {
                    bSrc.setPosition(0, 0, rw, rh)
                    val rec = bSrc.beginRecording(rw, rh)
                    try {
                        rec.scale(scale, scale)
                        rec.translate(0f, -bTop)
                        background?.draw(rec)
                        if (morphActive) {
                            morphController.drawFrame(rec, host, { c, v -> drawChild(c, v, drawingTime) }, background)
                        } else {
                            drawChild(rec, host, drawingTime)
                        }
                    } finally {
                        bSrc.endRecording()
                    }
                    bSoft.setPosition(0, 0, rw, rh)
                    bSoft.beginRecording(rw, rh).also { r ->
                        r.drawRenderNode(bSrc)
                    }.also { bSoft.endRecording() }

                    val strongOffset = (rh - strongRh).toFloat()
                    bStrong.setPosition(0, 0, rw, strongRh)
                    bStrong.beginRecording(rw, strongRh).also { r ->
                        r.translate(0f, -strongOffset)
                        r.drawRenderNode(bSrc)
                    }.also { bStrong.endRecording() }

                    lastBotStripH = botStripH
                }

                val bHF = botStripH.toFloat()
                // Tier 1: Soft wide progressive blur rising above the dock
                val c1 = canvas.saveLayer(0f, bTop, wF, hF, null)
                canvas.save()
                canvas.translate(0f, bTop)
                canvas.scale(1f / scale, 1f / scale)
                canvas.drawRenderNode(bSoft)
                canvas.restore()
                matrix.setScale(1f, bHF)
                matrix.postTranslate(0f, bTop)
                fadeInDown.setLocalMatrix(matrix)
                maskPaint.shader = fadeInDown
                canvas.drawRect(0f, bTop, wF, hF, maskPaint)
                canvas.restoreToCount(c1)

                // Tier 2: Deep blur behind & below the dock (exact sub-pixel match)
                val botStrongH = strongRh / scale
                val sTop = hF - botStrongH
                val c2 = canvas.saveLayer(0f, sTop, wF, hF, null)
                canvas.save()
                canvas.translate(0f, sTop)
                canvas.scale(1f / scale, 1f / scale)
                canvas.drawRenderNode(bStrong)
                canvas.restore()
                matrix.setScale(1f, botStrongH)
                matrix.postTranslate(0f, sTop)
                fadeInDownDeep.setLocalMatrix(matrix)
                maskPaint.shader = fadeInDownDeep
                canvas.drawRect(0f, sTop, wF, hF, maskPaint)
                canvas.restoreToCount(c2)

                // Luminous Xiaomi Soft-Glass bottom mist
                mistPaint.shader = botMistShader
                canvas.drawRect(0f, bTop, wF, hF, mistPaint)
            }

            // 4. Shadow-free HyperOS 4 floating dock live Gaussian blur + cached zero-stutter optical lens
            val dSrc = dockSrcNode
            val dNode = dockNode
            val lNode = lensNode
            // Anti-self-sampling guard (HIE v1.3.0): never sample a dock living inside pageHost
            if (dockActive && dSrc != null && dNode != null && !HieGeometryKit.isDescendantOf(dock, host)) {
                val dw = dock.width
                val dh = dock.height
                val dl = dock.left
                val dt = dock.top
                val cx = dl + dw / 2f + dock.translationX
                val cy = dt + dh / 2f + dock.translationY
                val halfW = (dw / 2f) * dock.scaleX
                val halfH = (dh / 2f) * dock.scaleY
                dockRect.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
                val radius = minOf(dockRect.width(), dockRect.height()) / 2f

                val rw = (dw * scale).toInt().coerceAtLeast(1)
                val rh = (dh * scale).toInt().coerceAtLeast(1)
                val needsDockRecord = morphActive || backdropDirty || dl != lastDockLeft || dt != lastDockTop || dw != lastDockW || dh != lastDockH
                if (needsDockRecord) {
                    dSrc.setPosition(0, 0, rw, rh)
                    val rec = dSrc.beginRecording(rw, rh)
                    try {
                        rec.scale(scale, scale)
                        rec.translate(-dl.toFloat(), -dt.toFloat())
                        background?.draw(rec)
                        if (morphActive) {
                            morphController.drawFrame(rec, host, { c, v -> drawChild(c, v, drawingTime) }, background)
                        } else {
                            drawChild(rec, host, drawingTime)
                        }
                    } finally {
                        dSrc.endRecording()
                    }
                    dNode.setPosition(0, 0, rw, rh)
                    dNode.beginRecording(rw, rh).also { r ->
                        r.drawRenderNode(dSrc)
                    }.also { dNode.endRecording() }

                    lNode?.let { ln ->
                        ln.setPosition(0, 0, rw, rh)
                        ln.beginRecording(rw, rh).also { r ->
                            r.drawRenderNode(dSrc)
                        }.also { ln.endRecording() }
                    }

                    lastDockLeft = dl
                    lastDockTop = dt
                    lastDockW = dw
                    lastDockH = dh
                }

                val layerCount = if (dock.alpha < 0.99f) {
                    canvas.saveLayerAlpha(
                        dockRect.left - 2f,
                        dockRect.top - 2f,
                        dockRect.right + 2f,
                        dockRect.bottom + 2f,
                        (dock.alpha * 255f).toInt().coerceIn(0, 255),
                    )
                } else {
                    canvas.save()
                }

                dockClipPath.reset()
                dockClipPath.addRoundRect(dockRect, radius, radius, Path.Direction.CW)
                canvas.clipPath(dockClipPath)

                canvas.save()
                canvas.translate(cx, cy)
                canvas.scale(dock.scaleX, dock.scaleY)
                canvas.translate(-dw / 2f, -dh / 2f)
                canvas.save()
                canvas.scale(1f / scale, 1f / scale)
                canvas.drawRenderNode(dNode)
                canvas.restore()

                // Zero-stutter optical lens pass reusing pre-recorded lNode (ZERO hierarchy re-recording!)
                val lp = dock.lensProgress
                val ind = dock.indicatorRectLocal
                if (lNode != null && lp > 0.01f && ind.right > ind.left && ind.bottom > ind.top) {
                    pillWorldRect.set(ind)
                    val pr = minOf(pillWorldRect.width(), pillWorldRect.height()) / 2f
                    lensClipPath.reset()
                    lensClipPath.addRoundRect(pillWorldRect, pr, pr, Path.Direction.CW)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && liquidRefractionEnabled && agslLensEffect?.isSupported == true) {
                        val shaderEff = agslLensEffect.buildRenderEffect(
                            widthPx = (dw * scale).coerceAtLeast(4f),
                            heightPx = (dh * scale).coerceAtLeast(4f),
                            cornerRadiusPx = pr * scale,
                            density = density * scale,
                            lensProgress = lp,
                            darkTheme = darkTheme,
                            baseEffect = lensBlurEffect,
                            touchX = if (dock.touchLocalX >= 0f) dock.touchLocalX * scale else -1f,
                            touchY = if (dock.touchLocalY >= 0f) dock.touchLocalY * scale else -1f,
                            touchIntensity = dock.touchBloom,
                        )
                        lNode.setRenderEffect(shaderEff)
                    } else {
                        lNode.setRenderEffect(lensBlurEffect)
                    }
                    val zoom = 1f + 0.08f * lp
                    canvas.save()
                    canvas.clipPath(lensClipPath)
                    canvas.scale(zoom, zoom, ind.centerX(), ind.centerY())
                    canvas.scale(1f / scale, 1f / scale)
                    canvas.drawRenderNode(lNode)
                    canvas.restore()
                }
                canvas.restore()
                canvas.restoreToCount(layerCount)
            }
            // Keep backdropDirty armed while morphing so the very first settled frame cleanly re-captures
            backdropDirty = morphActive
            } catch (t: Throwable) {
                CrashLog.record(context, "GlassFrame.blur", t)
                backdropDirty = false
            }
        } else if (width > 0 && height > 0) {
            // Clean pre-API 31 translucent mist fallback at both top & bottom edges
            ensureMistShaders(topStripH.toFloat(), botStripH.toFloat())
            if (topStripH > 0) {
                mistPaint.shader = topMistShader
                canvas.drawRect(0f, 0f, wF, topStripH.toFloat(), mistPaint)
            }
            if (botStripH > 0) {
                mistPaint.shader = botMistShader
                canvas.drawRect(0f, hF - botStripH, wF, hF, mistPaint)
            }
        }

        // 5. Razor-sharp floating dock chrome, pill tint, icons & labels on top (zero shadow)
        if (dock != null && dock.visibility == View.VISIBLE) {
            drawChild(canvas, dock, drawingTime)
        }

        // 6. Persistent overlays (toast, confetti celebration) cleanly on top
        overlayLayer?.let { ol ->
            if (ol.visibility == View.VISIBLE) drawChild(canvas, ol, drawingTime)
        }
    }
}
