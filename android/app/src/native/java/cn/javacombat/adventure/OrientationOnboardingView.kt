package cn.javacombat.adventure

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Choreographer
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Full-screen animated First-Launch Orientation Onboarding (Xiaomi Soft-Glass × iOS 26 Liquid Glass).
 * Lets learners choose Portrait (single-hand quick study) vs Landscape (split-screen Arena & IDE)
 * or Auto-Rotate, with live animated miniature device previews.
 */
internal class OrientationOnboardingView(
    context: Context,
    private val dark: Boolean,
    private val motion: Boolean,
    private val haptic: Boolean,
    avatarFile: String,
    initialMode: String = "portrait",
    private val onConfirm: (String) -> Unit,
) : FrameLayout(context), Choreographer.FrameCallback {

    private val density = resources.displayMetrics.density
    private val p = Palette.of(dark)
    private fun dp(v: Int) = (v * density + 0.5f).toInt()
    private fun dpf(v: Float) = v * density

    private var selectedMode = when (initialMode) {
        "landscape", "auto", "portrait" -> initialMode
        else -> "portrait"
    }

    // Animated aurora background state
    private var clock = 0f
    private var lastNanos = 0L
    private var loopActive = false
    private val auroraPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bgPaint = Paint()
    private var bgGrad: LinearGradient? = null

    private val previewPortrait = OrientationPreviewView(context, landscape = false)
    private val previewLandscape = OrientationPreviewView(context, landscape = true)

    private lateinit var portraitCard: LinearLayout
    private lateinit var landscapeCard: LinearLayout
    private lateinit var portraitBadge: TextView
    private lateinit var landscapeBadge: TextView
    private lateinit var autoPill: TextView
    private lateinit var ctaBtn: TextView

    private var safeTop = 0
    private var safeBottom = 0
    private var safeLeft = 0
    private var safeRight = 0
    private val scrollView: ScrollView
    private val contentWrap: LinearLayout
    private val cardsRow: LinearLayout

    init {
        setWillNotDraw(false)
        isClickable = true
        isFocusable = true

        contentWrap = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(28), dp(22), dp(28))
        }

        // Emblem + Brand + Hero Avatar
        val heroRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val avatarBmp = Art.getAvatar(context, avatarFile)
        val avatarBadge = AvatarBadgeView(
            context = context,
            bmp = avatarBmp,
            bgColor = if (dark) 0xFF16243D.toInt() else Color.WHITE,
            ringColor = p.accent,
            ringWidthDp = 2.4f,
            cornerRadiusDp = -1f,
        )
        heroRow.addView(avatarBadge, LinearLayout.LayoutParams(dp(56), dp(56)))

        val brandCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        val badgeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        badgeRow.addView(TextView(context).apply {
            text = " ›_ "
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(5), dp(2), dp(5), dp(2))
            background = roundBox(p.accent, 7)
        })
        badgeRow.addView(TextView(context).apply {
            text = "  JavaCombat 爪哇战纪"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.blue)
        })
        brandCol.addView(badgeRow)
        brandCol.addView(TextView(context).apply {
            text = "离线原生 · Soft-Glass 体验"
            textSize = 11.5f
            setTextColor(p.sub)
            setPadding(0, dp(3), 0, 0)
        })
        heroRow.addView(brandCol)
        contentWrap.addView(heroRow)

        // Headline
        contentWrap.addView(TextView(context).apply {
            text = "选择你的冒险视界"
            textSize = 27f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(p.ink)
            setPadding(0, dp(16), 0, 0)
        })
        contentWrap.addView(TextView(context).apply {
            text = "内置自适应宽度引擎与双模原生排版，随时可在「我的」页切换"
            textSize = 13f
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.25f)
            setTextColor(p.sub)
            setPadding(0, dp(6), 0, dp(18))
        })

        // Two Orientation Cards
        cardsRow = LinearLayout(context).apply {
            orientation = if (resources.displayMetrics.widthPixels > resources.displayMetrics.heightPixels) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        val pBuilt = buildChoiceCard(
            mode = "portrait",
            preview = previewPortrait,
            title = "📱 竖屏模式 · 单手轻学",
            tag = "通勤刷题推荐",
            tagColor = p.sky,
            tagBg = p.skyBg,
            desc = "单手刷题、微课精讲，窄屏内容自动无损缩放",
        )
        portraitCard = pBuilt.first
        portraitBadge = pBuilt.second

        val lBuilt = buildChoiceCard(
            mode = "landscape",
            preview = previewLandscape,
            title = "🖥 横屏模式 · 沉浸分屏",
            tag = "左战右码推荐",
            tagColor = p.emerald,
            tagBg = p.emeraldBg,
            desc = "2D 战场与编辑器分屏并排，宽屏代码零折行",
        )
        landscapeCard = lBuilt.first
        landscapeBadge = lBuilt.second

        layoutChoiceCards()
        contentWrap.addView(cardsRow, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        // Subtle 3rd pill toggle for Auto-Rotate
        autoPill = TextView(context).apply {
            text = "🔄 或：跟随设备自动旋转"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(9), dp(16), dp(9))
            attachPressSpring { motion }
            setOnClickListener { pickMode("auto", this) }
        }
        contentWrap.addView(autoPill, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(14)
        })

        // 3D-Lipped Primary CTA
        ctaBtn = TextView(context).apply {
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minHeight = dp(52)
            setTextColor(Color.WHITE)
            background = make3dBtn(p.accent, 0xFF1549B8.toInt(), 20)
            setPadding(dp(24), dp(11), dp(24), dp(14))
            attachPressSpring { motion }
            setOnClickListener {
                SoundFx.play(Sfx.VICTORY)
                if (haptic) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                val chosen = selectedMode
                if (motion) {
                    animate().alpha(0f).scaleX(1.06f).scaleY(1.06f).setDuration(320L).setInterpolator(MotionCurves.EASE_IOS)
                        .withEndAction {
                            stopLoop()
                            onConfirm(chosen)
                        }.start()
                } else {
                    stopLoop()
                    onConfirm(chosen)
                }
            }
        }
        contentWrap.addView(ctaBtn, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(18)
        })

        scrollView = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(contentWrap, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
        addView(scrollView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        applySelectionUi()

        if (motion) {
            contentWrap.alpha = 0f
            contentWrap.translationY = dpf(18f)
            contentWrap.animate().alpha(1f).translationY(0f).setDuration(420L).setInterpolator(MotionCurves.EASE_IOS).start()
            contentWrap.animateStaggerEntrance(true, 6)
            startLoop()
        }
    }

    fun applySafeInsets(left: Int, top: Int, right: Int, bottom: Int) {
        safeLeft = left; safeTop = top; safeRight = right; safeBottom = bottom
        contentWrap.setPadding(left + dp(22), top + dp(24), right + dp(22), bottom + dp(26))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        bgGrad = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            if (dark) intArrayOf(0xFF101C32.toInt(), 0xFF0A1120.toInt(), 0xFF151E38.toInt())
            else intArrayOf(0xFFDCEBFF.toInt(), 0xFFF2F7FF.toInt(), 0xFFE3F2FF.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        val isLand = w > h
        val wantOrient = if (isLand) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        if (cardsRow.orientation != wantOrient) {
            cardsRow.orientation = wantOrient
            layoutChoiceCards()
        }
    }

    private fun layoutChoiceCards() {
        cardsRow.removeAllViews()
        val isLand = cardsRow.orientation == LinearLayout.HORIZONTAL
        if (isLand) {
            cardsRow.addView(portraitCard, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(10) })
            cardsRow.addView(landscapeCard, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) })
        } else {
            cardsRow.addView(portraitCard, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            cardsRow.addView(landscapeCard, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) })
        }
    }

    private fun roundBox(fill: Int, rDp: Int, stroke: Int = 0, strokeDp: Float = 1f) = GradientDrawable().apply {
        cornerRadius = dpf(rDp.toFloat())
        setColor(fill)
        if (stroke != 0) setStroke(max(1, dpf(strokeDp).toInt()), stroke)
    }

    private fun make3dBtn(topColor: Int, lipColor: Int, radiusDp: Int): LayerDrawable {
        val lip = dp(4)
        val bot = GradientDrawable().apply { cornerRadius = dpf(radiusDp.toFloat()); setColor(lipColor) }
        val top = GradientDrawable().apply { cornerRadius = dpf(radiusDp.toFloat()); setColor(topColor) }
        return LayerDrawable(arrayOf(bot, top)).apply {
            setLayerInset(0, 0, lip, 0, 0)
            setLayerInset(1, 0, 0, 0, lip)
        }
    }

    private fun buildChoiceCard(
        mode: String,
        preview: OrientationPreviewView,
        title: String,
        tag: String,
        tagColor: Int,
        tagBg: Int,
        desc: String,
    ): Pair<LinearLayout, TextView> {
        val checkBadge = TextView(context).apply {
            text = "✓ 已选"
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(8), dp(3), dp(8), dp(3))
            background = roundBox(p.accent, 99)
        }
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            attachPressSpring { motion }
            setOnClickListener { pickMode(mode, this) }
        }
        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(TextView(context).apply {
            text = tag
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(tagColor)
            setPadding(dp(8), dp(3), dp(8), dp(3))
            background = roundBox(tagBg, 99)
        })
        head.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        head.addView(checkBadge)
        card.addView(head)

        val previewWrap = FrameLayout(context).apply {
            setPadding(0, dp(8), 0, dp(8))
            addView(preview, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(88)))
        }
        card.addView(previewWrap)

        card.addView(TextView(context).apply {
            text = title
            textSize = 15.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.ink)
        })
        card.addView(TextView(context).apply {
            text = desc
            textSize = 12f
            setLineSpacing(0f, 1.24f)
            setTextColor(p.sub)
            setPadding(0, dp(3), 0, 0)
        })
        return card to checkBadge
    }

    private fun pickMode(mode: String, source: View) {
        if (selectedMode == mode) return
        selectedMode = mode
        SoundFx.play(Sfx.GEM, 0.72f)
        if (haptic) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        if (motion) {
            source.scaleX = 0.96f
            source.scaleY = 0.96f
            source.animate().scaleX(1.02f).scaleY(1.02f).setDuration(140L).setInterpolator(MotionCurves.EASE_SPRING)
                .withEndAction {
                    source.animate().scaleX(1f).scaleY(1f).setDuration(160L).setInterpolator(MotionCurves.EASE_IOS).start()
                }.start()
        }
        applySelectionUi()
    }

    private fun applySelectionUi() {
        val isP = selectedMode == "portrait"
        val isL = selectedMode == "landscape"
        val isA = selectedMode == "auto"

        fun styleCard(card: LinearLayout, badge: TextView, active: Boolean, activeColor: Int) {
            val fill = when {
                active && dark -> 0xF01C2F52.toInt()
                active -> 0xF8FFFFFF.toInt()
                dark -> 0xCC16243B.toInt()
                else -> 0xCCF4F8FF.toInt()
            }
            val stroke = if (active) activeColor else p.panelBorder
            card.background = roundBox(fill, 22, stroke, if (active) 2.2f else 1f)
            badge.visibility = if (active) View.VISIBLE else View.INVISIBLE
            badge.background = roundBox(activeColor, 99)
        }

        styleCard(portraitCard, portraitBadge, isP, p.accent)
        styleCard(landscapeCard, landscapeBadge, isL, p.emerald)
        previewPortrait.active = isP
        previewLandscape.active = isL

        autoPill.setTextColor(if (isA) Color.WHITE else p.sub)
        autoPill.background = roundBox(
            if (isA) p.purple else p.tint,
            99,
            if (isA) p.purple else p.panelBorder,
        )

        ctaBtn.text = when (selectedMode) {
            "landscape" -> "以横屏分屏模式进入  ›"
            "auto" -> "以自动旋转模式进入  ›"
            else -> "以竖屏轻学模式进入  ›"
        }
        ctaBtn.background = when (selectedMode) {
            "landscape" -> make3dBtn(0xFF16A34A.toInt(), 0xFF15803D.toInt(), 20)
            "auto" -> make3dBtn(0xFF7C3AED.toInt(), 0xFF6D28D9.toInt(), 20)
            else -> make3dBtn(p.accent, 0xFF1549B8.toInt(), 20)
        }
    }

    private fun startLoop() {
        if (!loopActive) {
            loopActive = true
            lastNanos = 0L
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun stopLoop() {
        if (loopActive) {
            loopActive = false
            Choreographer.getInstance().removeFrameCallback(this)
        }
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!loopActive) return
        val dt = if (lastNanos == 0L) 0.016f else ((frameTimeNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
        lastNanos = frameTimeNanos
        clock += dt
        previewPortrait.animTime = clock
        previewLandscape.animTime = clock
        previewPortrait.invalidate()
        previewLandscape.invalidate()
        invalidate()
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        super.onDetachedFromWindow()
    }

    override fun dispatchDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w > 0f && h > 0f) {
            bgPaint.shader = bgGrad
            canvas.drawRect(0f, 0f, w, h, bgPaint)
            bgPaint.shader = null

            // 3 slow-breathing Soft-Glass aurora blobs
            fun blob(cx: Float, cy: Float, r: Float, color: Int) {
                auroraPaint.shader = RadialGradient(cx, cy, r, color, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
                canvas.drawCircle(cx, cy, r, auroraPaint)
                auroraPaint.shader = null
            }
            val c1 = if (dark) 0x382563EB else 0x4A60A5FA
            val c2 = if (dark) 0x307C3AED else 0x38A78BFA
            val c3 = if (dark) 0x2E10B981 else 0x3834D399
            blob(w * (0.20f + 0.08f * sin(clock * 0.45f)), h * (0.18f + 0.05f * cos(clock * 0.38f)), max(w, h) * 0.46f, c1)
            blob(w * (0.82f + 0.06f * cos(clock * 0.41f)), h * (0.34f + 0.07f * sin(clock * 0.32f)), max(w, h) * 0.40f, c2)
            blob(w * (0.48f + 0.10f * sin(clock * 0.36f + 1.2f)), h * (0.84f + 0.05f * cos(clock * 0.44f)), max(w, h) * 0.44f, c3)
        }
        super.dispatchDraw(canvas)
    }

    /**
     * Animated miniature phone/tablet UI preview inside each selection card.
     */
    private inner class OrientationPreviewView(
        ctx: Context,
        private val landscape: Boolean,
    ) : View(ctx) {
        var active = false
        var animTime = 0f
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val rect = RectF()

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val cx = w / 2f
            val cy = h / 2f
            val devW = if (landscape) min(w * 0.86f, h * 1.85f) else min(w * 0.38f, h * 0.62f)
            val devH = if (landscape) devW * 0.56f else min(h * 0.96f, devW * 1.72f)
            val dL = cx - devW / 2f
            val dT = cy - devH / 2f
            val dR = cx + devW / 2f
            val dB = cy + devH / 2f
            val rad = dpf(if (landscape) 12f else 11f)

            // Outer bezel
            rect.set(dL, dT, dR, dB)
            paint.color = if (dark) 0xFF0A1221.toInt() else 0xFFEAF2FC.toInt()
            canvas.drawRoundRect(rect, rad, rad, paint)
            strokePaint.strokeWidth = dpf(if (active) 2.2f else 1.4f)
            strokePaint.color = if (active) (if (landscape) p.emerald else p.accent) else p.panelBorder
            canvas.drawRoundRect(rect, rad, rad, strokePaint)

            val pad = dpf(5f)
            val sL = dL + pad
            val sT = dT + pad
            val sR = dR - pad
            val sB = dB - pad
            val sw = sR - sL
            val sh = sB - sT

            if (!landscape) {
                // Portrait mini UI: sky hero + 2 scrolling cards + floating iOS 26 dock
                val bob = sin(animTime * 2.2f) * dpf(2f)
                paint.color = if (dark) 0xFF1F3B68.toInt() else 0xFF9AD0FF.toInt()
                canvas.drawRoundRect(sL, sT, sR, sT + sh * 0.34f, dpf(6f), dpf(6f), paint)

                // Little island sun
                paint.color = 0xFFFFE082.toInt()
                canvas.drawCircle(sR - sw * 0.24f, sT + sh * 0.14f + bob * 0.4f, dpf(3.2f), paint)

                // Scrolling cards
                val cardY1 = sT + sh * 0.40f + bob * 0.5f
                paint.color = if (dark) 0xFF1C2D4A.toInt() else Color.WHITE
                canvas.drawRoundRect(sL + dpf(2f), cardY1, sR - dpf(2f), cardY1 + sh * 0.16f, dpf(4f), dpf(4f), paint)
                paint.color = p.accent
                canvas.drawRoundRect(sL + dpf(5f), cardY1 + dpf(3.5f), sL + sw * 0.56f, cardY1 + dpf(6.5f), dpf(2f), dpf(2f), paint)

                val cardY2 = cardY1 + sh * 0.21f
                paint.color = if (dark) 0xFF1C2D4A.toInt() else Color.WHITE
                canvas.drawRoundRect(sL + dpf(2f), cardY2, sR - dpf(2f), cardY2 + sh * 0.16f, dpf(4f), dpf(4f), paint)
                paint.color = p.emerald
                canvas.drawRoundRect(sL + dpf(5f), cardY2 + dpf(3.5f), sL + sw * 0.46f, cardY2 + dpf(6.5f), dpf(2f), dpf(2f), paint)

                // Floating iOS 26 dock pill
                val dockT = sB - dpf(10f)
                paint.color = if (dark) 0x88243656.toInt() else 0xCCF8FBFF.toInt()
                canvas.drawRoundRect(sL + dpf(3f), dockT, sR - dpf(3f), sB - dpf(2f), dpf(99f), dpf(99f), paint)
                val pillX = sL + dpf(5f) + (sw - dpf(20f)) * ((sin(animTime * 1.4f) + 1f) / 2f)
                paint.color = p.accent
                canvas.drawRoundRect(pillX, dockT + dpf(1.5f), pillX + dpf(10f), sB - dpf(3.5f), dpf(99f), dpf(99f), paint)
            } else {
                // Landscape split-screen mini UI: Left 2D board, Right syntax-colored IDE
                val midX = sL + sw * 0.45f
                paint.color = if (dark) 0xFF10203A.toInt() else 0xFFD9ECFF.toInt()
                canvas.drawRoundRect(sL, sT, midX - dpf(2.5f), sB, dpf(6f), dpf(6f), paint)

                // Mini 3x2 grid + bouncing hero + pulsing gem
                val gw = (midX - dpf(2.5f) - sL - dpf(6f)) / 3f
                val gh = (sh - dpf(10f)) / 2f
                val hop = abs(sin(animTime * 3.0f)) * dpf(4f)
                for (r in 0..1) {
                    for (c in 0..2) {
                        val tx = sL + dpf(3f) + c * gw + dpf(1f)
                        val ty = sT + dpf(5f) + r * gh + dpf(1f)
                        paint.color = if ((r + c) % 2 == 0) (if (dark) 0xFF193053.toInt() else 0xFFBEDCFF.toInt()) else (if (dark) 0xFF213C66.toInt() else 0xFFCFE6FF.toInt())
                        canvas.drawRoundRect(tx, ty, tx + gw - dpf(2f), ty + gh - dpf(2f), dpf(3f), dpf(3f), paint)
                    }
                }
                // Hero dot
                paint.color = p.accent
                canvas.drawCircle(sL + dpf(3f) + gw * 0.5f, sT + dpf(5f) + gh * 0.5f - hop, dpf(4.5f), paint)
                // Gem diamond
                val pulse = 1f + 0.16f * sin(animTime * 4.0f)
                paint.color = p.amber
                canvas.drawCircle(sL + dpf(3f) + gw * 2.5f, sT + dpf(5f) + gh * 1.5f, dpf(3.4f) * pulse, paint)

                // Right IDE pane
                val rL = midX + dpf(2.5f)
                paint.color = p.codeBg
                canvas.drawRoundRect(rL, sT, sR, sB, dpf(6f), dpf(6f), paint)
                strokePaint.strokeWidth = dpf(0.8f)
                strokePaint.color = p.codeBorder
                canvas.drawRoundRect(rL, sT, sR, sB, dpf(6f), dpf(6f), strokePaint)

                // Syntax colored code lines
                val lineCols = intArrayOf(0xFF7C3AED.toInt(), 0xFF0284C7.toInt(), 0xFF15803D.toInt(), 0xFFD97706.toInt())
                val lineLens = floatArrayOf(0.55f, 0.72f, 0.64f, 0.42f)
                val availLw = (sR - rL) - dpf(10f)
                for (i in 0..3) {
                    val ly = sT + dpf(8f) + i * dpf(8f)
                    paint.color = lineCols[i]
                    canvas.drawRoundRect(rL + dpf(5f), ly, rL + dpf(5f) + availLw * lineLens[i], ly + dpf(3.6f), dpf(2f), dpf(2f), paint)
                }
                // Run button
                paint.color = p.emerald
                canvas.drawRoundRect(rL + dpf(5f), sB - dpf(13f), sR - dpf(5f), sB - dpf(4.5f), dpf(99f), dpf(99f), paint)
            }
        }
    }
}
