package cn.javacombat.adventure

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import kotlin.math.sin

/**
 * Native floating island hero banner with:
 * - Strictly frame-locked hero composition (no scroll drift / misalignment)
 * - Defensive lazy sky gradient initialization (prevents dark first-frame flash)
 * - Automatic off-screen & background pause culling (0% CPU when scrolled away or paused)
 * - Night mode subtle shooting star & Day mode warm halo
 * - Zero allocations in onDraw()
 */
internal class Island(
    context: Context,
    private val night: Boolean,
    private val motion: Boolean,
    avatar: String,
    private val onTick: (() -> Unit)? = null,
) : View(context) {
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val featherPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val featherGrad = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(Color.WHITE, Color.WHITE, 0x00FFFFFF),
        floatArrayOf(0f, 0.80f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val featherMatrix = Matrix()
    private val skyFadePaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val skyFadeGrad = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0xFFFFFFFF.toInt(),
            0xFFFFFFFF.toInt(),
            0xDEFFFFFF.toInt(),
            0x99FFFFFF.toInt(),
            0x45FFFFFF.toInt(),
            0x14FFFFFF.toInt(),
            0x00FFFFFF,
        ),
        floatArrayOf(0f, 0.48f, 0.64f, 0.77f, 0.88f, 0.95f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val skyFadeMatrix = Matrix()
    private val art = Art.getAvatar(context, avatar)
    private val path = Path()
    private val rect = RectF()
    private var sky: LinearGradient? = null
    private var skyW = -1
    private var skyH = -1
    private var paused = false

    var scrollOffsetPx: Int = 0
        set(value) {
            val prevVisible = field < height
            field = value
            val nowVisible = height <= 0 || value < height
            if (nowVisible && !prevVisible && motion && !paused) invalidate()
        }

    fun setPaused(p: Boolean) {
        if (paused != p) {
            paused = p
            if (!p && motion && isShown && (height <= 0 || scrollOffsetPx < height)) {
                invalidate()
            }
        }
    }

    private fun ensureSky(w: Int, h: Int) {
        if (sky == null || skyW != w || skyH != h) {
            skyW = w
            skyH = h
            sky = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                if (night) intArrayOf(0xFF20365E.toInt(), 0xFF284979.toInt(), 0xFF665791.toInt())
                else intArrayOf(0xFFE1F5FF.toInt(), 0xFFAEDDFF.toInt(), 0xFF68C2FF.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        ensureSky(w, h)
    }

    private fun tone(hex: Long) {
        brush.color = hex.toInt()
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        if (width <= 0 || height <= 0) return
        val t = if (motion) (SystemClock.uptimeMillis() % 48000L) / 1000f else 0f
        ensureSky(width, height)
        val wF = width.toFloat()
        val hF = height.toFloat()
        val scale = minOf(height / 195f, width / 326f)
        val islandCenterX = wF * 0.763f
        val islandCenterY = hF * 0.565f

        // Atmospheric sky layer with smooth multi-stop bottom dissolve into the page background
        val skyLayer = c.saveLayer(0f, 0f, wF, hF, null)
        brush.color = if (night) 0xFF284979.toInt() else 0xFFAEDDFF.toInt()
        brush.shader = sky
        c.drawRect(0f, 0f, wF, hF, brush)
        brush.shader = null

        c.save()
        c.translate(islandCenterX, islandCenterY)
        c.scale(scale, scale)

        // Day halo / Night moon
        if (!night) {
            tone(0x33FFF7D1)
            c.drawCircle(27f, -44f, 44f + sin(t * 0.9f) * 3f, brush)
        }
        tone(if (night) 0xFFFFF4CA else 0xFFFFEFBA)
        c.drawCircle(27f, -44f, 30f, brush)
        if (night) {
            tone(0xFF3B4E81)
            c.drawCircle(39f, -53f, 28f, brush)

            // Occasional subtle shooting star in night mode
            val cycle = t % 6.5f
            if (cycle < 0.85f && motion) {
                val p = cycle / 0.85f
                val sx = 55f - p * 185f
                val sy = -88f + p * 68f
                val alpha = (sin(p * Math.PI).toFloat() * 210f).toInt().coerceIn(0, 255)
                streakPaint.color = (alpha shl 24) or 0xFFFFFF
                streakPaint.strokeWidth = 2.1f
                c.drawLine(sx, sy, sx + 26f, sy - 9.5f, streakPaint)
                tone((alpha.toLong() shl 24) or 0xFFF7D1L)
                c.drawCircle(sx, sy, 2.3f, brush)
            }
        }

        // Clouds
        tone(if (night) 0x294897E5 else 0x99FFFFFF)
        for (i in 0..2) {
            val dx = sin(t * 0.7854f + i) * 13f
            val x = if (i == 0) -73f else if (i == 1) 65f else -30f
            val y = if (i == 0) -48f else if (i == 1) -21f else 65f
            c.drawRoundRect(x - 25 + dx, y, x + 27 + dx, y + 11, 8f, 8f, brush)
            c.drawCircle(x + dx, y - 1, 11f, brush)
            c.drawCircle(x + 12 + dx, y + 1, 8f, brush)
        }
        // Twinkling starlight sparkles
        for (i in 0..11) {
            tone(if (night) 0xFFFFFFFF else 0xE6FFFFFF)
            val x = i * 37 % 134 - 68f
            val y = i * 53 % 142 - 84f
            val r = 2.8f + 1.8f * sin(3.14159f * t + i)
            c.drawOval(x - 0.9f, y - r, x + 0.9f, y + r, brush)
            c.drawOval(x - r, y - 0.9f, x + r, y + 0.9f, brush)
        }

        c.restore()

        // Smoothly fade the sky & distant atmosphere to transparent at the bottom edge
        skyFadeMatrix.setScale(1f, hF)
        skyFadeGrad.setLocalMatrix(skyFadeMatrix)
        skyFadePaint.shader = skyFadeGrad
        c.drawRect(0f, 0f, wF, hF, skyFadePaint)
        c.restoreToCount(skyLayer)

        // Floating island body & avatar rendered crisply above the dissolved horizon
        c.save()
        c.translate(islandCenterX, islandCenterY)
        c.scale(scale, scale)
        c.translate(0f, sin(1.5708f * t) * 4.5f)
        tone(0xFF356688)
        path.rewind()
        path.moveTo(-65f, 31f)
        path.lineTo(-44f, 60f)
        path.lineTo(-16f, 79f)
        path.lineTo(24f, 68f)
        path.lineTo(54f, 55f)
        path.lineTo(66f, 31f)
        path.close()
        c.drawPath(path, brush)
        tone(0xFF398B6E)
        c.drawOval(-66f, 15f, 66f, 54f, brush)
        tone(0xFFB6EB83)
        c.drawOval(-66f, 9f, 66f, 46f, brush)
        tone(0x55466442)
        c.drawOval(-35f, 25f, 35f, 37f, brush)
        tone(0xFF913E34)
        brush.strokeWidth = 3f
        c.drawLine(39f, 25f, 46f, -36f, brush)
        path.rewind()
        path.moveTo(46f, -36f)
        path.lineTo(73f, -32f)
        path.lineTo(65f, -24f)
        path.lineTo(71f, -13f)
        path.lineTo(44f, -16f)
        path.close()
        tone(0xFFFF5847)
        c.drawPath(path, brush)
        tone(0xFFFFDA57)
        c.drawCircle(46f, -36f, 4f, brush)
        // Starlight pedestal ring + softly feathered anime bust above the island
        art?.let {
            val maxH = 104f
            val maxW = 104f
            val ratio = minOf(maxW / it.width, maxH / it.height)
            val dw = it.width * ratio
            val dh = it.height * ratio
            val cx = -4f
            val bottomY = 30f
            val topY = bottomY - dh
            rect.set(cx - dw / 2f, topY, cx + dw / 2f, bottomY)

            // Soft magical halo behind bust
            tone(if (night) 0x337CB9FF else 0x55FFFFFF)
            c.drawCircle(cx, topY + dh * 0.48f, dw * 0.44f, brush)

            val lc = c.saveLayer(rect.left - 2f, rect.top - 2f, rect.right + 2f, rect.bottom + 2f, null)
            c.drawBitmap(it, null, rect, bitmapPaint)
            featherMatrix.setScale(1f, dh)
            featherMatrix.postTranslate(0f, topY)
            featherGrad.setLocalMatrix(featherMatrix)
            featherPaint.shader = featherGrad
            c.drawRect(rect, featherPaint)
            c.restoreToCount(lc)
        }
        c.restore()

        val onScreen = scrollOffsetPx < height
        if (motion && !paused && onScreen && isShown && windowVisibility == VISIBLE) {
            if (scrollOffsetPx > 0) onTick?.invoke()
            postInvalidateDelayed(32)
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE && !paused && scrollOffsetPx < height) invalidate()
    }
}
