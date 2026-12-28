package cn.javacombat.adventure

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.LruCache
import android.view.*
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.*
import kotlin.random.Random

/**
 * Selectable player hero metadata (excludes unified Boss `boss_dragon.png`).
 */
internal data class HeroProfile(
    val file: String,
    val name: String,
    val title: String,
    val accent: Int,
)

/**
 * Offline asset texture loader with path normalization, two-pass ARGB_8888 decoding,
 * DENSITY_NONE fix, pre-warm support, memory-trim hook, dynamic LRU cache,
 * and top-biased anime portrait crop helpers.
 */
internal object Art {
    const val DEFAULT_AVATAR = "char_whale.png"
    const val BOSS_AVATAR = "boss_dragon.png"
    const val BOSS_NAME = "白龙"
    const val ARENA_BANNER = "art/banners/arena_banner.png"

    val SELECTABLE_HEROES: List<HeroProfile> = listOf(
        HeroProfile("char_whale.png", "大肥鱼", "爱吃白饭", 0xFF0A84FF.toInt()),
        HeroProfile("char_daisy.png", "克劳德", "宗门圣女", 0xFFFF9F0A.toInt()),
        HeroProfile("char_starcat.png", "哈基米", "富家千金", 0xFFA855F7.toInt()),
        HeroProfile("char_zmaid.png", "GLM", "总是犯困", 0xFF3B82F6.toInt()),
        HeroProfile("char_fan.png", "千问", "大小姐", 0xFF2563EB.toInt()),
        HeroProfile("char_flute.png", "KIMI", "月之暗面", 0xFF64D2FF.toInt()),
    )

    private val SELECTABLE_SET = SELECTABLE_HEROES.map { it.file }.toSet()

    private val UNIT_HERO_MAP = mapOf(
        1 to "char_whale.png",
        2 to "char_daisy.png",
        3 to "char_starcat.png",
        4 to "char_zmaid.png",
        5 to "char_fan.png",
        6 to "char_flute.png",
        8 to "char_whale.png",
        11 to "char_daisy.png",
        12 to "char_flute.png",
        101 to "char_starcat.png",
        102 to "char_fan.png",
        103 to "char_zmaid.png",
    )

    private val ENEMY_MAP = mapOf(
        "slime" to "art/enemies/enemy_slime.png",
        "golem" to "art/enemies/enemy_golem.png",
        "knight" to "art/enemies/enemy_knight.png",
        "boss" to "art/characters/$BOSS_AVATAR",
    )

