package cn.javacombat.adventure

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.*
import android.widget.*
import kotlin.math.*
import kotlin.random.Random

internal enum class ToastKind { INFO, OK, WARN, ERROR }

/**
 * Tactile spring press scale that never consumes touch events (so clicks & scrolls work normally).
 */
@SuppressLint("ClickableViewAccessibility")
internal fun View.attachPressSpring(motionProvider: () -> Boolean) {
    setOnTouchListener { v, event ->
        if (!motionProvider()) return@setOnTouchListener false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                v.animate().cancel()
                v.animate().scaleX(0.972f).scaleY(0.972f).setDuration(90L).setInterpolator(MotionCurves.EASE_IOS).start()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                v.animate().cancel()
                v.animate().scaleX(1f).scaleY(1f).setDuration(190L).setInterpolator(MotionCurves.EASE_SPRING).start()
            }
        }
        false
    }
}

/**
 * Damped horizontal error shake + error SFX + haptic rejection feedback.
 */
internal fun View.shakeError(motion: Boolean, haptic: Boolean) {
    SoundFx.play(Sfx.ERROR)
    if (haptic) {
        val code = if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        performHapticFeedback(code)
    }
    if (!motion) return
    val amp = 10f * resources.displayMetrics.density
    ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 360L
        addUpdateListener { anim ->
            val t = anim.animatedValue as Float
            translationX = sin(t * PI * 5.0).toFloat() * amp * (1f - t)
            if (t >= 1f) translationX = 0f
        }
        start()
    }
}

/**
 * Subtle staggered upward fade-in on newly mounted screens.
 */
internal fun ViewGroup.animateStaggerEntrance(motion: Boolean, maxChildren: Int = 6) {
    if (!motion) return
    val dy = 12f * resources.displayMetrics.density
    val count = min(childCount, maxChildren)
    for (i in 0 until count) {
        val child = getChildAt(i)
        child.alpha = 0f
        child.translationY = dy
        child.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay((i * 24L))
            .setDuration(220L)
            .setInterpolator(MotionCurves.EASE_IOS)
            .start()
    }
}

/**
 * Celebratory non-linear spring reveal + haptic confirmation + sweeping specular sheen overlay
 * for compile-success and pass cards.
 */
internal fun View.animateSuccessReveal(motion: Boolean, haptic: Boolean = true) {
    if (haptic) {
        val code = if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
        performHapticFeedback(code)
    }
    if (!motion) return
    val density = resources.displayMetrics.density
    alpha = 0f
    scaleX = 0.86f
    scaleY = 0.86f
    translationY = 20f * density
    animate()
        .alpha(1f)
        .scaleX(1f)
        .scaleY(1f)
        .translationY(0f)
        .setDuration(360L)
        .setInterpolator(MotionCurves.EASE_SPRING)
        .start()

    post {
        if (!isAttachedToWindow || width <= 0 || height <= 0) return@post
        val w = width
        val h = height
        val radius = 18f * density
        val clipPath = Path().apply {
            addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, Path.Direction.CW)
        }
        val sheenDrawable = object : android.graphics.drawable.Drawable() {
            var frac = 0f
            private val p = Paint(Paint.ANTI_ALIAS_FLAG)
            private val bandW = max(w * 0.42f, 80f * density)

            override fun draw(canvas: Canvas) {
                val x = -bandW + (w + bandW * 2f) * frac
                p.shader = LinearGradient(
                    x, 0f, x + bandW, h * 0.55f,
                    intArrayOf(0x00FFFFFF, 0x62FFFFFF, 0x3834D399, 0x00FFFFFF),
                    floatArrayOf(0f, 0.42f, 0.65f, 1f),
                    Shader.TileMode.CLAMP,
                )
                val sc = canvas.save()
                canvas.clipPath(clipPath)
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
                canvas.restoreToCount(sc)
            }

            override fun setAlpha(alpha: Int) = Unit
            override fun setColorFilter(colorFilter: ColorFilter?) = Unit
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
        sheenDrawable.setBounds(0, 0, w, h)
        overlay.add(sheenDrawable)
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 520L
            startDelay = 90L
            interpolator = MotionCurves.EASE_IOS
            addUpdateListener { anim ->
                sheenDrawable.frac = anim.animatedValue as Float
                sheenDrawable.invalidateSelf()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    runCatching { overlay.remove(sheenDrawable) }
                }

                override fun onAnimationCancel(animation: android.animation.Animator) {
                    runCatching { overlay.remove(sheenDrawable) }
                }
            })
            start()
        }
    }
}

