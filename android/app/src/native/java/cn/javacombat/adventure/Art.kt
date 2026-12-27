package cn.javacombat.adventure

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.LruCache
import android.view.*
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import kotlin.math.max
import kotlin.math.min

/**
 * Offline asset texture loader with path normalization, two-pass ARGB_8888 decoding,
 * DENSITY_NONE fix (prevents unwanted high-DPI upscaling), and dynamic LRU cache.
 */
internal object Art {
    const val DEFAULT_AVATAR = "duck_anya.png"

    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 8L).toInt().coerceIn(16 * 1024 * 1024, 32 * 1024 * 1024),
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    private fun normalizePath(raw: String): String {
        var s = raw.trim()
            .substringBefore('?')
            .substringBefore('#')
            .replace('\\', '/')
        while (true) {
            val next = when {
                s.startsWith("file:///android_asset/") -> s.removePrefix("file:///android_asset/")
                s.startsWith("/") -> s.removePrefix("/")
                s.startsWith("./") -> s.removePrefix("./")
                s.startsWith("assets/") -> s.removePrefix("assets/")
                s.startsWith("data/") -> s.removePrefix("data/")
                else -> s
            }
            if (next == s) break
            s = next
        }
        return s
    }

    private fun resolveCandidates(raw: String): List<String> {
        val clean = normalizePath(raw)
        if (clean.isEmpty() || clean.equals("null", ignoreCase = true)) return emptyList()
        val base = clean.substringAfterLast('/')
        val hasExt = base.endsWith(".png", true) ||
            base.endsWith(".webp", true) ||
            base.endsWith(".jpg", true) ||
            base.endsWith(".jpeg", true)

        val out = LinkedHashSet<String>()
        if (clean.contains('/')) {
            out.add(clean)
            if (!hasExt) out.add("$clean.png")
        }
        out.add("coco-assets/pages/play/$base")
        out.add("media/$base")
        out.add("coco-assets/pages/courses/banners/$base")
        if (!hasExt) {
            out.add("coco-assets/pages/play/$base.png")
            out.add("media/$base.png")
            out.add("coco-assets/pages/courses/banners/$base.png")
        }
        if (!base.startsWith("duck_")) {
            val stem = base.substringBeforeLast('.')
            out.add("coco-assets/pages/play/duck_$stem.png")
        }
        return out.toList()
    }

    private fun decodeAssetBytes(bytes: ByteArray, maxDim: Int = 2048): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth / sample, bounds.outHeight / sample) > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.also {
            // Prevent BitmapDrawable from applying screen-density upscaling on high-DPI displays
            it.density = Bitmap.DENSITY_NONE
        }
    }

    private fun findLoaded(c: Context, path: String?): Pair<String, Bitmap>? {
        if (path.isNullOrBlank()) return null
        val candidates = resolveCandidates(path)
        synchronized(cache) {
            for (cand in candidates) {
                cache.get(cand)?.let { return cand to it }
            }
        }
        for (cand in candidates) {
            val bmp = runCatching {
                c.assets.open(cand).use { it.readBytes() }.let { decodeAssetBytes(it) }
            }.getOrNull()
            if (bmp != null) {
                synchronized(cache) {
                    cache.put(cand, bmp)
                }
                return cand to bmp
            }
        }
        return null
    }

    fun get(c: Context, path: String?): Bitmap? = findLoaded(c, path)?.second

    fun resolveAvatar(c: Context, raw: String?): String {
        val base = raw?.let { normalizePath(it).substringAfterLast('/') }.orEmpty()
        if (base.isEmpty() || base.equals("null", ignoreCase = true)) return DEFAULT_AVATAR
        val hit = findLoaded(c, base)
        if (hit != null && hit.first.startsWith("coco-assets/pages/play/")) {
            return hit.first.substringAfterLast('/')
        }
        return DEFAULT_AVATAR
    }

    fun getAvatar(c: Context, raw: String?): Bitmap? =
        get(c, resolveAvatar(c, raw)) ?: get(c, DEFAULT_AVATAR)
}

