package cn.javacombat.adventure

import android.content.Context
import android.graphics.*
import android.os.Build
import android.view.View
import android.widget.FrameLayout
import android.widget.ScrollView

/**
 * Hardware-accelerated progressive Gaussian blur host (Android 12+ / API 31+):
 * 1. Dual-tier progressive blur (5.5dp soft + 14dp deep) on BOTH top & bottom viewport edges,
 *    with 0.5x downsampling and single hierarchy capture per dirty frame into RenderNodes.
 * 2. Top blur expands smoothly with scrollY so the Home header stays razor-sharp at scroll 0.
 * 3. Bottom blur melts scrolling cards softly behind and beneath the floating HyperOS 4 dock.
 * 4. Floating dock uses live frosted RenderNode blur + on-demand optical lens pass, ZERO drop shadows.
 */
internal class GlassFrame(ctx: Context) : FrameLayout(ctx) {
    var safeTop = 0
    var safeBottom = 0
    var effectsEnabled = true
        set(value) {
            if (field != value) {
                field = value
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

    private val scale = 0.5f
    private val density = resources.displayMetrics.density

    private val softEdgeEffect = if (Build.VERSION.SDK_INT >= 31) {
        RenderEffect.createBlurEffect(5.5f * density, 5.5f * density, Shader.TileMode.CLAMP)
    } else null

    private val strongEdgeEffect = if (Build.VERSION.SDK_INT >= 31) {
        RenderEffect.createBlurEffect(14f * density, 14f * density, Shader.TileMode.CLAMP)
    } else null

    private val dockBlurEffect = if (Build.VERSION.SDK_INT >= 31) {
        val blur = RenderEffect.createBlurEffect(14f * density, 14f * density, Shader.TileMode.CLAMP)
        val sat = ColorMatrix().apply { setSaturation(1.42f) }
        val vibrancy = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(sat))
        RenderEffect.createChainEffect(vibrancy, blur)
    } else null

    private val lensBlurEffect = if (Build.VERSION.SDK_INT >= 31) {
        val blur = RenderEffect.createBlurEffect(7f * density, 7f * density, Shader.TileMode.CLAMP)
        val sat = ColorMatrix().apply { setSaturation(1.50f) }
        val vibrancy = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(sat))
        RenderEffect.createChainEffect(vibrancy, blur)
    } else null

    // Dual-tier progressive top nodes (single hierarchy capture into topSrcNode)
    private val topSrcNode = if (Build.VERSION.SDK_INT >= 31) RenderNode("jc_top_src") else null
    private val topSoftNode = if (Build.VERSION.SDK_INT >= 31) {
        RenderNode("jc_top_soft").apply { softEdgeEffect?.let { setRenderEffect(it) } }
    } else null
    private val topStrongNode = if (Build.VERSION.SDK_INT >= 31) {
        RenderNode("jc_top_strong").apply { strongEdgeEffect?.let { setRenderEffect(it) } }
    } else null

    // Dual-tier progressive bottom nodes (single hierarchy capture into botSrcNode)
    private val botSrcNode = if (Build.VERSION.SDK_INT >= 31) RenderNode("jc_bot_src") else null
    private val botSoftNode = if (Build.VERSION.SDK_INT >= 31) {
        RenderNode("jc_bot_soft").apply { softEdgeEffect?.let { setRenderEffect(it) } }
    } else null
    private val botStrongNode = if (Build.VERSION.SDK_INT >= 31) {
        RenderNode("jc_bot_strong").apply { strongEdgeEffect?.let { setRenderEffect(it) } }
    } else null

    private val dockNode = if (Build.VERSION.SDK_INT >= 31) {
        RenderNode("jc_dock_blur").apply { dockBlurEffect?.let { setRenderEffect(it) } }
    } else null
    private val lensNode = if (Build.VERSION.SDK_INT >= 31) {
        RenderNode("jc_dock_lens").apply { lensBlurEffect?.let { setRenderEffect(it) } }
    } else null

    private val maskPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val mistPaint = Paint()