    private val PREWARM_FILES = SELECTABLE_HEROES.map { "art/characters/${it.file}" } +
        listOf(
            "art/characters/$BOSS_AVATAR",
            "art/enemies/enemy_slime.png",
            "art/enemies/enemy_golem.png",
            "art/enemies/enemy_knight.png",
            ARENA_BANNER,
        )

    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 7L).toInt().coerceIn(20 * 1024 * 1024, 48 * 1024 * 1024),
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    fun prewarmAvatars(context: Context) {
        val app = context.applicationContext
        PREWARM_FILES.forEach { get(app, it) }
    }

    fun trimMemory(level: Int) {
        synchronized(cache) {
            if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL || level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
                cache.evictAll()
            } else if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW || level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE) {
                cache.trimToSize(cache.maxSize() / 2)
            }
        }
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
        out.add("art/characters/$base")
        out.add("art/enemies/$base")
        out.add("art/banners/$base")
        out.add("media/$base")
        if (!hasExt) {
            out.add("art/characters/$base.png")
            out.add("art/enemies/$base.png")
            out.add("art/banners/$base.png")
            out.add("media/$base.png")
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
                synchronized(cache) { cache.put(cand, bmp) }
                return cand to bmp
            }
        }
        return null
    }

    fun get(c: Context, path: String?): Bitmap? = findLoaded(c, path)?.second

    fun resolveAvatar(c: Context, raw: String?): String {
        val base = raw?.let { normalizePath(it).substringAfterLast('/') }.orEmpty()
        if (base in SELECTABLE_SET) return base
        // Legacy duck_*.png or boss_dragon.png cleanly migrate to default selectable hero
        return DEFAULT_AVATAR
    }

    fun heroProfile(file: String): HeroProfile =
        SELECTABLE_HEROES.firstOrNull { it.file == file } ?: SELECTABLE_HEROES.first()

    fun getAvatar(c: Context, raw: String?): Bitmap? =
        get(c, "art/characters/${resolveAvatar(c, raw)}") ?: get(c, "art/characters/$DEFAULT_AVATAR")

    fun getBoss(c: Context): Bitmap? = get(c, "art/characters/$BOSS_AVATAR")

    fun getEnemy(c: Context, kind: String): Bitmap? =
        get(c, ENEMY_MAP[kind.lowercase()] ?: "art/enemies/enemy_slime.png")

    fun getUnitArt(c: Context, unitId: Int): Bitmap? {
        val file = UNIT_HERO_MAP[unitId] ?: DEFAULT_AVATAR
        return get(c, "art/characters/$file")
    }

    /**
     * Draws a top-biased CENTER_CROP portrait clipped to a circle so anime faces stay sharp & framed.
     */
    fun drawCircularPortrait(
        canvas: Canvas,
        bmp: Bitmap,
        cx: Float,
        cy: Float,
        radius: Float,
        bmpPaint: Paint,
        clipPath: Path,
        dstRect: RectF,
        biasY: Float = 0.08f,
    ) {
        if (radius <= 0.5f || bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return
        val diam = radius * 2f
        val sc = maxOf(diam / bmp.width.toFloat(), diam / bmp.height.toFloat())
        val dw = bmp.width * sc
        val dh = bmp.height * sc
        val left = cx - dw / 2f
        val top = (cy - radius) - (dh - diam) * biasY
        dstRect.set(left, top, left + dw, top + dh)

        clipPath.reset()
        clipPath.addCircle(cx, cy, radius, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawBitmap(bmp, null, dstRect, bmpPaint)
        canvas.restore()
    }

    /**
     * Draws a top-biased CENTER_CROP portrait clipped to a rounded rectangle.
     */
    fun drawRoundedPortrait(
        canvas: Canvas,
        bmp: Bitmap,
        bounds: RectF,
        cornerR: Float,
        bmpPaint: Paint,
        clipPath: Path,
        dstRect: RectF,
        biasY: Float = 0.08f,
    ) {
        val bw = bounds.width()
        val bh = bounds.height()
        val sc = maxOf(bw / bmp.width.toFloat(), bh / bmp.height.toFloat())
        val dw = bmp.width * sc
        val dh = bmp.height * sc
        val left = bounds.centerX() - dw / 2f
        val top = bounds.top - (dh - bh) * biasY
        dstRect.set(left, top, left + dw, top + dh)

        clipPath.reset()
        clipPath.addRoundRect(bounds, cornerR, cornerR, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawBitmap(bmp, null, dstRect, bmpPaint)
        canvas.restore()
    }
}

/**
 * Crisp circular or rounded-square anime portrait badge with top-biased face crop and optional glow ring.
 */
internal class AvatarBadgeView(
    context: Context,
    private val bmp: Bitmap?,
    private val bgColor: Int,
    private val ringColor: Int = 0,
    private val ringWidthDp: Float = 1.5f,
    private val cornerRadiusDp: Float = -1f, // < 0 means full circle
    private val biasY: Float = 0.08f,
) : View(context) {
    private val density = resources.displayMetrics.density
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ringColor
    }
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val clipPath = Path()
    private val bounds = RectF()
    private val dst = RectF()

    override fun onDraw(c: Canvas) {
        if (width <= 0 || height <= 0) return
        val sw = if (ringColor != 0) ringWidthDp * density else 0f
        val inset = sw / 2f
        val w = width.toFloat()
        val h = height.toFloat()
        bounds.set(inset, inset, w - inset, h - inset)
        val r = if (cornerRadiusDp < 0f) min(bounds.width(), bounds.height()) / 2f else cornerRadiusDp * density
        if (cornerRadiusDp < 0f) {
            c.drawCircle(w / 2f, h / 2f, r, fillPaint)
            bmp?.let { Art.drawCircularPortrait(c, it, w / 2f, h / 2f, r, bmpPaint, clipPath, dst, biasY) }
            if (ringColor != 0) {
                ringPaint.strokeWidth = sw
                c.drawCircle(w / 2f, h / 2f, r, ringPaint)
            }
        } else {
            c.drawRoundRect(bounds, r, r, fillPaint)
            bmp?.let { Art.drawRoundedPortrait(c, it, bounds, r, bmpPaint, clipPath, dst, biasY) }
            if (ringColor != 0) {
                ringPaint.strokeWidth = sw
                c.drawRoundRect(bounds, r, r, ringPaint)
            }
        }
    }
}

/**
 * Aspect-ratio preserving ImageView tailored for ScrollView/LinearLayout containers.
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
 * Full-screen pinch-zoom (1x-5x), pan, double-tap (1x <-> 2.5x), and swipe-down-to-close viewer
 * with smooth bidirectional open/close animations.
 */
internal object ZoomImageDialog {
    fun show(activity: Activity, bitmap: Bitmap, motion: Boolean = true, sourceView: View? = null) {
        val density = activity.resources.displayMetrics.density
        var closing = false

        val srcRectWindow = if (sourceView != null && motion && sourceView.isAttachedToWindow && sourceView.width > 8 && sourceView.height > 8) {
            val loc = IntArray(2)
            sourceView.getLocationInWindow(loc)
            RectF(loc[0].toFloat(), loc[1].toFloat(), (loc[0] + sourceView.width).toFloat(), (loc[1] + sourceView.height).toFloat())
        } else null

        val dialog = object : Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar) {
            override fun onBackPressed() {
                dismissSmooth()
            }
            private var closeFn: (() -> Unit)? = null
            fun attachClose(fn: () -> Unit) { closeFn = fn }
            fun dismissSmooth() { closeFn?.invoke() ?: super.dismiss() }
            fun superDismiss() { runCatching { super.dismiss() } }
        }
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            statusBarColor = Color.TRANSPARENT
            navigationBarColor = Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= 30) setDecorFitsSystemWindows(false)
        }

        val container = FrameLayout(activity)
        val scrim = View(activity).apply { setBackgroundColor(0xEE050810.toInt()) }
        container.addView(scrim, FrameLayout.LayoutParams(-1, -1))

        lateinit var closeAction: (Float) -> Unit
        val zoomView = ZoomableBitmapView(activity, bitmap, srcRectWindow) { dismissDragY ->
            closeAction(dismissDragY)
        }
        container.addView(zoomView, FrameLayout.LayoutParams(-1, -1))

        val hint = TextView(activity).apply {
            text = "双指缩放  ·  双击放大  ·  下滑或点 × 关闭"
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
            FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                bottomMargin = (38 * density).toInt()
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
            attachPressSpring { motion }
            setOnClickListener { closeAction(0f) }
        }
        container.addView(
            closeBtn,
            FrameLayout.LayoutParams((42 * density).toInt(), (42 * density).toInt(), Gravity.TOP or Gravity.END).apply {
                topMargin = (44 * density).toInt()
                rightMargin = (18 * density).toInt()
            },
        )

        var openAnim: ValueAnimator? = null
        closeAction = { dragY ->
            if (!closing) {
                closing = true
                openAnim?.cancel()
                SoundFx.play(Sfx.MODAL_CLOSE)
                if (!motion) {
                    dialog.superDismiss()
                } else {
                    hint.animate().alpha(0f).setDuration(140L).start()
                    closeBtn.animate().alpha(0f).setDuration(140L).start()
                    if (srcRectWindow != null) {
                        val cLoc = IntArray(2)
                        container.getLocationInWindow(cLoc)
                        val localSrc = RectF(
                            srcRectWindow.left - cLoc[0],
                            srcRectWindow.top - cLoc[1],
                            srcRectWindow.right - cLoc[0],
                            srcRectWindow.bottom - cLoc[1],
                        )
                        val startRect = zoomView.captureCurrentDisplayRect(dragY)
                        zoomView.resetForCollapseMorph()
                        scrim.animate().alpha(0f).setDuration(290L).setInterpolator(cn.hie.engine.HieCurves.EASE_IOS).start()
                        ValueAnimator.ofFloat(0f, 1f).apply {
                            duration = 300L
                            interpolator = cn.hie.engine.HieCurves.EASE_SOFT_GLASS
                            addUpdateListener { anim ->
                                val t = anim.animatedValue as Float
                                zoomView.setExternalMorph(startRect, localSrc, t)
                            }
                            addListener(object : android.animation.AnimatorListenerAdapter() {
                                override fun onAnimationEnd(animation: android.animation.Animator) {
                                    dialog.superDismiss()
                                }
                            })
                            start()
                        }
                    } else {
                        scrim.animate().alpha(0f).setDuration(190L).setInterpolator(MotionCurves.EASE_EXIT).start()
                        zoomView.animate()
                            .alpha(0f)
                            .scaleX(0.86f)
                            .scaleY(0.86f)
                            .translationY(if (dragY > 0f) dragY + 140f * density else 0f)
                            .setDuration(195L)
                            .setInterpolator(MotionCurves.EASE_EXIT)
                            .withEndAction { dialog.superDismiss() }
                            .start()
                    }
                }
            }
        }
        dialog.attachClose { closeAction(0f) }
        dialog.setContentView(container)
        dialog.show()
        SoundFx.play(Sfx.MODAL_OPEN)
        if (motion) {
            if (srcRectWindow != null) {
                scrim.alpha = 0f
                hint.alpha = 0f
                closeBtn.alpha = 0f
                zoomView.alpha = 1f
                zoomView.post {
                    val cLoc = IntArray(2)
                    container.getLocationInWindow(cLoc)
                    val localSrc = RectF(
                        srcRectWindow.left - cLoc[0],
                        srcRectWindow.top - cLoc[1],
                        srcRectWindow.right - cLoc[0],
                        srcRectWindow.bottom - cLoc[1],
                    )
                    val fitted = zoomView.computeFittedRect()
                    zoomView.setExternalMorph(localSrc, fitted, 0f)
                    scrim.animate().alpha(1f).setDuration(300L).setInterpolator(cn.hie.engine.HieCurves.EASE_IOS).start()
                    hint.animate().alpha(1f).setStartDelay(100L).setDuration(220L).start()
                    closeBtn.animate().alpha(1f).setStartDelay(80L).setDuration(220L).start()
                    openAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                        duration = 360L
                        interpolator = cn.hie.engine.HieCurves.EASE_SOFT_GLASS
                        addUpdateListener { anim ->
                            val t = anim.animatedValue as Float
                            if (t >= 1f) zoomView.clearExternalMorph()
                            else zoomView.setExternalMorph(localSrc, fitted, t)
                        }
                        start()
                    }
                }
            } else {
                scrim.alpha = 0f
                scrim.animate().alpha(1f).setDuration(220L).setInterpolator(MotionCurves.EASE_IOS).start()
                zoomView.alpha = 0f
                zoomView.scaleX = 0.88f
                zoomView.scaleY = 0.88f
                zoomView.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(240L).setInterpolator(MotionCurves.EASE_IOS).start()
            }
        }
    }

    private class ZoomableBitmapView(
        c: Context,
        private val bmp: Bitmap,
        private val sourceRectWindow: RectF?,
        private val onSwipeDismiss: (Float) -> Unit,
    ) : View(c) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val clipPath = Path()
        private val dstRect = RectF()
        private var morphActive = false
        private val morphFrom = RectF()
        private val morphTo = RectF()
        private var morphT = 0f
        private var scale = 1f
        private var panX = 0f
        private var panY = 0f
        private var lastX = 0f
        private var lastY = 0f
        private var downY = 0f
        private var dragDismissY = 0f
        private var animator: ValueAnimator? = null
        private val density = resources.displayMetrics.density

        fun computeFittedRect(): RectF {
            val out = RectF()
            if (width <= 0 || height <= 0 || bmp.width <= 0 || bmp.height <= 0) return out
            val pad = 16f * density
            val availW = (width - pad * 2).coerceAtLeast(1f)
            val availH = (height - pad * 6).coerceAtLeast(1f)
            val ratio = min(availW / bmp.width, availH / bmp.height)
            val drawW = bmp.width * ratio
            val drawH = bmp.height * ratio
            val left = (width - drawW) / 2f
            val top = (height - drawH) / 2f
            out.set(left, top, left + drawW, top + drawH)
            return out
        }

        fun captureCurrentDisplayRect(extraDragY: Float): RectF {
            val base = computeFittedRect()
            val cx = width / 2f
            val cy = height / 2f
            return RectF(
                cx + (base.left - cx) * scale + panX,
                cy + (base.top - cy) * scale + panY + extraDragY,
                cx + (base.right - cx) * scale + panX,
                cy + (base.bottom - cy) * scale + panY + extraDragY,
            )
        }

        fun resetForCollapseMorph() {
            animator?.cancel()
            translationY = 0f
            alpha = 1f
            scale = 1f
            panX = 0f
            panY = 0f
            dragDismissY = 0f
        }

        fun setExternalMorph(from: RectF, to: RectF, t: Float) {
            morphActive = true
            morphFrom.set(from)
            morphTo.set(to)
            morphT = t.coerceIn(0f, 1f)
            invalidate()
        }

        fun clearExternalMorph() {
            morphActive = false
            invalidate()
        }

        private val scaleDetector = ScaleGestureDetector(
            c,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    if (morphActive) return false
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
                    if (morphActive) return false
                    val target = if (scale > 1.25f) 1f else 2.5f
                    animateTo(
                        target,
                        if (target == 1f) 0f else (width / 2f - e.x) * 1.1f,
                        if (target == 1f) 0f else (height / 2f - e.y) * 1.1f,
                    )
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
                interpolator = MotionCurves.EASE_IOS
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
            if (morphActive) return true
            scaleDetector.onTouchEvent(event)
            gestureDetector.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    animator?.cancel()
                    lastX = event.x
                    lastY = event.y
                    downY = event.rawY
                    dragDismissY = 0f
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!scaleDetector.isInProgress) {
                        if (scale > 1.02f) {
                            panX += event.x - lastX
                            panY += event.y - lastY
                            clampPan()
                            invalidate()
                        } else {
                            val dy = (event.rawY - downY).coerceAtLeast(0f)
                            dragDismissY = dy
                            translationY = dy
                            if (sourceRectWindow == null) {
                                alpha = (1f - dy / (480f * density)).coerceIn(0.35f, 1f)
                            } else {
                                val s = (1f - dy / (950f * density)).coerceIn(0.76f, 1f)
                                scaleX = s
                                scaleY = s
                            }
                        }
                    }
                    lastX = event.x
                    lastY = event.y
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (scale <= 1.02f && dragDismissY > 100f * density) {
                        scaleX = 1f
                        scaleY = 1f
                        onSwipeDismiss(dragDismissY)
                    } else if (dragDismissY > 0f) {
                        dragDismissY = 0f
                        animate().translationY(0f).scaleX(1f).scaleY(1f).alpha(1f)
                            .setDuration(240L).setInterpolator(MotionCurves.EASE_SPRING).start()
                    }
                }
            }
            return true
        }

        override fun onDraw(c: Canvas) {
            if (width <= 0 || height <= 0 || bmp.width <= 0 || bmp.height <= 0) return
            if (morphActive) {
                val l = morphFrom.left + (morphTo.left - morphFrom.left) * morphT
                val t = morphFrom.top + (morphTo.top - morphFrom.top) * morphT
                val r = morphFrom.right + (morphTo.right - morphFrom.right) * morphT
                val b = morphFrom.bottom + (morphTo.bottom - morphFrom.bottom) * morphT
                dstRect.set(l, t, r, b)
                val rad = 14f * density
                val cardPad = 6f * density
                c.drawRoundRect(
                    dstRect.left - cardPad,
                    dstRect.top - cardPad,
                    dstRect.right + cardPad,
                    dstRect.bottom + cardPad,
                    rad,
                    rad,
                    cardPaint,
                )
                clipPath.reset()
                clipPath.addRoundRect(dstRect, rad * 0.7f, rad * 0.7f, Path.Direction.CW)
                val sc = c.save()
                c.clipPath(clipPath)
                c.drawBitmap(bmp, null, dstRect, paint)
                c.restoreToCount(sc)
                return
            }

            dstRect.set(computeFittedRect())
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
        val cw = width - paddingLeft - paddingRight
        val ch = height - paddingTop - paddingBottom
        if (cw <= 0 || ch <= 0) return
        val size = minOf(cw, ch).toFloat()
        val dx = paddingLeft + (cw - size) / 2f
        val dy = paddingTop + (ch - size) / 2f
        c.save()
        c.translate(dx, dy)
        c.scale(size / 24f, size / 24f)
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

/**
 * 60fps Choreographer-driven 2D Arena Combat & VFX Engine:
 * - Parabolic hero hop, easeOutCubic move interpolation, landing squash/stretch, afterimages & ripple rings
 * - Rotating dual-ring magic portal, bobbing glowing gems with twinkle, password-labeled lock doors
 * - Breathing enemies with live HP bars (boss/golem/knight/guard)
 * - Double-layer glowing sword slashes, KO kill bursts, screen micro-shake, ice/fire summon circles,
 *   blocked wall bump sparks, elastic speech bubble, and 65-piece victory confetti
 * - Zero object allocation inside onDraw()
 */
internal class Board(
    c: Context,
    private val item: JSONObject,
    avatar: String,
    private val dark: Boolean = false,
) : View(c), Choreographer.FrameCallback {

    private class Particle {
        var active = false
        var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
        var life = 0f; var maxLife = 0.5f
        var size = 3f; var gravity = 0f
        var color = Color.WHITE; var shape = 0 // 0=circle, 1=rect, 2=diamond
        var rot = 0f; var vrot = 0f
    }

    private class Slash {
        var active = false
        var x = 0f; var y = 0f; var angle = 0f
        var life = 0f; var maxLife = 0.28f
        var radius = 20f; var color = 0xFF38BDF8.toInt()
    }

    private class Ring {
        var active = false
        var x = 0f; var y = 0f
        var life = 0f; var maxLife = 0.5f
        var maxR = 30f; var color = 0xFF38BDF8.toInt()
    }

    private class Popup {
        var active = false
        var x = 0f; var y = 0f
        var text = ""; var color = Color.WHITE
        var life = 0f; var maxLife = 0.9f
    }

    private class AfterImage {
        var x = 0f; var y = 0f; var alpha = 0f
    }

    private class Firefly {
        var x = 0f; var y = 0f; var r = 2f; var speed = 10f; var phase = 0f; var color = Color.WHITE
    }

    private val grid = item.getJSONArray("grid").strings()
    private val enemies = item.optJSONArray("enemies")?.objects().orEmpty()
    private val doorList = item.optJSONArray("doors")?.objects().orEmpty()
    private val bmp = Art.getAvatar(c, avatar)
    private val bossBmp = Art.getBoss(c)
    private val slimeBmp = Art.getEnemy(c, "slime")
    private val golemBmp = Art.getEnemy(c, "golem")
    private val knightBmp = Art.getEnemy(c, "knight")
    private val density = resources.displayMetrics.density

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val dashPortalOuter = DashPathEffect(floatArrayOf(10f, 7f), 0f)
    private val dashPortalInner = DashPathEffect(floatArrayOf(6f, 6f), 0f)
    private val path = Path()
    private val clipPath = Path()
    private val box = RectF()
    private val dst = RectF()

    // Cached initial grid coordinates
    private var startCellX = 0
    private var startCellY = 0
    private var gridCols = 1
    private var gridRows = 1
    private var cellSize = 48f
    private var offsetX = 0f
    private var offsetY = 0f

    // Playback state
    private var frames = listOf<JSONObject>()
    private var pos = -1
    private var playing = false
    private var passedOnFinish = false
    private var speedMult = 1f
    private var playbackAccum = 0f
    private var confettiFired = false
    var motionEnabled = true
    var soundEnabled = true
    var hapticEnabled = true
    var onFrameChanged: ((index: Int, total: Int, frame: JSONObject?) -> Unit)? = null

    // Animation state
    private var loopActive = false
    private var lastFrameNanos = 0L
    private var clock = 0f
    private var ambientAccum = 0f

    private var heroStartX = 0f; private var heroStartY = 0f
    private var heroRenderX = 0f; private var heroRenderY = 0f
    private var heroTargetX = 0f; private var heroTargetY = 0f
    private var moveT = 1f
    private var facingAngle = 0f
    private var lungeX = 0f; private var lungeY = 0f; private var lungeLife = 0f
    private var squashTimer = 0f
    private var shakeTime = 0f; private var shakeMag = 0f
    private var afterCooldown = 0f
    private var speechText = ""
    private var speechScale = 0f

    // Pre-allocated pools (zero GC in draw)
    private val particles = Array(110) { Particle() }
    private val slashes = Array(6) { Slash() }
    private val rings = Array(12) { Ring() }
    private val popups = Array(10) { Popup() }
    private val afterImages = ArrayList<AfterImage>(6)
    private val fireflies = Array(10) { Firefly() }

    private val confettiColors = intArrayOf(
        0xFFFBBF24.toInt(), 0xFF38BDF8.toInt(), 0xFF10B981.toInt(),
        0xFFF472B6.toInt(), 0xFFA78BFA.toInt(), 0xFFFB923C.toInt(), 0xFFFFFFFF.toInt(),
    )

    // Current frame parsed state (avoid per-frame JSON allocations)
    private val gemSet = HashSet<String>()
    private val doorSet = HashSet<String>()
    private val hpMap = HashMap<String, Int>()
    private val maxHpMap = HashMap<String, Int>()

    init {
        gridRows = grid.size.coerceAtLeast(1)
        gridCols = grid.maxOfOrNull { it.length }?.coerceAtLeast(1) ?: 1
        grid.forEachIndexed { y, row ->
            val sx = row.indexOf('S')
            if (sx >= 0) { startCellX = sx; startCellY = y }
        }
        enemies.forEach { e ->
            val k = "${e.optInt("x")},${e.optInt("y")}"
            maxHpMap[k] = e.optInt("hp", 1).coerceAtLeast(1)
        }
        resetStateFromGrid()
    }

    private fun resetStateFromGrid() {
        gemSet.clear()
        doorSet.clear()
        hpMap.clear()
        grid.forEachIndexed { y, row ->
            row.forEachIndexed { x, ch ->
                if (ch == '*') gemSet.add("$x,$y")
            }
        }
        doorList.forEach { d -> doorSet.add("${d.optInt("x")},${d.optInt("y")}") }
        enemies.forEach { e -> hpMap["${e.optInt("x")},${e.optInt("y")}"] = e.optInt("hp", 1) }
        snapHero(startCellX.toFloat(), startCellY.toFloat())
        speechText = ""
        speechScale = 0f
        confettiFired = false
        lungeLife = 0f
        squashTimer = 0f
        shakeTime = 0f
        particles.forEach { it.active = false }
        slashes.forEach { it.active = false }
        rings.forEach { it.active = false }
        popups.forEach { it.active = false }
        afterImages.clear()
    }

    private fun snapHero(x: Float, y: Float) {
        heroStartX = x; heroRenderX = x; heroTargetX = x
        heroStartY = y; heroRenderY = y; heroTargetY = y
        moveT = 1f
    }

    private fun cellCenterX(gx: Float) = gx * cellSize + cellSize / 2f
    private fun cellCenterY(gy: Float) = gy * cellSize + cellSize / 2f

    private fun initFireflies(w: Int, h: Int) {
        for (i in fireflies.indices) {
            val f = fireflies[i]
            f.x = Random.nextFloat() * w
            f.y = Random.nextFloat() * h
            f.r = (1.2f + Random.nextFloat() * 1.9f) * density
            f.speed = (7f + Random.nextFloat() * 12f) * density
            f.phase = Random.nextFloat() * 6.28f
            f.color = when (i % 3) {
                0 -> 0xFFFDE047.toInt()
                1 -> 0xFF7DD3FC.toInt()
                else -> 0xFF6EE7B7.toInt()
            }
        }
    }

    private fun spawnBurst(cx: Float, cy: Float, count: Int, colors: IntArray, speed: Float, gravity: Float, shape: Int) {
        var spawned = 0
        for (p in particles) {
            if (spawned >= count) break
            if (p.active) continue
            val a = (2.0 * PI * spawned / count.coerceAtLeast(1)).toFloat() + (Random.nextFloat() - 0.5f) * 0.55f
            val s = speed * (0.45f + Random.nextFloat() * 0.85f) * density
            p.active = true
            p.x = cx; p.y = cy
            p.vx = cos(a) * s
            p.vy = sin(a) * s - if (gravity > 0f) 32f * density else 0f
            p.life = 0f
            p.maxLife = 0.42f + Random.nextFloat() * 0.36f
            p.size = (2.4f + Random.nextFloat() * 3.0f) * density
            p.gravity = gravity * density
            p.color = colors[spawned % colors.size]
            p.shape = shape
            p.rot = Random.nextFloat() * 360f
            p.vrot = (Random.nextFloat() - 0.5f) * 420f
            spawned++
        }
    }

    private fun spawnSlash(x: Float, y: Float, angle: Float, color: Int) {
        val s = slashes.firstOrNull { !it.active } ?: slashes[0]
        s.active = true; s.x = x; s.y = y; s.angle = angle
        s.life = 0f; s.maxLife = 0.28f; s.radius = cellSize * 0.62f; s.color = color
    }

    private fun spawnRing(x: Float, y: Float, maxR: Float, color: Int, maxLife: Float = 0.5f) {
        val r = rings.firstOrNull { !it.active } ?: rings[0]
        r.active = true; r.x = x; r.y = y; r.life = 0f; r.maxLife = maxLife; r.maxR = maxR; r.color = color
    }

    private fun spawnPopup(x: Float, y: Float, text: String, color: Int, maxLife: Float = 0.9f) {
        val p = popups.firstOrNull { !it.active } ?: popups[0]
        p.active = true; p.x = x; p.y = y; p.text = text; p.color = color; p.life = 0f; p.maxLife = maxLife
    }

    private fun fireConfetti() {
        val w = width.toFloat().coerceAtLeast(100f)
        val h = height.toFloat().coerceAtLeast(100f)
        var n = 0
        for (p in particles) {
            if (n >= 65) break
            if (p.active) continue
            p.active = true
            p.x = w * (0.08f + Random.nextFloat() * 0.84f)
            p.y = h * (0.06f + Random.nextFloat() * 0.24f)
            p.vx = (Random.nextFloat() - 0.5f) * 200f * density
            p.vy = (-90f - Random.nextFloat() * 120f) * density
            p.life = 0f; p.maxLife = 1.0f + Random.nextFloat() * 0.8f
            p.size = (3.8f + Random.nextFloat() * 3.8f) * density
            p.gravity = 290f * density
            p.color = confettiColors[n % confettiColors.size]
            p.shape = 1
            p.rot = Random.nextFloat() * 360f
            p.vrot = (Random.nextFloat() - 0.5f) * 520f
            n++
        }
        spawnPopup(w / 2f, h * 0.42f, "🎉 通关!", 0xFFFDE047.toInt(), 1.45f)
        if (soundEnabled) SoundFx.play(Sfx.VICTORY)
    }

    fun play(list: JSONArray, passed: Boolean, motion: Boolean) {
        motionEnabled = motion
        val safeFrames = ArrayList<JSONObject>(list.length())
        for (i in 0 until list.length()) {
            list.optJSONObject(i)?.let { safeFrames.add(it) }
        }
        frames = safeFrames
        passedOnFinish = passed
        resetStateFromGrid()
        if (frames.isEmpty()) {
            pos = -1
            playing = false
            runCatching { onFrameChanged?.invoke(0, 0, null) }
            invalidate()
            return
        }
        if (motion) {
            pos = 0
            runCatching { applyFrame(frames[0], emitFx = true) }
            playing = frames.size > 1
            playbackAccum = 0f
            ensureLoop()
        } else {
            pos = frames.lastIndex
            runCatching { applyFrame(frames[pos], emitFx = false) }
            playing = false
            runCatching { onFrameChanged?.invoke(pos + 1, frames.size, frames[pos]) }
            invalidate()
        }
    }

    fun togglePlay(): Boolean {
        if (frames.isEmpty()) return false
        if (playing) {
            playing = false
        } else {
            if (pos >= frames.lastIndex) {
                resetStateFromGrid()
                pos = 0
                runCatching { applyFrame(frames[0], emitFx = true) }
            }
            playing = true
            playbackAccum = 0f
            ensureLoop()
        }
        return playing
    }

    fun stepForward() {
        if (frames.isEmpty()) return
        playing = false
        if (pos < frames.lastIndex) {
            pos++
            runCatching { applyFrame(frames[pos], emitFx = true) }
            ensureLoop()
        } else if (passedOnFinish && !confettiFired) {
            confettiFired = true
            fireConfetti()
            ensureLoop()
        }
    }

    fun setSpeed(mult: Float) {
        speedMult = mult.coerceIn(0.5f, 3f)
    }

    fun isPlaying(): Boolean = playing

    fun reset() {
        playing = false
        pos = -1
        resetStateFromGrid()
        runCatching { onFrameChanged?.invoke(0, frames.size, null) }
        invalidate()
    }

    fun setMotion(enabled: Boolean) {
        motionEnabled = enabled
        if (enabled && isAttachedToWindow) ensureLoop()
        else if (!enabled && !playing) stopLoop()
    }

    private fun applyFrame(f: JSONObject, emitFx: Boolean) {
        val nx = f.optInt("x", startCellX)
        val ny = f.optInt("y", startCellY)
        val event = f.optString("event")
        val text = f.optString("text")
        val tx = f.optInt("tx", nx)
        val ty = f.optInt("ty", ny)

        gemSet.clear()
        f.optJSONArray("gems")?.let { arr -> for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotEmpty() }?.let { gemSet.add(it) } }
        doorSet.clear()
        f.optJSONArray("doors")?.let { arr -> for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotEmpty() }?.let { doorSet.add(it) } }
        f.optJSONObject("hp")?.let { hpObj ->
            val keys = hpObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                hpMap[k] = hpObj.optInt(k, 0)
            }
        }
        val newSay = f.optString("say")
        if (newSay.isNotEmpty() && newSay != speechText) {
            speechText = newSay
            speechScale = 0.25f
        } else if (newSay.isEmpty()) {
            speechText = ""
        }

        if (nx.toFloat() != heroTargetX || ny.toFloat() != heroTargetY) {
            if (!emitFx || !motionEnabled || abs(nx - heroTargetX) > 2f || abs(ny - heroTargetY) > 2f) {
                snapHero(nx.toFloat(), ny.toFloat())
            } else {
                facingAngle = atan2(ny - heroTargetY, nx - heroTargetX)
                heroStartX = heroRenderX
                heroStartY = heroRenderY
                heroTargetX = nx.toFloat()
                heroTargetY = ny.toFloat()
                moveT = 0f
            }
        }

        if (emitFx) {
            val cx = offsetX + cellCenterX(tx.toFloat())
            val cy = offsetY + cellCenterY(ty.toFloat())
            val hx = offsetX + cellCenterX(heroRenderX)
            val hy = offsetY + cellCenterY(heroRenderY)
            when (event) {
                "start" -> {
                    spawnRing(hx, hy, cellSize * 0.85f, 0xFF38BDF8.toInt(), 0.52f)
                    spawnBurst(hx, hy, 12, intArrayOf(0xFF38BDF8.toInt(), 0xFFFBBF24.toInt(), 0xFFE0F2FE.toInt()), 70f, 0f, 2)
                }
                "move" -> if (soundEnabled) SoundFx.play(Sfx.STEP, 0.7f)
                "gem" -> {
                    spawnBurst(cx, cy, 18, intArrayOf(0xFF38BDF8.toInt(), 0xFF7DD3FC.toInt(), 0xFFFDE047.toInt(), 0xFFFFFFFF.toInt()), 110f, 60f, 2)
                    spawnRing(cx, cy, cellSize * 0.82f, 0xFF38BDF8.toInt(), 0.45f)
                    spawnPopup(cx, cy - cellSize * 0.28f, "+1 💎", 0xFF7DD3FC.toInt())
                    if (soundEnabled) SoundFx.play(Sfx.GEM)
                }
                "attack", "kill" -> {
                    val isKill = event == "kill"
                    val angle = atan2(ty - heroRenderY, tx - heroRenderX)
                    facingAngle = angle
                    lungeX = cos(angle) * cellSize * 0.34f
                    lungeY = sin(angle) * cellSize * 0.34f
                    lungeLife = 0.24f
                    spawnSlash(cx, cy, angle, if (isKill) 0xFFFDE047.toInt() else 0xFF38BDF8.toInt())
                    spawnBurst(
                        cx, cy,
                        if (isKill) 26 else 15,
                        if (isKill) intArrayOf(0xFFFBBF24.toInt(), 0xFFEF4444.toInt(), 0xFFFDE047.toInt(), 0xFFFB923C.toInt())
                        else intArrayOf(0xFFFBBF24.toInt(), 0xFFF8FAFC.toInt(), 0xFFFB923C.toInt()),
                        if (isKill) 165f else 115f,
                        180f,
                        0,
                    )
                    shakeTime = if (isKill) 0.28f else 0.16f
                    shakeMag = (if (isKill) 6.0f else 3.2f) * density
                    spawnPopup(cx, cy - cellSize * 0.34f, if (isKill) "💥 KO!" else "⚔️ -1", if (isKill) 0xFFFDE047.toInt() else 0xFFF87171.toInt())
                    if (isKill) {
                        spawnRing(cx, cy, cellSize * 1.05f, 0xFFFBBF24.toInt(), 0.56f)
                        if (hapticEnabled) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    } else if (hapticEnabled) {
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                    if (soundEnabled) SoundFx.play(if (isKill) Sfx.CRIT else Sfx.ATTACK)
                }
                "unlock" -> {
                    spawnBurst(cx, cy, 20, intArrayOf(0xFFFBBF24.toInt(), 0xFFF59E0B.toInt(), 0xFFFEF3C7.toInt(), 0xFFB45309.toInt()), 130f, 200f, 1)
                    spawnRing(cx, cy, cellSize * 0.92f, 0xFFF59E0B.toInt(), 0.55f)
                    shakeTime = 0.16f
                    shakeMag = 2.8f * density
                    spawnPopup(cx, cy - cellSize * 0.28f, "🔓 解锁!", 0xFFFDE047.toInt())
                    if (soundEnabled) SoundFx.play(Sfx.SHIELD_BREAK)
                }
                "summon" -> {
                    val isIce = text.contains("ice", true) || text.contains("冰")
                    val col = if (isIce) 0xFF38BDF8.toInt() else 0xFFF97316.toInt()
                    val cols = if (isIce) intArrayOf(0xFF38BDF8.toInt(), 0xFFE0F2FE.toInt(), 0xFF67E8F9.toInt())
                    else intArrayOf(0xFFF97316.toInt(), 0xFFFDE047.toInt(), 0xFFEF4444.toInt())
                    spawnRing(hx, hy, cellSize * 1.18f, col, 0.68f)
                    spawnBurst(hx, hy, 24, cols, 125f, -55f, 2)
                    spawnPopup(hx, hy - cellSize * 0.45f, if (isIce) "❄️ 冰霜法阵!" else "🔥 烈焰法阵!", col, 1.05f)
                    if (soundEnabled) SoundFx.play(Sfx.SPELL)
                }
                "blocked" -> {
                    val dx = (tx - heroRenderX).sign
                    val dy = (ty - heroRenderY).sign
                    lungeX = (if (dx == 0f && dy == 0f) 1f else dx) * cellSize * 0.16f
                    lungeY = dy * cellSize * 0.16f
                    lungeLife = 0.18f
                    spawnBurst(cx, cy, 12, intArrayOf(0xFFEF4444.toInt(), 0xFFFCA5A5.toInt(), 0xFFF59E0B.toInt()), 95f, 110f, 0)
                    shakeTime = 0.24f
                    shakeMag = 4.2f * density
                    spawnPopup(cx, cy - cellSize * 0.30f, "⚠️ 受阻!", 0xFFFCA5A5.toInt(), 0.8f)
                    if (soundEnabled) SoundFx.play(Sfx.ERROR)
                    if (hapticEnabled) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                }
            }
        }
        onFrameChanged?.invoke(pos + 1, frames.size, f)
    }

    private fun hasActiveFx(): Boolean {
        if (moveT < 1f || lungeLife > 0f || squashTimer > 0f || shakeTime > 0f || afterImages.isNotEmpty()) return true
        for (p in particles) if (p.active) return true
        for (s in slashes) if (s.active) return true
        for (r in rings) if (r.active) return true
        for (p in popups) if (p.active) return true
        return false
    }

    private fun ensureLoop() {
        if (!loopActive && (motionEnabled || playing) && isAttachedToWindow) {
            loopActive = true
            lastFrameNanos = 0L
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun stopLoop() {
        if (loopActive) {
            loopActive = false
            Choreographer.getInstance().removeFrameCallback(this)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (motionEnabled || playing) ensureLoop()
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        cellSize = minOf(w.toFloat() / gridCols, h.toFloat() / gridRows)
        offsetX = (w - cellSize * gridCols) / 2f
        offsetY = (h - cellSize * gridRows) / 2f
        initFireflies(w, h)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!loopActive) return
        try {
        val dt = if (lastFrameNanos == 0L) 0.016f
        else ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
        lastFrameNanos = frameTimeNanos
        clock += dt

        if (playing) {
            playbackAccum += dt
            val interval = 0.38f / speedMult
            if (playbackAccum >= interval) {
                playbackAccum -= interval
                if (pos < frames.lastIndex) {
                    pos++
                    runCatching { applyFrame(frames[pos], emitFx = true) }
                } else {
                    playing = false
                    if (passedOnFinish && !confettiFired) {
                        confettiFired = true
                        fireConfetti()
                    }
                }
            }
        }

        if (moveT < 1f) {
            moveT = (moveT + dt / 0.23f).coerceAtMost(1f)
            val e = 1f - (1f - moveT).pow(3)
            heroRenderX = heroStartX + (heroTargetX - heroStartX) * e
            heroRenderY = heroStartY + (heroTargetY - heroStartY) * e
            afterCooldown -= dt
            if (afterCooldown <= 0f) {
                if (afterImages.size >= 4) afterImages.removeAt(0)
                afterImages.add(AfterImage().apply { x = heroRenderX; y = heroRenderY; alpha = 0.44f })
                afterCooldown = 0.045f
            }
            if (moveT >= 1f) {
                squashTimer = 0.17f
                spawnRing(offsetX + cellCenterX(heroRenderX), offsetY + cellCenterY(heroRenderY) + cellSize * 0.22f, cellSize * 0.44f, 0x99FBBF24.toInt(), 0.30f)
            }
        }
        var aiIdx = afterImages.lastIndex
        while (aiIdx >= 0) {
            afterImages[aiIdx].alpha -= dt * 2.1f
            if (afterImages[aiIdx].alpha <= 0.02f) afterImages.removeAt(aiIdx)
            aiIdx--
        }

        if (lungeLife > 0f) lungeLife = (lungeLife - dt).coerceAtLeast(0f)
        if (squashTimer > 0f) squashTimer = (squashTimer - dt).coerceAtLeast(0f)
        if (shakeTime > 0f) shakeTime = (shakeTime - dt).coerceAtLeast(0f)
        if (speechText.isNotEmpty() && speechScale < 1f) speechScale = (speechScale + dt * 5.2f).coerceAtMost(1f)

        for (p in particles) {
            if (!p.active) continue
            p.life += dt
            if (p.life >= p.maxLife) { p.active = false; continue }
            p.x += p.vx * dt; p.y += p.vy * dt
            if (p.gravity != 0f) p.vy += p.gravity * dt
            p.rot += p.vrot * dt
        }
        for (s in slashes) if (s.active) { s.life += dt; if (s.life >= s.maxLife) s.active = false }
        for (r in rings) if (r.active) { r.life += dt; if (r.life >= r.maxLife) r.active = false }
        for (p in popups) if (p.active) { p.life += dt; p.y -= 34f * density * dt; if (p.life >= p.maxLife) p.active = false }

        // Fireflies drift gently
        val wF = width.toFloat().coerceAtLeast(1f)
        val hF = height.toFloat().coerceAtLeast(1f)
        for (f in fireflies) {
            f.y -= f.speed * dt
            f.x += sin(clock * 1.4f + f.phase) * 7f * density * dt
            if (f.y < -6f) { f.y = hF + 6f; f.x = Random.nextFloat() * wF }
        }

        val busy = playing || hasActiveFx()
        if (busy) {
            invalidate()
            Choreographer.getInstance().postFrameCallback(this)
        } else if (motionEnabled && isShown && windowVisibility == VISIBLE) {
            ambientAccum += dt
            if (ambientAccum >= 0.032f) {
                ambientAccum = 0f
                invalidate()
            }
            Choreographer.getInstance().postFrameCallback(this)
        } else {
            invalidate()
            stopLoop()
        }
        } catch (t: Throwable) {
            playing = false
            stopLoop()
            CrashLog.record(context, "Board.doFrame", t)
        }
    }

    override fun onDraw(c: Canvas) {
        if (width <= 0 || height <= 0 || grid.isEmpty()) return
        val saveCount = c.save()
        try {
        if (shakeTime > 0f) {
            val k = shakeTime * 4f
            c.translate((Random.nextFloat() - 0.5f) * shakeMag * k, (Random.nextFloat() - 0.5f) * shakeMag * k)
        }

        // Board backdrop card
        paint.color = if (dark) 0xFF0B1426.toInt() else 0xFFEAF3FF.toInt()
        c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), 16f * density, 16f * density, paint)

        c.save()
        c.translate(offsetX, offsetY)

        // 1. Tiles, portal, gems & doors
        for (y in grid.indices) {
            val row = grid[y]
            for (x in row.indices) {
                val ch = row[x]
                val pad = (cellSize * 0.05f).coerceAtLeast(1.5f)
                box.set(x * cellSize + pad, y * cellSize + pad, (x + 1) * cellSize - pad, (y + 1) * cellSize - pad)
                val isWall = ch == '#'
                paint.color = when {
                    isWall && dark -> 0xFF283C5E.toInt()
                    isWall -> 0xFF2E4975.toInt()
                    dark && (x + y) % 2 == 0 -> 0xFF101C32.toInt()
                    dark -> 0xFF15243D.toInt()
                    (x + y) % 2 == 0 -> 0xFFD9ECFF.toInt()
                    else -> 0xFFC8E2FF.toInt()
                }
                c.drawRoundRect(box, cellSize * 0.16f, cellSize * 0.16f, paint)
                if (isWall) {
                    paint.color = 0x33FFFFFF
                    c.drawRoundRect(box.left, box.top, box.right, box.top + box.height() * 0.30f, cellSize * 0.16f, cellSize * 0.16f, paint)
                }

                val key = "$x,$y"
                val cx = box.centerX()
                val cy = box.centerY()

                if (ch == 'G') drawPortal(c, cx, cy)
                if (ch == '*' && gemSet.contains(key)) drawGem(c, cx, cy, x)
                if (doorSet.contains(key)) {
                    val code = doorList.firstOrNull { it.optInt("x") == x && it.optInt("y") == y }?.optInt("code", 0) ?: 0
                    drawLockDoor(c, box, code)
                }
            }
        }

        // 2. Enemies with breathing + HP bar
        for (e in enemies) {
            val ex = e.optInt("x")
            val ey = e.optInt("y")
            val key = "$ex,$ey"
            val curHp = hpMap[key] ?: 0
            if (curHp <= 0) continue
            val maxHp = maxHpMap[key] ?: 1
            val cx = cellCenterX(ex.toFloat())
            val cy = cellCenterY(ey.toFloat())
            val kind = e.optString("kind", "guard")
            drawGuard(c, cx, cy, kind, curHp, maxHp, ex)
        }

        // 3. Hero motion afterimages
        for (ai in afterImages) {
            paint.color = (((ai.alpha * 0.55f) * 255f).toInt().coerceIn(0, 255) shl 24) or 0xFBBF24
            c.drawCircle(cellCenterX(ai.x), cellCenterY(ai.y), cellSize * 0.27f, paint)
        }

        // 4. Hero sprite with parabolic hop + squash/stretch + ground shadow + direction arrow
        val hop = if (moveT < 1f) sin(moveT * PI).toFloat() * cellSize * 0.28f else 0f
        val idleBob = if (moveT >= 1f && motionEnabled) sin(clock * 3.2f) * cellSize * 0.045f else 0f
        val lungeFrac = if (lungeLife > 0f) sin((lungeLife / 0.24f) * PI).toFloat() else 0f
        val baseX = cellCenterX(heroRenderX)
        val baseY = cellCenterY(heroRenderY)
        val hx = baseX + lungeX * lungeFrac
        val hy = baseY + lungeY * lungeFrac - hop + idleBob

        var sx = 1f; var sy = 1f
        if (squashTimer > 0f) {
            val sf = sin((squashTimer / 0.17f) * PI).toFloat() * 0.16f
            sx = 1f + sf; sy = 1f - sf
        } else if (moveT < 1f) {
            val st = sin(moveT * PI).toFloat() * 0.11f
            sx = 1f - st * 0.55f; sy = 1f + st
        }
        val shScale = (1f - hop / (cellSize * 0.65f)).coerceAtLeast(0.45f)
        paint.color = 0x42000000
        c.drawOval(
            baseX - cellSize * 0.28f * shScale,
            baseY + cellSize * 0.28f - cellSize * 0.08f * shScale,
            baseX + cellSize * 0.28f * shScale,
            baseY + cellSize * 0.28f + cellSize * 0.08f * shScale,
            paint,
        )
        val ringAlpha = ((0.38f + sin(clock * 3.8f) * 0.22f) * 255f).toInt().coerceIn(40, 200)
        strokePaint.color = (ringAlpha shl 24) or 0xFBBF24
        strokePaint.strokeWidth = (1.6f * density).coerceAtLeast(1.5f)
        strokePaint.pathEffect = null
        c.drawOval(baseX - cellSize * 0.34f, baseY + cellSize * 0.18f, baseX + cellSize * 0.34f, baseY + cellSize * 0.38f, strokePaint)

        // Direction indicator triangle
        c.save()
        c.translate(hx, hy)
        c.rotate(Math.toDegrees(facingAngle.toDouble()).toFloat())
        paint.color = 0xEEFBBF24.toInt()
        path.reset()
        path.moveTo(cellSize * 0.49f, 0f)
        path.lineTo(cellSize * 0.37f, -cellSize * 0.09f)
        path.lineTo(cellSize * 0.37f, cellSize * 0.09f)
        path.close()
        c.drawPath(path, paint)
        c.restore()

        c.save()
        c.translate(hx, hy)
        c.scale(sx, sy)
        val tokenR = cellSize * 0.36f
        paint.color = 0xFF0E182B.toInt()
        c.drawCircle(0f, 0f, tokenR, paint)
        bmp?.let {
            Art.drawCircularPortrait(c, it, 0f, 0f, tokenR - (1.8f * density).coerceAtLeast(1.5f), bitmapPaint, clipPath, dst, biasY = 0.08f)
        }
        strokePaint.pathEffect = null
        strokePaint.color = 0xFFFBBF24.toInt()
        strokePaint.strokeWidth = (2.1f * density).coerceAtLeast(1.8f)
        c.drawCircle(0f, 0f, tokenR, strokePaint)
        c.restore()

        // Elastic speech bubble
        if (speechText.isNotEmpty()) {
            val bx = hx.coerceIn(58f * density, (cellSize * gridCols - 58f * density).coerceAtLeast(58f * density))
            val by = (hy - cellSize * 0.62f).coerceAtLeast(16f * density)
            textPaint.textSize = 11f * density
            val tw = textPaint.measureText(speechText) + 18f * density
            c.save()
            c.translate(bx, by)
            c.scale(speechScale, speechScale)
            paint.color = 0xF7FFFFFF.toInt()
            c.drawRoundRect(-tw / 2f, -12f * density, tw / 2f, 11f * density, 9f * density, 9f * density, paint)
            path.reset()
            path.moveTo(-4f * density, 11f * density)
            path.lineTo(0f, 16f * density)
            path.lineTo(4f * density, 11f * density)
            path.close()
            c.drawPath(path, paint)
            textPaint.color = 0xFF0F172A.toInt()
            c.drawText(speechText, 0f, 3.5f * density, textPaint)
            c.restore()
        }

        c.restore() // end board translation

        // 5. Ambient floating fireflies
        for (f in fireflies) {
            val alpha = ((0.16f + 0.34f * abs(sin(clock * 2.1f + f.phase))) * 255f).toInt().coerceIn(0, 255)
            paint.color = (alpha shl 24) or (f.color and 0x00FFFFFF)
            c.drawCircle(f.x, f.y, f.r, paint)
        }

        // 6. Shockwave rings
        strokePaint.pathEffect = null
        for (r in rings) {
            if (!r.active) continue
            val t = (r.life / r.maxLife).coerceIn(0f, 1f)
            val ease = 1f - (1f - t).pow(3)
            val a = ((1f - t) * 255f).toInt().coerceIn(0, 255)
            strokePaint.color = (a shl 24) or (r.color and 0x00FFFFFF)
            strokePaint.strokeWidth = 3.2f * density * (1f - t * 0.65f)
            c.drawCircle(r.x, r.y, r.maxR * ease, strokePaint)
        }

        // 7. Double-layer glowing sword slashes
        for (s in slashes) {
            if (!s.active) continue
            val t = (s.life / s.maxLife).coerceIn(0f, 1f)
            val a = ((1f - t) * 255f).toInt().coerceIn(0, 255)
            c.save()
            c.translate(s.x, s.y)
            c.rotate(Math.toDegrees(s.angle.toDouble()).toFloat())
            val rad = s.radius
            box.set(-rad * 1.2f, -rad, rad * 0.8f, rad)
            strokePaint.color = (a shl 24) or (s.color and 0x00FFFFFF)
            strokePaint.strokeWidth = 10f * density * (1f - t * 0.6f)
            c.drawArc(box, -66f + t * 28f, 120f - t * 40f, false, strokePaint)
            strokePaint.color = (a shl 24) or 0xFFFFFF
            strokePaint.strokeWidth = 3.8f * density * (1f - t * 0.65f)
            c.drawArc(box, -56f + t * 28f, 102f - t * 40f, false, strokePaint)
            c.restore()
        }

        // 8. Sparks & Confetti particles
        for (p in particles) {
            if (!p.active) continue
            val a = ((1f - p.life / p.maxLife) * 255f).toInt().coerceIn(0, 255)
            paint.color = (a shl 24) or (p.color and 0x00FFFFFF)
            c.save()
            c.translate(p.x, p.y)
            c.rotate(p.rot)
            when (p.shape) {
                1 -> c.drawRect(-p.size / 2f, -p.size * 0.35f, p.size / 2f, p.size * 0.35f, paint)
                2 -> {
                    path.reset()
                    path.moveTo(0f, -p.size)
                    path.lineTo(p.size * 0.72f, 0f)
                    path.lineTo(0f, p.size)
                    path.lineTo(-p.size * 0.72f, 0f)
                    path.close()
                    c.drawPath(path, paint)
                }
                else -> c.drawCircle(0f, 0f, p.size * 0.8f, paint)
            }
            c.restore()
        }

        // 9. Floating popups
        textPaint.textSize = 14f * density
        for (p in popups) {
            if (!p.active) continue
            val a = ((1f - p.life / p.maxLife) * 255f).toInt().coerceIn(0, 255)
            strokePaint.color = (a shl 24) or 0x0F172A
            strokePaint.strokeWidth = 3f * density
            textPaint.style = Paint.Style.STROKE
            textPaint.strokeWidth = 3f * density
            textPaint.color = (a shl 24) or 0x0F172A
            c.drawText(p.text, p.x, p.y, textPaint)
            textPaint.style = Paint.Style.FILL
            textPaint.color = (a shl 24) or (p.color and 0x00FFFFFF)
            c.drawText(p.text, p.x, p.y, textPaint)
        }

        } catch (t: Throwable) {
            CrashLog.record(context, "Board.onDraw", t)
        } finally {
            c.restoreToCount(saveCount)
        }
    }

    private fun drawPortal(c: Canvas, cx: Float, cy: Float) {
        val pulse = 1f + sin(clock * 4f) * 0.09f
        paint.color = 0x33FF9F0A
        c.drawCircle(cx, cy, cellSize * 0.42f * pulse, paint)
        paint.color = 0x55FFE082
        c.drawCircle(cx, cy, cellSize * 0.25f * pulse, paint)

        c.save()
        c.translate(cx, cy)
        c.rotate(clock * 110f)
        strokePaint.color = 0xEEFEF08A.toInt()
        strokePaint.strokeWidth = (2.1f * density).coerceAtLeast(1.8f)
        strokePaint.pathEffect = dashPortalOuter
        c.drawCircle(0f, 0f, cellSize * 0.34f, strokePaint)
        c.rotate(-clock * 235f)
        strokePaint.color = 0xDD38BDF8.toInt()
        strokePaint.pathEffect = dashPortalInner
        c.drawCircle(0f, 0f, cellSize * 0.22f, strokePaint)
        strokePaint.pathEffect = null
        c.restore()

        // Core door glyph
        val dw = cellSize * 0.16f
        val dh = cellSize * 0.20f
        paint.color = 0xFFFF7043.toInt()
        c.drawRoundRect(cx - dw, cy - dh, cx + dw, cy + dh, dw * 0.6f, dw * 0.6f, paint)
        paint.color = 0xFFFFF59D.toInt()
        c.drawCircle(cx + dw * 0.45f, cy, cellSize * 0.032f, paint)
    }

    private fun drawGem(c: Canvas, cx: Float, cy: Float, seedX: Int) {
        val bob = if (motionEnabled) sin(clock * 3.8f + seedX * 1.1f) * cellSize * 0.07f else 0f
        val gy = cy + bob
        val r = cellSize * 0.25f
        paint.color = 0x3A000000
        c.drawOval(cx - cellSize * 0.15f, cy + cellSize * 0.24f, cx + cellSize * 0.15f, cy + cellSize * 0.32f, paint)
        paint.color = 0x4400B4FF
        c.drawCircle(cx, gy, r * 1.48f, paint)
        path.reset()
        path.moveTo(cx, gy - r)
        path.lineTo(cx + r * 0.85f, gy)
        path.lineTo(cx, gy + r)
        path.lineTo(cx - r * 0.85f, gy)
        path.close()
        paint.color = 0xFF199FFF.toInt()
        c.drawPath(path, paint)
        strokePaint.pathEffect = null
        strokePaint.color = 0xE6FFFFFF.toInt()
        strokePaint.strokeWidth = (cellSize * 0.045f).coerceAtLeast(1.2f)
        c.drawPath(path, strokePaint)
        val tw = sin(clock * 5.2f + seedX * 2f)
        if (tw > 0.55f) {
            paint.color = ((tw * 255f).toInt().coerceIn(0, 255) shl 24) or 0xFFFFFF
            c.drawCircle(cx - r * 0.25f, gy - r * 0.3f, 2.4f * density * tw, paint)
        }
    }

    private fun drawLockDoor(c: Canvas, b: RectF, code: Int) {
        val inset = cellSize * 0.10f
        val dr = RectF(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset)
        paint.color = 0xFF7B4817.toInt()
        c.drawRoundRect(dr, cellSize * 0.14f, cellSize * 0.14f, paint)
        val pulseA = ((0.70f + sin(clock * 4f) * 0.28f) * 255f).toInt().coerceIn(100, 255)
        strokePaint.pathEffect = null
        strokePaint.color = (pulseA shl 24) or 0xFBBF24
        strokePaint.strokeWidth = (cellSize * 0.055f).coerceAtLeast(1.8f)
        c.drawRoundRect(dr, cellSize * 0.14f, cellSize * 0.14f, strokePaint)
        if (code > 0) {
            textPaint.textSize = (cellSize * 0.26f).coerceAtLeast(10f * density)
            textPaint.style = Paint.Style.FILL
            textPaint.color = 0xFFFEF3C7.toInt()
            c.drawText(code.toString(), dr.centerX(), dr.centerY() + textPaint.textSize * 0.34f, textPaint)
        } else {
            paint.color = 0xFFFFDC66.toInt()
            c.drawCircle(dr.centerX(), dr.centerY() - cellSize * 0.04f, cellSize * 0.09f, paint)
        }
    }

    private fun drawGuard(c: Canvas, cx: Float, cy: Float, kind: String, hp: Int, maxHp: Int, seedX: Int) {
        val breath = if (motionEnabled) 1f + sin(clock * 3.6f + seedX) * 0.055f else 1f
        val r = cellSize * 0.34f
        paint.color = 0x42000000
        c.drawOval(cx - cellSize * 0.26f, cy + cellSize * 0.24f, cx + cellSize * 0.26f, cy + cellSize * 0.35f, paint)
        val auraColor = when (kind) {
            "boss" -> 0xFFFF453A.toInt()
            "golem" -> 0xFFFF9F0A.toInt()
            "knight" -> 0xFFA855F7.toInt()
            else -> 0xFF38BDF8.toInt()
        }
        paint.color = (0x34 shl 24) or (auraColor and 0x00FFFFFF)
        c.drawCircle(cx, cy, r * 1.24f * breath, paint)

        c.save()
        c.translate(cx, cy)
        c.scale(breath, 2f - breath)
        if (kind == "boss") {
            val br = cellSize * 0.37f
            paint.color = 0xFF1A0F1F.toInt()
            c.drawCircle(0f, 0f, br, paint)
            bossBmp?.let {
                Art.drawCircularPortrait(c, it, 0f, 0f, br - (1.8f * density).coerceAtLeast(1.5f), bitmapPaint, clipPath, dst, biasY = 0.08f)
            }
            strokePaint.pathEffect = null
            strokePaint.color = 0xFFFF453A.toInt()
            strokePaint.strokeWidth = (2.1f * density).coerceAtLeast(1.8f)
            c.drawCircle(0f, 0f, br, strokePaint)
        } else {
            val sprite = when (kind) {
                "golem" -> golemBmp
                "knight" -> knightBmp
                else -> slimeBmp
            }
            if (sprite != null && !sprite.isRecycled && sprite.width > 0 && sprite.height > 0) {
                val maxW = cellSize * 0.84f
                val maxH = cellSize * 0.86f
                val sc = minOf(maxW / sprite.width, maxH / sprite.height)
                val dw = sprite.width * sc
                val dh = sprite.height * sc
                dst.set(-dw / 2f, cellSize * 0.33f - dh, dw / 2f, cellSize * 0.33f)
                c.drawBitmap(sprite, null, dst, bitmapPaint)
            } else {
                paint.color = auraColor
                c.drawCircle(0f, 0f, r * 0.8f, paint)
            }
        }
        c.restore()

        // Enemy HP bar
        val ratio = (hp.toFloat() / maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
        val bw = cellSize * 0.66f
        val bh = (4.2f * density).coerceAtLeast(3f)
        val bx = cx - bw / 2f
        val by = cy - cellSize * 0.45f
        paint.color = 0xCC0F172A.toInt()
        c.drawRoundRect(bx, by, bx + bw, by + bh, bh / 2f, bh / 2f, paint)
        paint.color = if (ratio > 0.5f) 0xFFEF4444.toInt() else 0xFFFBBF24.toInt()
        c.drawRoundRect(bx, by, bx + bw * ratio, by + bh, bh / 2f, bh / 2f, paint)
    }
}