/**
 * Aspect-ratio preserving ImageView tailored for ScrollView/LinearLayout containers
 * so screenshots and banners always measure cleanly to their exact natural proportion.
 */
internal class AspectImageView(
    c: Context,
    private val bmp: Bitmap?,
    private val maxHeightPx: Int = 0,
) : ImageView(c) {
    init {
        scaleType = ScaleType.FIT_CENTER
        adjustViewBounds = false
        setImageBitmap(bmp)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val b = bmp
        val widthMode = MeasureSpec.getMode(widthMeasureSpec)
        val availW = MeasureSpec.getSize(widthMeasureSpec)
        if (b != null && b.width > 0 && b.height > 0 && widthMode != MeasureSpec.UNSPECIFIED && availW > 0) {
            val contentW = (availW - paddingLeft - paddingRight).coerceAtLeast(1)
            var contentH = ((contentW.toLong() * b.height.toLong()) / b.width.toLong()).toInt().coerceAtLeast(1)
            if (maxHeightPx > 0 && contentH > maxHeightPx) contentH = maxHeightPx
            val totalH = contentH + paddingTop + paddingBottom
            setMeasuredDimension(availW, resolveSize(totalH, heightMeasureSpec))
        } else {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }
}

/**
 * Full-screen pinch-zoom (1x-5x), pan, and double-tap (1x <-> 2.5x) image viewer dialog.
 */
internal object ZoomImageDialog {
    fun show(activity: Activity, bitmap: Bitmap) {
        val density = activity.resources.displayMetrics.density
        val dialog = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(0xF5050810.toInt()))
            statusBarColor = Color.TRANSPARENT
            navigationBarColor = Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= 30) setDecorFitsSystemWindows(false)
        }

        val container = FrameLayout(activity)
        val zoomView = ZoomableBitmapView(activity, bitmap)
        container.addView(zoomView, FrameLayout.LayoutParams(F, F))

        val hint = TextView(activity).apply {
            text = "双指缩放  ·  双击放大  ·  轻点关闭按钮返回"
            textSize = 12f
            setTextColor(0xFFEAF2FF.toInt())
            background = GradientDrawable().apply {
                cornerRadius = 99f * density
                setColor(0xCC121A2A.toInt())
                setStroke((1f * density).toInt(), 0x33FFFFFF)
            }
            setPadding((16 * density).toInt(), (8 * density).toInt(), (16 * density).toInt(), (8 * density).toInt())
        }
        container.addView(
            hint,
            FrameLayout.LayoutParams(W, W, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                bottomMargin = (36 * density).toInt()
            },
        )

        val closeBtn = TextView(activity).apply {
            text = "×"
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xCC182235.toInt())
                setStroke((1f * density).toInt(), 0x44FFFFFF)
            }
            setOnClickListener { dialog.dismiss() }
        }
        container.addView(
            closeBtn,
            FrameLayout.LayoutParams((42 * density).toInt(), (42 * density).toInt(), Gravity.TOP or Gravity.END).apply {
                topMargin = (44 * density).toInt()
                rightMargin = (18 * density).toInt()
            },
        )

        dialog.setContentView(container)
        dialog.show()
    }

    private class ZoomableBitmapView(c: Context, private val bmp: Bitmap) : View(c) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val dstRect = RectF()
        private var scale = 1f
        private var panX = 0f
        private var panY = 0f
        private var lastX = 0f
        private var lastY = 0f
        private var animator: ValueAnimator? = null
        private val density = resources.displayMetrics.density

        private val scaleDetector = ScaleGestureDetector(
            c,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    val next = (scale * detector.scaleFactor).coerceIn(1f, 5f)
                    if (next != scale) {
                        val factor = next / scale
                        panX = (panX - (detector.focusX - width / 2f)) * factor + (detector.focusX - width / 2f)
                        panY = (panY - (detector.focusY - height / 2f)) * factor + (detector.focusY - height / 2f)
                        scale = next
                        clampPan()
                        invalidate()
                    }
                    return true
                }
            },
        )

        private val gestureDetector = GestureDetector(
            c,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDoubleTap(e: MotionEvent): Boolean {
                    val target = if (scale > 1.25f) 1f else 2.5f
                    animateTo(target, if (target == 1f) 0f else (width / 2f - e.x) * 1.1f, if (target == 1f) 0f else (height / 2f - e.y) * 1.1f)
                    return true
                }
            },
        )

        private fun animateTo(targetScale: Float, targetX: Float, targetY: Float) {
            animator?.cancel()
            val s0 = scale
            val x0 = panX
            val y0 = panY
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 240L
                interpolator = PathInterpolator(0.32f, 0.72f, 0f, 1f)
                addUpdateListener {
                    val t = it.animatedValue as Float
                    scale = s0 + (targetScale - s0) * t
                    panX = x0 + (targetX - x0) * t
                    panY = y0 + (targetY - y0) * t
                    clampPan()
                    invalidate()
                }
                start()
            }
        }

        private fun clampPan() {
            if (scale <= 1.01f) {
                panX = 0f
                panY = 0f
                return
            }
            val maxX = width * (scale - 1f) * 0.55f
            val maxY = height * (scale - 1f) * 0.55f
            panX = panX.coerceIn(-maxX, maxX)
            panY = panY.coerceIn(-maxY, maxY)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            scaleDetector.onTouchEvent(event)
            gestureDetector.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    animator?.cancel()
                    lastX = event.x
                    lastY = event.y
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!scaleDetector.isInProgress && scale > 1.01f) {
                        panX += event.x - lastX
                        panY += event.y - lastY
                        clampPan()
                        invalidate()
                    }
                    lastX = event.x
                    lastY = event.y
                }
            }
            return true
        }

        override fun onDraw(c: Canvas) {
            if (width <= 0 || height <= 0 || bmp.width <= 0 || bmp.height <= 0) return
            val pad = 16f * density
            val availW = (width - pad * 2).coerceAtLeast(1f)
            val availH = (height - pad * 6).coerceAtLeast(1f)
            val ratio = min(availW / bmp.width, availH / bmp.height)
            val drawW = bmp.width * ratio
            val drawH = bmp.height * ratio
            val left = (width - drawW) / 2f
            val top = (height - drawH) / 2f
            dstRect.set(left, top, left + drawW, top + drawH)

            c.save()
            c.translate(panX, panY)
            c.scale(scale, scale, width / 2f, height / 2f)
            val cardPad = 8f * density
            c.drawRoundRect(
                dstRect.left - cardPad,
                dstRect.top - cardPad,
                dstRect.right + cardPad,
                dstRect.bottom + cardPad,
                14f * density,
                14f * density,
                cardPaint,
            )
            c.drawBitmap(bmp, null, dstRect, paint)
            c.restore()
        }
    }
}

