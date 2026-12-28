package cn.javacombat.adventure

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.ActivityInfo
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.text.TextUtils
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.compose.runtime.*
import cn.hie.engine.*
import org.json.*
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.min
import kotlin.math.sqrt

internal fun JSONArray.objects() = List(length()) { getJSONObject(it) }
internal fun JSONArray.strings() = List(length()) { getString(it) }
internal fun JSONObject.obj(k: String) = optJSONObject(k) ?: JSONObject().also { put(k, it) }
internal fun JSONObject.arr(k: String) = optJSONArray(k) ?: JSONArray().also { put(k, it) }
internal const val F = -1
internal const val W = -2
internal typealias Column = LinearLayout

class MainActivity : Activity() {
    internal val worker = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var composition: NativeComposition
    private lateinit var glassFrame: GlassFrame
    private lateinit var pageHost: FrameLayout
    private lateinit var transitionLayer: ImageView
    private lateinit var overlayRoot: FrameLayout
    private lateinit var glassToast: GlassToastOverlay
    private lateinit var celebrationOverlay: CelebrationOverlay
    private lateinit var hyperDock: HyperOs4Dock
    private var activeIsland: Island? = null
    private var lastBgDark: Boolean? = null

    private val storage by lazy { getSharedPreferences("interactive_progress", 0) }
    private val envelope by lazy { runCatching { JSONObject(storage.getString("state", "{}") ?: "{}") }.getOrDefault(JSONObject()) }
    internal val user by lazy { envelope.obj("state") }

    private val pendingSave = Runnable {
        val snapshot = envelope.put("primary", true).toString()
        worker.execute {
            storage.edit().putString("state", snapshot).apply()
        }
    }

    internal fun save() {
        mainHandler.removeCallbacks(pendingSave)
        mainHandler.postDelayed(pendingSave, 150L)
    }

    private fun saveNow() {
        mainHandler.removeCallbacks(pendingSave)
        storage.edit().putString("state", envelope.put("primary", true).toString()).apply()
    }

    private fun levelForXp(xpVal: Int) = 1 + sqrt(xpVal / 120.0).toInt()

    internal fun xp(n: Int) {
        if (n <= 0) { save(); return }
        val oldXp = user.optInt("xp")
        val newXp = oldXp + n
        val oldLv = levelForXp(oldXp)
        val newLv = levelForXp(newXp)
        user.put("xp", newXp)
        save()
        if (newLv > oldLv && ::celebrationOverlay.isInitialized) {
            celebrationOverlay.burst(
                title = "升级到 Lv.$newLv!",
                subtitle = "累计 $newXp XP · 继续冒险",
                accentColor = palette.amber,
                isLevelUp = true,
                dark = dark,
                motion = motion,
            )
        }
    }

    internal fun toast(s: String, kind: ToastKind = ToastKind.INFO) {
        if (::glassToast.isInitialized) glassToast.show(s, kind)
    }

    private fun json(name: String) = assets.open("$name.json").bufferedReader().use { JSONArray(it.readText()).objects() }
    internal val courses by lazy { json("catalog") }
    internal val labs by lazy { json("labs") }
    internal val levels by lazy { json("arena-levels") }
    internal val papers by lazy { json("papers") }
    internal val bank by lazy { json("question-bank") }
    internal val byId by lazy { bank.associateBy { it.getString("id") } }
    private val byUnit by lazy { bank.groupBy { it.optInt("unitId") } }
    private val byKpId by lazy { bank.groupBy { it.optString("kpId") } }
    private val cardById by lazy {
        courses.flatMap { u ->
            u.arr("cards").objects().map { c -> c.getString("id") to (u to c) }
        }.toMap()
    }
    private val uniqueBank by lazy {
        val seen = HashSet<String>()
        bank.filter { seen.add(it.optString("variantGroupId").ifBlank { it.getString("id") }) }
    }

    internal val dark get() = when (user.optString("mode", "auto")) {
        "light" -> false
        "dark" -> true
        else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
    internal val palette get() = Palette.of(dark)
    internal val motion get() = user.optBoolean("motion", true) && android.animation.ValueAnimator.areAnimatorsEnabled()
    internal val effects get() = user.optBoolean("effects", true)
    internal val hapticOn get() = user.optBoolean("haptic", true)
    internal val soundOn get() = user.optBoolean("sound", true)
    internal val avatar get() = Art.resolveAvatar(this, user.optString("avatar", Art.DEFAULT_AVATAR))

    internal val ink get() = palette.ink
    internal val sub get() = palette.sub
    internal val panel get() = palette.panel
    internal val tint get() = palette.tint
    internal val blue get() = palette.blue
    internal val accent get() = palette.accent

    internal fun dp(x: Int) = (x * resources.displayMetrics.density + 0.5f).toInt()
    internal fun shape(c: Int, r: Int, stroke: Int = 0) = GradientDrawable().apply {
        cornerRadius = dp(r).toFloat()
        setColor(c)
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    private var pendingMorphOrigin: HieMorphOrigin? = null
    private var pendingExpandOrigin: HieMorphOrigin? = null
    private var pendingExpandBackdrop: Bitmap? = null

    private fun markMorphOrigin(view: View?, radiusDp: Float = HiePalette.CARD_RADIUS_DP, fill: Int = panel) {
        pendingMorphOrigin?.recycle()
        pendingMorphOrigin = if (motion && view != null && ::glassFrame.isInitialized) {
            HieMorphOrigin.capture(view, glassFrame, radiusDp, fill)
        } else null
    }

    private fun captureScreenBitmap(scaleFactor: Float): Bitmap? {
        if (!::pageHost.isInitialized || !::glassFrame.isInitialized) return null
        val w = pageHost.width
        val h = pageHost.height
        if (w <= 0 || h <= 0) return null
        return runCatching {
            val bw = (w * scaleFactor).toInt().coerceAtLeast(1)
            val bh = (h * scaleFactor).toInt().coerceAtLeast(1)
            Bitmap.createBitmap(bw, bh, Bitmap.Config.RGB_565).also { bmp ->
                val c = Canvas(bmp)
                c.scale(scaleFactor, scaleFactor)
                glassFrame.background?.draw(c)
                pageHost.draw(c)
            }
        }.getOrNull()
    }

    internal fun View.press(fill: Int, r: Int = 22, border: Int = 0, fn: () -> Unit) {
        background = RippleDrawable(ColorStateList.valueOf(0x304578DC), shape(fill, r, border), null)
        attachPressSpring { motion }
        setOnClickListener {
            if (hapticOn) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            SoundFx.play(Sfx.CLICK, 0.8f)
            markMorphOrigin(this, r.toFloat(), if (fill != 0) fill else panel)
            try {
                fn()
            } finally {
                pendingMorphOrigin?.let {
                    it.recycle()
                    pendingMorphOrigin = null
                }
            }
        }
    }

    internal fun Column.group(
        row: Boolean = false,
        card: Boolean = false,
        gap: Int = 12,
        pad: Int = if (card) 16 else 0,
        click: (() -> Unit)? = null,
        body: Column.() -> Unit,
    ): Column {
        val v = LinearLayout(this@MainActivity).apply {
            orientation = if (row) 0 else 1
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(F, W).apply { topMargin = dp(gap) }
            if (click != null) press(panel, 22, palette.panelBorder, click)
            else if (card) background = shape(panel, 22, palette.panelBorder)
            if (card) {
                elevation = dp(2).toFloat()
                if (Build.VERSION.SDK_INT >= 28) outlineSpotShadowColor = if (dark) 0x55000000 else 0x33385E87
            }
            setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
        }
        addView(v)
        v.body()
        return v
    }

    internal fun Column.label(
        s: CharSequence,
        size: Int = 15,
        c: Int = ink,
        bold: Boolean = false,
        gap: Int = 0,
        flex: Boolean = false,
        fill: Int? = null,
        action: (() -> Unit)? = null,
    ): TextView {
        val v = TextView(this@MainActivity).apply {
            text = s
            textSize = size.toFloat()
            setTextColor(c)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setLineSpacing(0f, 1.16f)
            layoutParams = LinearLayout.LayoutParams(if (flex) 0 else if (fill != null && orientation == LinearLayout.VERTICAL) F else W, W, if (flex) 1f else 0f).apply {
                topMargin = dp(gap)
            }
            if (action != null) {
                press(fill ?: 0, 99, fn = action)
                gravity = Gravity.CENTER
                minHeight = dp(44)
                setPadding(dp(12), dp(8), dp(12), dp(8))
            }
        }
        addView(v)
        return v
    }

    internal fun Column.button(s: String, bg: Int = accent, fn: () -> Unit) =
        label(s, 15, Color.WHITE, true, 12, fill = bg, action = fn)

    internal fun Column.tile(s: String, desc: String = "", badge: String = "", fn: () -> Unit) {
        group(true, true, 10, 15, fn) {
            val v = LinearLayout(this@MainActivity).apply { orientation = 1 }
            addView(v, LinearLayout.LayoutParams(0, W, 1f))
            v.label(s, 15, ink, true)
            if (desc.isNotBlank()) v.label(desc, 12, sub, gap = 4)
            if (badge.isNotBlank()) {
                label(badge, 11, blue, true).apply {
                    background = shape(tint, 99)
                    setPadding(dp(8), dp(3), dp(8), dp(3))
                    layoutParams = LinearLayout.LayoutParams(W, W).apply { marginEnd = dp(6) }
                }
            }
            label(" ›", 22, blue, true)
        }
    }

    internal fun Column.input(value: String, hintText: String, lines: Int = 1): EditText {
        val e = EditText(this@MainActivity).apply {
            setText(value)
            hint = hintText
            setHintTextColor(sub)
            setTextColor(ink)
            textSize = if (lines > 1) 13.5f else 15f
            setSingleLine(lines == 1)
            minLines = lines
            gravity = Gravity.TOP
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = shape(if (lines > 1) palette.codeBg else tint, 16, palette.panelBorder)
            if (lines > 1) {
                typeface = Typeface.MONOSPACE
                setTextColor(palette.codeText)
                setHintTextColor(0x889AB2D4.toInt())
            }
            layoutParams = LinearLayout.LayoutParams(F, W).apply { topMargin = dp(10) }
        }
        addView(e)
        return e
    }

    internal fun Column.pic(name: String, size: Int, fn: (() -> Unit)? = null) {
        if (size == 0) {
            val bmp = Art.get(this@MainActivity, name)
            if (bmp == null) {
                label("图片加载失败：$name", 13, sub, gap = 10)
                return
            }
            val card = FrameLayout(this@MainActivity).apply {
                background = shape(Color.WHITE, 14)
                clipToOutline = true
                setPadding(dp(6), dp(6), dp(6), dp(6))
                layoutParams = LinearLayout.LayoutParams(F, W).apply { topMargin = dp(10) }
                attachPressSpring { motion }
                setOnClickListener {
                    if (hapticOn) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    if (fn != null) fn() else ZoomImageDialog.show(this@MainActivity, bmp, motion, sourceView = this)
                }
            }
            card.addView(AspectImageView(this@MainActivity, bmp), FrameLayout.LayoutParams(F, W))
            addView(card)
        } else {
            val heroFile = Art.resolveAvatar(this@MainActivity, name)
            val hero = Art.heroProfile(heroFile)
            val bmp = Art.getAvatar(this@MainActivity, heroFile)
            val badge = AvatarBadgeView(
                context = this@MainActivity,
                bmp = bmp,
                bgColor = if (dark) 0xFF16243D.toInt() else tint,
                ringColor = (0x99 shl 24) or (hero.accent and 0x00FFFFFF),
                ringWidthDp = if (size >= 60) 2.2f else 1.5f,
                cornerRadiusDp = -1f,
            ).apply {
                contentDescription = hero.name
                if (fn != null) {
                    attachPressSpring { motion }
                    setOnClickListener {
                        if (hapticOn) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        SoundFx.play(Sfx.CLICK, 0.8f)
                        fn()
                    }
                }
            }
            addView(badge, dp(size), dp(size))
        }
    }

    private fun zoom(img: String, sourceView: View? = null) {
        val bmp = Art.get(this, img)
        if (bmp != null) ZoomImageDialog.show(this, bmp, motion, sourceView = sourceView) else toast("图片加载失败：$img", ToastKind.ERROR)
    }

    // Orientation & responsive layout state
    private var onboardingView: OrientationOnboardingView? = null
    private var activeSplitRoot: LinearLayout? = null
    internal val isLandscape: Boolean
        get() = when (resources.configuration.orientation) {
            Configuration.ORIENTATION_LANDSCAPE -> true
            Configuration.ORIENTATION_PORTRAIT -> false
            else -> resources.displayMetrics.widthPixels > resources.displayMetrics.heightPixels
        }

    private val useSideDock: Boolean
        get() = isLandscape && user.optString("landscapeDock", "bottom") == "side"

    private fun applyOrientationPreference() {
        val mode = user.optString("orientationMode", "")
        if (mode.isBlank()) return
        val target = when (mode) {
            "landscape" -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            "auto" -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (requestedOrientation != target) requestedOrientation = target
    }

    private fun showOrientationOnboarding() {
        if (!::overlayRoot.isInitialized) return
        onboardingView?.let { overlayRoot.removeView(it) }
        val initMode = user.optString("orientationMode", if (isLandscape) "landscape" else "portrait")
        val view = OrientationOnboardingView(
            context = this,
            dark = dark,
            motion = motion,
            haptic = hapticOn,
            avatarFile = avatar,
            initialMode = initMode,
        ) { chosen ->
            user.put("orientationMode", chosen)
            saveNow()
            val removing = onboardingView
            onboardingView = null
            if (motion && removing != null && ::pageHost.isInitialized) {
                pageHost.animate().cancel()
                pageHost.scaleX = 0.95f
                pageHost.scaleY = 0.95f
                pageHost.animate().scaleX(1f).scaleY(1f).setDuration(320L).setInterpolator(HieCurves.EASE_SOFT_GLASS).start()
                removing.animate().cancel()
                removing.animate().scaleX(1.07f).scaleY(1.07f).alpha(0f).setDuration(280L)
                    .setInterpolator(HieCurves.EASE_SOFT_GLASS)
                    .withEndAction {
                        overlayRoot.removeView(removing)
                        applyOrientationPreference()
                        insets()
                        refresh(fade = false)
                    }.start()
            } else {
                removing?.let { overlayRoot.removeView(it) }
                applyOrientationPreference()
                insets()
                refresh(fade = false)
            }
        }
        view.applySafeInsets(safe.left, safe.top, safe.right, safe.bottom)
        onboardingView = view
        overlayRoot.addView(view, FrameLayout.LayoutParams(F, F))
        if (::hyperDock.isInitialized) hyperDock.setDockVisible(false, animate = false)
    }

    private fun <T> Column.grid2(items: List<T>, gapDp: Int = 10, renderItem: Column.(Int, T) -> Unit) {
        if (!isLandscape || items.size <= 1) {
            items.forEachIndexed { idx, item -> renderItem(idx, item) }
            return
        }
        items.chunked(2).forEachIndexed { rowIdx, pair ->
            val row = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
            }
            addView(row, LinearLayout.LayoutParams(F, W))
            pair.forEachIndexed { colIdx, item ->
                val globalIdx = rowIdx * 2 + colIdx
                val cell = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                row.addView(
                    cell,
                    LinearLayout.LayoutParams(0, W, 1f).apply {
                        if (colIdx == 0) marginEnd = dp(gapDp / 2) else marginStart = dp(gapDp / 2)
                    },
                )
                cell.renderItem(globalIdx, item)
            }
            if (pair.size == 1) {
                row.addView(View(this@MainActivity), LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = dp(gapDp / 2) })
            }
        }
    }

    // Navigation & transition state
    private data class StackEntry(
        val portrait: Column.() -> Unit,
        val split: ((Column, Column) -> Unit)? = null,
        val leftWeight: Float = 0.44f,
        val morphOrigin: HieMorphOrigin? = null,
    )

    private var version by mutableIntStateOf(0)
    internal var tab = 0
    private var prevTab = 0
    private var prevDepth = 0
    internal var extra = false
    private var pendingTransitionKind = 0 // 0=none, 1=push, 2=pop, 3=tab, 4=fade
    private var curContextKey = "home"
    private val stack = mutableListOf<StackEntry>()
    private val offsets = mutableListOf<Int>()
    internal lateinit var scroll: ScrollView
    private var leftScrollRef: ScrollView? = null
    private lateinit var body: Column
    private var safe = Rect()
    private var keyboard = 0
    private var dockHiddenByScroll = false
    private var scrollDyAccum = 0
    private var lastTrackedScrollView: ScrollView? = null
    private var selectedArenaIdx = 0
    private var selectedLabId: String? = null
    private var reviewSubTab = 0
    private var forgeFilterUid = 0
    internal var flush: (() -> Unit)? = null

    private fun syncDockVisibility(animate: Boolean = motion) {
        val canShow = stack.isEmpty() && keyboard <= safe.bottom && onboardingView == null
        if (::hyperDock.isInitialized) {
            val hidden = if (useSideDock) false else dockHiddenByScroll
            hyperDock.setDockVisible(canShow && !hidden, animate = animate)
        }
    }

    private fun bindScrollDockBehavior(sv: ScrollView, onExtraScroll: ((Int) -> Unit)? = null) {
        sv.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            glassFrame.activeScrollView = sv
            onExtraScroll?.invoke(scrollY)
            glassFrame.invalidateBackdrop()
            if (glassFrame.isSuppressingScrollTracking) return@setOnScrollChangeListener
            glassFrame.morphController.onContentScroll(scrollY - oldScrollY)
            if (stack.isNotEmpty() || onboardingView != null || keyboard > safe.bottom) return@setOnScrollChangeListener
            if (useSideDock) {
                if (dockHiddenByScroll || scrollDyAccum != 0) {
                    dockHiddenByScroll = false
                    scrollDyAccum = 0
                    syncDockVisibility(animate = false)
                }
                return@setOnScrollChangeListener
            }
            if (lastTrackedScrollView !== sv) {
                lastTrackedScrollView = sv
                scrollDyAccum = 0
            }
            val dy = scrollY - oldScrollY
            if (scrollY <= dp(10)) {
                if (dockHiddenByScroll || scrollDyAccum != 0) {
                    dockHiddenByScroll = false
                    scrollDyAccum = 0
                    syncDockVisibility()
                }
            } else if (dy > 0) {
                scrollDyAccum = if (scrollDyAccum > 0) scrollDyAccum + dy else dy
                if (!dockHiddenByScroll && scrollDyAccum >= dp(if (isLandscape) 16 else 28)) {
                    dockHiddenByScroll = true
                    scrollDyAccum = 0
                    syncDockVisibility()
                }
            } else if (dy < 0) {
                scrollDyAccum = if (scrollDyAccum < 0) scrollDyAccum + dy else dy
                if (dockHiddenByScroll && -scrollDyAccum >= dp(if (isLandscape) 14 else 22)) {
                    dockHiddenByScroll = false
                    scrollDyAccum = 0
                    syncDockVisibility()
                }
            }
        }
    }