/**
 * Unified HyperOS 4 x Miuix Glass Bottom Sheet & Centered Modal Dialog.
 * Guarantees bidirectional open/close animations and swipe-down-to-dismiss on bottom sheets.
 */
internal class GlassSheetDialog private constructor(
    activity: Activity,
    private val dark: Boolean,
    private val motion: Boolean,
    private val bottomSheet: Boolean,
) : Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar) {

    private val density = activity.resources.displayMetrics.density
    private val palette = Palette.of(dark)
    private val root = FrameLayout(activity)
    private val scrimView = View(activity)
    private val panel = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private val contentHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private var isDismissing = false
    private var scrollView: ScrollView? = null
    private var panelHeight = 0f

    // Swipe-down drag state
    private var dragStartY = 0f
    private var draggingSheet = false
    private var tracker: VelocityTracker? = null

    private fun dp(v: Int) = (v * density + 0.5f).toInt()

    init {
        setCancelable(true)
        setCanceledOnTouchOutside(true)
        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            statusBarColor = Color.TRANSPARENT
            navigationBarColor = Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= 30) setDecorFitsSystemWindows(false)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }

        scrimView.setBackgroundColor(palette.scrim)
        scrimView.setOnClickListener { dismissAnimated() }
        root.addView(scrimView, FrameLayout.LayoutParams(-1, -1))

        val radius = dp(if (bottomSheet) 28 else 26).toFloat()
        panel.background = GradientDrawable().apply {
            setColor(if (dark) 0xF5162338.toInt() else 0xFCFFFFFF.toInt())
            cornerRadii = if (bottomSheet) {
                floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f)
            } else {
                FloatArray(8) { radius }
            }
            setStroke(max(1, dp(1)), palette.panelBorder)
        }
        panel.elevation = dp(18).toFloat()
        panel.isClickable = true

        if (bottomSheet) {
            val handleWrap = FrameLayout(activity).apply {
                setPadding(0, dp(10), 0, dp(6))
            }
            val handle = View(activity).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dp(99).toFloat()
                    setColor(if (dark) 0x55FFFFFF else 0x33142A46)
                }
            }
            handleWrap.addView(handle, FrameLayout.LayoutParams(dp(42), dp(5), Gravity.CENTER))
            attachSwipeClose(handleWrap)
            panel.addView(handleWrap, LinearLayout.LayoutParams(-1, -2))
        }

        val maxH = (activity.resources.displayMetrics.heightPixels * (if (bottomSheet) 0.86f else 0.80f)).toInt()
        val lp = if (bottomSheet) {
            FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)
        } else {
            val maxW = min(activity.resources.displayMetrics.widthPixels - dp(36), dp(440))
            FrameLayout.LayoutParams(maxW, -2, Gravity.CENTER)
        }
        root.addView(panel, lp)

        val sv = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        }
        sv.addView(contentHost, FrameLayout.LayoutParams(-1, -2))
        scrollView = sv

        panel.addView(sv, object : LinearLayout.LayoutParams(-1, -2) {
            init { weight = 1f }
        })
        panel.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
            val h = bottom - top
            if (h > maxH) {
                panel.layoutParams = (panel.layoutParams as FrameLayout.LayoutParams).apply { height = maxH }
            }
            panelHeight = h.toFloat()
        }

        root.setOnApplyWindowInsetsListener { _, insets ->
            val bottomInset = if (Build.VERSION.SDK_INT >= 30) {
                max(
                    insets.getInsets(WindowInsets.Type.systemBars()).bottom,
                    insets.getInsets(WindowInsets.Type.ime()).bottom,
                )
            } else {
                @Suppress("DEPRECATION") insets.systemWindowInsetBottom
            }
            if (bottomSheet) {
                panel.setPadding(0, 0, 0, bottomInset + dp(10))
            } else {
                root.setPadding(0, 0, 0, bottomInset / 2)
            }
            insets
        }
        setContentView(root)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachSwipeClose(handle: View) {
        handle.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragStartY = ev.rawY
                    draggingSheet = true
                    tracker?.recycle()
                    tracker = VelocityTracker.obtain().apply { addMovement(ev) }
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!draggingSheet) return@setOnTouchListener false
                    tracker?.addMovement(ev)
                    val dy = (ev.rawY - dragStartY).coerceAtLeast(0f)
                    panel.translationY = dy
                    val denom = panelHeight.coerceAtLeast(dp(260).toFloat())
                    scrimView.alpha = (1f - (dy / denom) * 0.7f).coerceIn(0.1f, 1f)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!draggingSheet) return@setOnTouchListener false
                    draggingSheet = false
                    tracker?.addMovement(ev)
                    tracker?.computeCurrentVelocity(1000)
                    val vy = tracker?.yVelocity ?: 0f
                    tracker?.recycle()
                    tracker = null
                    val dy = (ev.rawY - dragStartY).coerceAtLeast(0f)
                    val threshold = min(panelHeight * 0.28f, dp(120).toFloat())
                    if (dy > threshold || vy > 1100f) {
                        dismissAnimated()
                    } else {
                        panel.animate().translationY(0f).setDuration(220L).setInterpolator(MotionCurves.EASE_SPRING).start()
                        scrimView.animate().alpha(1f).setDuration(180L).start()
                    }
                    true
                }
                else -> false
            }
        }
    }

    override fun show() {
        super.show()
        SoundFx.play(Sfx.MODAL_OPEN)
        if (!motion) return
        scrimView.alpha = 0f
        scrimView.animate().alpha(1f).setDuration(220L).setInterpolator(MotionCurves.EASE_IOS).start()
        if (bottomSheet) {
            panel.alpha = 0.9f
            panel.translationY = dp(240).toFloat()
            panel.post {
                val start = max(panel.height.toFloat(), dp(260).toFloat())
                panel.translationY = start
                panel.animate().translationY(0f).alpha(1f).setDuration(280L).setInterpolator(MotionCurves.EASE_IOS).start()
            }
        } else {
            panel.alpha = 0f
            panel.scaleX = 0.92f
            panel.scaleY = 0.92f
            panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(240L).setInterpolator(MotionCurves.EASE_SPRING).start()
        }
    }

    fun dismissAnimated(onDone: (() -> Unit)? = null) {
        if (isDismissing) return
        isDismissing = true
        SoundFx.play(Sfx.MODAL_CLOSE)
        if (!motion) {
            runCatching { super.dismiss() }
            onDone?.invoke()
            return
        }
        scrimView.animate().alpha(0f).setDuration(190L).setInterpolator(MotionCurves.EASE_EXIT).start()
        val anim = if (bottomSheet) {
            val endY = max(panel.height.toFloat(), dp(280).toFloat())
            panel.animate().translationY(endY).alpha(0.7f).setDuration(210L).setInterpolator(MotionCurves.EASE_EXIT)
        } else {
            panel.animate().alpha(0f).scaleX(0.92f).scaleY(0.92f).setDuration(180L).setInterpolator(MotionCurves.EASE_EXIT)
        }
        anim.withEndAction {
            runCatching { super.dismiss() }
            onDone?.invoke()
        }.start()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        dismissAnimated()
    }

    override fun cancel() {
        dismissAnimated()
    }

    override fun dismiss() {
        dismissAnimated()
    }

    companion object {
        fun showSheet(
            activity: Activity,
            title: String,
            subtitle: String = "",
            dark: Boolean,
            motion: Boolean,
            contentBuilder: (LinearLayout, GlassSheetDialog) -> Unit,
        ): GlassSheetDialog {
            val d = GlassSheetDialog(activity, dark, motion, bottomSheet = true)
            val p = Palette.of(dark)
            val padH = d.dp(20)
            val header = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(padH, d.dp(8), padH, d.dp(10))
            }
            d.attachSwipeClose(header)
            val titleCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            titleCol.addView(TextView(activity).apply {
                text = title
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(p.ink)
            })
            if (subtitle.isNotBlank()) {
                titleCol.addView(TextView(activity).apply {
                    text = subtitle
                    textSize = 12.5f
                    setTextColor(p.sub)
                    setPadding(0, d.dp(3), 0, 0)
                })
            }
            header.addView(titleCol, LinearLayout.LayoutParams(0, -2, 1f))
            val closeBtn = TextView(activity).apply {
                text = "×"
                textSize = 20f
                gravity = Gravity.CENTER
                setTextColor(p.sub)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(p.tint)
                }
                attachPressSpring { motion }
                setOnClickListener { d.dismissAnimated() }
            }
            header.addView(closeBtn, LinearLayout.LayoutParams(d.dp(34), d.dp(34)))
            d.panel.addView(header, 1, LinearLayout.LayoutParams(-1, -2))

            d.contentHost.setPadding(padH, d.dp(2), padH, d.dp(18))
            contentBuilder(d.contentHost, d)
            d.show()
            return d
        }

        fun confirm(
            activity: Activity,
            title: String,
            body: String,
            confirmText: String = "确认",
            cancelText: String = "取消",
            danger: Boolean = false,
            dark: Boolean,
            motion: Boolean,
            onConfirm: () -> Unit,
        ): GlassSheetDialog {
            val d = GlassSheetDialog(activity, dark, motion, bottomSheet = false)
            val p = Palette.of(dark)
            d.contentHost.setPadding(d.dp(22), d.dp(22), d.dp(22), d.dp(20))
            d.contentHost.addView(TextView(activity).apply {
                text = title
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (danger) p.rose else p.ink)
            })
            if (body.isNotBlank()) {
                d.contentHost.addView(TextView(activity).apply {
                    text = body
                    textSize = 14f
                    setLineSpacing(0f, 1.25f)
                    setTextColor(p.sub)
                    setPadding(0, d.dp(10), 0, 0)
                })
            }
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, d.dp(20), 0, 0)
            }
            val cancelBtn = TextView(activity).apply {
                text = cancelText
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                minHeight = d.dp(46)
                setTextColor(p.ink)
                background = GradientDrawable().apply {
                    cornerRadius = d.dp(99).toFloat()
                    setColor(p.tint)
                }
                attachPressSpring { motion }
                setOnClickListener { d.dismissAnimated() }
            }
            val okBtn = TextView(activity).apply {
                text = confirmText
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                minHeight = d.dp(46)
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    cornerRadius = d.dp(99).toFloat()
                    setColor(if (danger) 0xFFE53935.toInt() else p.accent)
                }
                attachPressSpring { motion }
                setOnClickListener {
                    d.dismissAnimated { onConfirm() }
                }
            }
            row.addView(cancelBtn, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = d.dp(8) })
            row.addView(okBtn, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = d.dp(8) })
            d.contentHost.addView(row, LinearLayout.LayoutParams(-1, -2))
            d.show()
            return d
        }

        fun promptInput(
            activity: Activity,
            title: String,
            message: String = "",
            initial: String = "",
            hint: String = "",
            confirmText: String = "确定",
            mono: Boolean = false,
            dark: Boolean,
            motion: Boolean,
            onSubmit: (String) -> Unit,
        ): GlassSheetDialog {
            val d = GlassSheetDialog(activity, dark, motion, bottomSheet = false)
            val p = Palette.of(dark)
            d.contentHost.setPadding(d.dp(22), d.dp(22), d.dp(22), d.dp(20))
            d.contentHost.addView(TextView(activity).apply {
                text = title
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(p.ink)
            })
            if (message.isNotBlank()) {
                d.contentHost.addView(TextView(activity).apply {
                    text = message
                    textSize = 13.5f
                    setLineSpacing(0f, 1.2f)
                    setTextColor(p.sub)
                    if (mono) typeface = Typeface.MONOSPACE
                    setPadding(0, d.dp(8), 0, 0)
                })
            }
            val edit = EditText(activity).apply {
                setText(initial)
                setSelection(text.length)
                this.hint = hint
                setHintTextColor(p.sub)
                setTextColor(p.ink)
                textSize = 15f
                isSingleLine = true
                if (mono) typeface = Typeface.MONOSPACE
                setPadding(d.dp(14), d.dp(12), d.dp(14), d.dp(12))
                background = GradientDrawable().apply {
                    cornerRadius = d.dp(14).toFloat()
                    setColor(p.tint)
                    setStroke(d.dp(1), p.panelBorder)
                }
            }
            d.contentHost.addView(edit, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d.dp(14) })

            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, d.dp(18), 0, 0)
            }
            val cancelBtn = TextView(activity).apply {
                text = "取消"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                minHeight = d.dp(44)
                setTextColor(p.ink)
                background = GradientDrawable().apply {
                    cornerRadius = d.dp(99).toFloat()
                    setColor(p.tint)
                }
                attachPressSpring { motion }
                setOnClickListener { d.dismissAnimated() }
            }
            val okBtn = TextView(activity).apply {
                text = confirmText
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                minHeight = d.dp(44)
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    cornerRadius = d.dp(99).toFloat()
                    setColor(p.accent)
                }
                attachPressSpring { motion }
                setOnClickListener {
                    val value = edit.text.toString()
                    d.dismissAnimated { onSubmit(value) }
                }
            }
            row.addView(cancelBtn, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = d.dp(8) })
            row.addView(okBtn, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = d.dp(8) })
            d.contentHost.addView(row, LinearLayout.LayoutParams(-1, -2))
            d.show()
            edit.postDelayed({ edit.requestFocus() }, 120L)
            return d
        }
    }
}