internal class Glyph(c: Context, val index: Int, color: Int) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 1.95f
        this.color = color
    }
    private val path = Path()

    fun setTint(color: Int) {
        if (p.color != color) {
            p.color = color
            invalidate()
        }
    }

    override fun onDraw(c: Canvas) {
        if (width <= 0 || height <= 0) return
        c.save()
        c.scale(width / 24f, height / 24f)
        fun line(vararg pts: Int) {
            path.reset()
            path.moveTo(pts[0].toFloat(), pts[1].toFloat())
            for (i in 2 until pts.size step 2) path.lineTo(pts[i].toFloat(), pts[i + 1].toFloat())
            c.drawPath(path, p)
        }
        when (index) {
            0 -> line(12, 6, 8, 4, 2, 4, 2, 18, 8, 18, 12, 20, 16, 18, 22, 18, 22, 4, 16, 4, 12, 6, 12, 20)
            1 -> {
                c.drawRoundRect(2f, 5f, 22f, 19f, 6f, 6f, p)
                line(6, 12, 10, 12)
                line(8, 10, 8, 14)
                line(15, 13, 15, 13)
                line(18, 10, 18, 10)
            }
            2 -> {
                line(6, 7, 1, 12, 6, 17)
                line(18, 7, 23, 12, 18, 17)
                line(14, 3, 10, 21)
            }
            3 -> {
                line(2, 8, 12, 3, 22, 8, 12, 13, 2, 8)
                line(2, 12, 12, 17, 22, 12)
                line(2, 16, 12, 21, 22, 16)
            }
            4 -> {
                c.drawCircle(12f, 7f, 4.5f, p)
                c.drawArc(4f, 14f, 20f, 29f, 180f, 180f, false, p)
            }
            5 -> {
                c.drawCircle(10f, 10f, 7f, p)
                line(15, 15, 21, 21)
            }
        }
        c.restore()
    }
}