    // Reusable 0..1 unit vertical masks mapped via LocalMatrix (zero GC in draw)
    private val fadeOutDown = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(Color.WHITE, 0x8CFFFFFF.toInt(), 0x00FFFFFF),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val fadeOutDownFast = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(Color.WHITE, 0x70FFFFFF, 0x00FFFFFF),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val fadeInDown = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x00FFFFFF, 0xA6FFFFFF.toInt(), Color.WHITE),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val fadeInDownDeep = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x00FFFFFF, 0x99FFFFFF.toInt(), Color.WHITE),
        floatArrayOf(0f, 0.48f, 1f),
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
        backdropDirty = true
        cachedTopMistH = -1f
        cachedBotMistH = -1f
    }

    private fun ensureMistShaders(topH: Float, botH: Float) {
        if (cachedMistDark != darkTheme || cachedTopMistH != topH) {
            cachedTopMistH = topH
            val topColor = if (darkTheme) 0x8F0B1424.toInt() else 0x88DCECFF.toInt()
            topMistShader = LinearGradient(
                0f, 0f, 0f, topH.coerceAtLeast(1f),
                intArrayOf(topColor, topColor and 0x00FFFFFF),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        if (cachedMistDark != darkTheme || cachedBotMistH != botH) {
            cachedBotMistH = botH
            val botColor = if (darkTheme) 0xA808101E.toInt() else 0x94EAF4FF.toInt()
            botMistShader = LinearGradient(
                0f, height - botH, 0f, height.toFloat(),
                intArrayOf(botColor and 0x00FFFFFF, botColor),
                floatArrayOf(0f, 1f),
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

        // 1. Full scrollable page layer
        drawChild(canvas, host, drawingTime)

        // Outgoing transition snapshot outside blur capture
        transitionLayer?.let { tl ->
            if (tl.visibility == View.VISIBLE) drawChild(canvas, tl, drawingTime)
        }

        val wF = width.toFloat()
        val hF = height.toFloat()
        val dockActive = dock != null && dock.visibility == View.VISIBLE && dock.alpha > 0.01f && dock.width > 0 && dock.height > 0

        val scrollY = activeScrollView?.scrollY ?: 0
        val scrollFrac = (scrollY / (44f * density)).coerceIn(0f, 1f)
        val topStripH = if (safeTop > 0 || scrollFrac > 0f) {
            (safeTop + ((10f + 38f * scrollFrac) * density).toInt()).coerceIn(0, (height / 3).coerceAtLeast(1))
        } else 0
        val botStripH = if (dockActive) {
            ((height - dock.top) + (48f * density).toInt()).coerceIn(1, (height / 3).coerceAtLeast(1))
        } else {
            (safeBottom + (40f * density).toInt()).coerceIn(0, (height / 3).coerceAtLeast(1))
        }

        if (hw && width > 0 && height > 0) {
            try {
            ensureMistShaders(topStripH.toFloat(), botStripH.toFloat())

            // 2. Dual-tier progressive TOP blur (single capture into topSrcNode)
            val tSrc = topSrcNode
            val tSoft = topSoftNode
            val tStrong = topStrongNode
            if (tSrc != null && tSoft != null && tStrong != null && topStripH > 0) {
                val rw = (width * scale).toInt().coerceAtLeast(1)
                val rh = (topStripH * scale).toInt().coerceAtLeast(1)
                val strongRh = (rh * 0.62f).toInt().coerceAtLeast(1)
                if (backdropDirty || topStripH != lastTopStripH) {
                    tSrc.setPosition(0, 0, rw, rh)
                    val rec = tSrc.beginRecording(rw, rh)
                    try {
                        rec.scale(scale, scale)
                        background?.draw(rec)
                        drawChild(rec, host, drawingTime)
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

                // Delicate atmospheric top mist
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
                val strongRh = (rh * 0.70f).toInt().coerceAtLeast(1)
                val bTop = (height - botStripH).toFloat()
                if (backdropDirty || botStripH != lastBotStripH) {
                    bSrc.setPosition(0, 0, rw, rh)
                    val rec = bSrc.beginRecording(rw, rh)
                    try {
                        rec.scale(scale, scale)
                        rec.translate(0f, -bTop)
                        background?.draw(rec)
                        drawChild(rec, host, drawingTime)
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

                // Delicate atmospheric bottom mist
                mistPaint.shader = botMistShader
                canvas.drawRect(0f, bTop, wF, hF, mistPaint)
            }

            // 4. Shadow-free HyperOS 4 floating dock live Gaussian blur + on-demand optical lens
            val dNode = dockNode
            val lNode = lensNode
            if (dockActive && dNode != null) {
                val dw = dock.width
                val dh = dock.height
                val dl = dock.left
                val dt = dock.top
                val cx = dl + dw / 2f + dock.translationX
                val cy = dt + dh / 2f + dock.translationY
                val halfW = (dw / 2f) * dock.scaleX
                val halfH = (dh / 2f) * dock.scaleY
                dockRect.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
                val radius = dockRect.height() / 2f

                val rw = (dw * scale).toInt().coerceAtLeast(1)
                val rh = (dh * scale).toInt().coerceAtLeast(1)
                val needsDockRecord = backdropDirty || dl != lastDockLeft || dt != lastDockTop || dw != lastDockW || dh != lastDockH
                if (needsDockRecord) {
                    dNode.setPosition(0, 0, rw, rh)
                    val rec = dNode.beginRecording(rw, rh)
                    try {
                        rec.scale(scale, scale)
                        rec.translate(-dl.toFloat(), -dt.toFloat())
                        background?.draw(rec)
                        drawChild(rec, host, drawingTime)
                    } finally {
                        dNode.endRecording()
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

                // Secondary optical lens pass only when actively pressed/dragged
                val lp = dock.lensProgress
                val ind = dock.indicatorRectLocal
                if (lNode != null && lp > 0.01f && ind.right > ind.left && ind.bottom > ind.top) {
                    val pw = (ind.width() * scale).toInt().coerceAtLeast(1)
                    val ph = (ind.height() * scale).toInt().coerceAtLeast(1)
                    val zoom = 1f + 0.045f * lp
                    lNode.setPosition(0, 0, pw, ph)
                    val lRec = lNode.beginRecording(pw, ph)
                    try {
                        lRec.scale(scale * zoom, scale * zoom, pw / 2f, ph / 2f)
                        lRec.translate(-(dl + ind.left), -(dt + ind.top))
                        background?.draw(lRec)
                        drawChild(lRec, host, drawingTime)
                    } finally {
                        lNode.endRecording()
                    }
                    pillWorldRect.set(ind)
                    val pr = pillWorldRect.height() / 2f
                    lensClipPath.reset()
                    lensClipPath.addRoundRect(pillWorldRect, pr, pr, Path.Direction.CW)
                    canvas.save()
                    canvas.clipPath(lensClipPath)
                    canvas.translate(ind.left, ind.top)
                    canvas.scale(1f / scale, 1f / scale)
                    canvas.drawRenderNode(lNode)
                    canvas.restore()
                }
                canvas.restore()
                canvas.restoreToCount(layerCount)
            }
            backdropDirty = false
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