/**
 * Persistent top-anchored HyperOS floating glass pill toast (replaces system Toast).
 */
internal class GlassToastOverlay(context: Context) : FrameLayout(context) {
    private val density = resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())
    private val pill = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(16), dp(10), dp(18), dp(10))
        elevation = dp(10).toFloat()
    }
    private val dot = View(context)
    private val label = TextView(context).apply {
        textSize = 13.5f
        typeface = Typeface.DEFAULT_BOLD
        maxLines = 2
    }
    var safeTop = 0
    private var darkTheme = false
    private var motionEnabled = true

    private val dismissRunnable = Runnable { hide() }

    private fun dp(v: Int) = (v * density + 0.5f).toInt()

    init {
        isClickable = false
        isFocusable = false
        pill.addView(dot, LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(8) })
        pill.addView(label, LinearLayout.LayoutParams(-2, -2))
        pill.visibility = GONE
        addView(pill, LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            leftMargin = dp(20)
            rightMargin = dp(20)
        })
    }

    fun updateTheme(dark: Boolean, motion: Boolean) {
        darkTheme = dark
        motionEnabled = motion
    }

    fun show(text: String, kind: ToastKind = ToastKind.INFO) {
        handler.removeCallbacks(dismissRunnable)
        pill.animate().cancel()
        val p = Palette.of(darkTheme)
        val accentColor = when (kind) {
            ToastKind.OK -> p.emerald
            ToastKind.WARN -> p.amber
            ToastKind.ERROR -> p.rose
            ToastKind.INFO -> p.blue
        }
        dot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(accentColor)
        }
        pill.background = GradientDrawable().apply {
            cornerRadius = dp(99).toFloat()
            setColor(if (darkTheme) 0xF018253A.toInt() else 0xF8FFFFFF.toInt())
            setStroke(dp(1), (accentColor and 0x00FFFFFF) or 0x66000000)
        }
        label.setTextColor(p.ink)
        label.text = text

        val targetY = (safeTop + dp(12)).toFloat()
        pill.visibility = VISIBLE
        if (motionEnabled) {
            pill.alpha = 0f
            pill.translationY = targetY - dp(26)
            pill.scaleX = 0.92f
            pill.scaleY = 0.92f
            pill.animate()
                .alpha(1f)
                .translationY(targetY)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(260L)
                .setInterpolator(MotionCurves.EASE_SPRING)
                .start()
        } else {
            pill.alpha = 1f
            pill.translationY = targetY
            pill.scaleX = 1f
            pill.scaleY = 1f
        }
        handler.postDelayed(dismissRunnable, 2200L)
    }

    private fun hide() {
        val targetY = (safeTop + dp(12)).toFloat()
        if (!motionEnabled) {
            pill.visibility = GONE
            return
        }
        pill.animate()
            .alpha(0f)
            .translationY(targetY - dp(22))
            .scaleX(0.94f)
            .scaleY(0.94f)
            .setDuration(190L)
            .setInterpolator(MotionCurves.EASE_EXIT)
            .withEndAction { pill.visibility = GONE }
            .start()
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(dismissRunnable)
        super.onDetachedFromWindow()
    }
}