internal class Board(c: Context, item: org.json.JSONObject, avatar: String) : View(c) {
    private val grid = item.getJSONArray("grid").strings()
    private val bmp = Art.getAvatar(c, avatar)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val box = RectF()
    private val dst = RectF()
    private var frames = listOf<org.json.JSONObject>()
    private var pos = 0

    private val advance = object : Runnable {
        override fun run() {
            if (pos < frames.lastIndex) {
                pos++
                invalidate()
                postDelayed(this, 260)
            }
        }
    }

    fun play(list: org.json.JSONArray, motion: Boolean) {
        removeCallbacks(advance)
        frames = list.objects()
        pos = if (motion) 0 else frames.lastIndex
        invalidate()
        if (motion) postDelayed(advance, 260)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(advance)
        super.onDetachedFromWindow()
    }

    override fun onDraw(c: Canvas) {
        if (width <= 0 || height <= 0 || grid.isEmpty()) return
        val cols = grid.maxOf { it.length }.coerceAtLeast(1)
        val rows = grid.size
        val cell = minOf(width.toFloat() / cols, height.toFloat() / rows)
        val state = frames.getOrNull(pos)
        val gems = state?.optJSONArray("gems")?.strings()
        val doors = state?.optJSONArray("doors")?.strings()

        c.save()
        c.translate((width - cell * cols) / 2f, (height - cell * rows) / 2f)

        grid.forEachIndexed { y, row ->
            row.forEachIndexed { x, ch ->
                val pad = (cell * 0.055f).coerceAtLeast(1.5f)
                box.set(x * cell + pad, y * cell + pad, (x + 1) * cell - pad, (y + 1) * cell - pad)
                val isWall = ch == '#'
                paint.color = if (isWall) 0xFF283E69.toInt() else if ((x + y) % 2 == 0) 0xFFD9ECFF.toInt() else 0xFFC7E1FF.toInt()
                c.drawRoundRect(box, cell * 0.16f, cell * 0.16f, paint)
                if (isWall) {
                    paint.color = 0x38FFFFFF
                    c.drawRoundRect(box.left, box.top, box.right, box.top + box.height() * 0.34f, cell * 0.16f, cell * 0.16f, paint)
                }

                val key = "$x,$y"
                val cx = box.centerX()
                val cy = box.centerY()
                val heroHere = if (state == null) ch == 'S' else x == state.optInt("x") && y == state.optInt("y")

                if (heroHere && bmp != null) {
                    // Subtle contact shadow
                    paint.color = 0x38132645
                    c.drawOval(cx - cell * 0.28f, box.bottom - cell * 0.20f, cx + cell * 0.28f, box.bottom - cell * 0.06f, paint)
                    // Aspect-preserving hero sprite
                    val maxW = box.width() * 0.88f
                    val maxH = box.height() * 0.90f
                    val ratio = minOf(maxW / bmp.width, maxH / bmp.height)
                    val dw = bmp.width * ratio
                    val dh = bmp.height * ratio
                    dst.set(cx - dw / 2f, box.bottom - cell * 0.10f - dh, cx + dw / 2f, box.bottom - cell * 0.10f)
                    c.drawBitmap(bmp, null, dst, bitmapPaint)
                } else {
                    when {
                        ch == 'G' -> drawGoalFlag(c, cx, cy, cell)
                        gems?.contains(key) ?: (ch == '*') -> drawGem(c, cx, cy, cell)
                        doors?.contains(key) ?: (ch == 'D') -> drawLockDoor(c, box, cell)
                        (state?.optJSONObject("hp")?.optInt(key) ?: if (ch == 'E') 1 else 0) > 0 -> drawGuard(c, cx, cy, cell)
                    }
                }
            }
        }
        c.restore()
    }