    private fun captureAndAnimateOut(kind: Int) {
        if (!motion || !::transitionLayer.isInitialized || !::pageHost.isInitialized) return
        val w = pageHost.width
        val h = pageHost.height
        if (w <= 0 || h <= 0) return
        runCatching {
            val ds = 0.35f
            val bw = (w * ds).toInt().coerceAtLeast(1)
            val bh = (h * ds).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.RGB_565)
            val c = Canvas(bmp)
            c.scale(ds, ds)
            glassFrame.background?.draw(c)
            pageHost.draw(c)
            transitionLayer.animate().cancel()
            transitionLayer.scaleType = ImageView.ScaleType.FIT_XY
            transitionLayer.setImageBitmap(bmp)
            transitionLayer.alpha = 1f
            transitionLayer.translationX = 0f
            transitionLayer.translationY = 0f
            transitionLayer.scaleX = 1f
            transitionLayer.scaleY = 1f
            transitionLayer.visibility = View.VISIBLE
            MotionBlurFx.clear(transitionLayer)
            val useS = MotionConfig.useSCurve
            val outDur = MotionConfig.scaleMs(if (useS) 290L else 240L)
            val outBlurAnim = if (kind in 1..3 && (!::glassFrame.isInitialized || glassFrame.effectsEnabled)) {
                if (useS) MotionBlurFx.animateBlur(transitionLayer, 14.0f, 1.0f, outDur, interpolator = MotionCurves.EASE_S_CLOSE)
                else MotionBlurFx.animateBlur(transitionLayer, 6.5f, 0.7f, outDur, mode = 2)
            } else null
            val anim = when (kind) {
                1 -> transitionLayer.animate().alpha(0f).translationX(-dp(if (useS) 48 else 36).toFloat()).setDuration(outDur)
                2 -> transitionLayer.animate().alpha(0f).translationX(dp(if (useS) 68 else 56).toFloat()).setDuration(outDur)
                3 -> transitionLayer.animate().alpha(0f).translationX(dp(if (tab > prevTab) (if (useS) -42 else -32) else (if (useS) 42 else 32)).toFloat()).setDuration(outDur)
                else -> transitionLayer.animate().alpha(0f).setDuration(MotionConfig.scaleMs(240L))
            }
            anim.setInterpolator(if (useS) MotionCurves.EASE_S_CLOSE else MotionCurves.EASE_EXIT).withEndAction {
                outBlurAnim?.cancel()
                MotionBlurFx.clear(transitionLayer)
                transitionLayer.visibility = View.GONE
                transitionLayer.setImageDrawable(null)
                if (!bmp.isRecycled) bmp.recycle()
            }.start()
        }
    }

    internal fun refresh(fade: Boolean = false) {
        if (::scroll.isInitialized && offsets.isNotEmpty()) offsets[stack.size.coerceAtMost(offsets.lastIndex)] = scroll.scrollY
        if (fade) {
            pendingTransitionKind = 4
            captureAndAnimateOut(4)
        }
        version++
    }

    internal fun push(contextKey: String = curContextKey, page: Column.() -> Unit) {
        flush?.invoke(); flush = null
        if (::scroll.isInitialized && offsets.isNotEmpty()) offsets[stack.size.coerceAtMost(offsets.lastIndex)] = scroll.scrollY
        prevDepth = stack.size
        curContextKey = contextKey
        val origin = pendingMorphOrigin
        pendingMorphOrigin = null
        if (motion && origin != null && ::glassFrame.isInitialized) {
            val backdrop = captureScreenBitmap(0.48f)
            pendingExpandOrigin?.recycle()
            pendingExpandBackdrop?.let { if (!it.isRecycled) it.recycle() }
            pendingTransitionKind = 5
            pendingExpandOrigin = origin
            pendingExpandBackdrop = backdrop
            stack.add(StackEntry(portrait = page, morphOrigin = origin))
        } else {
            origin?.recycle()
            if (::glassFrame.isInitialized) glassFrame.morphController.cancelAndRecycle()
            pendingTransitionKind = 1
            captureAndAnimateOut(1)
            stack.add(StackEntry(portrait = page))
        }
        offsets.add(0)
        version++
    }

    private fun pushSplit(contextKey: String, leftWeight: Float = 0.44f, portrait: Column.() -> Unit, split: (Column, Column) -> Unit) {
        flush?.invoke(); flush = null
        if (::scroll.isInitialized && offsets.isNotEmpty()) offsets[stack.size.coerceAtMost(offsets.lastIndex)] = scroll.scrollY
        prevDepth = stack.size
        curContextKey = contextKey
        val origin = pendingMorphOrigin
        pendingMorphOrigin = null
        if (motion && origin != null && ::glassFrame.isInitialized) {
            val backdrop = captureScreenBitmap(0.48f)
            pendingExpandOrigin?.recycle()
            pendingExpandBackdrop?.let { if (!it.isRecycled) it.recycle() }
            pendingTransitionKind = 5
            pendingExpandOrigin = origin
            pendingExpandBackdrop = backdrop
            stack.add(StackEntry(portrait = portrait, split = split, leftWeight = leftWeight, morphOrigin = origin))
        } else {
            origin?.recycle()
            if (::glassFrame.isInitialized) glassFrame.morphController.cancelAndRecycle()
            pendingTransitionKind = 1
            captureAndAnimateOut(1)
            stack.add(StackEntry(portrait = portrait, split = split, leftWeight = leftWeight))
        }
        offsets.add(0)
        version++
    }

    internal fun select(index: Int) {
        val next = index.coerceIn(0, 4)
        flush?.invoke(); flush = null
        prevTab = tab
        prevDepth = stack.size
        if (::glassFrame.isInitialized) glassFrame.morphController.cancelAndRecycle()
        pendingExpandOrigin?.recycle()
        pendingExpandOrigin = null
        pendingExpandBackdrop?.let { if (!it.isRecycled) it.recycle() }
        pendingExpandBackdrop = null
        if (next != tab || stack.isNotEmpty()) {
            pendingTransitionKind = if (next != tab) 3 else 2
            tab = next
            captureAndAnimateOut(pendingTransitionKind)
        }
        curContextKey = when (tab) { 0 -> "home"; 1 -> "arena"; 2 -> "forge"; 3 -> "grimoire"; else -> "profile" }
        stack.forEach { it.morphOrigin?.recycle() }
        stack.clear()
        offsets.clear()
        offsets.add(0)
        if (::hyperDock.isInitialized) hyperDock.setSelectedTab(tab, animate = motion)
        version++
    }

    private fun popWithMorph(startRect: RectF? = null, startRadius: Float = 0f, vx: Float = 0f, vy: Float = 0f) {
        if (stack.isEmpty()) return
        prevDepth = stack.size
        val popped = stack.removeAt(stack.lastIndex)
        if (offsets.size > 1) offsets.removeAt(offsets.lastIndex)
        if (stack.isEmpty()) {
            curContextKey = when (tab) { 0 -> "home"; 1 -> "arena"; 2 -> "forge"; 3 -> "grimoire"; else -> "profile" }
        }
        val origin = popped.morphOrigin
        if (motion && origin != null && ::glassFrame.isInitialized) {
            val outgoing = captureScreenBitmap(0.48f)
            pendingTransitionKind = 6
            glassFrame.morphController.startCollapse(
                origin = origin,
                outgoingPage = outgoing,
                startRect = startRect,
                startRadius = startRadius,
                initVx = vx,
                initVy = vy,
                dark = dark,
            ) { origin.recycle() }
        } else {
            origin?.recycle()
            pendingTransitionKind = 2
            captureAndAnimateOut(2)
        }
        version++
    }

    /** Pops the top stack entry silently without launching a collapse morph (used for in-place lesson/level replacement). */
    private fun popSilent() {
        flush?.invoke(); flush = null
        if (stack.isEmpty()) return
        prevDepth = stack.size
        val popped = stack.removeAt(stack.lastIndex)
        popped.morphOrigin?.recycle()
        if (offsets.size > 1) offsets.removeAt(offsets.lastIndex)
        if (stack.isEmpty()) {
            curContextKey = when (tab) { 0 -> "home"; 1 -> "arena"; 2 -> "forge"; 3 -> "grimoire"; else -> "profile" }
        }
    }

    internal fun back() {
        flush?.invoke(); flush = null
        if (onboardingView != null) {
            if (user.optString("orientationMode", "").isNotBlank()) {
                onboardingView?.let { overlayRoot.removeView(it) }
                onboardingView = null
                insets()
            } else {
                moveTaskToBack(true)
            }
            return
        }
        if (stack.isNotEmpty()) {
            popWithMorph()
        } else if (tab != 0) {
            select(0)
        } else {
            moveTaskToBack(true)
        }
    }

    @Deprecated("Legacy")
    override fun onBackPressed() = back()

    private fun insets() {
        if (!::body.isInitialized) return
        glassFrame.safeTop = safe.top
        glassFrame.safeBottom = safe.bottom
        glassToast.safeTop = safe.top
        onboardingView?.applySafeInsets(safe.left, safe.top, safe.right, safe.bottom)
        glassFrame.invalidateBackdrop()

        val land = isLandscape
        val splitActive = activeSplitRoot != null
        val home = tab == 0 && stack.isEmpty() && !splitActive
        val hero = if (home) body.getChildAt(0) else null
        if (hero is FrameLayout) {
            val lp = hero.layoutParams
            val h = if (land) dp(196) + safe.top
            else dp(maxOf(284, (262 * resources.configuration.fontScale).toInt())) + safe.top
            if (lp.height != h) { lp.height = h; hero.layoutParams = lp }
            hero.getChildAt(1)?.setPadding(safe.left + dp(20), safe.top + dp(8), safe.right + dp(20), 0)
        }
        val sideDock = useSideDock && stack.isEmpty()
        val extraLeft = if (sideDock) dp(78) else 0
        if (splitActive) {
            activeSplitRoot?.setPadding(safe.left + dp(14) + extraLeft, safe.top + dp(6), safe.right + dp(14), maxOf(safe.bottom, keyboard))
        } else {
            body.setPadding(
                (if (home) 0 else safe.left + dp(18)) + extraLeft,
                if (home) 0 else safe.top + dp(10),
                if (home) 0 else safe.right + dp(18),
                maxOf(safe.bottom, keyboard) + dp(if (stack.isEmpty()) (if (land) (if (sideDock) 28 else 92) else 112) else 34),
            )
        }
        if (home) (body.getChildAt(1) as? LinearLayout)?.setPadding(safe.left + dp(18) + extraLeft, 0, safe.right + dp(18), 0)

        if (::hyperDock.isInitialized) {
            val lp = hyperDock.layoutParams as FrameLayout.LayoutParams
            if (land && useSideDock) {
                dockHiddenByScroll = false
                scrollDyAccum = 0
                val availH = (resources.displayMetrics.heightPixels - safe.top - safe.bottom - dp(24)).coerceAtLeast(dp(220))
                hyperDock.setVertical(true)
                lp.width = dp(62)
                lp.height = min(availH, dp(328))
                lp.gravity = Gravity.START or Gravity.CENTER_VERTICAL
                lp.setMargins(safe.left + dp(10), safe.top + dp(6), 0, safe.bottom + dp(6))
            } else if (land) {
                hyperDock.setVertical(false)
                // Symmetric horizontal margin so display cutouts never shift the centered dock off-center
                val symSide = maxOf(safe.left, safe.right) + dp(16)
                val availW = (resources.displayMetrics.widthPixels - symSide * 2).coerceAtLeast(dp(260))
                lp.width = min(availW, dp(460))
                lp.height = dp(56)
                lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                lp.setMargins(0, 0, 0, safe.bottom + dp(8))
            } else {
                hyperDock.setVertical(false)
                lp.width = F
                lp.height = dp(62)
                lp.gravity = Gravity.BOTTOM
                lp.setMargins(safe.left + dp(16), 0, safe.right + dp(16), safe.bottom + dp(12))
            }
            hyperDock.layoutParams = lp
            syncDockVisibility(animate = motion)
        }
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        CrashLog.install(this)
        val prefs = getSharedPreferences("display", 0)
        if (!user.has("mode")) user.put("mode", prefs.getString("mode", "auto") ?: "auto")
        if (!user.has("motion")) user.put("motion", prefs.getBoolean("motion", true))
        val rawAvatar = user.optString("avatar", prefs.getString("avatar", Art.DEFAULT_AVATAR) ?: Art.DEFAULT_AVATAR)
        user.put("avatar", Art.resolveAvatar(this, rawAvatar))
        SoundFx.enabled = soundOn

        val hasOrientationPref = user.optString("orientationMode", "").isNotBlank()
        if (hasOrientationPref) applyOrientationPreference()

        tab = (saved?.getInt("tab") ?: 0).coerceIn(0, 4)
        prevTab = tab
        offsets.add(0)

        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        else @Suppress("DEPRECATION") { window.decorView.systemUiVisibility = 1792 }
        @Suppress("DEPRECATION")
        window.statusBarColor = 0
        @Suppress("DEPRECATION")
        window.navigationBarColor = 0
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            @Suppress("DEPRECATION")
            window.isStatusBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) 3 else 1
            }
        }

        glassFrame = GlassFrame(this)
        pageHost = FrameLayout(this)
        transitionLayer = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_XY
            visibility = View.GONE
            isClickable = false
        }
        hyperDock = HyperOs4Dock(
            context = this,
            onSelect = { idx -> select(idx) },
            onReselect = {
                leftScrollRef?.smoothScrollTo(0, 0)
                if (::scroll.isInitialized) scroll.smoothScrollTo(0, 0)
                dockHiddenByScroll = false
                scrollDyAccum = 0
                syncDockVisibility()
            },
        )
        hyperDock.onVisualChanged = { glassFrame.invalidate() }

        overlayRoot = FrameLayout(this).apply { isClickable = false }
        glassToast = GlassToastOverlay(this)
        celebrationOverlay = CelebrationOverlay(this)
        overlayRoot.addView(celebrationOverlay, FrameLayout.LayoutParams(F, F))
        overlayRoot.addView(glassToast, FrameLayout.LayoutParams(F, W, Gravity.TOP))

        glassFrame.pageHost = pageHost
        glassFrame.transitionLayer = transitionLayer
        glassFrame.dockView = hyperDock
        glassFrame.overlayLayer = overlayRoot
        glassFrame.canEdgeBack = { stack.isNotEmpty() && onboardingView == null }
        glassFrame.onCommitEdgeBack = { rect, rad, vx, vy -> popWithMorph(rect, rad, vx, vy) }
        glassFrame.addView(pageHost, FrameLayout.LayoutParams(F, F))
        glassFrame.addView(transitionLayer, FrameLayout.LayoutParams(F, F))
        glassFrame.addView(hyperDock, FrameLayout.LayoutParams(F, dp(62), Gravity.BOTTOM))
        glassFrame.addView(overlayRoot, FrameLayout.LayoutParams(F, F))
        hyperDock.setSelectedTab(tab, animate = false)

        glassFrame.setOnApplyWindowInsetsListener { _, i ->
            if (Build.VERSION.SDK_INT >= 30) {
                val b = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                safe.set(b.left, b.top, b.right, b.bottom)
                keyboard = i.getInsets(WindowInsets.Type.ime()).bottom
            } else {
                @Suppress("DEPRECATION")
                safe.set(i.systemWindowInsetLeft, i.systemWindowInsetTop, i.systemWindowInsetRight, i.systemWindowInsetBottom)
            }
            insets()
            i
        }

        setContentView(glassFrame)
        if (Build.VERSION.SDK_INT >= 33) onBackInvokedDispatcher.registerOnBackInvokedCallback(0, ::back)
        composition = NativeComposition(pageHost)
        composition.render { key(version) { Widget({ renderPage() }) } }
        glassFrame.requestApplyInsets()

        if (!hasOrientationPref) {
            showOrientationOnboarding()
        }

        // Prewarm offline assets, indexes & original main OGG sound pool asynchronously
        val isColdStart = saved == null
        worker.execute {
            Art.prewarmAvatars(applicationContext)
            SoundFx.init(applicationContext)
            if (isColdStart && soundOn) SoundFx.playOnceLoaded(Sfx.SPLASH_CHIME, 0.65f)
            bank; byId; byUnit; byKpId; cardById; uniqueBank; levels; labs; papers
        }
    }

    private fun renderPage(): View {
        val isDark = dark
        if (Build.VERSION.SDK_INT >= 30) window.insetsController?.setSystemBarsAppearance(if (isDark) 0 else 24, 24)
        else @Suppress("DEPRECATION") { window.decorView.systemUiVisibility = 1792 or if (isDark) 0 else 8208 }

        glassFrame.darkTheme = isDark
        MotionConfig.useSCurve = user.optString("animCurve", "scurve") != "classic"
        MotionConfig.speedPct = user.optInt("animSpeedPct", 100).coerceIn(50, 200)
        glassFrame.effectsEnabled = effects
        glassFrame.motionEnabled = motion
        glassFrame.morphController.useSCurveStyle = MotionConfig.useSCurve
        glassFrame.morphController.speedFactor = MotionConfig.speedFactor
        if (lastBgDark != isDark) {
            lastBgDark = isDark
            glassFrame.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(palette.bgTop, palette.bgBottom),
            )
        }
        SoundFx.enabled = soundOn
        glassToast.updateTheme(isDark, motion)
        hyperDock.updateStyle(isDark, effects, motion, hapticOn, soundOn)
        hyperDock.setSelectedTab(tab, animate = motion)

        activeIsland = null
        activeSplitRoot = null
        leftScrollRef = null
        dockHiddenByScroll = false
        scrollDyAccum = 0
        lastTrackedScrollView = null

        val topEntry = stack.lastOrNull()
        val useRootSplit = topEntry == null && isLandscape
        val usePushedSplit = topEntry?.split != null && isLandscape
        val useSplit = useRootSplit || usePushedSplit

        val rootView: View
        if (useSplit) {
            val splitRoot = LinearLayout(this).apply { orientation = 1 }
            activeSplitRoot = splitRoot

            if (usePushedSplit) {
                splitRoot.group(true, gap = 0) {
                    label("‹  返回", 16, blue, true, flex = false, action = ::back)
                    View(this@MainActivity).also { addView(it, LinearLayout.LayoutParams(0, 1, 1f)) }
                    label("? 助教", 13, blue, true, fill = tint) { openAssistant() }.apply {
                        layoutParams = LinearLayout.LayoutParams(W, W)
                    }
                }
            }

            val panes = LinearLayout(this).apply { orientation = 0 }
            val paneBottomPad = dp(if (useRootSplit) 82 else 28)
            val leftCol = LinearLayout(this).apply { orientation = 1; setPadding(0, dp(6), dp(8), paneBottomPad) }
            val rightCol = LinearLayout(this).apply { orientation = 1; setPadding(dp(8), dp(6), 0, paneBottomPad) }

            val leftScroll = ScrollView(this).apply {
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                addView(leftCol, F, W)
            }
            val rightScroll = ScrollView(this).apply {
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                addView(rightCol, F, W)
            }
            bindScrollDockBehavior(leftScroll) { scrollY -> activeIsland?.scrollOffsetPx = scrollY }
            bindScrollDockBehavior(rightScroll)
            leftScrollRef = leftScroll
            scroll = rightScroll
            body = rightCol
            glassFrame.activeScrollView = rightScroll

            val lw = if (usePushedSplit) topEntry.leftWeight else when (tab) { 1, 2 -> 0.42f; else -> 0.44f }
            val divider = View(this).apply { setBackgroundColor(palette.panelBorder) }
            panes.addView(leftScroll, LinearLayout.LayoutParams(0, F, lw))
            panes.addView(divider, LinearLayout.LayoutParams(dp(1), F).apply { topMargin = dp(8); bottomMargin = dp(12) })
            panes.addView(rightScroll, LinearLayout.LayoutParams(0, F, 1f - lw))
            splitRoot.addView(panes, LinearLayout.LayoutParams(F, 0, 1f))
            if (usePushedSplit) {
                topEntry.split.invoke(leftCol, rightCol)
            } else {
                when (tab) {
                    0 -> homeSplit(leftCol, rightCol)
                    1 -> challengesSplit(leftCol, rightCol)
                    2 -> programsSplit(leftCol, rightCol)
                    3 -> reviewSplit(leftCol, rightCol)
                    4 -> profileSplit(leftCol, rightCol)
                }
            }
            rootView = splitRoot
        } else {
            scroll = ScrollView(this).apply {
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            }
            bindScrollDockBehavior(scroll) { scrollY -> activeIsland?.scrollOffsetPx = scrollY }
            glassFrame.activeScrollView = scroll
            body = LinearLayout(this).apply { orientation = 1 }
            scroll.addView(body, F, W)

            if (topEntry == null) {
                when (tab) {
                    0 -> body.home()
                    1 -> body.challenges()
                    2 -> body.programs()
                    3 -> body.review()
                    4 -> body.profile()
                }
            } else {
                body.group(true, gap = 0) {
                    label("‹  返回", 16, blue, true, flex = false, action = ::back)
                    View(this@MainActivity).also { addView(it, LinearLayout.LayoutParams(0, 1, 1f)) }
                    label("? 助教", 13, blue, true, fill = tint) { openAssistant() }.apply {
                        layoutParams = LinearLayout.LayoutParams(W, W)
                    }
                }
                topEntry.portrait.invoke(body)
            }
            rootView = scroll
        }
        insets()

        val y = if (useSplit) 0 else offsets.lastOrNull() ?: 0
        if (y > 0) scroll.let { view ->
            view.post {
                glassFrame.withSuppressedScrollTracking {
                    view.scrollTo(0, y)
                }
                activeIsland?.scrollOffsetPx = y
                glassFrame.invalidateBackdrop()
            }
        }

        val kind = pendingTransitionKind
        pendingTransitionKind = 0
        val animTarget = if (useSplit) rootView else body
        if (kind == 5) {
            val o = pendingExpandOrigin
            pendingExpandOrigin = null
            val b = pendingExpandBackdrop
            pendingExpandBackdrop = null
            if (o != null && motion) {
                glassFrame.morphController.startExpand(o, b, isDark)
            } else {
                o?.recycle()
                b?.let { if (!it.isRecycled) it.recycle() }
            }
        } else if (kind == 6) {
            // One-shot collapse draws outgoing page over revealed destination page; keep destination steady.
        } else if (motion && y == 0 && kind != 0) {
            animTarget.alpha = 0.20f
            val allowBlur = !::glassFrame.isInitialized || glassFrame.effectsEnabled
            val useS = MotionConfig.useSCurve
            val inCurve = if (useS) MotionCurves.EASE_S_OPEN else MotionCurves.EASE_IOS
            val tabCurve = if (useS) MotionCurves.EASE_S_TENSION else MotionCurves.EASE_IOS
            when (kind) {
                1 -> {
                    val dur = MotionConfig.scaleMs(if (useS) 340L else 290L)
                    animTarget.translationX = dp(if (useS) 56 else 42).toFloat()
                    if (allowBlur) {
                        if (useS) MotionBlurFx.animateBlur(animTarget, 14.0f, 1.0f, dur, interpolator = MotionCurves.EASE_S_OPEN)
                        else MotionBlurFx.animateBlur(animTarget, 6.5f, 0.7f, dur, mode = 1)
                    }
                    animTarget.animate().alpha(1f).translationX(0f).setDuration(dur).setInterpolator(inCurve).start()
                }
                2 -> {
                    val dur = MotionConfig.scaleMs(if (useS) 320L else 270L)
                    animTarget.translationX = -dp(if (useS) 42 else 28).toFloat()
                    if (allowBlur) {
                        if (useS) MotionBlurFx.animateBlur(animTarget, 13.0f, 1.0f, dur, interpolator = MotionCurves.EASE_S_OPEN)
                        else MotionBlurFx.animateBlur(animTarget, 5.5f, 0.7f, dur, mode = 1)
                    }
                    animTarget.animate().alpha(1f).translationX(0f).setDuration(dur).setInterpolator(inCurve).start()
                }
                3 -> {
                    val dur = MotionConfig.scaleMs(if (useS) 320L else 280L)
                    val offset = if (useS) 42 else 28
                    animTarget.translationX = dp(if (tab > prevTab) offset else -offset).toFloat()
                    if (allowBlur) {
                        if (useS) MotionBlurFx.animateBlur(animTarget, 13.0f, 1.0f, dur, interpolator = MotionCurves.EASE_S_TENSION)
                        else MotionBlurFx.animateBlur(animTarget, 5.5f, 0.7f, dur, mode = 1)
                    }
                    animTarget.animate().alpha(1f).translationX(0f).setDuration(dur).setInterpolator(tabCurve).start()
                }
                else -> {
                    animTarget.animate().alpha(1f).setDuration(MotionConfig.scaleMs(240L)).setInterpolator(tabCurve).start()
                }
            }
        } else if (motion && y == 0 && !useSplit) {
            body.animateStaggerEntrance(true, 4)
        }
        prevTab = tab
        prevDepth = stack.size
        glassFrame.invalidateBackdrop()
        glassFrame.post { glassFrame.invalidateBackdrop() }
        return rootView
    }

    private fun openAssistant() {
        AssistantSheet.show(this, curContextKey, dark, motion) { dest ->
            when (dest) {
                "tutorial" -> tutorial()
                "arena-1-1" -> levels.firstOrNull { it.optString("id") == "arena-1-1" }?.let { editor(it, true) }
                "grimoire" -> select(3)
            }
        }
    }

    override fun onSaveInstanceState(out: Bundle) {
        out.putInt("tab", tab)
        super.onSaveInstanceState(out)
    }

    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        flush?.invoke()
        lastBgDark = null
        glassFrame.invalidateBackdrop()
        refresh(fade = true)
    }

    override fun onResume() {
        super.onResume()
        activeIsland?.setPaused(false)
    }

    override fun onPause() {
        activeIsland?.setPaused(true)
        flush?.invoke()
        saveNow()
        super.onPause()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        Art.trimMemory(level)
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        worker.shutdownNow()
        SoundFx.release()
        composition.dispose()
        super.onDestroy()
    }

    // ==================== TAB 0: 学习 (HOME / UNIT / LESSON / TUTORIAL) ====================

    private fun Column.home() {
        val banner = FrameLayout(this@MainActivity)
        addView(banner, F, dp(if (isLandscape) 196 else 284))
        val isl = Island(context, dark, motion, avatar, onTick = {
            if (::scroll.isInitialized && scroll.scrollY > 0 && effects) glassFrame.invalidateBackdrop()
        })
        activeIsland = isl
        banner.addView(isl, F, F)

        val hero = LinearLayout(context).apply { orientation = 1 }
        banner.addView(hero, F, F)
        hero.group(true, gap = 0) {
            label(" ›_ ", 16, Color.WHITE, true).apply {
                background = shape(accent, 10)
                gravity = Gravity.CENTER
                minHeight = dp(34)
            }
            label("  JavaCombat", 20, ink, true, flex = true)
            addView(
                Glyph(context, 5, ink).apply {
                    setPadding(dp(11), dp(11), dp(11), dp(11))
                    contentDescription = "搜索"
                    press(panel, 22, palette.panelBorder) { search() }
                },
                dp(42),
                dp(42),
            )
            label("?", 18, blue, true).apply {
                gravity = Gravity.CENTER
                contentDescription = "随身助教"
                press(panel, 22, palette.panelBorder) { openAssistant() }
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginStart = dp(6); marginEnd = dp(6) }
            }
            pic(avatar, 42) { select(4) }
        }
        val last = user.optString("nativeLesson", "u1-c1")
        val card = cardById[last]?.second
        val intro = !user.optBoolean("onboarded")
        hero.label(if (intro) "●  零基础入门 · ${user.optInt("step", 1)} / 8" else "●  上次学习", 13, ink, true, if (isLandscape) 10 else 22)
        hero.label(if (intro) "初识 Java" else card?.optString("title") ?: "学习地图", if (intro) (if (isLandscape) 24 else 28) else 20, ink, true, 6).apply {
            maxWidth = (resources.displayMetrics.widthPixels * (if (isLandscape) 0.62f else 0.50f)).toInt()
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        hero.label(if (intro) "  开始冒险  ›  " else "  继续学习  ›  ", 15, Color.WHITE, true, if (isLandscape) 8 else 12, fill = accent) {
            if (intro) tutorial() else lessonById(last)
        }.apply { layoutParams = LinearLayout.LayoutParams(W, W).also { it.topMargin = dp(if (isLandscape) 10 else 14) } }

        group(gap = 0) {
            val progress = user.obj("progress")
            val all = progress.keys().asSequence().mapNotNull { progress.optJSONObject(it) }.toList()
            val today = if (user.optString("day") == day()) user.optInt("today") else 0
            val readiness = FsrsEngine.computeRadar(bank, progress).overallReadiness
            group(true, true, 12, 10) {
                for ((v, t) in listOf(
                    "$today" to "今日答题",
                    all.count { due(it) }.toString() to "待复习",
                    all.count { it.optString("status") == "mastered" }.toString() to "已掌握",
                    "$readiness%" to "备考度",
                )) {
                    label("$v\n$t", 13, ink, true, flex = true) { select(3) }.apply { gravity = Gravity.CENTER }
                }
            }
            group(true, gap = 12) {
                label("学习地图", 22, ink, true, flex = true)
                label("入门学院 ›", 14, blue, true) { tutorial() }
            }
            val segTabs = ArrayList<TextView>(2)
            val unitListHost = LinearLayout(context).apply { orientation = 1 }
            fun renderHomeUnits(animate: Boolean) {
                segTabs.forEachIndexed { idx, tv ->
                    val on = (idx == 1) == extra
                    tv.setTextColor(if (on) Color.WHITE else sub)
                    tv.background = shape(if (on) accent else 0, 99)
                }
                unitListHost.removeAllViews()
                val visibleUnits = courses.filter { it.optBoolean("isExtension") == extra }
                unitListHost.grid2(visibleUnits, gapDp = 10) { _, u ->
                    val cards = u.arr("cards").objects()
                    val unitIconBmp = Art.getUnitArt(context, u.optInt("id"))
                    group(true, true, 11, 14, { unit(u) }) {
                        if (unitIconBmp != null) {
                            addView(
                                AvatarBadgeView(
                                    context = context,
                                    bmp = unitIconBmp,
                                    bgColor = tint,
                                    ringColor = palette.panelBorder,
                                    ringWidthDp = 1.0f,
                                    cornerRadiusDp = 14f,
                                ),
                                dp(48),
                                dp(48),
                            )
                        } else {
                            addView(Glyph(context, 0, blue).apply {
                                background = shape(tint, 16); setPadding(dp(11), dp(11), dp(11), dp(11))
                            }, dp(48), dp(48))
                        }
                        val details = LinearLayout(context).apply { orientation = 1; setPadding(dp(14), 0, 0, 0) }
                        addView(details, LinearLayout.LayoutParams(0, W, 1f))
                        val done = cards.count { user.obj("read").optBoolean(it.getString("id")) }
                        details.label("UNIT ${u.optInt("id").toString().padStart(2, '0')}  ·  $done / ${cards.size} 节", 11, sub, true)
                        details.label(u.getString("title"), 16, ink, true, 3)
                        val pct = if (cards.isEmpty()) 0 else (done * 100 / cards.size)
                        val bar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                            max = 100
                            setProgress(pct)
                            progressTintList = ColorStateList.valueOf(palette.emerald)
                            progressBackgroundTintList = ColorStateList.valueOf(tint)
                        }
                        details.addView(bar, LinearLayout.LayoutParams(F, dp(6)).apply { topMargin = dp(6) })
                        label(" ›", 22, blue, true)
                    }
                }
                if (animate) {
                    if (motion) {
                        unitListHost.animate().cancel()
                        unitListHost.alpha = 0.35f
                        unitListHost.translationY = dp(8).toFloat()
                        unitListHost.animate().alpha(1f).translationY(0f).setDuration(190L)
                            .setInterpolator(HieCurves.EASE_SOFT_GLASS).start()
                    }
                    glassFrame.invalidateBackdrop()
                }
            }
            group(true, true, 4, 4) {
                listOf("主线课程", "拓展秘境").forEachIndexed { i, t ->
                    val on = (i == 1) == extra
                    val tabView = label(t, 14, if (on) Color.WHITE else sub, true, flex = true, fill = if (on) accent else 0) {
                        if (extra != (i == 1)) {
                            extra = i == 1
                            SoundFx.play(Sfx.TICK, 0.7f)
                            renderHomeUnits(animate = true)
                        }
                    }
                    segTabs.add(tabView)
                }
            }
            addView(unitListHost, LinearLayout.LayoutParams(F, W))
            renderHomeUnits(animate = false)
        }
    }

    private fun Column.renderUnitCard(u: JSONObject) {
        val ctx = this@MainActivity
        val cards = u.arr("cards").objects()
        val unitIconBmp = Art.getUnitArt(ctx, u.optInt("id"))
        group(true, true, 10, 13, { unit(u) }) {
            if (unitIconBmp != null) {
                addView(
                    AvatarBadgeView(
                        context = ctx,
                        bmp = unitIconBmp,
                        bgColor = tint,
                        ringColor = palette.panelBorder,
                        ringWidthDp = 1.0f,
                        cornerRadiusDp = 14f,
                    ),
                    dp(46),
                    dp(46),
                )
            } else {
                addView(Glyph(ctx, 0, blue).apply {
                    background = shape(tint, 16); setPadding(dp(11), dp(11), dp(11), dp(11))
                }, dp(46), dp(46))
            }
            val details = LinearLayout(ctx).apply { orientation = 1; setPadding(dp(13), 0, 0, 0) }
            addView(details, LinearLayout.LayoutParams(0, W, 1f))
            val done = cards.count { user.obj("read").optBoolean(it.getString("id")) }
            details.label("UNIT ${u.optInt("id").toString().padStart(2, '0')}  ·  $done / ${cards.size} 节", 11, sub, true)
            details.label(u.getString("title"), 15, ink, true, 2)
            val pct = if (cards.isEmpty()) 0 else (done * 100 / cards.size)
            val bar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                setProgress(pct)
                progressTintList = ColorStateList.valueOf(palette.emerald)
                progressBackgroundTintList = ColorStateList.valueOf(tint)
            }
            details.addView(bar, LinearLayout.LayoutParams(F, dp(6)).apply { topMargin = dp(5) })
            label(" ›", 20, blue, true)
        }
    }

    private fun homeSplit(left: Column, right: Column) {
        val ctx = this@MainActivity
        // Left Pane: Framed Hero Card + 2x2 Bento Stats + Tutorial Entry
        val banner = FrameLayout(ctx).apply {
            background = shape(if (dark) 0xFF284979.toInt() else 0xFFD9F0FF.toInt(), 22, palette.panelBorder)
            clipToOutline = true
        }
        val isl = Island(ctx, dark, motion, avatar, onTick = {
            if ((leftScrollRef?.scrollY ?: 0) > 0 && effects) glassFrame.invalidateBackdrop()
        })
        activeIsland = isl
        banner.addView(isl, F, F)

        val hero = LinearLayout(ctx).apply {
            orientation = 1
            setPadding(dp(14), dp(10), dp(14), dp(12))
        }
        banner.addView(hero, F, F)
        hero.group(true, gap = 0) {
            label(" ›_ ", 14, Color.WHITE, true).apply {
                background = shape(accent, 9)
                gravity = Gravity.CENTER
                minHeight = dp(30)
            }
            label("  JavaCombat", 17, ink, true, flex = true)
            addView(
                Glyph(ctx, 5, ink).apply {
                    setPadding(dp(9), dp(9), dp(9), dp(9))
                    contentDescription = "搜索"
                    press(panel, 19, palette.panelBorder) { search() }
                },
                dp(36),
                dp(36),
            )
            label("?", 16, blue, true).apply {
                gravity = Gravity.CENTER
                contentDescription = "随身助教"
                press(panel, 19, palette.panelBorder) { openAssistant() }
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginStart = dp(5); marginEnd = dp(5) }
            }
            pic(avatar, 36) { select(4) }
        }
        val last = user.optString("nativeLesson", "u1-c1")
        val card = cardById[last]?.second
        val intro = !user.optBoolean("onboarded")
        hero.label(if (intro) "●  零基础入门 · ${user.optInt("step", 1)} / 8" else "●  上次学习", 12, ink, true, 12)
        hero.label(if (intro) "初识 Java" else card?.optString("title") ?: "学习地图", if (intro) 22 else 18, ink, true, 4).apply {
            maxWidth = (resources.displayMetrics.widthPixels * 0.24f).toInt().coerceAtLeast(dp(150))
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        hero.label(if (intro) "  开始冒险  ›  " else "  继续学习  ›  ", 13, Color.WHITE, true, 8, fill = accent) {
            if (intro) tutorial() else lessonById(last)
        }.apply { layoutParams = LinearLayout.LayoutParams(W, W).also { it.topMargin = dp(8) } }
        left.addView(banner, LinearLayout.LayoutParams(F, dp(178)))

        val progress = user.obj("progress")
        val all = progress.keys().asSequence().mapNotNull { progress.optJSONObject(it) }.toList()
        val today = if (user.optString("day") == day()) user.optInt("today") else 0
        val readiness = FsrsEngine.computeRadar(bank, progress).overallReadiness
        val stats = listOf(
            "$today" to "今日答题",
            all.count { due(it) }.toString() to "待复习",
            all.count { it.optString("status") == "mastered" }.toString() to "已掌握",
            "$readiness%" to "备考度",
        )
        left.group(card = true, gap = 10, pad = 10) {
            stats.chunked(2).forEachIndexed { rIdx, pair ->
                group(true, gap = if (rIdx == 0) 0 else 8) {
                    pair.forEachIndexed { cIdx, (v, t) ->
                        val cell = LinearLayout(ctx).apply {
                            orientation = 1
                            gravity = Gravity.CENTER
                            setPadding(dp(8), dp(8), dp(8), dp(8))
                            background = shape(palette.subtleCard, 12, palette.panelBorder)
                            attachPressSpring { motion }
                            setOnClickListener { select(3) }
                        }
                        cell.addView(TextView(ctx).apply {
                            text = v; textSize = 18f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setTextColor(ink)
                        })
                        cell.addView(TextView(ctx).apply {
                            text = t; textSize = 11f; gravity = Gravity.CENTER; setTextColor(sub)
                        })
                        addView(cell, LinearLayout.LayoutParams(0, W, 1f).apply {
                            if (cIdx == 0) marginEnd = dp(4) else marginStart = dp(4)
                        })
                    }
                }
            }
        }
        left.tile("🚀 8 步零基础启蒙学院", "单词闪卡、拼装工坊与循环实验") { tutorial() }

        // Right Pane: Header + Segmented Pill + In-Place Unit List (never tears down left Island)
        val segTabs = ArrayList<TextView>(2)
        val unitListHost = LinearLayout(ctx).apply { orientation = 1 }
        fun renderUnitList(animate: Boolean) {
            segTabs.forEachIndexed { idx, tv ->
                val on = (idx == 1) == extra
                tv.setTextColor(if (on) Color.WHITE else sub)
                tv.background = shape(if (on) accent else 0, 99)
            }
            unitListHost.removeAllViews()
            val visibleUnits = courses.filter { it.optBoolean("isExtension") == extra }
            visibleUnits.forEach { u -> unitListHost.renderUnitCard(u) }
            if (animate) {
                if (::scroll.isInitialized) scroll.smoothScrollTo(0, 0)
                SoundFx.play(Sfx.TICK, 0.7f)
                if (hapticOn) unitListHost.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                if (motion) {
                    unitListHost.animate().cancel()
                    unitListHost.alpha = 0.35f
                    unitListHost.translationY = dp(8).toFloat()
                    unitListHost.animate().alpha(1f).translationY(0f).setDuration(190L)
                        .setInterpolator(HieCurves.EASE_SOFT_GLASS).start()
                }
                glassFrame.invalidateBackdrop()
            }
        }
        right.group(true, gap = 0) {
            label("学习地图", 21, ink, true, flex = true)
            val seg = LinearLayout(ctx).apply {
                orientation = 0
                background = shape(panel, 99, palette.panelBorder)
                setPadding(dp(3), dp(3), dp(3), dp(3))
            }
            listOf("主线课程", "拓展秘境").forEachIndexed { i, t ->
                val on = (i == 1) == extra
                val tv = TextView(ctx).apply {
                    text = t; textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                    setTextColor(if (on) Color.WHITE else sub)
                    setPadding(dp(12), dp(6), dp(12), dp(6))
                    background = shape(if (on) accent else 0, 99)
                    setOnClickListener {
                        if (extra != (i == 1)) {
                            extra = i == 1
                            renderUnitList(animate = true)
                        }
                    }
                }
                segTabs.add(tv)
                seg.addView(tv)
            }
            addView(seg)
        }
        right.addView(unitListHost, LinearLayout.LayoutParams(F, W))
        renderUnitList(animate = false)
    }

    private fun search() {
        GlassSheetDialog.promptInput(
            activity = this,
            title = "搜索课程与实训",
            hint = "输入关键词，如 for / String / JDBC",
            confirmText = "搜索",
            dark = dark,
            motion = motion,
        ) { raw ->
            val word = raw.trim()
            if (word.isNotBlank()) push("home") {
                label("搜索 · $word", 22, ink, true)
                var count = 0
                courses.forEach { u ->
                    u.arr("cards").objects().forEach { c ->
                        if (c.toString().contains(word, true)) {
                            count++
                            tile(c.getString("title"), u.getString("title")) { lessonById(c.getString("id")) }
                        }
                    }
                }
                labs.filter { it.getString("title").contains(word, true) }.forEach { l ->
                    count++
                    tile(l.getString("title"), "实训 · 单元 ${l.optInt("unitId")}") { editor(l, false) }
                }
                if (count == 0) label("没有匹配的课程或实训", 15, sub, gap = 16)
            }
        }
    }

    private fun unit(u: JSONObject) {
        val uid = u.optInt("id")
        val cards = u.arr("cards").objects()
        val favSet = user.arr("favoriteCards").strings().toSet()
        val unitArena = levels.firstOrNull { it.optInt("unitId") == uid }
        val unitLab = labs.firstOrNull { it.optInt("unitId") == uid }
        val done = cards.count { user.obj("read").optBoolean(it.getString("id")) }
        val pct = if (cards.isEmpty()) 0 else (done * 100 / cards.size)

        fun Column.renderLessonsList() {
            cards.forEachIndexed { i, c ->
                val cid = c.getString("id")
                val isRead = user.obj("read").optBoolean(cid)
                val isFav = cid in favSet
                val badge = listOfNotNull(
                    if (isFav) "★ 已收藏" else null,
                    c.optString("examTag").takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                tile("${if (isRead) "✓ " else "${i + 1}. "}${c.getString("title")}", RichText.strip(c.optString("plainExplain")).take(36), badge) {
                    lessonById(cid)
                }
            }
        }

        pushSplit(
            contextKey = "home",
            leftWeight = 0.42f,
            portrait = {
                label(u.getString("title"), 24, ink, true)
                label(u.getString("summary"), 14, sub, gap = 8)
                group(true, gap = 12) {
                    if (unitArena != null) label("⚔️ 2D 战场", 13, Color.WHITE, true, flex = true, fill = palette.emerald) { editor(unitArena, true) }.apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
                    }
                    if (unitLab != null) label("🔨 代码实训", 13, Color.WHITE, true, flex = true, fill = palette.sky) { editor(unitLab, false) }.apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
                    }
                    label("🎯 单元试炼", 13, Color.WHITE, true, flex = true, fill = accent) {
                        quiz(byUnit[uid].orEmpty().shuffled(), unitId = uid)
                    }
                }
                renderLessonsList()
            },
            split = { leftCol, rightCol ->
                val ctx = this@MainActivity
                leftCol.group(card = true, gap = 0) {
                    val artBmp = Art.getUnitArt(ctx, uid)
                    group(true, gap = 0) {
                        if (artBmp != null) {
                            addView(
                                AvatarBadgeView(ctx, artBmp, tint, palette.panelBorder, 1.0f, 16f),
                                dp(54),
                                dp(54),
                            )
                        }
                        val headInfo = LinearLayout(ctx).apply { orientation = 1; setPadding(if (artBmp != null) dp(12) else 0, 0, 0, 0) }
                        headInfo.label("UNIT ${uid.toString().padStart(2, '0')}  ·  $done / ${cards.size} 节", 11, blue, true)
                        headInfo.label(u.getString("title"), 20, ink, true, 3)
                        addView(headInfo, LinearLayout.LayoutParams(0, W, 1f))
                    }
                    label(u.getString("summary"), 13, sub, gap = 10)
                    val bar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
                        max = 100
                        setProgress(pct)
                        progressTintList = ColorStateList.valueOf(palette.emerald)
                        progressBackgroundTintList = ColorStateList.valueOf(tint)
                    }
                    addView(bar, LinearLayout.LayoutParams(F, dp(7)).apply { topMargin = dp(10) })
                }
                if (unitArena != null) leftCol.button("⚔️ 进入本单元 2D 战场", palette.emerald) { editor(unitArena, true) }
                if (unitLab != null) leftCol.button("🔨 打开本单元代码实训", palette.sky) { editor(unitLab, false) }
                leftCol.button("🎯 开启本单元试炼 (${byUnit[uid].orEmpty().size} 题)", accent) {
                    quiz(byUnit[uid].orEmpty().shuffled(), unitId = uid)
                }
                rightCol.label("课程章节 (${cards.size})", 15, sub, true)
                rightCol.renderLessonsList()
            },
        )
    }

    private fun lessonById(id: String) {
        val pair = cardById[id] ?: return
        val (unit, c) = pair
        val cards = unit.arr("cards").objects()
        val curIdx = cards.indexOfFirst { it.getString("id") == id }.coerceAtLeast(0)
        user.put("nativeLesson", id)
        save()

        fun Column.buildPage1Content() {
            val plain = c.optString("plainExplain")
            if (plain.isNotBlank()) {
                addView(
                    LessonUi.plainExplainCard(this@MainActivity, plain, dark, palette),
                    LinearLayout.LayoutParams(F, W),
                )
            }
            val labView = MicroLabView.create(context, c, unit.optInt("id"), dark, motion)
            addView(labView, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(10) })
        }

        fun Column.buildPage2Content() {
            addView(LessonUi.legendCard(this@MainActivity, palette), LinearLayout.LayoutParams(F, W))
            c.arr("bullets").strings().forEachIndexed { idx, bullet ->
                addView(
                    LessonUi.bulletCard(this@MainActivity, idx + 1, bullet, dark, palette),
                    LinearLayout.LayoutParams(F, W).apply { topMargin = dp(8) },
                )
            }
            val code = c.optString("codeExample", "")
            if (code.isNotBlank() && code != "null") {
                addView(
                    LessonUi.codeExampleCard(
                        activity = this@MainActivity,
                        code = code,
                        p = palette,
                        dark = dark,
                        motion = motion,
                        onCopy = { toast("已复制示例代码", ToastKind.OK) },
                        onRun = { editor(null, false, code) },
                    ),
                    LinearLayout.LayoutParams(F, W).apply { topMargin = dp(12) },
                )
            }
            val trap = c.optString("trap")
            if (trap.isNotBlank()) {
                addView(
                    LessonUi.trapCard(this@MainActivity, trap, dark, palette),
                    LinearLayout.LayoutParams(F, W).apply { topMargin = dp(12) },
                )
            }
        }

        fun Column.buildLessonHeader(favSet: MutableSet<String>) {
            val topRow = LinearLayout(context).apply { orientation = 0; gravity = Gravity.CENTER_VERTICAL }
            val favBtn = TextView(context).apply {
                textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                setPadding(dp(12), dp(7), dp(12), dp(7))
            }
            fun syncFav() {
                val on = favSet.contains(id)
                favBtn.text = if (on) "★ 已收藏" else "☆ 收藏"
                favBtn.setTextColor(if (on) palette.amber else sub)
                favBtn.background = shape(if (on) palette.amberBg else tint, 99)
            }
            syncFav()
            favBtn.press(tint, 99) {
                if (favSet.contains(id)) favSet.remove(id) else favSet.add(id)
                user.put("favoriteCards", JSONArray(favSet.toList()))
                save()
                SoundFx.play(Sfx.GEM)
                syncFav()
                toast(if (favSet.contains(id)) "已收藏到魔典" else "已取消收藏", ToastKind.INFO)
            }
            val tocBtn = TextView(context).apply {
                text = "☰ 目录 (${curIdx + 1}/${cards.size})"; textSize = 12f; typeface = Typeface.DEFAULT_BOLD
                setTextColor(blue); setPadding(dp(12), dp(7), dp(12), dp(7))
                press(tint, 99) {
                    GlassSheetDialog.showSheet(this@MainActivity, unit.getString("title"), "共 ${cards.size} 节微课 · ${cards.size * 2} 页", dark, motion) { host, d ->
                        cards.forEachIndexed { idx, item ->
                            val cid = item.getString("id")
                            val rowBtn = TextView(this@MainActivity).apply {
                                text = "${idx + 1}. ${item.getString("title")}${if (cid == id) "  （当前）" else ""}"
                                textSize = 14f; typeface = if (cid == id) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                                setTextColor(if (cid == id) blue else ink)
                                setPadding(dp(14), dp(12), dp(14), dp(12))
                                background = shape(if (cid == id) tint else palette.subtleCard, 14)
                                setOnClickListener {
                                    d.dismissAnimated {
                                        if (cid != id) { popSilent(); lessonById(cid) }
                                    }
                                }
                            }
                            host.addView(rowBtn, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(8) })
                        }
                    }
                }
            }
            topRow.addView(tocBtn)
            topRow.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
            topRow.addView(favBtn)
            addView(topRow, LinearLayout.LayoutParams(F, W))
        }

        pushSplit(
            contextKey = "lesson",
            portrait = {
                var subPage = 0 // 0=互动示范, 1=考点精讲
                val favSet = user.arr("favoriteCards").strings().toMutableSet()
                buildLessonHeader(favSet)

                val progressHost = LinearLayout(context).apply { orientation = 1 }
                addView(progressHost, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(10) })

                val eyebrow = LinearLayout(context).apply { orientation = 0; gravity = Gravity.CENTER_VERTICAL }
                eyebrow.addView(TextView(context).apply {
                    text = "✦ ${unit.optString("title")}"
                    textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(palette.amber)
                })
                val tag = c.optString("examTag")
                if (tag.isNotBlank()) {
                    eyebrow.addView(TextView(context).apply {
                        text = tag; textSize = 10f; typeface = Typeface.DEFAULT_BOLD; setTextColor(palette.rose)
                        background = shape(palette.roseBg, 99)
                        setPadding(dp(8), dp(2), dp(8), dp(2))
                    }, LinearLayout.LayoutParams(W, W).apply { marginStart = dp(6) })
                }
                addView(eyebrow, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(10) })
                label(c.getString("title"), 22, ink, true, 5)

                val segRow = group(true, true, 12, 4) {}
                val pageBox = LinearLayout(context).apply { orientation = 1 }
                addView(pageBox, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(12) })
                val footerHost = LinearLayout(context).apply { orientation = 1 }

                val qs = byKpId[id].orEmpty()
                if (qs.isNotEmpty()) button("配套练习 · ${qs.size} 题", palette.emerald) { quiz(qs, unitId = unit.optInt("id")) }
                addView(footerHost, LinearLayout.LayoutParams(F, W))

                lateinit var renderSubPage: () -> Unit
                renderSubPage = {
                    val totalPages = (cards.size * 2).coerceAtLeast(1)
                    val frac = (curIdx * 2 + subPage + 1).toFloat() / totalPages.toFloat()
                    progressHost.removeAllViews()
                    progressHost.addView(LessonUi.progressBar(this@MainActivity, frac, palette), LinearLayout.LayoutParams(F, dp(4)))

                    segRow.removeAllViews()
                    listOf("第 1 页 · 互动示范", "第 2 页 · 考点精讲").forEachIndexed { idx, txt ->
                        val on = idx == subPage
                        segRow.label(txt, 13, if (on) Color.WHITE else sub, true, flex = true, fill = if (on) accent else 0) {
                            if (subPage != idx) {
                                subPage = idx
                                SoundFx.play(Sfx.PAGE_TURN)
                                renderSubPage()
                                scroll.smoothScrollTo(0, 0)
                            }
                        }
                    }
                    pageBox.removeAllViews()
                    if (subPage == 0) pageBox.buildPage1Content() else pageBox.buildPage2Content()
                    if (motion) pageBox.animateStaggerEntrance(true, 6)

                    footerHost.removeAllViews()
                    footerHost.addView(
                        LessonUi.paginationFooter(
                            activity = this@MainActivity,
                            cardIdx = curIdx,
                            totalCards = cards.size,
                            subPage = subPage,
                            p = palette,
                            motion = motion,
                            onPrev = {
                                SoundFx.play(Sfx.PAGE_TURN)
                                if (subPage == 1) {
                                    subPage = 0
                                    renderSubPage()
                                    scroll.smoothScrollTo(0, 0)
                                } else if (curIdx > 0) {
                                    popSilent()
                                    lessonById(cards[curIdx - 1].getString("id"))
                                }
                            },
                            onJumpSub = { target ->
                                if (subPage != target) {
                                    subPage = target
                                    SoundFx.play(Sfx.PAGE_TURN)
                                    renderSubPage()
                                    scroll.smoothScrollTo(0, 0)
                                }
                            },
                            onNext = {
                                SoundFx.play(Sfx.PAGE_TURN)
                                if (subPage == 0) {
                                    subPage = 1
                                    renderSubPage()
                                    scroll.smoothScrollTo(0, 0)
                                } else {
                                    if (!user.obj("read").optBoolean(id)) { user.obj("read").put(id, true); xp(10) }
                                    if (curIdx < cards.lastIndex) {
                                        popSilent()
                                        lessonById(cards[curIdx + 1].getString("id"))
                                    } else {
                                        toast("已完成本节学习 +10 XP", ToastKind.OK)
                                        back()
                                    }
                                }
                            },
                        ),
                        LinearLayout.LayoutParams(F, W),
                    )
                }
                renderSubPage()
            },
            split = { leftCol, rightCol ->
                val favSet = user.arr("favoriteCards").strings().toMutableSet()
                leftCol.buildLessonHeader(favSet)
                val frac = (curIdx + 1).toFloat() / cards.size.coerceAtLeast(1).toFloat()
                leftCol.addView(LessonUi.progressBar(this@MainActivity, frac, palette), LinearLayout.LayoutParams(F, dp(4)).apply { topMargin = dp(8) })
                leftCol.label("✦ ${unit.optString("title")} · 双页摊开模式", 11.5f.toInt(), palette.amber, true, 8)
                leftCol.label(c.getString("title"), 20, ink, true, 3)
                leftCol.addView(View(this@MainActivity), LinearLayout.LayoutParams(1, dp(8)))
                leftCol.buildPage1Content()

                rightCol.buildPage2Content()
                val qs = byKpId[id].orEmpty()
                if (qs.isNotEmpty()) rightCol.button("配套练习 · ${qs.size} 题", palette.emerald) { quiz(qs, unitId = unit.optInt("id")) }
                val nav = LinearLayout(this@MainActivity).apply { orientation = 0; setPadding(0, dp(12), 0, 0) }
                nav.addView(TextView(this@MainActivity).apply {
                    text = "‹ 上一节"; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                    minHeight = dp(44); setTextColor(if (curIdx > 0) blue else sub); alpha = if (curIdx > 0) 1f else 0.4f
                    background = shape(tint, 99)
                    if (curIdx > 0) {
                        attachPressSpring { motion }
                        setOnClickListener { SoundFx.play(Sfx.PAGE_TURN); popSilent(); lessonById(cards[curIdx - 1].getString("id")) }
                    }
                }, LinearLayout.LayoutParams(0, W, 1f).apply { marginEnd = dp(6) })
                nav.addView(TextView(this@MainActivity).apply {
                    text = if (curIdx < cards.lastIndex) "完成并下一节 ›" else "完成本节 ✓"
                    textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                    minHeight = dp(44); setTextColor(Color.WHITE)
                    background = shape(if (curIdx < cards.lastIndex) accent else palette.emerald, 99)
                    attachPressSpring { motion }
                    setOnClickListener {
                        SoundFx.play(Sfx.PAGE_TURN)
                        if (!user.obj("read").optBoolean(id)) { user.obj("read").put(id, true); xp(10) }
                        if (curIdx < cards.lastIndex) { popSilent(); lessonById(cards[curIdx + 1].getString("id")) }
                        else { toast("已完成本节学习 +10 XP", ToastKind.OK); back() }
                    }
                }, LinearLayout.LayoutParams(0, W, 1.3f).apply { marginStart = dp(6) })
                rightCol.addView(nav, LinearLayout.LayoutParams(F, W))
            },
        )
    }

    private fun tutorial() = push("tutorial") {
        val view = TutorialEngine.create(
            activity = this@MainActivity,
            dark = dark,
            motion = motion,
            user = user,
            isLandscape = isLandscape,
            onSave = { save() },
            onGraduate = {
                if (!user.optBoolean("onboarded")) xp(40)
                user.put("onboarded", true).put("step", 1)
                saveNow()
                celebrationOverlay.burst("入门学院毕业！", "+40 XP · 开启第一关", palette.emerald, isLevelUp = false, dark = dark, motion = motion)
            },
            onLaunchArena1 = {
                levels.firstOrNull { it.optString("id") == "arena-1-1" }?.let { popSilent(); editor(it, true) } ?: back()
            },
            onToast = { msg, kind -> toast(msg, kind) },
            onCelebrate = { title, subText ->
                celebrationOverlay.burst(title, subText, palette.emerald, isLevelUp = false, dark = dark, motion = motion)
            },
        )
        addView(view, LinearLayout.LayoutParams(F, W))
    }

    // ==================== TAB 4: 我的 (PROFILE & SETTINGS) ====================

    private fun Column.buildProfileHero() {
        val ctx = this@MainActivity
        group(card = true) {
            group(true, gap = 0) {
                pic(avatar, 76)
                val curXp = user.optInt("xp")
                label("   ${user.optString("name", "见习魔导士")}\n   Lv. ${levelForXp(curXp)}  ·  $curXp XP", 17, ink, true, flex = true) {
                    GlassSheetDialog.promptInput(
                        activity = ctx,
                        title = "修改昵称",
                        initial = user.optString("name", "见习魔导士"),
                        hint = "最多 16 个字符",
                        confirmText = "保存",
                        dark = dark,
                        motion = motion,
                    ) { v ->
                        user.put("name", v.trim().take(16).ifBlank { "见习魔导士" })
                        save(); refresh()
                    }
                }
            }
            val activeHero = Art.heroProfile(avatar)
            label("切换出战角色（当前：${activeHero.name} · ${activeHero.title}）", 12, sub, true, 14)
            Art.SELECTABLE_HEROES.chunked(3).forEach { row ->
                group(true, gap = 8) {
                    row.forEachIndexed { idx, hero ->
                        val selected = hero.file == avatar
                        val card = LinearLayout(ctx).apply {
                            orientation = 1
                            gravity = Gravity.CENTER_HORIZONTAL
                            setPadding(dp(8), dp(10), dp(8), dp(9))
                            val bg = if (selected) (0x24 shl 24) or (hero.accent and 0x00FFFFFF) else palette.subtleCard
                            val bd = if (selected) hero.accent else palette.panelBorder
                            background = shape(bg, 16, bd)
                            attachPressSpring { motion }
                            setOnClickListener {
                                if (!selected) {
                                    user.put("avatar", hero.file)
                                    save()
                                    SoundFx.play(Sfx.GEM, 0.75f)
                                    if (hapticOn) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                    toast("已切换为 ${hero.name}", ToastKind.OK)
                                    refresh()
                                }
                            }
                        }
                        card.addView(
                            AvatarBadgeView(
                                context = ctx,
                                bmp = Art.getAvatar(ctx, hero.file),
                                bgColor = if (dark) 0xFF101B2E.toInt() else Color.WHITE,
                                ringColor = if (selected) hero.accent else palette.panelBorder,
                                ringWidthDp = if (selected) 2.4f else 1.1f,
                                cornerRadiusDp = -1f,
                            ),
                            LinearLayout.LayoutParams(dp(56), dp(56)),
                        )
                        card.addView(TextView(ctx).apply {
                            text = if (selected) "✓ ${hero.name}" else hero.name
                            textSize = 12f
                            typeface = Typeface.DEFAULT_BOLD
                            gravity = Gravity.CENTER
                            setTextColor(if (selected) hero.accent else ink)
                            maxLines = 1
                            setPadding(0, dp(6), 0, 0)
                        })
                        card.addView(TextView(ctx).apply {
                            text = hero.title
                            textSize = 10f
                            gravity = Gravity.CENTER
                            setTextColor(sub)
                            maxLines = 1
                        })
                        addView(card, LinearLayout.LayoutParams(0, W, 1f).apply {
                            if (idx > 0) marginStart = dp(8)
                        })
                    }
                }
            }
        }
    }

    private fun Column.buildProfileSettings() {
        val ctx = this@MainActivity
        label("外观与反馈", 19, ink, true, if (isLandscape) 6 else 20)
        group(true, true, 10, 5) {
            listOf("light" to "浅色", "dark" to "深色", "auto" to "跟随系统").forEach { (k, t) ->
                val on = user.optString("mode", "auto") == k
                label(t, 14, if (on) Color.WHITE else sub, true, flex = true, fill = if (on) accent else 0) {
                    if (!on) { user.put("mode", k); save(); refresh(fade = true) }
                }
            }
        }
        label("屏幕视界", 13, sub, true, 12)
        group(true, true, 6, 5) {
            val curOrient = user.optString("orientationMode", "portrait")
            listOf("portrait" to "📱 竖屏", "landscape" to "🖥 横屏", "auto" to "🔄 跟随旋转").forEach { (k, t) ->
                val on = curOrient == k
                label(t, 13, if (on) Color.WHITE else sub, true, flex = true, fill = if (on) palette.emerald else 0) {
                    if (!on) {
                        user.put("orientationMode", k)
                        saveNow()
                        applyOrientationPreference()
                        toast("已切换为${t.substringAfter(" ")}模式", ToastKind.OK)
                        refresh(fade = true)
                    }
                }
            }
        }
        label("横屏悬浮底栏", 13, sub, true, 10)
        group(true, true, 6, 5) {
            val curDock = user.optString("landscapeDock", "bottom")
            listOf("bottom" to "▬ 底部居中", "side" to "▮ 侧边竖排").forEach { (k, t) ->
                val on = curDock == k
                label(t, 13, if (on) Color.WHITE else sub, true, flex = true, fill = if (on) accent else 0) {
                    if (!on) {
                        user.put("landscapeDock", k)
                        saveNow()
                        insets()
                        toast(if (k == "side") "已启用侧边竖排（仅横屏生效，常驻不隐藏）" else "横屏底栏已切换为底部居中", ToastKind.OK)
                        refresh(fade = true)
                    }
                }
            }
        }
        label("动画曲线风格", 13, sub, true, 12)
        group(true, true, 6, 5) {
            val curCurve = user.optString("animCurve", "scurve")
            listOf("scurve" to "⚡ 极速 S 曲线", "classic" to "🌊 经典弹簧").forEach { (k, t) ->
                val on = curCurve == k
                label(t, 13, if (on) Color.WHITE else sub, true, flex = true, fill = if (on) accent else 0) {
                    if (!on) {
                        user.put("animCurve", k)
                        MotionConfig.useSCurve = (k != "classic")
                        if (::glassFrame.isInitialized) glassFrame.morphController.useSCurveStyle = MotionConfig.useSCurve
                        saveNow()
                        toast(if (k == "scurve") "已切换为高张力 S 曲线 · 极速动态模糊" else "已切换为经典 HyperOS 物理弹簧曲线", ToastKind.OK)
                        refresh()
                    }
                }
            }
        }
        group(card = true, gap = 10) {
            val curSpeedPct = user.optInt("animSpeedPct", 100).coerceIn(50, 200)
            val headerRow = LinearLayout(ctx).apply {
                orientation = 0
                gravity = Gravity.CENTER_VERTICAL
            }
            headerRow.addView(TextView(ctx).apply {
                text = "动画曲线速度"
                textSize = 14.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(ink)
            }, LinearLayout.LayoutParams(0, W, 1f))
            val speedBadge = TextView(ctx).apply {
                text = String.format("%.1f×", curSpeedPct / 100f)
                textSize = 12.5f
                typeface = Typeface.MONOSPACE
                setTextColor(accent)
                setPadding(dp(9), dp(3), dp(9), dp(3))
                background = shape(tint, 99)
            }
            headerRow.addView(speedBadge)
            if (curSpeedPct != 100) {
                headerRow.addView(TextView(ctx).apply {
                    text = "重置"
                    textSize = 11.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(sub)
                    setPadding(dp(8), dp(3), dp(8), dp(3))
                    background = shape(palette.panel, 99, palette.panelBorder)
                    setOnClickListener {
                        user.put("animSpeedPct", 100)
                        MotionConfig.speedPct = 100
                        if (::glassFrame.isInitialized) glassFrame.morphController.speedFactor = 1.0f
                        saveNow()
                        SoundFx.play(Sfx.TICK)
                        refresh()
                    }
                }, LinearLayout.LayoutParams(W, W).apply { marginStart = dp(6) })
            }
            addView(headerRow, LinearLayout.LayoutParams(F, W))
            addView(TextView(ctx).apply {
                text = "0.5× 慢放赏析 · 1.0× 标准 · 2.0× 极速跟手（实时生效）"
                textSize = 11.5f
                setTextColor(sub)
                setPadding(0, dp(2), 0, 0)
            }, LinearLayout.LayoutParams(F, W))
            addView(
                LiquidGlassSlider(
                    context = ctx,
                    minVal = 50,
                    maxVal = 200,
                    initialVal = curSpeedPct,
                    step = 10,
                    dark = dark,
                    motion = motion,
                    haptic = hapticOn,
                    showTicks = true,
                    showFloatingBubble = true,
                    valueFormatter = { v -> String.format("%.1f×", v / 100f) },
                    onValueChanged = { v ->
                        user.put("animSpeedPct", v)
                        MotionConfig.speedPct = v
                        if (::glassFrame.isInitialized) glassFrame.morphController.speedFactor = MotionConfig.speedFactor
                        speedBadge.text = String.format("%.1f×", v / 100f)
                        save()
                    },
                ),
                LinearLayout.LayoutParams(F, dp(76)).apply { topMargin = dp(2) },
            )
        }
        group(card = true) {
            listOf("motion" to "动态场景与转场", "effects" to "渐进模糊与玻璃底栏", "haptic" to "触感反馈", "sound" to "游戏音效").forEach { (k, t) ->
                if (k == "effects" && Build.VERSION.SDK_INT < 31) return@forEach
                val sw = Switch(ctx).apply {
                    text = t
                    textSize = 15.5f
                    setTextColor(ink)
                    minHeight = dp(52)
                    isChecked = user.optBoolean(k, true)
                    setOnCheckedChangeListener { _, value ->
                        user.put(k, value)
                        if (k == "sound") SoundFx.enabled = value
                        save(); refresh()
                    }
                }
                addView(sw, F, W)
            }
        }
        label("学习助手", 19, ink, true, 20)
        tile("零基础随身助教 · 31 条词典", "搜索符号/关键字与本页指引") { openAssistant() }
        tile("8 步零基础启蒙学院", "单词闪卡、拼装工坊与循环实验") { tutorial() }
        tile("重看视界引导页", "重新预览竖屏 / 横屏沉浸模式") { showOrientationOnboarding() }
        val savedCrash = CrashLog.read(ctx)
        if (savedCrash.isNotBlank()) {
            tile("🩺 最近错误诊断日志", "点此查看或复制堆栈，方便定位设备问题", "有记录") {
                GlassSheetDialog.showSheet(ctx, "错误诊断日志", "仅保存在本机，可一键复制反馈", dark, motion) { host, d ->
                    val logView = TextView(ctx).apply {
                        text = CrashLog.read(ctx).ifBlank { "暂无错误记录" }
                        textSize = 11f
                        typeface = Typeface.MONOSPACE
                        setTextColor(palette.codeText)
                        setTextIsSelectable(true)
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                        background = shape(palette.codeBg, 14, palette.codeBorder)
                    }
                    host.addView(HorizontalScrollView(ctx).apply {
                        isHorizontalScrollBarEnabled = false
                        addView(logView)
                    }, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(6) })
                    val btnRow = LinearLayout(ctx).apply { orientation = 0 }
                    val copyBtn = TextView(ctx).apply {
                        text = "复制日志"; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                        setTextColor(Color.WHITE); background = shape(accent, 99); minHeight = dp(44)
                        setOnClickListener {
                            val cm = getSystemService(ClipboardManager::class.java)
                            cm?.setPrimaryClip(ClipData.newPlainText("JavaCombat Crash Log", CrashLog.read(ctx)))
                            SoundFx.play(Sfx.TICK)
                            toast("已复制错误日志", ToastKind.OK)
                        }
                    }
                    val clearBtn = TextView(ctx).apply {
                        text = "清除日志"; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                        setTextColor(palette.rose); background = shape(palette.roseBg, 99); minHeight = dp(44)
                        setOnClickListener {
                            CrashLog.clear(ctx)
                            toast("已清除错误日志", ToastKind.INFO)
                            d.dismissAnimated { refresh() }
                        }
                    }
                    btnRow.addView(copyBtn, LinearLayout.LayoutParams(0, W, 1f).apply { marginEnd = dp(8) })
                    btnRow.addView(clearBtn, LinearLayout.LayoutParams(0, W, 1f))
                    host.addView(btnRow, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(12) })
                }
            }
        }
        tile("JavaCombat  1.1.0-fix 正式版", "开源许可 · HIE v1.3.0 一镜到底与动态模糊引擎") {
            push("profile") {
                label("开源许可与离线数据", 22, ink, true)
                group(card = true) {
                    label(assets.open("NOTICE.txt").bufferedReader().use { it.readText() }, 13, sub).setTextIsSelectable(true)
                }
            }
        }
    }

    private fun Column.profile() {
        label("我的", 28, ink, true, 12)
        buildProfileHero()
        buildProfileSettings()
    }

    private fun profileSplit(left: Column, right: Column) {
        left.label("我的", 24, ink, true, 4)
        left.buildProfileHero()
        right.buildProfileSettings()
    }

    // ==================== TAB 3: 复习 / 封印魔典 / 模考高塔 ====================

    private fun day() = SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(Date())
    private fun due(p: JSONObject?) = p != null && (p.optString("status") == "review" || p.optLong("next_review_at") <= System.currentTimeMillis())

    private fun buildReviewLeft(target: Column, compactTitle: Boolean) {
        val progress = user.obj("progress")
        val pending = bank.filter { due(progress.optJSONObject(it.getString("id"))) }
        val radar = FsrsEngine.computeRadar(bank, progress)

        val examCount = papers.count { it.optString("kind") == "exam" }
        target.label("魔典与复习", if (compactTitle) 22 else 27, ink, true, if (compactTitle) 4 else 10)
        target.group(card = true, gap = 8, pad = 14) {
            group(true, gap = 0) {
                label("待复习 ${pending.size} 题  ·  备考度 ${radar.overallReadiness}%", if (compactTitle) 14 else 16, ink, true, flex = true)
                label("清空", 12, palette.rose, true, fill = palette.roseBg) {
                    GlassSheetDialog.confirm(
                        activity = this@MainActivity,
                        title = "确认清空封印魔典？",
                        body = "将会清空：待复习错题队列与各题的错误统计。\n\n将会保留：XP 等级、2D 战场通关、实训进度、已收藏考点与收藏题目。",
                        confirmText = "确认清空",
                        danger = true,
                        dark = dark,
                        motion = motion,
                    ) {
                        val keys = progress.keys().asSequence().toList()
                        for (k in keys) progress.remove(k)
                        save()
                        SoundFx.play(Sfx.CLEAR)
                        toast("已清空错题队列（XP 与收藏已保留）", ToastKind.OK)
                        refresh()
                    }
                }
            }
            group(true, gap = 10) {
                label(
                    if (pending.isEmpty()) "🎲 随机练 20 题" else "⚔️ 错题突击 (${pending.size} 题)",
                    14,
                    Color.WHITE,
                    true,
                    flex = true,
                    fill = if (pending.isEmpty()) accent else palette.rose,
                ) {
                    quiz(pending.ifEmpty { bank.shuffled().take(20) }, unitId = 0)
                }
                label(
                    "📝 ${examCount} 套模拟卷",
                    13,
                    Color.WHITE,
                    true,
                    fill = palette.amber,
                ) {
                    if (reviewSubTab != 2) {
                        reviewSubTab = 2
                        refresh()
                    } else {
                        toast("已在下方展开全部 $examCount 套模拟卷", ToastKind.INFO)
                    }
                }.apply {
                    (layoutParams as? LinearLayout.LayoutParams)?.marginStart = dp(8)
                }
            }
        }
    }

    private fun buildReviewHeatmap(target: Column) {
        val progress = user.obj("progress")
        val radar = FsrsEngine.computeRadar(bank, progress)
        target.addView(
            RadarHeatmapView.create(this@MainActivity, radar, dark, motion) { uid, tp ->
                val slice = bank.filter { it.optInt("unitId") == uid && it.optString("type") == tp }.shuffled()
                if (slice.isEmpty()) toast("该格子暂无题目", ToastKind.INFO)
                else quiz(slice, unitId = uid)
            },
            LinearLayout.LayoutParams(F, W).apply { topMargin = dp(14) },
        )
    }

    private fun Column.renderAllOptions(q: JSONObject, gapDp: Int = 6) {
        val opts = q.optJSONArray("options") ?: return
        if (opts.length() == 0) return
        val rightKey = q.optString("answer").trim().uppercase()
        for (i in 0 until opts.length()) {
            val o = opts.optJSONObject(i) ?: continue
            val k = o.optString("key")
            val isRight = k.trim().uppercase() == rightKey
            group(true, gap = if (i == 0) gapDp else 4, pad = 9) {
                background = shape(if (isRight) palette.emeraldBg else tint, 12, if (isRight) palette.emerald else 0)
                label(k, 12, if (isRight) Color.WHITE else sub, true).apply {
                    background = shape(if (isRight) palette.emerald else palette.panelBorder, 8)
                    setPadding(dp(7), dp(2), dp(7), dp(2))
                    layoutParams = LinearLayout.LayoutParams(W, W).apply { marginEnd = dp(8) }
                }
                label(o.optString("text"), 12, if (isRight) palette.emerald else ink, isRight, flex = true)
                if (isRight) {
                    label("✓ 正确", 11, palette.emerald, true).apply {
                        layoutParams = LinearLayout.LayoutParams(W, W).apply { marginStart = dp(6) }
                    }
                }
            }
        }
    }

    private fun formatQuestionAnswer(q: JSONObject): String {
        val type = q.optString("type")
        if (type == "tf") return if (q.optBoolean("answer")) "正确 (√)" else "错误 (×)"
        val raw = q.optString("answer")
        if (type == "mcq" || type == "bug_hunt") {
            val matched = q.arr("options").objects().firstOrNull { it.optString("key").equals(raw, ignoreCase = true) }
            if (matched != null) return "${matched.optString("key")} · ${matched.optString("text")}"
        }
        return raw
    }

    private fun buildReviewRight(target: Column, topGapDp: Int) {
        val ctx = this@MainActivity
        val progress = user.obj("progress")
        val pending = bank.filter { due(progress.optJSONObject(it.getString("id"))) }

        val tabNames = listOf("错题队列", "错题考点", "模考高塔", "收藏", "考前速查", "专项")
        val tabScroll = HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false }
        val tabRow = LinearLayout(ctx).apply { orientation = 0 }
        tabScroll.addView(tabRow)
        target.addView(tabScroll, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(topGapDp) })
        val subHost = LinearLayout(ctx).apply { orientation = 1 }
        target.addView(subHost, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(8) })

        lateinit var renderSub: () -> Unit
        renderSub = {
            tabRow.removeAllViews()
            tabNames.forEachIndexed { idx, name ->
                val on = idx == reviewSubTab
                val b = TextView(ctx).apply {
                    text = name; textSize = 13f; typeface = Typeface.DEFAULT_BOLD
                    setTextColor(if (on) Color.WHITE else sub)
                    setPadding(dp(14), dp(8), dp(14), dp(8))
                    background = shape(if (on) accent else tint, 99)
                    attachPressSpring { motion }
                    setOnClickListener {
                        if (reviewSubTab != idx) { reviewSubTab = idx; SoundFx.play(Sfx.TICK); renderSub() }
                    }
                }
                tabRow.addView(b, LinearLayout.LayoutParams(W, W).apply { if (idx > 0) marginStart = dp(6) })
            }
            subHost.removeAllViews()
            when (reviewSubTab) {
                0 -> {
                    if (pending.isEmpty()) subHost.label("🎉 暂无待复习错题，点上方「12 套模拟卷」或去圣殿挑战吧！", 14, sub, gap = 14)
                    else pending.take(40).forEach { q ->
                        val p = progress.optJSONObject(q.getString("id"))
                        val ansText = formatQuestionAnswer(q)
                        val exp = q.optString("explanation")
                        subHost.group(card = true, gap = 10, pad = 14, click = {
                            quiz(listOf(q), unitId = q.optInt("unitId"))
                        }) {
                            group(true, gap = 0) {
                                label(FsrsEngine.TYPE_LABELS[q.optString("type")] ?: q.optString("type"), 11, palette.rose, true).apply {
                                    background = shape(palette.roseBg, 99); setPadding(dp(8), dp(3), dp(8), dp(3))
                                    layoutParams = LinearLayout.LayoutParams(W, W).apply { marginEnd = dp(6) }
                                }
                                label("单元 ${q.optInt("unitId")} · 错 ${p?.optInt("wrong_count") ?: 0} 次", 12, sub, flex = true)
                                label("重刷 ›", 12, blue, true)
                            }
                            label(q.optString("stem"), 14, ink, true, 6)
                            renderAllOptions(q, gapDp = 6)
                            label("正确答案：$ansText", 12, palette.emerald, true, 6)
                            if (exp.isNotBlank()) {
                                label(RichText.render("💡 本题解析：$exp", dark, resources.displayMetrics.density), 12, sub, gap = 4)
                            }
                        }
                    }
                }
                1 -> {
                    val wrongKps = FsrsEngine.computeWrongKps(user, bank, courses)
                    if (wrongKps.isEmpty()) subHost.label("🎉 目前还没有错题知识点！", 14, sub, gap = 14)
                    else wrongKps.forEachIndexed { idx, wkp ->
                        val badgeCol = when (idx) { 0 -> palette.rose; 1 -> 0xFFF97316.toInt(); 2 -> palette.amber; else -> blue }
                        subHost.group(card = true, gap = 10) {
                            group(true, gap = 0) {
                                label("TOP ${idx + 1}", 11, Color.WHITE, true).apply {
                                    background = shape(badgeCol, 99); setPadding(dp(8), dp(3), dp(8), dp(3))
                                    layoutParams = LinearLayout.LayoutParams(W, W).apply { marginEnd = dp(8) }
                                }
                                label("错 ${wkp.totalWrongCount} 次 · ${wkp.questions.size} 题", 12, palette.rose, true, flex = true)
                                label("刷本单元 ›", 12, blue, true) { quiz(byUnit[wkp.unitId].orEmpty().shuffled(), unitId = wkp.unitId) }
                            }
                            label(wkp.card.getString("title"), 16, ink, true, 6)
                            val plain = wkp.card.optString("plainExplain")
                            if (plain.isNotBlank()) {
                                label("📖 $plain", 12, blue, gap = 4)
                            }
                            wkp.card.arr("bullets").strings().take(2).forEach {
                                label(RichText.render("• $it", dark, resources.displayMetrics.density), 13, ink, gap = 4)
                            }
                            val trap = wkp.card.optString("trap")
                            if (trap.isNotBlank()) label(RichText.render("⚠ $trap", dark, resources.displayMetrics.density), 12, palette.rose, gap = 6)

                            // Per-question specific explanations under this knowledge point
                            label("涉及错题与逐题解析（${wkp.questions.size} 题）", 12, palette.amber, true, 10)
                            wkp.questions.take(6).forEach { (wq, wc) ->
                                val qAns = formatQuestionAnswer(wq)
                                val qExp = wq.optString("explanation")
                                group(card = false, gap = 6, pad = 10, click = {
                                    quiz(listOf(wq), unitId = wq.optInt("unitId"))
                                }) {
                                    background = shape(tint, 14)
                                    label("• ${wq.optString("stem")}  (错 ${wc} 次)", 12, ink, true)
                                    renderAllOptions(wq, gapDp = 5)
                                    label("正确答案：$qAns", 11, palette.emerald, true, 4)
                                    if (qExp.isNotBlank()) {
                                        label(RichText.render("💡 $qExp", dark, resources.displayMetrics.density), 12, sub, gap = 3)
                                    }
                                }
                            }
                            label("查看完整微课卡 ›", 12, blue, true, 8) { lessonById(wkp.kpId) }
                        }
                    }
                }
                2 -> {
                    val bestMap = mutableMapOf<String, Int>()
                    user.arr("exams").objects().forEach { e ->
                        val pid = e.optString("id")
                        val sc = e.optInt("score")
                        bestMap[pid] = maxOf(bestMap[pid] ?: -1, sc)
                    }
                    val examPapers = papers.filter { it.optString("kind") == "exam" }
                    val unitTests = papers.filter { it.optString("kind") == "unit_test" }
                    subHost.label("综合模拟真题卷（${examPapers.size} 套）", 15, palette.amber, true, 6)
                    examPapers.forEach { p ->
                        val pid = p.getString("id")
                        val best = bestMap[pid]
                        val desc = "${p.arr("questionIds").length()} 题 · ${p.optInt("durationMinutes", 90)} 分钟" + (if (best != null && best >= 0) " · 最高 $best%" else "")
                        subHost.tile(p.optString("title"), desc, if (p.optBoolean("hasImages")) "含原图" else "") {
                            startExamPaper(p)
                        }
                    }
                    subHost.label("教材单元测试卷（${unitTests.size} 份）", 15, palette.emerald, true, 14)
                    unitTests.forEach { p ->
                        val pid = p.getString("id")
                        val best = bestMap[pid]
                        val desc = "${p.arr("questionIds").length()} 题 · ${p.optInt("durationMinutes", 45)} 分钟" + (if (best != null && best >= 0) " · 最高 $best%" else "")
                        subHost.tile(p.optString("title"), desc) { startExamPaper(p) }
                    }
                }
                3 -> {
                    val favCards = user.arr("favoriteCards").strings().mapNotNull { cardById[it] }
                    val favQs = user.arr("favorite").strings().mapNotNull { byId[it] }
                    subHost.label("收藏的易混微课 (${favCards.size})", 15, palette.amber, true, 6)
                    if (favCards.isEmpty()) subHost.label("在微课右上角点 ☆ 收藏即可汇总到这里。", 13, sub, gap = 4)
                    else favCards.forEach { (u, c) ->
                        subHost.tile(c.getString("title"), u.getString("title")) { lessonById(c.getString("id")) }
                    }
                    subHost.label("收藏的题目 (${favQs.size})", 15, blue, true, 14)
                    if (favQs.isEmpty()) subHost.label("在刷题右上角点 ☆ 收藏即可汇总到这里。", 13, sub, gap = 4)
                    else subHost.tile("刷全部收藏题目", "${favQs.size} 题") { quiz(favQs, unitId = 0) }
                }
                4 -> {
                    FsrsEngine.EXAM_PITFALLS.forEachIndexed { idx, txt ->
                        subHost.group(card = true, gap = 8, pad = 12) {
                            label("${idx + 1}.  $txt", 13.5f.toInt(), ink)
                        }
                    }
                }
                else -> {
                    subHost.tile("顺序刷全部题库", "${bank.size} 题") { quiz(bank, unitId = 0) }
                    subHost.tile("精简去重刷题（按变体去重）", "${uniqueBank.size} 题") { quiz(uniqueBank.shuffled(), unitId = 0) }
                    bank.groupBy { it.optString("type") }.forEach { (k, qs) ->
                        subHost.tile(FsrsEngine.TYPE_LABELS[k] ?: k, "${qs.size} 题") { quiz(qs.shuffled(), unitId = 0) }
                    }
                }
            }
        }
        renderSub()
    }

    private fun Column.review() {
        buildReviewLeft(this, compactTitle = false)
        buildReviewRight(this, topGapDp = 12)
        buildReviewHeatmap(this)
    }

    private fun reviewSplit(left: Column, right: Column) {
        buildReviewLeft(left, compactTitle = true)
        buildReviewHeatmap(left)
        buildReviewRight(right, topGapDp = 2)
    }

    private fun startExamPaper(paper: JSONObject) {
        val pid = paper.getString("id")
        val qs = paper.arr("questionIds").strings().mapNotNull { byId[it] }
        if (qs.isEmpty()) { toast("试卷暂无题目", ToastKind.WARN); return }
        val durationMin = paper.optInt("durationMinutes", 90)
        val draft = user.obj("nativePapers").obj(pid)
        val expires = draft.optLong("expires", System.currentTimeMillis() + durationMin * 60_000L)
        draft.put("expires", expires)
        val ansObj = draft.obj("answers")
        save()

        var pos = draft.optInt("position").coerceIn(qs.indices)
        var reportMode = false
        var reportScore = 0
        var reportRight = 0
        val reportRows = mutableListOf<Triple<Int, Boolean, String>>()

        fun gradeQ(q: JSONObject, raw: String): Boolean {
            fun norm(t: String) = Normalizer.normalize(t, Normalizer.Form.NFKC).lowercase().filterNot { it.isWhitespace() }
            val a = norm(raw)
            if (a.isEmpty() || q.optString("type") == "coding") return false
            if (q.optString("type") == "tf") {
                val exp = q.optBoolean("answer")
                return if (exp) a in listOf("t", "true", "正确", "√") else a in listOf("f", "false", "错误", "×")
            }
            if (q.optString("type") == "short_answer") {
                return q.arr("keywords").strings().count { a.contains(norm(it)) } >= 2
            }
            return (listOf(q.optString("answer")) + q.arr("acceptedAnswers").strings()).any { norm(it) == a }
        }

        fun buildExam(leftHost: Column, rightHost: Column, splitMode: Boolean) {
            val ctx = this@MainActivity
            val timerBar = leftHost.group(true, true, 0, 10) {}
            val timerLabel = TextView(ctx).apply { textSize = 13f; typeface = Typeface.DEFAULT_BOLD; setTextColor(palette.amber) }
            timerBar.addView(timerLabel, LinearLayout.LayoutParams(0, W, 1f))
            val sheetBtn = if (!splitMode) TextView(ctx).apply {
                text = "答题卡"; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setTextColor(blue)
                setPadding(dp(10), dp(6), dp(10), dp(6))
                background = shape(tint, 99)
            }.also { timerBar.addView(it) } else null

            val sheetHost = if (splitMode) LinearLayout(ctx).apply { orientation = 1 }.also {
                leftHost.addView(it, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(10) })
            } else null

            val bodyHost = LinearLayout(ctx).apply { orientation = 1 }
            rightHost.addView(bodyHost, LinearLayout.LayoutParams(F, W).apply { if (!splitMode) topMargin = dp(10) })

            lateinit var renderExam: () -> Unit

            fun submitPaper() {
                if (reportMode) return
                reportRows.clear()
                var totalAuto = 0
                var rightAuto = 0
                qs.forEachIndexed { idx, q ->
                    val qid = q.getString("id")
                    val t = q.optString("type")
                    val userAns = ansObj.optString(qid)
                    if (t == "coding") {
                        reportRows.add(Triple(idx + 1, userAns == "done", "编程题 · 请对照 Forge 自评"))
                    } else {
                        totalAuto++
                        val ok = gradeQ(q, userAns)
                        val pObj = user.obj("progress")
                        pObj.put(qid, FsrsEngine.scheduleReview(pObj.optJSONObject(qid), ok))
                        if (ok) rightAuto++
                        reportRows.add(Triple(idx + 1, ok, "你的作答: ${userAns.ifBlank { "未填" }}  |  正解: ${formatQuestionAnswer(q)}\n💡 ${q.optString("explanation")}"))
                    }
                }
                reportRight = rightAuto
                reportScore = if (totalAuto == 0) 100 else (100 * rightAuto / totalAuto)
                val examsArr = user.arr("exams")
                val entry = JSONObject().put("id", pid).put("score", reportScore).put("right", rightAuto).put("total", totalAuto).put("now", System.currentTimeMillis())
                val nextArr = JSONArray().put(entry)
                for (i in 0 until min(29, examsArr.length())) nextArr.put(examsArr.get(i))
                user.put("exams", nextArr)
                user.obj("nativePapers").remove(pid)
                xp(5 * rightAuto)
                reportMode = true
                celebrationOverlay.burst("模考得分 $reportScore%", "对 $rightAuto / $totalAuto 题 · 错题已进魔典", if (reportScore >= 60) palette.emerald else palette.amber, false, dark, motion)
                renderExam()
            }

            fun renderAnswerGrid(host: LinearLayout, perRow: Int, onPick: (Int) -> Unit) {
                qs.indices.chunked(perRow).forEach { chunk ->
                    val r = LinearLayout(ctx).apply { orientation = 0 }
                    chunk.forEachIndexed { ci, qi ->
                        val qid = qs[qi].getString("id")
                        val answered = ansObj.optString(qid).isNotBlank()
                        val isCur = qi == pos
                        val cell = TextView(ctx).apply {
                            text = "${qi + 1}"; textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                            setTextColor(if (isCur || answered) Color.WHITE else ink)
                            setPadding(0, dp(9), 0, dp(9))
                            background = shape(when { isCur -> accent; answered -> palette.emerald; else -> tint }, 11)
                            setOnClickListener { onPick(qi) }
                        }
                        r.addView(cell, LinearLayout.LayoutParams(0, W, 1f).apply { if (ci > 0) marginStart = dp(6) })
                    }
                    repeat(perRow - chunk.size) {
                        r.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = dp(6) })
                    }
                    host.addView(r, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(6) })
                }
            }

            timerLabel.post(object : Runnable {
                override fun run() {
                    if (!timerLabel.isAttachedToWindow || reportMode) return
                    val left = (expires - System.currentTimeMillis()) / 1000
                    if (left <= 0) {
                        toast("考试时间到，已自动交卷", ToastKind.WARN)
                        submitPaper()
                    } else {
                        timerLabel.text = "⏱ ${left / 60}:${(left % 60).toString().padStart(2, '0')}  ·  ${paper.optString("title")}"
                        timerLabel.postDelayed(this, 1000L)
                    }
                }
            })

            sheetBtn?.setOnClickListener {
                GlassSheetDialog.showSheet(ctx, "答题卡", "已答 ${ansObj.length()} / ${qs.size} 题 · 点击跳题", dark, motion) { host, d ->
                    renderAnswerGrid(host, 5) { qi ->
                        d.dismissAnimated { pos = qi; draft.put("position", pos); save(); renderExam() }
                    }
                    val subBtn = TextView(ctx).apply {
                        text = "交卷自动批改"; textSize = 15f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                        setTextColor(Color.WHITE); setPadding(0, dp(12), 0, dp(12)); background = shape(palette.rose, 99)
                        setOnClickListener { d.dismissAnimated { submitPaper() } }
                    }
                    host.addView(subBtn, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(16) })
                }
            }

            renderExam = {
                sheetHost?.let { sh ->
                    sh.removeAllViews()
                    sh.group(card = true, gap = 0, pad = 12) {
                        label("答题卡  ·  已答 ${ansObj.length()} / ${qs.size}", 13, ink, true)
                        if (!reportMode) {
                            renderAnswerGrid(this, 4) { qi ->
                                flush?.invoke()
                                pos = qi; draft.put("position", pos); save(); SoundFx.play(Sfx.TICK); renderExam()
                            }
                            button("交卷自动批改", palette.rose) {
                                flush?.invoke()
                                GlassSheetDialog.confirm(ctx, "确认交卷？", "当前已答 ${ansObj.length()} / ${qs.size} 题。", "立即交卷", dark = dark, motion = motion) { submitPaper() }
                            }
                        } else {
                            label("得分：$reportScore%（对 $reportRight 题）", 15, palette.emerald, true, 6)
                        }
                    }
                }
                bodyHost.removeAllViews()
                if (reportMode) {
                    bodyHost.group(card = true) {
                        label("批改完成！", 20, palette.emerald, true)
                        label("得分：$reportScore%（答对 $reportRight 题）", 24, blue, true, 6)
                        label("所有错题已自动导入封印魔典。", 13, sub, gap = 4)
                    }
                    reportRows.forEach { (num, ok, info) ->
                        bodyHost.group(card = true, gap = 8, pad = 12) {
                            label("#$num  ${if (ok) "✓ 正确" else "✗ 有误"}", 14, if (ok) palette.emerald else palette.rose, true)
                            label(RichText.render(info, dark, resources.displayMetrics.density), 12, sub, gap = 4)
                        }
                    }
                    bodyHost.button("返回模考高塔") { back() }
                } else {
                    val q = qs[pos]
                    val qid = q.getString("id")
                    val type = q.optString("type")
                    val curAns = ansObj.optString(qid)
                    bodyHost.group(card = true, gap = 0) {
                        label("第 ${pos + 1} / ${qs.size} 题  ·  ${FsrsEngine.TYPE_LABELS[type] ?: type}", 12, blue, true)
                        label(q.optString("stem"), 16, ink, true, 6)
                        q.arr("images").strings().forEach { img -> pic(img, 0) }
                    }
                    val opts = if (type == "tf") listOf("正确" to "正确", "错误" to "错误")
                    else q.arr("options").objects().map { it.optString("key") to "${it.optString("key")}   ${it.optString("text")}" }
                    if (opts.isNotEmpty()) {
                        opts.forEach { (k, t) ->
                            val picked = curAns == k
                            bodyHost.group(true, true, 8, 13, {
                                ansObj.put(qid, k); save(); SoundFx.play(Sfx.TICK); renderExam()
                            }) {
                                label((if (picked) "●  " else "○  ") + t, 14, if (picked) blue else ink, picked, flex = true)
                            }
                        }
                    } else if (type == "coding") {
                        bodyHost.button("打开对应实训练习") {
                            labs.firstOrNull { it.optString("id") == "exam-lab-$qid" }?.let { editor(it, false) } ?: toast("可在编程Tab练习", ToastKind.INFO)
                        }
                        bodyHost.label(if (curAns == "done") "✓ 已标记完成" else "标记为已完成", 14, palette.emerald, true, 8, fill = palette.emeraldBg) {
                            ansObj.put(qid, if (curAns == "done") "" else "done"); save(); renderExam()
                        }
                    } else {
                        val e = bodyHost.input(curAns, "输入作答...", if (type == "short_answer") 3 else 1)
                        flush = { ansObj.put(qid, e.text.toString()); save() }
                        bodyHost.button("保存本题作答") { ansObj.put(qid, e.text.toString()); save(); toast("已暂存", ToastKind.OK) }
                    }
                    bodyHost.group(true, gap = 14) {
                        label("‹ 上一题", 14, if (pos > 0) blue else sub, true, flex = true, fill = tint) {
                            flush?.invoke(); if (pos > 0) { pos--; draft.put("position", pos); save(); renderExam() }
                        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6) }
                        if (pos < qs.lastIndex) {
                            label("下一题 ›", 14, Color.WHITE, true, flex = true, fill = accent) {
                                flush?.invoke(); pos++; draft.put("position", pos); save(); renderExam()
                            }.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6) }
                        } else {
                            label("交卷批改 ✓", 14, Color.WHITE, true, flex = true, fill = palette.rose) {
                                flush?.invoke()
                                GlassSheetDialog.confirm(ctx, "确认交卷？", "当前已答 ${ansObj.length()} / ${qs.size} 题。", "立即交卷", dark = dark, motion = motion) { submitPaper() }
                            }.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6) }
                        }
                    }
                }
            }
            renderExam()
        }

        pushSplit(
            contextKey = "exams",
            leftWeight = 0.36f,
            portrait = { buildExam(this, this, splitMode = false) },
            split = { leftCol, rightCol -> buildExam(leftCol, rightCol, splitMode = true) },
        )
    }

    // ==================== RPG DUEL QUIZ ====================

    private fun quiz(qs: List<JSONObject>, unitId: Int = 0) {
        if (qs.isEmpty()) { toast("暂无题目", ToastKind.INFO); return }
        val resolvedUnit = if (unitId > 0) unitId else qs.first().optInt("unitId", 1)

        var pos = 0
        var heroHp = 100
        val bossMaxHp = (qs.size * 100).coerceAtLeast(100)
        var bossHp = bossMaxHp
        var combo = 0
        var score = 0
        var lensCharges = 3
        var bookCharges = 2
        var rewindCharges = 2
        var spellUsedThisQ = ""
        var eliminatedKey = ""
        var graded = false
        var rightNow = false
        var lastReply = ""
        var shieldBroken = false
        val pickedKws = mutableSetOf<String>()

        fun buildQuiz(leftHost: Column, rightHost: Column, splitMode: Boolean) {
            val duel = DuelStageView(this@MainActivity, dark, avatar, resolvedUnit, user.optString("name", "见习魔导士")) { motion }
            leftHost.addView(duel, LinearLayout.LayoutParams(F, dp(if (splitMode) 156 else 126)))
            val spellBar = LinearLayout(this@MainActivity).apply { orientation = 0 }
            leftHost.addView(spellBar, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(10) })
            val qHost = LinearLayout(this@MainActivity).apply { orientation = 1 }
            rightHost.addView(qHost, LinearLayout.LayoutParams(F, W).apply { if (!splitMode) topMargin = dp(10) })

            fun recordFsrs(q: JSONObject, ok: Boolean, usedHint: Boolean, selfRating: String? = null) {
                val id = q.getString("id")
                val pObj = user.obj("progress")
                pObj.put(id, FsrsEngine.scheduleReview(pObj.optJSONObject(id), ok, usedHint, selfRating))
                user.put("today", if (user.optString("day") == day()) user.optInt("today") + 1 else 1).put("day", day())
                xp(if (ok) 5 else 0)
            }

            fun openMiniBook(uId: Int) {
                val u = courses.firstOrNull { it.optInt("id") == uId } ?: return
                val favSet = user.arr("favoriteCards").strings().toMutableSet()
                GlassSheetDialog.showSheet(this@MainActivity, "语法圣典 · ${u.getString("title")}", "速记考点卡（可收藏到魔典）", dark, motion) { host, _ ->
                    u.arr("cards").objects().forEach { c ->
                        val cid = c.getString("id")
                        val card = LinearLayout(this@MainActivity).apply {
                            orientation = 1; setPadding(dp(12), dp(12), dp(12), dp(12))
                            background = shape(palette.subtleCard, 16, palette.panelBorder)
                        }
                        card.label(c.getString("title"), 15, ink, true)
                        c.arr("bullets").strings().take(3).forEach {
                            card.label(RichText.render("• $it", dark, resources.displayMetrics.density), 12, ink, gap = 4)
                        }
                        val fBtn = TextView(this@MainActivity).apply {
                            textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setPadding(dp(10), dp(5), dp(10), dp(5))
                            fun sync() {
                                val on = cid in favSet
                                text = if (on) "★ 已收藏" else "☆ 收藏"
                                setTextColor(if (on) palette.amber else sub)
                                background = shape(if (on) palette.amberBg else tint, 99)
                            }
                            sync()
                            setOnClickListener {
                                if (cid in favSet) favSet.remove(cid) else favSet.add(cid)
                                user.put("favoriteCards", JSONArray(favSet.toList())); save(); SoundFx.play(Sfx.GEM); sync()
                            }
                        }
                        card.addView(fBtn, LinearLayout.LayoutParams(W, W).apply { topMargin = dp(8) })
                        host.addView(card, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(8) })
                    }
                }
            }

            lateinit var renderTurn: () -> Unit

            fun renderSpells(q: JSONObject) {
                spellBar.removeAllViews()
                val type = q.optString("type")
                val isMcq = type in listOf("mcq", "bug_hunt") && q.arr("options").length() >= 3
                val lensOk = !graded && isMcq
                val bookOk = !graded && type != "coding"
                val rewindOk = graded && !rightNow

                fun spellBtn(id: String, text: String, count: Int, applicable: Boolean, col: Int, unavailableHint: String = "当前题型/状态不适用该道具（未扣次）", onUse: () -> Unit): TextView {
                    val used = spellUsedThisQ == id
                    return TextView(this@MainActivity).apply {
                        this.text = "$text ($count)"
                        textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                        setTextColor(when { used -> palette.emerald; applicable && spellUsedThisQ.isEmpty() && count > 0 -> col; else -> sub })
                        alpha = if (used || (applicable && spellUsedThisQ.isEmpty() && count > 0)) 1f else 0.45f
                        setPadding(dp(8), dp(9), dp(8), dp(9))
                        background = shape(if (used) palette.emeraldBg else panel, 14, palette.panelBorder)
                        setOnClickListener {
                            when {
                                spellUsedThisQ.isNotEmpty() -> { toast("每题限用 1 个道具", ToastKind.WARN); shakeError(motion, hapticOn) }
                                count <= 0 -> { toast("本轮该道具次数已用完", ToastKind.WARN); shakeError(motion, hapticOn) }
                                !applicable -> { toast(unavailableHint, ToastKind.WARN); shakeError(motion, hapticOn) }
                                else -> { SoundFx.play(Sfx.SPELL); onUse() }
                            }
                        }
                    }
                }

                spellBar.addView(spellBtn(
                    "lens",
                    "👁 透镜",
                    lensCharges,
                    lensOk,
                    palette.sky,
                    unavailableHint = if (!isMcq) "排错透镜仅适用于选择题（未扣次）" else "当前状态不可使用透镜（未扣次）",
                ) {
                    val wrongOpt = q.arr("options").objects().firstOrNull { it.optString("key") != q.optString("answer") }
                    if (wrongOpt != null) {
                        lensCharges--; spellUsedThisQ = "lens"
                        eliminatedKey = wrongOpt.optString("key")
                        toast("排错透镜已排除干扰项 $eliminatedKey", ToastKind.INFO)
                        renderTurn()
                    } else {
                        toast("排错透镜仅适用于选择题（未扣次）", ToastKind.WARN)
                    }
                }, LinearLayout.LayoutParams(0, W, 1f).apply { marginEnd = dp(5) })

                spellBar.addView(spellBtn("book", "📖 圣典", bookCharges, bookOk, palette.amber) {
                    val opened = runCatching {
                        openMiniBook(q.optInt("unitId", resolvedUnit))
                    }.onFailure {
                        CrashLog.record(applicationContext, "openMiniBook", it)
                        toast("圣典打开失败，已记录诊断日志（未扣次）", ToastKind.ERROR)
                    }.isSuccess
                    if (opened) {
                        bookCharges--; spellUsedThisQ = "book"
                        spellBar.post { renderSpells(q) }
                    }
                }, LinearLayout.LayoutParams(0, W, 1f).apply { marginEnd = dp(5) })

                spellBar.addView(spellBtn("rewind", "↺ 回溯", rewindCharges, rewindOk, palette.emerald) {
                    rewindCharges--; spellUsedThisQ = "rewind"
                    heroHp = min(100, heroHp + 12)
                    duel.triggerHeal(12)
                    graded = false; lastReply = ""
                    toast("时光已回溯！恢复 +12 HP 请重答", ToastKind.OK)
                    renderTurn()
                }, LinearLayout.LayoutParams(0, W, 1f))
            }

            renderTurn = {
                qHost.removeAllViews()
                if (pos >= qs.size) {
                    duel.setState(heroHp, 0, bossMaxHp, combo, "战斗胜利")
                    spellBar.removeAllViews()
                    qHost.group(card = true, gap = 0) {
                        label("🏆 试炼通关！", 24, palette.amber, true)
                        label("本轮答对  $score / ${qs.size} 题", 19, blue, true, 8)
                        label("答错或使用提示的题目已自动收录进魔典。", 13, sub, gap = 6)
                    }
                    qHost.button("返回") { back() }
                    celebrationOverlay.burst("试炼通关！", "答对 $score / ${qs.size} 题", palette.amber, false, dark, motion)
                } else {
                    val q = qs[pos]
                    val id = q.getString("id")
                    val type = q.optString("type")
                    val fav = user.arr("favorite")
                    val favIdx = fav.strings().indexOf(id)
                    val answer = if (type == "tf") (if (q.optBoolean("answer")) "正确" else "错误") else q.optString("answer")

                    duel.setState(heroHp, bossHp, bossMaxHp, combo, "第 ${pos + 1} / ${qs.size} 回合 · ${FsrsEngine.TYPE_LABELS[type] ?: type}")
                    renderSpells(q)

                    qHost.group(card = true, gap = 0) {
                        group(true, gap = 0) {
                            label("第 ${pos + 1} / ${qs.size} 题 · ${q.optString("source")}", 12, blue, true, flex = true)
                            label(if (favIdx < 0) "☆ 收藏" else "★ 已收藏", 12, palette.amber, true) {
                                if (favIdx < 0) fav.put(id) else fav.remove(favIdx)
                                save(); SoundFx.play(Sfx.GEM); renderTurn()
                            }
                        }
                        label(q.optString("stem"), 16, ink, true, 8)
                        q.arr("images").strings().forEach { img -> pic(img, 0) }
                    }

                    fun submit(v: String, manual: Boolean? = null, selfRating: String? = null) {
                        if (graded) return
                        fun norm(t: String) = Normalizer.normalize(t, Normalizer.Form.NFKC).lowercase().filterNot { it.isWhitespace() }
                        lastReply = v
                        rightNow = manual ?: if (type == "short_answer") {
                            q.arr("keywords").strings().count { norm(v).contains(norm(it)) } >= 2
                        } else {
                            (listOf(answer) + q.arr("acceptedAnswers").strings()).any { norm(it) == norm(v) }
                        }
                        graded = true
                        if (rightNow) {
                            score++
                            combo++
                            val dmg = (100 * (1.0 + min(1.0, combo * 0.15))).toInt()
                            bossHp = (bossHp - dmg).coerceAtLeast(0)
                            val isCrit = combo >= 3
                            duel.triggerHeroStrike(dmg, isCrit, bossHp == 0)
                            SoundFx.play(if (isCrit) Sfx.CRIT else Sfx.ATTACK)
                            if (hapticOn) duel.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        } else {
                            combo = 0
                            heroHp = (heroHp - 12).coerceAtLeast(10)
                            duel.triggerBossStrike(12)
                            SoundFx.play(Sfx.HURT)
                            if (hapticOn) duel.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        }
                        recordFsrs(q, rightNow, spellUsedThisQ.isNotEmpty(), selfRating)
                        renderTurn()
                    }

                    if (!graded) {
                        when {
                            type == "tf" -> {
                                qHost.group(true, gap = 10) {
                                    label("🛡 正确 (√)", 15, palette.emerald, true, flex = true, fill = palette.emeraldBg) { submit("正确") }.apply {
                                        (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
                                    }
                                    label("⚔ 错误 (×)", 15, palette.rose, true, flex = true, fill = palette.roseBg) { submit("错误") }.apply {
                                        (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6)
                                    }
                                }
                            }
                            type == "mcq" || type == "bug_hunt" -> {
                                q.arr("options").objects().forEach { o ->
                                    val k = o.optString("key")
                                    val elim = k == eliminatedKey
                                    val t = "$k   ${o.optString("text")}"
                                    qHost.group(true, true, 8, 13, if (elim) null else ({ submit(k) })) {
                                        label(t, 14, if (elim) sub else ink, false, flex = true).apply {
                                            if (elim) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                                        }
                                        if (elim) label("已排除", 11, palette.rose, true)
                                    }.apply { if (elim) alpha = 0.4f }
                                }
                            }
                            type == "short_answer" -> {
                                val kws = q.arr("keywords").strings()
                                qHost.label("两步奥义破盾：① 点选回忆采分关键词 → ② 击碎护盾自评", 12, sub, gap = 10)
                                val kwWrap = LinearLayout(this@MainActivity).apply { orientation = 1 }
                                kws.chunked(3).forEach { chunk ->
                                    val row = LinearLayout(this@MainActivity).apply { orientation = 0; setPadding(0, dp(6), 0, 0) }
                                    chunk.forEachIndexed { ci, kw ->
                                        val on = kw in pickedKws
                                        val tv = TextView(this@MainActivity).apply {
                                            text = "✦ $kw"; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                                            setTextColor(if (on) Color.WHITE else palette.amber)
                                            setPadding(dp(8), dp(7), dp(8), dp(7))
                                            background = shape(if (on) palette.amber else palette.amberBg, 99)
                                            setOnClickListener {
                                                if (kw in pickedKws) pickedKws.remove(kw) else pickedKws.add(kw)
                                                SoundFx.play(Sfx.TICK); renderTurn()
                                            }
                                        }
                                        row.addView(tv, LinearLayout.LayoutParams(0, W, 1f).apply { if (ci > 0) marginStart = dp(6) })
                                    }
                                    kwWrap.addView(row)
                                }
                                qHost.addView(kwWrap)
                                if (!shieldBroken) {
                                    qHost.button("💥 击碎护盾，查看满分模板", palette.amber) {
                                        shieldBroken = true; SoundFx.play(Sfx.SHIELD_BREAK); renderTurn()
                                    }
                                } else {
                                    qHost.group(card = true, gap = 10) {
                                        label(answer, 14, ink)
                                        group(true, gap = 10) {
                                            label("重来", 13, palette.rose, true, flex = true, fill = palette.roseBg) { submit("", false, "again") }.apply {
                                                (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(5)
                                            }
                                            label("模糊", 13, palette.amber, true, flex = true, fill = palette.amberBg) { submit("", true, "hard") }.apply {
                                                (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(5)
                                            }
                                            label("已掌握", 13, palette.emerald, true, flex = true, fill = palette.emeraldBg) { submit("", true, "good") }
                                        }
                                    }
                                }
                            }
                            type == "coding" -> {
                                val matchingLab = labs.firstOrNull { it.optString("id") == "exam-lab-$id" }
                                if (matchingLab != null) {
                                    qHost.button("前往代码锻造坊编写", accent) { editor(matchingLab, false) }
                                }
                                val e = qHost.input(lastReply, "也可在此记录思路后自评", 5)
                                qHost.button("查看参考答案并自评", palette.emerald) {
                                    GlassSheetDialog.confirm(
                                        activity = this@MainActivity,
                                        title = "参考答案",
                                        body = "$answer\n\n${RichText.strip(q.optString("explanation"))}",
                                        confirmText = "已通过",
                                        cancelText = "需复习",
                                        dark = dark,
                                        motion = motion,
                                    ) { submit(e.text.toString(), true) }
                                }
                            }
                            else -> {
                                val e = qHost.input(lastReply, if (type == "code_trace") "输入运行输出结果" else "输入填空答案", 2)
                                qHost.button("出招验证") {
                                    if (e.text.isNotBlank()) submit(e.text.toString())
                                    else { toast("请先填写答案", ToastKind.WARN); e.shakeError(motion, hapticOn) }
                                }
                            }
                        }
                    } else {
                        qHost.group(card = true, gap = 10) {
                            label(if (rightNow) "✓ 漂亮命中！+5 XP" else "✗ 回答有误 · 已加入复习队列", 17, if (rightNow) palette.emerald else palette.rose, true)
                            if (lastReply.isNotBlank() && !rightNow) label("你的作答：$lastReply", 13, sub, gap = 4)
                            label("正确答案：${formatQuestionAnswer(q)}", 14, if (rightNow) palette.emerald else ink, true, 6)
                            if (!rightNow) {
                                val wrongReason = OptionAnalyzer.explainWrongChoice(q, lastReply)
                                if (wrongReason.isNotBlank()) {
                                    group(card = false, gap = 8, pad = 12) {
                                        background = shape(palette.roseBg, 14)
                                        label("⚠ 错选诊断 · 为什么你的答案不对", 12, palette.rose, true)
                                        label(RichText.render(wrongReason, dark, resources.displayMetrics.density), 13, ink, gap = 4)
                                    }
                                }
                            }
                            val exp = q.optString("explanation")
                            if (exp.isNotBlank()) {
                                group(card = false, gap = 8, pad = 12) {
                                    background = shape(if (rightNow) palette.emeraldBg else palette.amberBg, 14)
                                    label(if (rightNow) "💡 本题速记解析" else "💡 本题通俗解析", 12, if (rightNow) palette.emerald else palette.amber, true)
                                    label(RichText.render(exp, dark, resources.displayMetrics.density), 13, ink, gap = 4)
                                }
                            }
                            if (!rightNow) {
                                val kpEntry = cardById[q.optString("kpId")]
                                if (kpEntry != null) {
                                    val (_, kpCard) = kpEntry
                                    val kpId = kpCard.optString("id")
                                    group(card = false, gap = 8, pad = 12) {
                                        background = shape(tint, 14)
                                        group(true, gap = 0) {
                                            label("📌 关联考点：${kpCard.optString("title")}", 12, blue, true, flex = true)
                                            if (kpId.isNotBlank()) {
                                                label("微课 ›", 12, blue, true) { lessonById(kpId) }
                                            }
                                        }
                                        val plain = kpCard.optString("plainExplain")
                                        if (plain.isNotBlank()) label(plain, 12, sub, gap = 4)
                                        val trap = kpCard.optString("trap")
                                        if (trap.isNotBlank()) {
                                            label(RichText.render("⚠ $trap", dark, resources.displayMetrics.density), 12, palette.rose, gap = 4)
                                        }
                                    }
                                }
                            }
                        }
                        qHost.button(if (pos + 1 == qs.size) "结算战利品 🏆" else "下一回合 ›") {
                            pos++; graded = false; lastReply = ""; eliminatedKey = ""; spellUsedThisQ = ""; shieldBroken = false; pickedKws.clear()
                            SoundFx.play(Sfx.PAGE_TURN)
                            renderTurn()
                        }
                    }
                    if (motion) qHost.animateStaggerEntrance(true, 4)
                }
            }
            renderTurn()
        }

        pushSplit(
            contextKey = "battle",
            portrait = { buildQuiz(this, this, splitMode = false) },
            split = { leftCol, rightCol -> buildQuiz(leftCol, rightCol, splitMode = true) },
        )
    }

    // ==================== TAB 1: 代码战场 (ARENAS) ====================

    private fun Column.challenges() {
        label("代码战场", 27, ink, true, 12)
        label("编写指令，收集宝石，击败守卫，抵达传送门。", 14, sub, gap = 4)
        Art.get(context, Art.ARENA_BANNER)?.let { bmp ->
            val card = FrameLayout(context).apply {
                background = shape(tint, 18)
                clipToOutline = true
                layoutParams = LinearLayout.LayoutParams(F, dp(if (isLandscape) 104 else 116)).apply { topMargin = dp(12) }
                elevation = dp(2).toFloat()
            }
            card.addView(ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setImageBitmap(bmp) }, FrameLayout.LayoutParams(F, F))
            addView(card)
        }
        val starsObj = user.obj("arenaStars")
        levels.forEachIndexed { i, l ->
            val lid = l.getString("id")
            val passed = user.obj("passed").optBoolean(lid)
            val st = starsObj.optInt(lid, if (passed) 2 else 0)
            val starBadge = if (passed) "★".repeat(st.coerceIn(1, 3)) else ""
            tile((if (passed) "✓ " else "${i + 1}. ") + l.getString("title"), l.optString("subtitle"), starBadge) {
                selectedArenaIdx = i
                editor(l, true)
            }
        }
    }

    private fun challengesSplit(left: Column, right: Column) {
        val ctx = this@MainActivity
        if (levels.isEmpty()) {
            left.label("代码战场", 22, ink, true, 4)
            right.label("暂无关卡数据", 14, sub, gap = 12)
            return
        }
        selectedArenaIdx = selectedArenaIdx.coerceIn(0, levels.lastIndex)
        left.label("代码战场", 22, ink, true, 4)
        Art.get(ctx, Art.ARENA_BANNER)?.let { bmp ->
            val card = FrameLayout(ctx).apply {
                background = shape(tint, 16)
                clipToOutline = true
                layoutParams = LinearLayout.LayoutParams(F, dp(82)).apply { topMargin = dp(8) }
            }
            card.addView(ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setImageBitmap(bmp) }, FrameLayout.LayoutParams(F, F))
            left.addView(card)
        }

        val listHost = LinearLayout(ctx).apply { orientation = 1 }
        left.addView(listHost, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(8) })
        val detailHost = LinearLayout(ctx).apply { orientation = 1 }
        right.addView(detailHost, LinearLayout.LayoutParams(F, W))

        val starsObj = user.obj("arenaStars")
        lateinit var renderSplit: () -> Unit
        renderSplit = {
            listHost.removeAllViews()
            levels.forEachIndexed { i, l ->
                val lid = l.getString("id")
                val passed = user.obj("passed").optBoolean(lid)
                val st = starsObj.optInt(lid, if (passed) 2 else 0)
                val active = i == selectedArenaIdx
                val rowBg = if (active) (0x22 shl 24) or (palette.emerald and 0x00FFFFFF) else panel
                val rowBd = if (active) palette.emerald else palette.panelBorder
                val card = LinearLayout(ctx).apply {
                    orientation = 0
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    background = shape(rowBg, 15, rowBd)
                    attachPressSpring { motion }
                    setOnClickListener {
                        if (selectedArenaIdx != i) {
                            selectedArenaIdx = i
                            SoundFx.play(Sfx.TICK)
                            renderSplit()
                        }
                    }
                }
                val txtCol = LinearLayout(ctx).apply { orientation = 1 }
                txtCol.addView(TextView(ctx).apply {
                    text = (if (passed) "✓ " else "${i + 1}. ") + l.getString("title")
                    textSize = 13.5f; typeface = Typeface.DEFAULT_BOLD; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    setTextColor(if (active) palette.emerald else ink)
                })
                txtCol.addView(TextView(ctx).apply {
                    text = l.optString("subtitle")
                    textSize = 11f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setTextColor(sub)
                })
                card.addView(txtCol, LinearLayout.LayoutParams(0, W, 1f))
                if (passed) {
                    card.addView(TextView(ctx).apply {
                        text = "★".repeat(st.coerceIn(1, 3))
                        textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(palette.amber)
                    }, LinearLayout.LayoutParams(W, W).apply { marginStart = dp(6) })
                }
                listHost.addView(card, LinearLayout.LayoutParams(F, W).apply { if (i > 0) topMargin = dp(7) })
            }

            detailHost.removeAllViews()
            val lvl = levels[selectedArenaIdx]
            val lid = lvl.getString("id")
            val passed = user.obj("passed").optBoolean(lid)
            val st = starsObj.optInt(lid, if (passed) 2 else 0)
            val optLines = lvl.optInt("optimalLines", 99)

            detailHost.group(card = true, gap = 0) {
                group(true, gap = 0) {
                    label("关卡 ${selectedArenaIdx + 1} / ${levels.size}", 11, palette.sky, true, fill = palette.skyBg)
                    label("+${lvl.optInt("xp", 50)} XP", 11, palette.amber, true, fill = palette.amberBg).apply {
                        (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6)
                    }
                    if (passed) {
                        label("★".repeat(st.coerceIn(1, 3)) + " 已通关", 11, palette.emerald, true, fill = palette.emeraldBg).apply {
                            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6)
                        }
                    }
                }
                label(lvl.getString("title"), 20, ink, true, 8)
                label(lvl.optString("subtitle"), 12.5f.toInt(), blue, true, 2)
                label(lvl.optString("goal"), 13, sub, gap = 6)

                val previewBoard = Board(ctx, lvl, avatar, dark).apply {
                    motionEnabled = motion
                    soundEnabled = false
                    hapticEnabled = false
                }
                addView(previewBoard, LinearLayout.LayoutParams(F, dp(172)).apply { topMargin = dp(10) })
                label("三星目标：有效代码 ≤ $optLines 行", 11.5f.toInt(), palette.amber, true, 8)
            }

            val hints = lvl.arr("hints").strings()
            if (hints.isNotEmpty()) {
                detailHost.group(card = true, gap = 10, pad = 12) {
                    label("💡 通关提示", 12.5f.toInt(), palette.amber, true)
                    hints.forEachIndexed { hi, h ->
                        label("${hi + 1}. $h", 12, ink, gap = 4)
                    }
                }
            }

            val cta = TextView(ctx).apply {
                text = "▶ 进入第 ${selectedArenaIdx + 1} 关实战 ›"
                textSize = 15.5f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; minHeight = dp(50)
                setTextColor(Color.WHITE)
                background = make3dButtonDrawable(0xFF22C55E.toInt(), 0xFF15803D.toInt(), 18)
                setPadding(dp(16), dp(10), dp(16), dp(13))
                attachPressSpring { motion }
                setOnClickListener {
                    markMorphOrigin(this, 18f, 0xFF22C55E.toInt())
                    try {
                        editor(lvl, true)
                    } finally {
                        pendingMorphOrigin?.let { it.recycle(); pendingMorphOrigin = null }
                    }
                }
            }
            detailHost.addView(cta, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(12) })
        }
        renderSplit()
    }

    // ==================== TAB 2: 编程实训 (CODE FORGE) ====================

    private fun Column.programs() {
        label("编程实训", 27, ink, true, 12)
        button("自由编程 · 离线子集 ›") { editor(null, false) }

        val unitFilterIds = listOf(0) + labs.map { it.optInt("unitId") }.distinct().sorted()
        val chipScroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
        val chipRow = LinearLayout(context).apply { orientation = 0 }
        chipScroll.addView(chipRow)
        addView(chipScroll, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(12) })
        val listHost = LinearLayout(context).apply { orientation = 1 }
        addView(listHost, LinearLayout.LayoutParams(F, W))

        lateinit var renderList: () -> Unit
        renderList = {
            chipRow.removeAllViews()
            unitFilterIds.forEachIndexed { idx, uid ->
                val on = forgeFilterUid == uid
                val tv = TextView(context).apply {
                    text = if (uid == 0) "全部 (${labs.size})" else "单元 $uid"
                    textSize = 12f; typeface = Typeface.DEFAULT_BOLD
                    setTextColor(if (on) Color.WHITE else sub)
                    setPadding(dp(12), dp(7), dp(12), dp(7))
                    background = shape(if (on) accent else tint, 99)
                    setOnClickListener { forgeFilterUid = uid; SoundFx.play(Sfx.TICK); renderList() }
                }
                chipRow.addView(tv, LinearLayout.LayoutParams(W, W).apply { if (idx > 0) marginStart = dp(6) })
            }
            listHost.removeAllViews()
            val shown = if (forgeFilterUid == 0) labs else labs.filter { it.optInt("unitId") == forgeFilterUid }
            shown.forEach { l ->
                val lid = l.getString("id")
                val modeBadge = when (l.optString("mode")) {
                    "io_sandbox" -> "虚拟IO"
                    "jdbc_sandbox" -> "H2库"
                    "swing_sandbox" -> "Swing"
                    else -> "控制台"
                }
                val practiced = user.obj("practiced").optBoolean(lid)
                listHost.tile(
                    (if (practiced) "✓ " else "") + l.getString("title"),
                    "单元 ${l.optInt("unitId")} · ${if (practiced) "已练习" else "未完成"}",
                    modeBadge,
                ) {
                    selectedLabId = lid
                    editor(l, false)
                }
            }
        }
        renderList()
    }

    private fun programsSplit(left: Column, right: Column) {
        val ctx = this@MainActivity
        left.group(true, gap = 4) {
            label("编程实训", 22, ink, true, flex = true)
            label("自由编程 ›", 12, Color.WHITE, true, fill = accent) { editor(null, false) }
        }
        val unitFilterIds = listOf(0) + labs.map { it.optInt("unitId") }.distinct().sorted()
        val chipScroll = HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false }
        val chipRow = LinearLayout(ctx).apply { orientation = 0 }
        chipScroll.addView(chipRow)
        left.addView(chipScroll, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(8) })
        val listHost = LinearLayout(ctx).apply { orientation = 1 }
        left.addView(listHost, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(8) })
        val detailHost = LinearLayout(ctx).apply { orientation = 1 }
        right.addView(detailHost, LinearLayout.LayoutParams(F, W))

        lateinit var renderSplit: () -> Unit
        renderSplit = {
            chipRow.removeAllViews()
            unitFilterIds.forEachIndexed { idx, uid ->
                val on = forgeFilterUid == uid
                val tv = TextView(ctx).apply {
                    text = if (uid == 0) "全部 (${labs.size})" else "单元 $uid"
                    textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD
                    setTextColor(if (on) Color.WHITE else sub)
                    setPadding(dp(11), dp(6), dp(11), dp(6))
                    background = shape(if (on) accent else tint, 99)
                    setOnClickListener {
                        if (forgeFilterUid != uid) {
                            forgeFilterUid = uid
                            SoundFx.play(Sfx.TICK)
                            renderSplit()
                        }
                    }
                }
                chipRow.addView(tv, LinearLayout.LayoutParams(W, W).apply { if (idx > 0) marginStart = dp(6) })
            }

            val shown = if (forgeFilterUid == 0) labs else labs.filter { it.optInt("unitId") == forgeFilterUid }
            if (shown.isNotEmpty() && shown.none { it.getString("id") == selectedLabId }) {
                selectedLabId = shown.first().getString("id")
            }

            listHost.removeAllViews()
            shown.forEachIndexed { idx, l ->
                val lid = l.getString("id")
                val modeBadge = when (l.optString("mode")) {
                    "io_sandbox" -> "虚拟IO"
                    "jdbc_sandbox" -> "H2库"
                    "swing_sandbox" -> "Swing"
                    else -> "控制台"
                }
                val practiced = user.obj("practiced").optBoolean(lid)
                val active = lid == selectedLabId
                val card = LinearLayout(ctx).apply {
                    orientation = 0
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    background = shape(
                        if (active) (0x20 shl 24) or (blue and 0x00FFFFFF) else panel,
                        15,
                        if (active) blue else palette.panelBorder,
                    )
                    attachPressSpring { motion }
                    setOnClickListener {
                        if (selectedLabId != lid) {
                            selectedLabId = lid
                            SoundFx.play(Sfx.TICK)
                            renderSplit()
                        }
                    }
                }
                val col = LinearLayout(ctx).apply { orientation = 1 }
                col.addView(TextView(ctx).apply {
                    text = (if (practiced) "✓ " else "") + l.getString("title")
                    textSize = 13.5f; typeface = Typeface.DEFAULT_BOLD; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    setTextColor(if (active) blue else ink)
                })
                col.addView(TextView(ctx).apply {
                    text = "单元 ${l.optInt("unitId")} · ${if (practiced) "已练习" else "未完成"}"
                    textSize = 11f; setTextColor(sub)
                })
                card.addView(col, LinearLayout.LayoutParams(0, W, 1f))
                card.addView(TextView(ctx).apply {
                    text = modeBadge; textSize = 10.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(palette.sky)
                    setPadding(dp(7), dp(3), dp(7), dp(3)); background = shape(palette.skyBg, 99)
                }, LinearLayout.LayoutParams(W, W).apply { marginStart = dp(6) })
                listHost.addView(card, LinearLayout.LayoutParams(F, W).apply { if (idx > 0) topMargin = dp(7) })
            }

            detailHost.removeAllViews()
            val lab = shown.firstOrNull { it.getString("id") == selectedLabId }
            if (lab == null) {
                detailHost.label("当前筛选暂无实训题目", 14, sub, gap = 14)
            } else {
                val lid = lab.getString("id")
                val modeLabel = when (lab.optString("mode")) {
                    "io_sandbox" -> "📁 虚拟IO"
                    "jdbc_sandbox" -> "🗄 H2库"
                    "swing_sandbox" -> "🖥 Swing"
                    else -> "☕ 控制台"
                }
                val practiced = user.obj("practiced").optBoolean(lid)
                detailHost.group(card = true, gap = 0) {
                    group(true, gap = 0) {
                        label(modeLabel, 11, palette.sky, true, fill = palette.skyBg)
                        label("单元 ${lab.optInt("unitId")}", 11, blue, true, fill = tint).apply {
                            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6)
                        }
                        label(
                            if (practiced) "✓ 已练习" else "未完成",
                            11,
                            if (practiced) palette.emerald else sub,
                            true,
                            fill = if (practiced) palette.emeraldBg else tint,
                        ).apply {
                            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6)
                        }
                    }
                    label(lab.getString("title"), 19, ink, true, 8)
                    label(lab.optString("prompt"), 13, sub, gap = 6)
                    lab.optJSONArray("images")?.strings()?.forEach { img -> pic(img, 0) }
                }

                val skel = lab.optString("skeletonCode").trimEnd('\n', '\r')
                if (skel.isNotBlank()) {
                    detailHost.group(card = true, gap = 10, pad = 12) {
                        label("骨架代码预览", 12, sub, true)
                        val codeView = TextView(ctx).apply {
                            text = JavaSyntax.highlight(skel, dark = dark)
                            textSize = 11.5f
                            typeface = Typeface.MONOSPACE
                            setTextColor(palette.codeText)
                            setLineSpacing(0f, 1.32f)
                            setPadding(dp(11), dp(9), dp(11), dp(9))
                        }
                        addView(HorizontalScrollView(ctx).apply {
                            isHorizontalScrollBarEnabled = false
                            background = shape(palette.codeBg, 13, palette.codeBorder)
                            addView(codeView)
                        }, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(6) })
                    }
                }

                val cta = TextView(ctx).apply {
                    text = "</> 打开代码锻造坊编写 ›"
                    textSize = 15.5f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; minHeight = dp(50)
                    setTextColor(Color.WHITE)
                    background = make3dButtonDrawable(0xFF2563EB.toInt(), 0xFF1D4ED8.toInt(), 18)
                    setPadding(dp(16), dp(10), dp(16), dp(13))
                    attachPressSpring { motion }
                    setOnClickListener {
                        markMorphOrigin(this, 18f, 0xFF2563EB.toInt())
                        try {
                            editor(lab, false)
                        } finally {
                            pendingMorphOrigin?.let { it.recycle(); pendingMorphOrigin = null }
                        }
                    }
                }
                detailHost.addView(cta, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(12) })
            }
        }
        renderSplit()
    }

    // ==================== UNIFIED EDITOR (ARENA + EMBEDDED FADED PARSONS + 3-TIER FORGE) ====================

    private fun make3dButtonDrawable(topColor: Int, lipColor: Int, radiusDp: Int = 18): LayerDrawable {
        val lip = dp(4)
        val bottomShape = GradientDrawable().apply {
            cornerRadius = dp(radiusDp).toFloat()
            setColor(lipColor)
        }
        val topShape = GradientDrawable().apply {
            cornerRadius = dp(radiusDp).toFloat()
            setColor(topColor)
        }
        return LayerDrawable(arrayOf(bottomShape, topShape)).apply {
            setLayerInset(0, 0, lip, 0, 0)
            setLayerInset(1, 0, 0, 0, lip)
        }
    }

    private fun editor(item: JSONObject?, arena: Boolean, seed: String = "") {
        val id = item?.getString("id") ?: if (seed.isEmpty()) "free" else "example" + seed.hashCode()
        val mode = item?.optString("mode") ?: "console_oop"
        val draft = user.obj("drafts").obj(id)
        val starter = when {
            arena -> item!!.optString("starterCode")
            item != null -> item.optString("skeletonCode")
            seed.contains("class ") -> seed
            else -> "class Main {\n  public static void main(String[] args) {\n    ${seed.ifBlank { "System.out.println(\"Hello, Java!\");" }}\n  }\n}"
        }
        val mainClassName = if (arena) "HeroAction" else item?.optString("mainClass", "Main")?.ifBlank { "Main" } ?: "Main"
        val whiteboard = if (!arena && item != null) {
            "public class $mainClassName {\n    public static void main(String[] args) {\n        // 考场白板模式 (1.5× XP)：请独立写出完整代码\n    }\n}\n"
        } else starter
        val stdinDefault = mapOf("lab-2-3" to "1 5", "lab-5-2" to "admin admin", "lab-6-2" to "2 4 6 8 10")[id] ?: item?.optString("stdin").orEmpty()
        val puzzleObj = item?.optJSONObject("parsons")
        val hintText = when {
            item == null -> ""
            else -> {
                val steps = item.arr("hints").strings().mapIndexed { i, h -> "${i + 1}. $h" }
                val kw = if (!arena) item.arr("expectedContains").strings().takeIf { it.isNotEmpty() }?.joinToString("  |  ")?.let { "核心关键词：$it" } else null
                (steps + listOfNotNull(kw)).joinToString("\n")
            }
        }
        val explanationText = item?.optString("explanation").orEmpty().trim()
        val isCompleted = item != null && user.obj(if (arena) "passed" else "practiced").optBoolean(id)
        val baseXp = if (arena) item?.optInt("xp", 50) ?: 50 else 5

        var tier = when {
            arena && id == "arena-1-1" && !user.obj("passed").optBoolean(id) && puzzleObj != null -> 1
            else -> 2 // 1=积木拼装, 2=真Java/骨架, 3=白板 (1.5x XP)
        }
        var hintsOpen = false
        var explainOpen = false

        fun buildEditor(leftHost: Column, rightHost: Column, splitMode: Boolean) {
            val ctx = this@MainActivity

            // 1. Duolingo-Style Hero Mission Briefing Card
            val activeHero = Art.heroProfile(avatar)
            val missionWrap = LinearLayout(ctx).apply {
                orientation = 0
                gravity = Gravity.TOP
            }
            val heroBadge = AvatarBadgeView(
                context = ctx,
                bmp = Art.getAvatar(ctx, avatar),
                bgColor = if (dark) 0xFF16243D.toInt() else tint,
                ringColor = (0xAA shl 24) or (activeHero.accent and 0x00FFFFFF),
                ringWidthDp = 2.0f,
                cornerRadiusDp = -1f,
            )
            missionWrap.addView(heroBadge, LinearLayout.LayoutParams(dp(46), dp(46)).apply {
                marginEnd = dp(10)
                topMargin = dp(4)
            })

            val bubbleCard = LinearLayout(ctx).apply {
                orientation = 1
                background = shape(panel, 18, palette.panelBorder)
                setPadding(dp(13), dp(11), dp(13), dp(11))
            }
            val eyebrow = LinearLayout(ctx).apply {
                orientation = 0
                gravity = Gravity.CENTER_VERTICAL
            }
            val modeLabel = when {
                arena -> "⚔️ 2D 战场"
                mode == "io_sandbox" -> "📁 虚拟IO"
                mode == "jdbc_sandbox" -> "🗄 H2库"
                mode == "swing_sandbox" -> "🖥 Swing"
                else -> "☕ 离线控制台"
            }
            fun makeBadge(text: String, fg: Int, bg: Int) = TextView(ctx).apply {
                this.text = text
                textSize = 10f
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
                setTextColor(fg)
                setPadding(dp(7), dp(3), dp(7), dp(3))
                background = shape(bg, 99)
            }
            eyebrow.addView(makeBadge(modeLabel, palette.sky, palette.skyBg))
            val xpBadge = makeBadge("+$baseXp XP", palette.amber, palette.amberBg)
            eyebrow.addView(xpBadge, LinearLayout.LayoutParams(W, W).apply { marginStart = dp(5) })
            if (isCompleted) {
                eyebrow.addView(makeBadge("✓ 已通关", palette.emerald, palette.emeraldBg), LinearLayout.LayoutParams(W, W).apply { marginStart = dp(5) })
            }
            bubbleCard.addView(eyebrow)
            bubbleCard.addView(TextView(ctx).apply {
                text = item?.optString("title") ?: "自由编程"
                textSize = 17.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(ink)
                setPadding(0, dp(6), 0, 0)
            })
            bubbleCard.addView(TextView(ctx).apply {
                text = if (arena) item!!.optString("goal") else item?.optString("prompt") ?: "离线运行 Java 教学子集。"
                textSize = 12.8f
                setTextColor(sub)
                setLineSpacing(0f, 1.36f)
                setPadding(0, dp(4), 0, 0)
            })

            val hintBox = TextView(ctx).apply {
                visibility = if (hintsOpen) View.VISIBLE else View.GONE
                text = "💡 解题引导\n$hintText"
                textSize = 12f
                setTextColor(palette.amber)
                setLineSpacing(0f, 1.38f)
                setPadding(dp(11), dp(9), dp(11), dp(9))
                background = shape(palette.amberBg, 13, (0x55 shl 24) or (palette.amber and 0x00FFFFFF))
            }
            val explainBox = TextView(ctx).apply {
                visibility = if (explainOpen) View.VISIBLE else View.GONE
                text = "📘 做题解析\n$explanationText"
                textSize = 12f
                setTextColor(palette.sky)
                setLineSpacing(0f, 1.38f)
                setPadding(dp(11), dp(9), dp(11), dp(9))
                background = shape(palette.skyBg, 13, (0x55 shl 24) or (palette.sky and 0x00FFFFFF))
            }
            if (hintText.isNotBlank() || explanationText.isNotBlank()) {
                val guideRow = LinearLayout(ctx).apply {
                    orientation = 0
                    gravity = Gravity.CENTER_VERTICAL
                }
                if (hintText.isNotBlank()) {
                    val hintToggle = TextView(ctx).apply {
                        text = if (hintsOpen) "🙈 收起引导" else "💡 解题引导"
                        textSize = 11f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(palette.amber)
                        setPadding(dp(9), dp(4), dp(9), dp(4))
                        background = shape(palette.amberBg, 99, (0x44 shl 24) or (palette.amber and 0x00FFFFFF))
                        attachPressSpring { motion }
                        setOnClickListener {
                            hintsOpen = !hintsOpen
                            hintBox.visibility = if (hintsOpen) View.VISIBLE else View.GONE
                            text = if (hintsOpen) "🙈 收起引导" else "💡 解题引导"
                            SoundFx.play(Sfx.TICK)
                        }
                    }
                    guideRow.addView(hintToggle, LinearLayout.LayoutParams(W, W).apply { marginEnd = dp(6) })
                }
                if (explanationText.isNotBlank()) {
                    val explainToggle = TextView(ctx).apply {
                        text = if (explainOpen) "🙈 收起解析" else "📘 做题解析"
                        textSize = 11f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(palette.sky)
                        setPadding(dp(9), dp(4), dp(9), dp(4))
                        background = shape(palette.skyBg, 99, (0x44 shl 24) or (palette.sky and 0x00FFFFFF))
                        attachPressSpring { motion }
                        setOnClickListener {
                            explainOpen = !explainOpen
                            explainBox.visibility = if (explainOpen) View.VISIBLE else View.GONE
                            text = if (explainOpen) "🙈 收起解析" else "📘 做题解析"
                            SoundFx.play(Sfx.TICK)
                        }
                    }
                    guideRow.addView(explainToggle, LinearLayout.LayoutParams(W, W))
                }
                bubbleCard.addView(guideRow, LinearLayout.LayoutParams(W, W).apply { topMargin = dp(8) })
            }
            missionWrap.addView(bubbleCard, LinearLayout.LayoutParams(0, W, 1f))
            leftHost.addView(missionWrap, LinearLayout.LayoutParams(F, W))
            if (hintText.isNotBlank()) {
                leftHost.addView(hintBox, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(8) })
            }
            if (explanationText.isNotBlank()) {
                leftHost.addView(explainBox, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(8) })
            }

            if (!arena) {
                item?.optJSONArray("images")?.strings()?.forEach { img -> leftHost.pic(img, 0) }
            }

            // 2. 60fps Arena Board + playback controls + live vars
            val board = if (arena) Board(ctx, item!!, avatar, dark).also {
                it.motionEnabled = motion; it.soundEnabled = soundOn; it.hapticEnabled = hapticOn
                leftHost.addView(it, LinearLayout.LayoutParams(F, dp(if (splitMode) 196 else 206)).apply { topMargin = dp(10) })
            } else null

            val liveVarHost = if (arena) LinearLayout(ctx).apply { orientation = 0 } else null
            if (arena) {
                val speeds = listOf(0.5f, 1f, 2f)
                var spIdx = 1
                val playLabel = TextView(ctx).apply {
                    text = "▶ 回放"; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setTextColor(blue)
                    setPadding(dp(11), dp(7), dp(11), dp(7)); background = shape(tint, 99)
                }
                val frameInfo = TextView(ctx).apply {
                    text = "0 / 0"; textSize = 11.5f; typeface = Typeface.MONOSPACE; setTextColor(sub)
                    gravity = Gravity.CENTER
                }
                board!!.onFrameChanged = { idx, total, f ->
                    runCatching {
                        frameInfo.text = "$idx / $total"
                        playLabel.text = if (board.isPlaying()) "⏸ 暂停" else "▶ 回放"
                        liveVarHost?.removeAllViews()
                        f?.optJSONObject("vars")?.let { vo ->
                            val ks = vo.keys()
                            while (ks.hasNext()) {
                                val k = ks.next()
                                liveVarHost?.addView(TextView(ctx).apply {
                                    text = "$k=${vo.optString(k)}"; textSize = 11f; typeface = Typeface.MONOSPACE
                                    setTextColor(palette.sky); setPadding(dp(8), dp(3), dp(8), dp(3))
                                    background = shape(palette.skyBg, 99)
                                }, LinearLayout.LayoutParams(W, W).apply { marginEnd = dp(6) })
                            }
                        }
                    }.onFailure { CrashLog.record(applicationContext, "board.onFrameChanged", it) }
                }
                val ctrlRow = LinearLayout(ctx).apply { orientation = 0; gravity = Gravity.CENTER_VERTICAL }
                playLabel.setOnClickListener {
                    val nowPlaying = board.togglePlay()
                    playLabel.text = if (nowPlaying) "⏸ 暂停" else "▶ 回放"
                }
                ctrlRow.addView(playLabel)
                ctrlRow.addView(TextView(ctx).apply {
                    text = "⏭ 单步"; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setTextColor(ink)
                    setPadding(dp(11), dp(7), dp(11), dp(7)); background = shape(tint, 99)
                    setOnClickListener { board.stepForward() }
                }, LinearLayout.LayoutParams(W, W).apply { marginStart = dp(6) })
                ctrlRow.addView(TextView(ctx).apply {
                    text = "1.0×"; textSize = 12f; typeface = Typeface.MONOSPACE; setTextColor(palette.amber)
                    setPadding(dp(10), dp(7), dp(10), dp(7)); background = shape(palette.amberBg, 99)
                    setOnClickListener {
                        spIdx = (spIdx + 1) % speeds.size
                        board.setSpeed(speeds[spIdx])
                        text = "${speeds[spIdx]}×"
                        SoundFx.play(Sfx.TICK)
                    }
                }, LinearLayout.LayoutParams(W, W).apply { marginStart = dp(6) })
                ctrlRow.addView(frameInfo, LinearLayout.LayoutParams(0, W, 1f))
                leftHost.addView(ctrlRow, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(8) })
                liveVarHost?.let { host ->
                    leftHost.addView(HorizontalScrollView(ctx).apply {
                        isHorizontalScrollBarEnabled = false
                        addView(host)
                    }, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(6) })
                }
            }

            // 3. Crisp Single-Line Segmented Tier Switcher
            val tierSeg = LinearLayout(ctx).apply {
                orientation = 0
                gravity = Gravity.CENTER_VERTICAL
                background = shape(palette.panel, 99, palette.panelBorder)
                setPadding(dp(4), dp(4), dp(4), dp(4))
            }
            val parsonsHost = LinearLayout(ctx).apply { orientation = 1 }
            val codeHost = LinearLayout(ctx).apply { orientation = 1 }

            if (puzzleObj != null || (!arena && item != null)) {
                rightHost.addView(tierSeg, LinearLayout.LayoutParams(F, W).apply { if (!splitMode) topMargin = dp(12) })
            }
            rightHost.addView(parsonsHost, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(10) })
            rightHost.addView(codeHost, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(10) })

            // 4. Adaptive Modern JavaCodeEditorView (replaces bare Vim box)
            val codeEditor = JavaCodeEditorView(
                context = ctx,
                fileName = mainClassName,
                initialCode = draft.optString("body", starter),
                arena = arena,
                initialDark = dark,
                motion = motion,
                haptic = hapticOn,
                onToast = { m, k -> toast(m, k) },
            )
            codeHost.addView(codeEditor, LinearLayout.LayoutParams(F, W))

            // 5. Collapsible optional stdin input for non-Arena Forge labs
            val initialStdin = draft.optString("stdin", stdinDefault)
            var stdinEdit: EditText? = null
            if (!arena) {
                val stdinRow = LinearLayout(ctx).apply {
                    orientation = 0
                    gravity = Gravity.CENTER_VERTICAL
                    background = shape(palette.subtleCard, 14, palette.panelBorder)
                    setPadding(dp(11), dp(4), dp(11), dp(4))
                    visibility = if (initialStdin.isNotBlank()) View.VISIBLE else View.GONE
                }
                stdinRow.addView(TextView(ctx).apply {
                    text = "📥 stdin"
                    textSize = 11.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(palette.sky)
                })
                val se = EditText(ctx).apply {
                    setText(initialStdin)
                    hint = "空格分隔（可选）"
                    setHintTextColor(sub)
                    setTextColor(ink)
                    textSize = 12.5f
                    typeface = Typeface.MONOSPACE
                    setSingleLine(true)
                    background = null
                    setPadding(dp(8), dp(8), dp(4), dp(8))
                }
                stdinEdit = se
                stdinRow.addView(se, LinearLayout.LayoutParams(0, W, 1f))
                if (initialStdin.isBlank()) {
                    val stdinToggle = TextView(ctx).apply {
                        text = "📥 添加标准输入 stdin（可选）"
                        textSize = 11.5f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(sub)
                        setPadding(dp(10), dp(6), dp(10), dp(6))
                        background = shape(tint, 99)
                        attachPressSpring { motion }
                        setOnClickListener {
                            visibility = View.GONE
                            stdinRow.visibility = View.VISIBLE
                            se.requestFocus()
                            SoundFx.play(Sfx.TICK)
                        }
                    }
                    codeHost.addView(stdinToggle, LinearLayout.LayoutParams(W, W).apply { topMargin = dp(8) })
                }
                codeHost.addView(stdinRow, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(8) })
            }

            codeEditor.onCodeChanged = { src ->
                draft.put("body", src).put("stdin", stdinEdit?.text?.toString().orEmpty())
                save()
            }
            flush = {
                draft.put("body", codeEditor.code).put("stdin", stdinEdit?.text?.toString().orEmpty())
                save()
            }

            // 6. Duolingo-Style 3D-Lipped Primary Run Button
            val runBtn = TextView(ctx).apply {
                text = if (arena) "▶ 运行并出招" else "▶ 编译运行判题"
                textSize = 15.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                minHeight = dp(50)
                setTextColor(Color.WHITE)
                background = if (arena) {
                    make3dButtonDrawable(0xFF22C55E.toInt(), 0xFF15803D.toInt(), 18)
                } else {
                    make3dButtonDrawable(0xFF2563EB.toInt(), 0xFF1D4ED8.toInt(), 18)
                }
                setPadding(dp(16), dp(10), dp(16), dp(13))
                attachPressSpring { motion }
            }
            codeHost.addView(runBtn, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(12) })

            // 7. Shared Execution & Diagnostics Panel (visible in BOTH Lv.1 and Lv.2/Lv.3)
            val diagHost = LinearLayout(ctx).apply { orientation = 1 }
            val idleStrip = TextView(ctx).apply {
                text = "⚡ 离线 Java 教学引擎就绪"
                textSize = 12f
                setTextColor(sub)
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(13), dp(9), dp(13), dp(9))
                background = shape(palette.subtleCard, 13, palette.panelBorder)
            }
            diagHost.addView(idleStrip, LinearLayout.LayoutParams(F, W))
            leftHost.addView(diagHost, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(12) })

            fun runJudge(src: String) {
                codeEditor.hideKeyboard()
                val args = stdinEdit?.text?.toString().orEmpty()
                if (codeEditor.code != src) codeEditor.setCode(src, recordUndo = false)
                draft.put("body", src).put("stdin", args)
                save()
                runBtn.isEnabled = false
                runBtn.alpha = 0.65f
                diagHost.removeAllViews()
                diagHost.addView(TextView(ctx).apply {
                    text = "⏳ 正在离线编译运行…"
                    textSize = 12.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(palette.sky)
                    setPadding(dp(13), dp(10), dp(13), dp(10))
                    background = shape(palette.skyBg, 14, (0x44 shl 24) or (palette.sky and 0x00FFFFFF))
                }, LinearLayout.LayoutParams(F, W))

                Engine.executeAsync(applicationContext, src, if (arena) item else null, args) { r ->
                    runOnUiThread {
                        if (isDestroyed || !diagHost.isAttachedToWindow) return@runOnUiThread
                        try {
                            runBtn.isEnabled = true
                            runBtn.alpha = 1f
                            val ok = r.optBoolean("passed")
                            val stdout = r.optString("stdout")
                            val errRaw = r.optString("error")
                            val frames = r.optJSONArray("frames") ?: JSONArray()
                            diagHost.removeAllViews()

                            if (ok) {
                                codeEditor.setErrorLine(null)
                                val lineCount = src.lines().count { it.trim().isNotEmpty() && !it.trim().startsWith("//") }
                                val opt = item?.optInt("optimalLines", 99) ?: 99
                                val stars = when { lineCount <= opt -> 3; lineCount <= opt + 3 -> 2; else -> 1 }

                                var earnedXp = 0
                                if (item != null) {
                                    val log = user.obj(if (arena) "passed" else "practiced")
                                    if (!log.optBoolean(id)) {
                                        earnedXp = if (tier == 3) (baseXp * 1.5).toInt() else baseXp
                                        log.put(id, true)
                                        if (arena) user.obj("arenaStars").put(id, stars)
                                        xp(earnedXp)
                                    } else if (arena && stars > user.obj("arenaStars").optInt(id)) {
                                        user.obj("arenaStars").put(id, stars); save()
                                    }
                                }

                                val passCard = LinearLayout(ctx).apply {
                                    orientation = 1
                                    setPadding(dp(14), dp(13), dp(14), dp(13))
                                    background = shape(palette.emeraldBg, 18, (0x66 shl 24) or (palette.emerald and 0x00FFFFFF))
                                }
                                val passHead = LinearLayout(ctx).apply {
                                    orientation = 0
                                    gravity = Gravity.CENTER_VERTICAL
                                }
                                passHead.addView(TextView(ctx).apply {
                                    text = if (arena) "🎉 通关成功！" else "✓ 编译运行通过！"
                                    textSize = 15.5f
                                    typeface = Typeface.DEFAULT_BOLD
                                    setTextColor(palette.emerald)
                                })
                                if (arena) {
                                    val starsRow = LinearLayout(ctx).apply {
                                        orientation = 0
                                        gravity = Gravity.CENTER_VERTICAL
                                    }
                                    for (sIdx in 0 until 3) {
                                        val lit = sIdx < stars
                                        val starView = TextView(ctx).apply {
                                            text = if (lit) "★" else "☆"
                                            textSize = 18f
                                            typeface = Typeface.DEFAULT_BOLD
                                            setTextColor(if (lit) palette.amber else sub)
                                            setPadding(dp(2), 0, dp(2), 0)
                                        }
                                        starsRow.addView(starView)
                                        if (motion && lit) {
                                            starView.scaleX = 0.2f
                                            starView.scaleY = 0.2f
                                            starView.alpha = 0f
                                            starView.animate()
                                                .scaleX(1f)
                                                .scaleY(1f)
                                                .alpha(1f)
                                                .setStartDelay(sIdx * 110L)
                                                .setDuration(420L)
                                                .setInterpolator(MotionCurves.EASE_SPRING)
                                                .start()
                                        }
                                    }
                                    passHead.addView(starsRow, LinearLayout.LayoutParams(W, W).apply { marginStart = dp(8) })
                                }
                                passCard.addView(passHead)
                                if (arena) {
                                    passCard.addView(TextView(ctx).apply {
                                        text = "有效代码 $lineCount 行（三星目标 ≤ $opt 行）" + if (earnedXp > 0) " · +$earnedXp XP" else ""
                                        textSize = 11.5f
                                        setTextColor(sub)
                                        setPadding(0, dp(3), 0, 0)
                                    })
                                } else if (earnedXp > 0) {
                                    passCard.addView(TextView(ctx).apply {
                                        text = "奖励已入账 · +$earnedXp XP"
                                        textSize = 11.5f
                                        setTextColor(sub)
                                        setPadding(0, dp(3), 0, 0)
                                    })
                                }
                                if (stdout.isNotBlank()) {
                                    passCard.addView(TextView(ctx).apply {
                                        text = "控制台输出 (stdout)"
                                        textSize = 10.5f
                                        typeface = Typeface.DEFAULT_BOLD
                                        setTextColor(sub)
                                        setPadding(0, dp(9), 0, dp(4))
                                    })
                                    passCard.addView(TextView(ctx).apply {
                                        text = stdout.trimEnd()
                                        textSize = 12f
                                        typeface = Typeface.MONOSPACE
                                        setTextColor(palette.codeOutputFg)
                                        setTextIsSelectable(true)
                                        setPadding(dp(11), dp(8), dp(11), dp(8))
                                        background = shape(palette.codeBg, 12, palette.codeBorder)
                                    })
                                }
                                diagHost.addView(passCard, LinearLayout.LayoutParams(F, W))
                                passCard.animateSuccessReveal(motion, hapticOn)

                                if (arena) {
                                    val subText = if (earnedXp > 0) "+$earnedXp XP · $lineCount 行代码通关" else "$lineCount 行代码通关 · 已刷新最佳星级"
                                    celebrationOverlay.burst("通关成功！ ${"★".repeat(stars)}", subText, palette.amber, false, dark, motion, CelebrationStyle.TROPHY, hapticOn)
                                    val idx = levels.indexOfFirst { it.optString("id") == id }
                                    val next = levels.getOrNull(idx + 1)
                                    if (next != null) {
                                        val nextBtn = TextView(ctx).apply {
                                            text = "下一关：${next.optString("title", "下一关")} ›"
                                            textSize = 14.5f
                                            typeface = Typeface.DEFAULT_BOLD
                                            gravity = Gravity.CENTER
                                            minHeight = dp(46)
                                            setTextColor(Color.WHITE)
                                            background = make3dButtonDrawable(0xFF22C55E.toInt(), 0xFF15803D.toInt(), 16)
                                            setPadding(dp(14), dp(8), dp(14), dp(11))
                                            attachPressSpring { motion }
                                            setOnClickListener { popSilent(); editor(next, true) }
                                        }
                                        diagHost.addView(nextBtn, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(10) })
                                    }
                                } else {
                                    val subText = if (earnedXp > 0) "+$earnedXp XP · 输出校验通过" else "输出校验全部通过"
                                    celebrationOverlay.burst("编译成功！", subText, 0xFF30D158.toInt(), false, dark, motion, CelebrationStyle.CHECKMARK, hapticOn)
                                }
                            } else {
                                val d = ErrorTranslator.translate(errRaw, src)
                                codeEditor.setErrorLine(d.line)

                                // main:ErrorDiagnosticPanel.vue style diagnostic card
                                val errCard = LinearLayout(ctx).apply {
                                    orientation = 1
                                    setPadding(dp(14), dp(13), dp(14), dp(13))
                                    background = shape(palette.roseBg, 18, (0x70 shl 24) or (palette.rose and 0x00FFFFFF))
                                }
                                val headRow = LinearLayout(ctx).apply {
                                    orientation = 0
                                    gravity = Gravity.CENTER_VERTICAL
                                }
                                headRow.addView(TextView(ctx).apply {
                                    text = "❌ ${d.title}"
                                    textSize = 14f
                                    typeface = Typeface.DEFAULT_BOLD
                                    setTextColor(palette.rose)
                                }, LinearLayout.LayoutParams(0, W, 1f))
                                d.line?.let { ln ->
                                    headRow.addView(TextView(ctx).apply {
                                        text = "第 $ln 行"
                                        textSize = 10.5f
                                        typeface = Typeface.MONOSPACE
                                        setTextColor(palette.rose)
                                        setPadding(dp(7), dp(3), dp(7), dp(3))
                                        background = shape((0x2C shl 24) or (palette.rose and 0x00FFFFFF), 99)
                                    }, LinearLayout.LayoutParams(W, W).apply { marginStart = dp(6) })
                                }
                                errCard.addView(headRow)
                                errCard.addView(TextView(ctx).apply {
                                    text = d.explanation
                                    textSize = 12.8f
                                    setTextColor(ink)
                                    setLineSpacing(0f, 1.35f)
                                    setPadding(0, dp(6), 0, 0)
                                })
                                errCard.addView(TextView(ctx).apply {
                                    text = "💡 修复建议：${d.fixHint}"
                                    textSize = 12f
                                    typeface = Typeface.DEFAULT_BOLD
                                    setTextColor(palette.amber)
                                    setLineSpacing(0f, 1.3f)
                                    setPadding(dp(10), dp(8), dp(10), dp(8))
                                    background = shape(palette.amberBg, 12, (0x44 shl 24) or (palette.amber and 0x00FFFFFF))
                                }, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(8) })
                                if (stdout.isNotBlank()) {
                                    errCard.addView(TextView(ctx).apply {
                                        text = "输出：$stdout"
                                        textSize = 11.5f
                                        typeface = Typeface.MONOSPACE
                                        setTextColor(sub)
                                        setPadding(0, dp(7), 0, 0)
                                    })
                                }
                                if (d.raw.isNotBlank()) {
                                    var rawShown = false
                                    val rawView = TextView(ctx).apply {
                                        visibility = View.GONE
                                        text = d.raw
                                        textSize = 11f
                                        typeface = Typeface.MONOSPACE
                                        setTextIsSelectable(true)
                                        setTextColor(palette.rose)
                                        setPadding(dp(10), dp(8), dp(10), dp(8))
                                        background = shape(palette.codeBg, 11, palette.codeBorder)
                                    }
                                    val rawToggle = TextView(ctx).apply {
                                        text = "查看原始输出 ▾"
                                        textSize = 11f
                                        typeface = Typeface.DEFAULT_BOLD
                                        setTextColor(sub)
                                        setPadding(0, dp(8), 0, 0)
                                        setOnClickListener {
                                            rawShown = !rawShown
                                            rawView.visibility = if (rawShown) View.VISIBLE else View.GONE
                                            text = if (rawShown) "收起原始输出 ▴" else "查看原始输出 ▾"
                                        }
                                    }
                                    errCard.addView(rawToggle)
                                    errCard.addView(rawView, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(5) })
                                }
                                diagHost.addView(errCard, LinearLayout.LayoutParams(F, W))
                                diagHost.shakeError(motion, hapticOn)
                            }
                            runCatching { board?.play(frames, ok, motion) }
                                .onFailure { CrashLog.record(applicationContext, "board.play", it) }
                            runCatching {
                                if (board != null && !splitMode) scroll.smoothScrollTo(0, maxOf(0, board.top - safe.top - dp(10)))
                            }
                        } catch (t: Throwable) {
                            CrashLog.record(applicationContext, "runJudge.ui", t)
                            runBtn.isEnabled = true
                            runBtn.alpha = 1f
                            diagHost.removeAllViews()
                            diagHost.addView(TextView(ctx).apply {
                                text = "运行结果展示异常：${t.javaClass.simpleName}（可在「我的」页查看错误日志）"
                                textSize = 12.5f
                                setTextColor(palette.rose)
                                setPadding(dp(12), dp(10), dp(12), dp(10))
                                background = shape(palette.roseBg, 14)
                            })
                        }
                    }
                }
            }

            runBtn.setOnClickListener {
                SoundFx.play(Sfx.COMPILE_RUN)
                runJudge(codeEditor.code)
            }

            lateinit var syncTierUi: () -> Unit
            syncTierUi = {
                xpBadge.text = if (tier == 3) "⚡ 1.5× XP" else "+$baseXp XP"
                tierSeg.removeAllViews()
                val options = buildList {
                    if (puzzleObj != null) add(1 to (if (arena) "🧱 积木拼装" else "🧱 积木"))
                    if (arena) add(2 to "</> 真 Java")
                    else if (item != null) {
                        add(2 to "</> 骨架")
                        add(3 to "⚡ 白板 1.5×")
                    }
                }
                options.forEachIndexed { idx, (tVal, txt) ->
                    val on = tier == tVal
                    val tv = TextView(ctx).apply {
                        text = txt
                        textSize = 12f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        typeface = Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER
                        setTextColor(if (on) Color.WHITE else sub)
                        setPadding(dp(8), dp(9), dp(8), dp(9))
                        val bg = if (on) (if (tVal == 1) palette.amber else if (tVal == 3) palette.purple else accent) else 0
                        background = shape(bg, 99)
                        attachPressSpring { motion }
                        setOnClickListener {
                            if (tier != tVal) {
                                tier = tVal
                                SoundFx.play(Sfx.TICK)
                                codeEditor.setErrorLine(null)
                                if (!arena && tVal == 2) codeEditor.setCode(starter, recordUndo = true)
                                if (!arena && tVal == 3) codeEditor.setCode(whiteboard, recordUndo = true)
                                syncTierUi()
                            }
                        }
                    }
                    tierSeg.addView(tv, LinearLayout.LayoutParams(0, W, 1f).apply { if (idx > 0) marginStart = dp(4) })
                }

                val showParsons = tier == 1 && puzzleObj != null
                parsonsHost.visibility = if (showParsons) View.VISIBLE else View.GONE
                codeHost.visibility = if (showParsons) View.GONE else View.VISIBLE
                if (motion) {
                    val active = if (showParsons) parsonsHost else codeHost
                    active.alpha = 0.2f
                    active.animate().alpha(1f).setDuration(200L).setInterpolator(MotionCurves.EASE_IOS).start()
                }
            }

            if (puzzleObj != null) {
                parsonsHost.addView(
                    FadedParsonsView(
                        context = ctx,
                        puzzle = puzzleObj,
                        dark = dark,
                        motion = motion,
                        haptic = hapticOn,
                        onRun = { assembled -> runJudge(assembled) },
                        onSyncToCode = { assembled ->
                            codeEditor.setCode(assembled, recordUndo = true)
                            codeEditor.setErrorLine(null)
                            draft.put("body", assembled)
                            save()
                            tier = 2
                            syncTierUi()
                            toast("已写入代码区，可继续编辑", ToastKind.OK)
                        },
                    ),
                )
            }
            syncTierUi()

            // Offline multi-modal preview card for IO / JDBC / Swing labs
            if (!arena && mode in listOf("io_sandbox", "jdbc_sandbox", "swing_sandbox")) {
                leftHost.group(card = true, gap = 12) {
                    val labelTitle = when (mode) {
                        "io_sandbox" -> "📁 离线虚拟文件系统沙箱"
                        "jdbc_sandbox" -> "🗄 离线 H2-MySQL 示例数据表 (ebook.book)"
                        else -> "🖥 离线 Swing 组件检验器"
                    }
                    label(labelTitle, 13, palette.sky, true)
                    val previewText = when (mode) {
                        "io_sandbox" -> "初始目录：/workspace/source.txt (128B)\n目标产物：按题干完成 File / Stream 复制与读写，下方可标记练习完成。"
                        "jdbc_sandbox" -> "id | name        | price\n1  | Java 核心技术 | ¥99.0\n2  | 算法导论     | ¥128.0\n（移动端仅做 SQL 与 JDBC 语法对照，无内嵌 H2 JVM）"
                        else -> "检测项：JFrame / Layout / JButton / JTextField / ActionListener\n可点运行做关键词检查，完成后手动勾选掌握。"
                    }
                    label(previewText, 12, palette.codeText, gap = 6).apply {
                        typeface = Typeface.MONOSPACE
                        setPadding(dp(10), dp(8), dp(10), dp(8))
                        background = shape(palette.codeBg, 12, palette.codeBorder)
                        layoutParams = LinearLayout.LayoutParams(F, W).apply { topMargin = dp(6) }
                    }
                    button("标记此沙箱实训已完成 (+5 XP)", palette.emerald) {
                        if (!user.obj("practiced").optBoolean(id)) {
                            user.obj("practiced").put(id, true); xp(5)
                            SoundFx.play(Sfx.VICTORY)
                            toast("已标记完成 +5 XP", ToastKind.OK)
                        } else toast("该实训已标记完成", ToastKind.INFO)
                    }
                }
            }

            // 8. Compact 2-Pill Utility Row (Reference Code Sheet + Reset Template)
            val utilRow = LinearLayout(ctx).apply { orientation = 0 }
            if (item != null) {
                val refBtn = TextView(ctx).apply {
                    text = "📖 参考源码"
                    textSize = 13f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    minHeight = dp(44)
                    setTextColor(blue)
                    background = shape(tint, 14, palette.panelBorder)
                    attachPressSpring { motion }
                    setOnClickListener {
                        val sol = item.optString("solutionCode").trimEnd('\n', '\r')
                        GlassSheetDialog.showSheet(ctx, "参考答案与解析", "$mainClassName.java · 点击底部一键载入", dark, motion) { host, d ->
                            if (explanationText.isNotBlank()) {
                                host.addView(TextView(ctx).apply {
                                    text = "📘 做题解析\n$explanationText"
                                    textSize = 12f
                                    setTextColor(palette.sky)
                                    setLineSpacing(0f, 1.38f)
                                    setPadding(dp(11), dp(9), dp(11), dp(9))
                                    background = shape(palette.skyBg, 13, (0x44 shl 24) or (palette.sky and 0x00FFFFFF))
                                }, LinearLayout.LayoutParams(F, W).apply { bottomMargin = dp(8) })
                            }
                            val lines = sol.lines()
                            val ideBox = LinearLayout(ctx).apply {
                                orientation = 0
                                background = shape(palette.codeBg, 16, palette.codeBorder)
                                setPadding(dp(10), dp(11), dp(12), dp(11))
                            }
                            ideBox.addView(TextView(ctx).apply {
                                text = lines.indices.joinToString("\n") { (it + 1).toString() }
                                textSize = 11.5f
                                typeface = Typeface.MONOSPACE
                                gravity = Gravity.END
                                setTextColor(palette.codeGutterText)
                                setLineSpacing(0f, 1.32f)
                                setPadding(0, 0, dp(8), 0)
                            })
                            ideBox.addView(View(ctx).apply {
                                setBackgroundColor(if (dark) 0x1EFFFFFF else 0x18000000)
                            }, LinearLayout.LayoutParams(dp(1), F).apply { marginEnd = dp(9) })
                            ideBox.addView(TextView(ctx).apply {
                                text = JavaSyntax.highlight(sol, dark = dark)
                                textSize = 12f
                                typeface = Typeface.MONOSPACE
                                setTextColor(palette.codeText)
                                setLineSpacing(0f, 1.32f)
                                setTextIsSelectable(true)
                            })
                            host.addView(HorizontalScrollView(ctx).apply {
                                isHorizontalScrollBarEnabled = false
                                addView(ideBox)
                            }, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(6) })

                            val loadBtn = TextView(ctx).apply {
                                text = "一键载入到编辑器"
                                textSize = 14f
                                typeface = Typeface.DEFAULT_BOLD
                                gravity = Gravity.CENTER
                                minHeight = dp(46)
                                setTextColor(Color.WHITE)
                                background = make3dButtonDrawable(0xFF2563EB.toInt(), 0xFF1D4ED8.toInt(), 16)
                                setPadding(dp(14), dp(8), dp(14), dp(11))
                                attachPressSpring { motion }
                                setOnClickListener {
                                    codeEditor.setCode(sol, recordUndo = true)
                                    codeEditor.setErrorLine(null)
                                    tier = 2
                                    syncTierUi()
                                    SoundFx.play(Sfx.GEM, 0.7f)
                                    toast("已载入参考源码", ToastKind.OK)
                                    d.dismissAnimated()
                                }
                            }
                            host.addView(loadBtn, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(12) })
                        }
                    }
                }
                utilRow.addView(refBtn, LinearLayout.LayoutParams(0, W, 1f).apply { marginEnd = dp(8) })
            }
            val resetBtn = TextView(ctx).apply {
                text = "↻ 重置模板"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                minHeight = dp(44)
                setTextColor(palette.rose)
                background = shape(palette.roseBg, 14, (0x44 shl 24) or (palette.rose and 0x00FFFFFF))
                attachPressSpring { motion }
                setOnClickListener {
                    GlassSheetDialog.confirm(ctx, "重置代码", "恢复到当前模式的初始模板代码？", "恢复", danger = true, dark = dark, motion = motion) {
                        val targetTpl = if (!arena && tier == 3) whiteboard else starter
                        codeEditor.setCode(targetTpl, recordUndo = true)
                        codeEditor.setErrorLine(null)
                        toast("已恢复初始模板", ToastKind.INFO)
                    }
                }
            }
            utilRow.addView(resetBtn, LinearLayout.LayoutParams(0, W, 1f))
            leftHost.addView(utilRow, LinearLayout.LayoutParams(F, W).apply { topMargin = dp(12) })
        }

        pushSplit(
            contextKey = if (arena) "arena" else "forge",
            portrait = { buildEditor(this, this, splitMode = false) },
            split = { leftCol, rightCol -> buildEditor(leftCol, rightCol, splitMode = true) },
        )
    }
}