/**
 * Full-screen celebratory confetti + floating glass banner overlay.
 * Visibility is GONE when idle so it consumes 0% CPU/GPU.
 */
internal class CelebrationOverlay(context: Context) : FrameLayout(context), Choreographer.FrameCallback {
    private class Piece(
        var x: Float, var y: Float, var vx: Float, var vy: Float,
        var size: Float, var rot: Float, var vrot: Float,
        var color: Int, var rect: Boolean, var phase: Float,
    )

    private val colors = intArrayOf(
        0xFFFBBF24.toInt(), 0xFF38BDF8.toInt(), 0xFF10B981.toInt(),
        0xFFF472B6.toInt(), 0xFFA78BFA.toInt(), 0xFFFB923C.toInt(), 0xFFFFFFFF.toInt(),
    )
    private val density = resources.displayMetrics.density
    private val pieces = ArrayList<Piece>(72)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val diamondPath = Path()
    private val banner = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(28), dp(18), dp(28), dp(18))
        elevation = dp(14).toFloat()
    }
    private val badgeView = TextView(context).apply {
        textSize = 20f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
    }
    private val titleView = TextView(context).apply {
        textSize = 21f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setPadding(0, dp(8), 0, 0)
    }
    private val subView = TextView(context).apply {
        textSize = 13.5f
        gravity = Gravity.CENTER
        setPadding(0, dp(4), 0, 0)
    }

    private var active = false
    private var elapsed = 0f
    private var lastNanos = 0L
    private var motionEnabled = true
    private var ringColorPrimary = 0xFF30D158.toInt()
    private var ringColorSecondary = 0xFF64D2FF.toInt()

    private fun dp(v: Int) = (v * density + 0.5f).toInt()

    init {
        setWillNotDraw(false)
        visibility = GONE
        isClickable = false
        isFocusable = false
        banner.addView(badgeView, LinearLayout.LayoutParams(dp(44), dp(44)))
        banner.addView(titleView)
        banner.addView(subView)
        addView(banner, LayoutParams(-2, -2, Gravity.CENTER))
    }

    fun burst(title: String, subtitle: String = "", accentColor: Int = 0xFFFFB545.toInt(), isLevelUp: Boolean = false, dark: Boolean = false, motion: Boolean = true) {
        motionEnabled = motion
        val p = Palette.of(dark)
        ringColorPrimary = accentColor
        ringColorSecondary = if (isLevelUp) p.amber else p.sky
        val topTint = if (dark) 0xEE1B2C48.toInt() else 0xF8FFFFFF.toInt()
        val botTint = if (dark) 0xEE121E32.toInt() else 0xF2EEF6FF.toInt()
        banner.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(topTint, botTint),
        ).apply {
            cornerRadius = dp(28).toFloat()
            setStroke(max(1, dp(2)), (0xAA shl 24) or (accentColor and 0x00FFFFFF))
        }
        badgeView.text = when {
            isLevelUp -> "★"
            title.contains("🎉") || title.contains("🏆") -> "🎉"
            else -> "✓"
        }
        badgeView.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(accentColor)
        }
        titleView.setTextColor(accentColor)
        titleView.text = title
        subView.setTextColor(p.ink)
        subView.text = subtitle
        subView.visibility = if (subtitle.isBlank()) GONE else VISIBLE

        SoundFx.play(if (isLevelUp) Sfx.LEVEL_UP else Sfx.VICTORY)
        visibility = VISIBLE
        elapsed = 0f
        lastNanos = 0L

        pieces.clear()
        val w = width.takeIf { it > 0 }?.toFloat() ?: resources.displayMetrics.widthPixels.toFloat()
        val h = height.takeIf { it > 0 }?.toFloat() ?: resources.displayMetrics.heightPixels.toFloat()
        if (motion) {
            for (i in 0 until 72) {
                val originX = when (i % 3) {
                    0 -> w * 0.50f
                    1 -> w * 0.16f
                    else -> w * 0.84f
                }
                val originY = when (i % 3) {
                    0 -> h * 0.34f
                    else -> h * 0.24f
                }
                val angle = (Random.nextFloat() * PI * 2.0).toFloat()
                val speed = (140f + Random.nextFloat() * 260f) * density
                pieces.add(
                    Piece(
                        x = originX + (Random.nextFloat() - 0.5f) * 32f * density,
                        y = originY + (Random.nextFloat() - 0.5f) * 20f * density,
                        vx = cos(angle) * speed * 0.85f,
                        vy = sin(angle) * speed * 0.65f - 190f * density,
                        size = (5f + Random.nextFloat() * 5.5f) * density,
                        rot = Random.nextFloat() * 360f,
                        vrot = (Random.nextFloat() - 0.5f) * 440f,
                        color = colors[i % colors.size],
                        rect = i % 3 != 0,
                        phase = Random.nextFloat() * 6.283f,
                    ),
                )
            }
            banner.alpha = 0f
            banner.scaleX = 0.78f
            banner.scaleY = 0.78f
            banner.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(300L).setInterpolator(MotionCurves.EASE_SPRING).start()
            badgeView.scaleX = 0.4f
            badgeView.scaleY = 0.4f
            badgeView.animate().scaleX(1.15f).scaleY(1.15f).setDuration(180L).setInterpolator(MotionCurves.EASE_SPRING)
                .withEndAction {
                    badgeView.animate().scaleX(1f).scaleY(1f).setDuration(160L).setInterpolator(MotionCurves.EASE_SPRING).start()
                }.start()
            if (!active) {
                active = true
                Choreographer.getInstance().postFrameCallback(this)
            }
        } else {
            banner.alpha = 1f
            banner.scaleX = 1f
            banner.scaleY = 1f
            badgeView.scaleX = 1f
            badgeView.scaleY = 1f
            postDelayed({ visibility = GONE }, 1100L)
        }
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!active) return
        val dt = if (lastNanos == 0L) 0.016f else ((frameTimeNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
        lastNanos = frameTimeNanos
        elapsed += dt

        val g = 460f * density
        for (i in pieces.indices) {
            val p = pieces[i]
            val flutter = sin(elapsed * 7f + i * 0.7f + p.phase) * 32f * density
            p.x += (p.vx + flutter) * dt
            p.y += p.vy * dt
            p.vy += g * dt
            p.rot += p.vrot * dt
        }
        if (elapsed > 1.45f) {
            val fade = ((1.90f - elapsed) / 0.45f).coerceIn(0f, 1f)
            banner.alpha = fade
        }
        invalidate()

        if (elapsed >= 1.90f) {
            active = false
            pieces.clear()
            visibility = GONE
        } else {
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (motionEnabled && active) {
            val w = width.toFloat()
            val h = height.toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val maxR = max(w, h) * 0.48f
            val startR = 24f * density

            fun drawRing(offsetSec: Float, col: Int, strokeDp: Float) {
                val rt = ((elapsed - offsetSec) / 0.85f).coerceIn(0f, 1f)
                if (rt <= 0f || rt >= 1f) return
                val eased = 1f - (1f - rt).pow(3)
                val r = startR + (maxR - startR) * eased
                val alpha = ((1f - rt) * 0.62f * 255f).toInt().coerceIn(0, 255)
                ringPaint.color = (alpha shl 24) or (col and 0x00FFFFFF)
                ringPaint.strokeWidth = strokeDp * density * (1f - rt * 0.55f)
                canvas.drawCircle(cx, cy, r, ringPaint)
            }
            drawRing(0f, ringColorPrimary, 4.5f)
            drawRing(0.14f, ringColorSecondary, 3.0f)
        }

        if (pieces.isNotEmpty()) {
            val fade = if (elapsed > 1.38f) ((1.90f - elapsed) / 0.52f).coerceIn(0f, 1f) else 1f
            for (p in pieces) {
                paint.color = p.color
                paint.alpha = (fade * 255f).toInt()
                canvas.save()
                canvas.translate(p.x, p.y)
                canvas.rotate(p.rot)
                if (p.rect) {
                    canvas.drawRect(-p.size / 2f, -p.size * 0.35f, p.size / 2f, p.size * 0.35f, paint)
                } else {
                    diamondPath.reset()
                    diamondPath.moveTo(0f, -p.size * 0.6f)
                    diamondPath.lineTo(p.size * 0.48f, 0f)
                    diamondPath.lineTo(0f, p.size * 0.6f)
                    diamondPath.lineTo(-p.size * 0.48f, 0f)
                    diamondPath.close()
                    canvas.drawPath(diamondPath, paint)
                }
                canvas.restore()
            }
        }
        super.dispatchDraw(canvas)
    }

    override fun onDetachedFromWindow() {
        active = false
        Choreographer.getInstance().removeFrameCallback(this)
        super.onDetachedFromWindow()
    }
}
