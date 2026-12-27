package cn.javacombat.adventure

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.sin

/** Native floating island hero banner with guaranteed non-null avatar texture and clean bitmap paint. */
internal class Island(
    context: Context,
    private val night: Boolean,
    private val motion: Boolean,
    avatar: String,
    private val onTick: (() -> Unit)? = null,
) : View(context) {
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val art = Art.getAvatar(context, avatar)
    private val path = Path()
    private val rect = RectF()
    private lateinit var sky: LinearGradient

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        sky = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            if (night) intArrayOf(0xFF20365E.toInt(), 0xFF284979.toInt(), 0xFF665791.toInt())
            else intArrayOf(0xFFE1F5FF.toInt(), 0xFFAEDDFF.toInt(), 0xFF68C2FF.toInt()),
            null,
            Shader.TileMode.CLAMP,
        )
    }

    private fun tone(hex: Long) {
        brush.color = hex.toInt()
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        if (width <= 0 || height <= 0) return
        val t = if (motion) (android.os.SystemClock.uptimeMillis() % 48000L) / 1000f else 0f
        brush.shader = sky
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), brush)
        brush.shader = null
        c.save()
        val scale = minOf(height / 195f, width / 326f)
        c.translate(width * 0.763f, height * 0.60f)
        c.scale(scale, scale)
        tone(if (night) 0xFFFFF4CA else 0xFFFFEFBA)
        c.drawCircle(27f, -44f, 30f, brush)
        if (night) {
            tone(0xFF3B4E81)
            c.drawCircle(39f, -53f, 28f, brush)
        }
        tone(if (night) 0x294897E5 else 0x99FFFFFF)
        for (i in 0..2) {
            val dx = sin(t * 0.7854f + i) * 13f
            val x = if (i == 0) -73f else if (i == 1) 65f else -30f
            val y = if (i == 0) -48f else if (i == 1) -21f else 65f
            c.drawRoundRect(x - 25 + dx, y, x + 27 + dx, y + 11, 8f, 8f, brush)
            c.drawCircle(x + dx, y - 1, 11f, brush)
            c.drawCircle(x + 12 + dx, y + 1, 8f, brush)
        }
        for (i in 0..11) {
            tone(0xFFFFFFFF)
            val x = i * 37 % 134 - 68f
            val y = i * 53 % 142 - 84f
            val r = 2.8f + 1.8f * sin(3.14159f * t + i)
            c.drawOval(x - 0.9f, y - r, x + 0.9f, y + r, brush)
            c.drawOval(x - r, y - 0.9f, x + r, y + 0.9f, brush)
        }
        c.translate(0f, sin(1.5708f * t) * 5f)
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
        art?.let {
            val ratio = minOf(88f / it.width, 93f / it.height)
            val half = it.width * ratio / 2f
            rect.set(-half - 4f, 32f - it.height * ratio, half - 4f, 32f)
            c.drawBitmap(it, null, rect, bitmapPaint)
        }
        c.restore()
        if (motion && isShown && windowVisibility == VISIBLE) {
            onTick?.invoke()
            postInvalidateDelayed(32)
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) invalidate()
    }
}
