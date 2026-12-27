package cn.javacombat.adventure

import android.content.Context
import android.graphics.*
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ScrollView

/**
 * Hardware-accelerated Gaussian blur host (Android 12+ / API 31+):
 * 1. Uses 0.5x downsampled RenderNodes (~4x lower GPU blur fill cost with identical softness).
 * 2. Caches backdrop recordings via dirty flag so dock spring animations stay silky without re-recording the page.
 * 3. Only records & composites the optical lens pass when the user is actively pressing or dragging (lensProgress > 0.01).
 * 4. Hosts optional transitionLayer & overlayLayer cleanly outside blur sampling.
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
    var dockView: HyperOs4Dock? = null
    var transitionLayer: View? = null
    var overlayLayer: View? = null

    private var backdropDirty = true
    private var lastDockLeft = -1
    private var lastDockTop = -1
    private var lastDockW = 0
    private var lastDockH = 0
    private var lastTopStripH = 0
    private var lastScrollPositive = false

    fun invalidateBackdrop() {
        backdropDirty = true
        invalidate()
    }

    private val scale = 0.5f
    private val density = resources.displayMetrics.density

    private val topEdgeEffect = if (Build.VERSION.SDK_INT >= 31) {
        RenderEffect.createBlurEffect(9f * density, 9f * density, Shader.TileMode.CLAMP)
    } else null

    private val dockBlurEffect = if (Build.VERSION.SDK_INT >= 31) {
        val blur = RenderEffect.createBlurEffect(13f * density, 13f * density, Shader.TileMode.CLAMP)
        val sat = ColorMatrix().apply { setSaturation(1.38f) }
        val vibrancy = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(sat))
        RenderEffect.createChainEffect(vibrancy, blur)
    } else null

    private val lensBlurEffect = if (Build.VERSION.SDK_INT >= 31) {
        val blur = RenderEffect.createBlurEffect(7f * density, 7f * density, Shader.TileMode.CLAMP)
        val sat = ColorMatrix().apply { setSaturation(1.48f) }
        val vibrancy = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(sat))
        RenderEffect.createChainEffect(vibrancy, blur)
    } else null

    private val upperNode = if (Build.VERSION.SDK_INT >= 31) {
        RenderNode("jc_top_blur").apply { topEdgeEffect?.let { setRenderEffect(it) } }
    } else null

    private val dockNode = if (Build.VERSION.SDK_INT >= 31) {
        RenderNode("jc_dock_blur").apply { dockBlurEffect?.let { setRenderEffect(it) } }
    } else null

    private val lensNode = if (Build.VERSION.SDK_INT >= 31) {
        RenderNode("jc_dock_lens").apply { lensBlurEffect?.let { setRenderEffect(it) } }
    } else null

    private val maskPaint = Paint().apply { blendMode = BlendMode.DST_IN }
    private val blend = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x00FFFFFF, 0x99FFFFFF.toInt(), Color.WHITE),
        floatArrayOf(0f, 0.58f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val matrix = Matrix()
    private val dockClipPath = Path()
    private val lensClipPath = Path()
    private val dockRect = RectF()
    private val pillWorldRect = RectF()
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        backdropDirty = true
    }

    override fun dispatchDraw(canvas: Canvas) {
        val host = pageHost
        val dock = dockView
        val hw = Build.VERSION.SDK_INT >= 31 && canvas.isHardwareAccelerated && effectsEnabled

        if (host == null) {
            super.dispatchDraw(canvas)
            return
        }

        // 1. Draw the full scrollable page layer normally
        drawChild(canvas, host, drawingTime)

        // Draw outgoing transition snapshot right over pageHost (never sampled into dock blur)
        transitionLayer?.let { tl ->
            if (tl.visibility == View.VISIBLE) drawChild(canvas, tl, drawingTime)
        }

        if (hw && width > 0 && height > 0) {
            // 2. Top progressive blur strip behind status bar when scrolled (0.5x downsampled & cached)
            val scroller = activeScrollView
            val scrollPositive = scroller != null && scroller.scrollY > 0
            val uNode = upperNode
            if (uNode != null && scrollPositive && safeTop > 0) {
                val stripH = minOf(height / 3, safeTop + (24f * density).toInt())
                if (stripH > 0) {
                    val rw = (width * scale).toInt().coerceAtLeast(1)
                    val rh = (stripH * scale).toInt().coerceAtLeast(1)
                    if (backdropDirty || stripH != lastTopStripH || !lastScrollPositive) {
                        uNode.setPosition(0, 0, rw, rh)
                        val rec = uNode.beginRecording(rw, rh)
                        try {
                            rec.scale(scale, scale)
                            background?.draw(rec)
                            drawChild(rec, host, drawingTime)
                        } finally {
                            uNode.endRecording()
                        }
                        lastTopStripH = stripH
                    }
                    val count = canvas.saveLayer(0f, 0f, width.toFloat(), stripH.toFloat(), null)
                    canvas.save()
                    canvas.scale(1f / scale, 1f / scale)
                    canvas.drawRenderNode(uNode)
                    canvas.restore()
                    matrix.setScale(1f, -stripH.toFloat())
                    matrix.postTranslate(0f, stripH.toFloat())
                    blend.setLocalMatrix(matrix)
                    maskPaint.shader = blend
                    canvas.drawRect(0f, 0f, width.toFloat(), stripH.toFloat(), maskPaint)
                    canvas.restoreToCount(count)
                }
            }
            lastScrollPositive = scrollPositive

            // 3. HyperOS 4 floating dock live Gaussian blur + shadow + on-demand optical lens refraction
            val dNode = dockNode
            val lNode = lensNode
            if (dock != null && dock.visibility == View.VISIBLE && dock.alpha > 0.01f && dock.width > 0 && dock.height > 0 && dNode != null) {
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

                val shadowAlpha = ((if (darkTheme) 0.48f else 0.16f) * dock.alpha * 255f).toInt().coerceIn(0, 255)
                shadowPaint.color = shadowAlpha shl 24
                canvas.drawRoundRect(
                    dockRect.left + 2f * density,
                    dockRect.top + 6f * density,
                    dockRect.right - 2f * density,
                    dockRect.bottom + 10f * density,
                    radius,
                    radius,
                    shadowPaint,
                )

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

                // Secondary optical lens pass only when actively pressed/dragged (0 cost when idle)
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
        }

        // 4. Composite razor-sharp floating dock chrome, pill tint, icons & labels on top
        if (dock != null && dock.visibility == View.VISIBLE) {
            drawChild(canvas, dock, drawingTime)
        }

        // 5. Composite persistent overlays (toast, confetti celebration) cleanly on top
        overlayLayer?.let { ol ->
            if (ol.visibility == View.VISIBLE) drawChild(canvas, ol, drawingTime)
        }
    }
}
