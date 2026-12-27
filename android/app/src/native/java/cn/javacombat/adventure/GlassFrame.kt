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
 * 1. Renders a smooth top progressive blur strip behind the status bar when scrolled.
 * 2. Renders real-time 26dp Gaussian blur + 1.38x vibrancy saturation clipped precisely
 *    to HyperOs4Dock's floating pill silhouette (plus floating elevation shadow).
 * 3. Renders a subtle optical lens refraction pass (14dp blur + 1.045x zoom) inside
 *    the active sliding capsule as the user presses or drags across tabs.
 * Never self-samples the dock view so there is zero recursion.
 */
internal class GlassFrame(ctx: Context) : FrameLayout(ctx) {
    var safeTop = 0
    var safeBottom = 0
    var effectsEnabled = true
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }
    var darkTheme = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var pageHost: View? = null
    var dockView: HyperOs4Dock? = null

    private val density = resources.displayMetrics.density
    private val topEdgeEffect = if (Build.VERSION.SDK_INT >= 31) {
        RenderEffect.createBlurEffect(18f * density, 18f * density, Shader.TileMode.CLAMP)
    } else null

    private val dockBlurEffect = if (Build.VERSION.SDK_INT >= 31) {
        val blur = RenderEffect.createBlurEffect(26f * density, 26f * density, Shader.TileMode.CLAMP)
        val sat = ColorMatrix().apply { setSaturation(1.38f) }
        val vibrancy = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(sat))
        RenderEffect.createChainEffect(vibrancy, blur)
    } else null

    private val lensBlurEffect = if (Build.VERSION.SDK_INT >= 31) {
        val blur = RenderEffect.createBlurEffect(14f * density, 14f * density, Shader.TileMode.CLAMP)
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

    private fun findActiveScrollView(view: View?): ScrollView? {
        if (view is ScrollView) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                findActiveScrollView(view.getChildAt(i))?.let { return it }
            }
        }
        return null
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

        if (hw && width > 0 && height > 0) {
            // 2. Top progressive blur strip behind status bar when scrolled
            val scroller = findActiveScrollView(host)
            val uNode = upperNode
            if (uNode != null && scroller != null && scroller.scrollY > 0 && safeTop > 0) {
                val stripH = minOf(height / 3, safeTop + (26f * density).toInt())
                if (stripH > 0) {
                    uNode.setPosition(0, 0, width, stripH)
                    val rec = uNode.beginRecording(width, stripH)
                    try {
                        background?.draw(rec)
                        drawChild(rec, host, drawingTime)
                    } finally {
                        uNode.endRecording()
                    }
                    val count = canvas.saveLayer(0f, 0f, width.toFloat(), stripH.toFloat(), null)
                    canvas.drawRenderNode(uNode)
                    matrix.setScale(1f, -stripH.toFloat())
                    matrix.postTranslate(0f, stripH.toFloat())
                    blend.setLocalMatrix(matrix)
                    maskPaint.shader = blend
                    canvas.drawRect(0f, 0f, width.toFloat(), stripH.toFloat(), maskPaint)
                    canvas.restoreToCount(count)
                }
            }

            // 3. HyperOS 4 floating dock live Gaussian blur + shadow + optical lens refraction
            val dNode = dockNode
            val lNode = lensNode
            if (dock != null && dock.visibility == View.VISIBLE && dock.alpha > 0.01f && dock.width > 0 && dock.height > 0 && dNode != null) {
                val dw = dock.width
                val dh = dock.height
                val dl = dock.left.toFloat()
                val dt = dock.top.toFloat()
                val cx = dl + dw / 2f + dock.translationX
                val cy = dt + dh / 2f + dock.translationY
                val halfW = (dw / 2f) * dock.scaleX
                val halfH = (dh / 2f) * dock.scaleY
                dockRect.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
                val radius = dockRect.height() / 2f

                // Soft floating drop shadow beneath capsule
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

                // Record background + pageHost (never dock itself) into dock blur node
                dNode.setPosition(0, 0, dw, dh)
                val rec = dNode.beginRecording(dw, dh)
                try {
                    rec.translate(-dl, -dt)
                    background?.draw(rec)
                    drawChild(rec, host, drawingTime)
                } finally {
                    dNode.endRecording()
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
                canvas.drawRenderNode(dNode)

                // Optical lens refraction pass inside active sliding capsule
                val lp = dock.lensProgress
                val ind = dock.indicatorRectLocal
                if (lNode != null && ind.right > ind.left && ind.bottom > ind.top) {
                    val pw = ind.width().toInt().coerceAtLeast(1)
                    val ph = ind.height().toInt().coerceAtLeast(1)
                    val zoom = 1f + 0.045f * lp
                    lNode.setPosition(0, 0, pw, ph)
                    val lRec = lNode.beginRecording(pw, ph)
                    try {
                        lRec.scale(zoom, zoom, pw / 2f, ph / 2f)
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
                    canvas.drawRenderNode(lNode)
                    canvas.restore()
                }
                canvas.restore()
                canvas.restoreToCount(layerCount)
            }
        }

        // 4. Composite razor-sharp floating dock chrome, pill tint, icons & labels on top
        if (dock != null && dock.visibility == View.VISIBLE) {
            drawChild(canvas, dock, drawingTime)
        }
    }
}