    private fun drawGem(c: Canvas, cx: Float, cy: Float, cell: Float) {
        val r = cell * 0.27f
        paint.color = 0x4400B4FF
        c.drawCircle(cx, cy, r * 1.45f, paint)
        path.reset()
        path.moveTo(cx, cy - r)
        path.lineTo(cx + r * 0.88f, cy)
        path.lineTo(cx, cy + r)
        path.lineTo(cx - r * 0.88f, cy)
        path.close()
        paint.color = 0xFF199FFF.toInt()
        c.drawPath(path, paint)
        strokePaint.color = 0xDDFFFFFF.toInt()
        strokePaint.strokeWidth = (cell * 0.045f).coerceAtLeast(1.2f)
        c.drawPath(path, strokePaint)
    }

    private fun drawGoalFlag(c: Canvas, cx: Float, cy: Float, cell: Float) {
        val r = cell * 0.30f
        paint.color = 0x33FF9F0A
        c.drawCircle(cx, cy, r * 1.2f, paint)
        strokePaint.color = 0xFF8C3B2B.toInt()
        strokePaint.strokeWidth = (cell * 0.06f).coerceAtLeast(2f)
        c.drawLine(cx - r * 0.45f, cy + r * 0.9f, cx - r * 0.45f, cy - r * 0.9f, strokePaint)
        path.reset()
        path.moveTo(cx - r * 0.42f, cy - r * 0.88f)
        path.lineTo(cx + r * 0.72f, cy - r * 0.45f)
        path.lineTo(cx - r * 0.42f, cy + r * 0.02f)
        path.close()
        paint.color = 0xFFFF5945.toInt()
        c.drawPath(path, paint)
    }

    private fun drawLockDoor(c: Canvas, b: RectF, cell: Float) {
        val inset = cell * 0.11f
        val dr = RectF(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset)
        paint.color = 0xFF7B4817.toInt()
        c.drawRoundRect(dr, cell * 0.14f, cell * 0.14f, paint)
        strokePaint.color = 0xFFFFB224.toInt()
        strokePaint.strokeWidth = (cell * 0.055f).coerceAtLeast(1.8f)
        c.drawRoundRect(dr, cell * 0.14f, cell * 0.14f, strokePaint)
        paint.color = 0xFFFFDC66.toInt()
        c.drawCircle(dr.centerX(), dr.centerY() - cell * 0.04f, cell * 0.09f, paint)
        c.drawRect(dr.centerX() - cell * 0.04f, dr.centerY(), dr.centerX() + cell * 0.04f, dr.centerY() + cell * 0.15f, paint)
    }

    private fun drawGuard(c: Canvas, cx: Float, cy: Float, cell: Float) {
        val r = cell * 0.28f
        paint.color = 0x38E53935
        c.drawCircle(cx, cy, r * 1.32f, paint)
        path.reset()
        path.moveTo(cx, cy - r * 0.95f)
        path.lineTo(cx + r * 0.85f, cy - r * 0.55f)
        path.lineTo(cx + r * 0.72f, cy + r * 0.25f)
        path.lineTo(cx, cy + r)
        path.lineTo(cx - r * 0.72f, cy + r * 0.25f)
        path.lineTo(cx - r * 0.85f, cy - r * 0.55f)
        path.close()
        paint.color = 0xFFE53935.toInt()
        c.drawPath(path, paint)
        strokePaint.color = 0xEEFFD54F.toInt()
        strokePaint.strokeWidth = (cell * 0.04f).coerceAtLeast(1.2f)
        c.drawPath(path, strokePaint)
    }
}
