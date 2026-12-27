package cn.javacombat.adventure

import android.app.*
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.view.animation.PathInterpolator
import android.widget.*
import androidx.compose.runtime.*
import org.json.*
import java.util.concurrent.Executors

internal fun JSONArray.objects() = List(length()) { getJSONObject(it) }
internal fun JSONArray.strings() = List(length()) { getString(it) }
internal fun JSONObject.obj(k: String) = optJSONObject(k) ?: JSONObject().also { put(k, it) }
internal fun JSONObject.arr(k: String) = optJSONArray(k) ?: JSONArray().also { put(k, it) }
internal const val F = -1
internal const val W = -2
internal typealias Column = LinearLayout

class MainActivity : Activity() {
    internal val worker = Executors.newSingleThreadExecutor()
    private lateinit var composition: NativeComposition
    private lateinit var glassFrame: GlassFrame
    private lateinit var pageHost: FrameLayout
    private lateinit var hyperDock: HyperOs4Dock

    private val storage by lazy { getSharedPreferences("interactive_progress", 0) }
    private val envelope by lazy { runCatching { JSONObject(storage.getString("state", "{}")!!) }.getOrDefault(JSONObject()) }
    internal val user by lazy { envelope.obj("state") }
    internal fun save() { storage.edit().putString("state", envelope.put("primary", true).toString()).apply() }
    internal fun xp(n: Int) { user.put("xp", user.optInt("xp") + n); save() }
    internal fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun json(name: String) = assets.open("$name.json").bufferedReader().use { JSONArray(it.readText()).objects() }
    internal val courses by lazy { json("catalog") }
    internal val labs by lazy { json("labs") }
    internal val levels by lazy { json("arena-levels") }
    internal val papers by lazy { json("papers") }
    internal val bank by lazy { json("question-bank") }
    internal val byId by lazy { bank.associateBy { it.getString("id") } }

    internal val dark get() = when (user.optString("mode", "auto")) {
        "light" -> false
        "dark" -> true
        else -> resources.configuration.uiMode and 48 == 32
    }
    internal val motion get() = user.optBoolean("motion", true) && android.animation.ValueAnimator.areAnimatorsEnabled()
    internal val effects get() = user.optBoolean("effects", true)
    internal val avatar get() = Art.resolveAvatar(this, user.optString("avatar", Art.DEFAULT_AVATAR))

    internal val ink get() = if (dark) 0xFFEEF5FF.toInt() else 0xFF142A46.toInt()
    internal val sub get() = if (dark) 0xFFABBFDC.toInt() else 0xFF536B87.toInt()
    internal val panel get() = if (dark) 0xF51C2A40.toInt() else 0xFAFFFFFF.toInt()
    internal val tint get() = if (dark) 0xFF283E61.toInt() else 0xFFE5EFFF.toInt()
    internal val blue get() = if (dark) 0xFF91C5FF.toInt() else 0xFF135FD7.toInt()
    internal val accent = 0xFF2169ED.toInt()

    internal fun dp(x: Int) = (x * resources.displayMetrics.density + 0.5f).toInt()
    internal fun shape(c: Int, r: Int) = GradientDrawable().apply { cornerRadius = dp(r).toFloat(); setColor(c) }
    internal fun View.press(fill: Int, r: Int = 22, fn: () -> Unit) {
        background = RippleDrawable(ColorStateList.valueOf(0x404578DC), shape(fill, r), null)
        isSoundEffectsEnabled = user.optBoolean("sound", true)
        setOnClickListener {
            if (user.optBoolean("haptic", true)) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            fn()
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
            if (click != null) press(panel, 23, click) else if (card) background = shape(panel, 23)
            if (card) {
                elevation = dp(2).toFloat()
                if (Build.VERSION.SDK_INT >= 28) outlineSpotShadowColor = 0x42385E87
            }
            setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
        }
        addView(v)
        v.body()
        return v
    }

    internal fun Column.label(
        s: String,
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
            setLineSpacing(0f, 1.12f)
            layoutParams = LinearLayout.LayoutParams(if (flex) 0 else if (fill != null) F else W, W, if (flex) 1f else 0f).apply {
                topMargin = dp(gap)
            }
            if (action != null) {
                press(fill ?: 0, 24, action)
                gravity = Gravity.CENTER
                minHeight = dp(46)
                setPadding(dp(9), dp(7), dp(9), dp(7))
            }
        }
        addView(v)
        return v
    }

    internal fun Column.button(s: String, fn: () -> Unit) = label(s, 16, Color.WHITE, true, 14, fill = accent, action = fn)

    internal fun Column.tile(s: String, desc: String = "", fn: () -> Unit) {
        group(true, true, 10, 16, fn) {
            val v = LinearLayout(this@MainActivity).apply { orientation = 1 }
            addView(v, LinearLayout.LayoutParams(0, W, 1f))
            v.label(s, 16, ink, true)
            if (desc.isNotBlank()) v.label(desc, 13, sub, gap = 5)
            label("  ›", 23, blue, true)
        }
    }

    internal fun Column.input(value: String, hintText: String, lines: Int = 1): EditText {
        val e = EditText(this@MainActivity).apply {
            setText(value)
            hint = hintText
            setHintTextColor(sub)
            setTextColor(ink)
            textSize = 15f
            setSingleLine(lines == 1)
            minLines = lines
            gravity = Gravity.TOP
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = shape(tint, 16)
            if (lines > 1) typeface = Typeface.MONOSPACE
            layoutParams = LinearLayout.LayoutParams(F, W).apply { topMargin = dp(12) }
        }
        addView(e)
        return e
    }

    /**
     * Renders avatars (size > 0) with FIT_CENTER or full-width exam/lab screenshots (size == 0)
     * inside a crisp rounded white card backed by AspectImageView so textures always appear cleanly.
     */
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
                setOnClickListener {
                    if (user.optBoolean("haptic", true)) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    if (fn != null) fn() else ZoomImageDialog.show(this@MainActivity, bmp)
                }
            }
            card.addView(AspectImageView(this@MainActivity, bmp), FrameLayout.LayoutParams(F, W))
            addView(card)
        } else {
            val bmp = Art.getAvatar(this@MainActivity, name)
            val img = ImageView(this@MainActivity).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageBitmap(bmp)
                contentDescription = name
                clipToOutline = true
                if (fn != null) press(0, 24, fn)
            }
            addView(img, dp(size), dp(size))
        }
    }

    private var version by mutableIntStateOf(0)
    internal var tab = 0
    private var prevTab = 0
    private var prevDepth = 0
    internal var extra = false
    private val stack = mutableListOf<Column.() -> Unit>()
    private val offsets = mutableListOf<Int>()
    internal lateinit var scroll: ScrollView
    private lateinit var body: Column
    private var safe = Rect()
    private var keyboard = 0
    internal var flush: (() -> Unit)? = null

    internal fun refresh() {
        if (::scroll.isInitialized) offsets[stack.size] = scroll.scrollY
        version++
    }

    internal fun push(page: Column.() -> Unit) {
        flush?.invoke(); flush = null
        offsets[stack.size] = scroll.scrollY
        prevDepth = stack.size
        stack.add(page)
        offsets.add(0)
        version++
    }

    internal fun select(index: Int) {
        flush?.invoke(); flush = null
        prevTab = tab
        prevDepth = stack.size
        tab = index.coerceIn(0, 4)
        stack.clear()
        offsets.clear()
        offsets.add(0)
        if (::hyperDock.isInitialized) hyperDock.setSelectedTab(tab, animate = motion)
        version++
    }

    internal fun back() {
        flush?.invoke(); flush = null
        if (stack.isNotEmpty()) {
            prevDepth = stack.size
            stack.removeAt(stack.lastIndex)
            offsets.removeAt(offsets.lastIndex)
            version++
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
        glassFrame.invalidate()

        val home = tab == 0 && stack.isEmpty()
        val hero = if (home) body.getChildAt(0) else null
        if (hero is FrameLayout) {
            val lp = hero.layoutParams
            val h = dp(maxOf(267, (248 * resources.configuration.fontScale).toInt())) + safe.top
            if (lp.height != h) {
                lp.height = h
                hero.layoutParams = lp
            }
            hero.getChildAt(1)?.setPadding(safe.left + dp(20), safe.top + dp(8), safe.right + dp(20), 0)
        }
        val showDock = stack.isEmpty() && keyboard <= safe.bottom
        body.setPadding(
            if (home) 0 else safe.left + dp(18),
            if (home) 0 else safe.top + dp(9),
            if (home) 0 else safe.right + dp(18),
            maxOf(safe.bottom, keyboard) + dp(if (stack.isEmpty()) 112 else 32),
        )
        if (home) (body.getChildAt(1) as? LinearLayout)?.setPadding(safe.left + dp(18), 0, safe.right + dp(18), 0)

        if (::hyperDock.isInitialized) {
            val lp = hyperDock.layoutParams as FrameLayout.LayoutParams
            lp.setMargins(safe.left + dp(16), 0, safe.right + dp(16), safe.bottom + dp(12))
            hyperDock.layoutParams = lp
            hyperDock.setDockVisible(showDock, animate = motion)
        }
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        val prefs = getSharedPreferences("display", 0)
        if (!user.has("mode")) user.put("mode", prefs.getString("mode", "auto"))
        if (!user.has("motion")) user.put("motion", prefs.getBoolean("motion", true))
        val rawAvatar = user.optString("avatar", prefs.getString("avatar", Art.DEFAULT_AVATAR))
        user.put("avatar", Art.resolveAvatar(this, rawAvatar))

        tab = (saved?.getInt("tab") ?: 0).coerceIn(0, 4)
        prevTab = tab
        offsets.add(0)

        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        else @Suppress("DEPRECATION") { window.decorView.systemUiVisibility = 1792 }
        window.statusBarColor = 0
        window.navigationBarColor = 0
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) 3 else 1
            }
        }

        // Persistent root GlassFrame + pageHost + HyperOS 4 floating draggable dock
        glassFrame = GlassFrame(this)
        pageHost = FrameLayout(this)
        hyperDock = HyperOs4Dock(
            context = this,
            onSelect = { idx -> select(idx) },
            onReselect = {
                if (::scroll.isInitialized) scroll.smoothScrollTo(0, 0)
            },
        )
        hyperDock.onVisualChanged = { glassFrame.invalidate() }

        glassFrame.pageHost = pageHost
        glassFrame.dockView = hyperDock
        glassFrame.addView(pageHost, FrameLayout.LayoutParams(F, F))
        glassFrame.addView(hyperDock, FrameLayout.LayoutParams(F, dp(62), Gravity.BOTTOM))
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
        worker.execute { bank; byId; levels; labs; papers }
    }

    private fun renderPage(): View {
        if (Build.VERSION.SDK_INT >= 30) window.insetsController?.setSystemBarsAppearance(if (dark) 0 else 24, 24)
        else @Suppress("DEPRECATION") { window.decorView.systemUiVisibility = 1792 or if (dark) 0 else 8208 }

        glassFrame.darkTheme = dark
        glassFrame.effectsEnabled = effects
        glassFrame.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (dark) intArrayOf(0xFF182B48.toInt(), 0xFF0C1425.toInt())
            else intArrayOf(0xFFDCECFF.toInt(), 0xFFF5F8FE.toInt()),
        )

        hyperDock.updateStyle(
            dark = dark,
            effects = effects,
            motion = motion,
            haptic = user.optBoolean("haptic", true),
            sound = user.optBoolean("sound", true),
        )
        hyperDock.setSelectedTab(tab, animate = motion)

        scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            setOnScrollChangeListener { _, _, _, _, _ -> glassFrame.invalidate() }
        }
        body = LinearLayout(this).apply { orientation = 1 }
        scroll.addView(body, F, W)

        if (stack.isEmpty()) {
            when (tab) {
                0 -> body.home()
                1 -> body.challenges()
                2 -> body.programs()
                3 -> body.review()
                4 -> body.profile()
            }
        } else {
            body.label("‹   返回", 16, blue, true, action = ::back)
            stack.last().invoke(body)
        }
        insets()

        val y = offsets.last()
        if (y > 0) scroll.let { view -> view.post { view.scrollTo(0, y); glassFrame.invalidate() } }

        val depth = stack.size
        if (motion && y == 0) {
            val interp = PathInterpolator(0.32f, 0.72f, 0f, 1f)
            if (depth == 0 && prevDepth == 0 && tab != prevTab) {
                body.alpha = 0.25f
                body.translationX = dp(if (tab > prevTab) 26 else -26).toFloat()
                body.animate().alpha(1f).translationX(0f).setDuration(300).setInterpolator(interp).start()
            } else {
                body.alpha = 0.35f
                body.translationY = dp(18).toFloat()
                body.animate().alpha(1f).translationY(0f).setDuration(320).setInterpolator(interp).start()
            }
        }
        prevTab = tab
        prevDepth = depth
        glassFrame.post { glassFrame.invalidate() }
        return scroll
    }

    override fun onSaveInstanceState(out: Bundle) {
        out.putInt("tab", tab)
        super.onSaveInstanceState(out)
    }

    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        flush?.invoke()
        refresh()
    }

    override fun onPause() {
        flush?.invoke()
        save()
        super.onPause()
    }

    override fun onDestroy() {
        worker.shutdownNow()
        composition.dispose()
        super.onDestroy()
    }

    private fun Column.home() {
        val banner = FrameLayout(this@MainActivity)
        addView(banner, F, dp(270))
        banner.addView(
            Island(context, dark, motion, avatar, onTick = {
                if (::scroll.isInitialized && scroll.scrollY > 0 && effects) glassFrame.invalidate()
            }),
            F,
            F,
        )
        val hero = LinearLayout(context).apply { orientation = 1 }
        banner.addView(hero, F, F)
        hero.group(true, gap = 0) {
            label(" ›_ ", 17, Color.WHITE, true).apply {
                background = shape(accent, 10)
                gravity = Gravity.CENTER
                minHeight = dp(34)
            }
            label("  JavaCombat", 20, ink, true, flex = true)
            addView(
                Glyph(context, 5, ink).apply {
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    contentDescription = "搜索"
                    press(panel) { search() }
                },
                dp(44),
                dp(44),
            )
            pic(avatar, 46) { select(4) }
        }
        val last = user.optString("nativeLesson", "u1-c1")
        val card = courses.flatMap { it.arr("cards").objects() }.find { it.optString("id") == last }
        val intro = !user.optBoolean("onboarded")
        hero.label(if (intro) "●  零基础入门   ·   " + user.optInt("step", 1) + " / 8" else "●  上次学习", 13, ink, true, 24)
        hero.label(if (intro) "初识 Java" else card?.optString("title") ?: "学习地图", if (intro) 29 else 20, ink, true, 6).apply {
            maxWidth = (resources.displayMetrics.widthPixels * 0.48f).toInt()
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        hero.label(if (intro) "  开始冒险   ›  " else "  继续学习   ›  ", 16, Color.WHITE, true, 14, fill = accent) {
            if (intro) tutorial() else lessonById(last)
        }.apply { layoutParams = LinearLayout.LayoutParams(W, W).also { it.topMargin = dp(14) } }

        group(gap = 0) {
            val progress = user.obj("progress")
            val all = progress.keys().asSequence().mapNotNull { progress.optJSONObject(it) }.toList()
            val today = if (user.optString("day") == day()) user.optInt("today") else 0
            group(true, true, 12, 10) {
                for ((v, t) in listOf("$today" to "今日答题", all.count { due(it) }.toString() to "待复习", all.count { it.optString("status") == "mastered" }.toString() to "已掌握"))
                    label("$v\n$t", 14, ink, true, flex = true) { select(3) }
            }
            group(true, gap = 12) {
                label("学习地图", 22, ink, true, flex = true)
                label("入门学院   ›", 14, blue, true) { tutorial() }
            }
            group(true, true, 4, 4) {
                listOf("主线课程", "拓展秘境").forEachIndexed { i, t ->
                    val on = (i == 1) == extra
                    label(t, 15, if (on) blue else sub, true, flex = true, fill = if (on) tint else 0) {
                        extra = i == 1
                        refresh()
                    }
                }
            }
            courses.filter { it.optBoolean("isExtension") == extra }.forEach { u ->
                val cards = u.arr("cards").objects()
                val unitIconBmp = Art.get(context, u.optString("icon"))
                group(true, true, 12, 14, { unit(u) }) {
                    if (unitIconBmp != null) {
                        val iconView = ImageView(context).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            setImageBitmap(unitIconBmp)
                            background = shape(tint, 16)
                            setPadding(dp(4), dp(4), dp(4), dp(4))
                            clipToOutline = true
                            contentDescription = u.optString("title")
                        }
                        addView(iconView, dp(48), dp(48))
                    } else {
                        addView(
                            Glyph(context, if (u.optInt("id") % 2 == 1) 0 else 2, blue).apply {
                                background = shape(tint, 16)
                                setPadding(dp(11), dp(11), dp(11), dp(11))
                            },
                            dp(48),
                            dp(48),
                        )
                    }
                    val details = LinearLayout(context).apply { orientation = 1; setPadding(dp(14), 0, 0, 0) }
                    addView(details, LinearLayout.LayoutParams(0, W, 1f))
                    val done = cards.count { user.obj("read").optBoolean(it.getString("id")) }
                    details.label("UNIT  " + u.optInt("id").toString().padStart(2, '0') + "    ·    $done / ${cards.size} 节", 12, sub, true)
                    details.label(u.getString("title"), 17, ink, true, 3)
                    label(" ›", 24, blue, true)
                }
            }
        }
    }

    private fun search() {
        val field = EditText(this).apply { hint = "搜索课程、考点与实训"; setSingleLine() }
        AlertDialog.Builder(this).setTitle("搜索").setView(field).setPositiveButton("搜索") { _, _ ->
            val word = field.text.toString().trim()
            if (word.isNotBlank()) push {
                label("搜索  ·  $word", 22, ink, true)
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
                    tile(l.getString("title")) { editor(l, false) }
                }
                if (count == 0) label("没有匹配的课程或实训", 16, sub, gap = 20)
            }
        }.setNegativeButton("取消", null).show()
    }

    private fun unit(u: JSONObject) = push {
        label(u.getString("title"), 25, ink, true)
        label(u.getString("summary"), 15, sub, gap = 10)
        u.arr("cards").objects().forEachIndexed { i, c -> tile("${i + 1}    " + c.getString("title")) { lessonById(c.getString("id")) } }
        button("单元试炼") { quiz(bank.filter { it.optInt("unitId") == u.optInt("id") }.shuffled()) }
    }

    private fun clean(s: String) = s.replace("**", "").replace("`", "")

    private fun lessonById(id: String) {
        val cards = courses.flatMap { it.arr("cards").objects() }
        val c = cards.find { it.getString("id") == id } ?: return
        user.put("nativeLesson", id)
        save()
        push {
            label(c.getString("title"), 24, ink, true)
            label(clean(c.optString("plainExplain")), 16, ink, gap = 12)
            group(card = true) {
                label("考点精讲", 17, blue, true)
                c.arr("bullets").strings().forEach { label("•  " + clean(it), 15, ink, gap = 10) }
            }
            val code = c.optString("codeExample", "")
            if (code.isNotBlank() && code != "null") {
                group(card = true) { label(code, 14).apply { typeface = Typeface.MONOSPACE; setTextIsSelectable(true) } }
                button("动手编程") { editor(null, false, code) }
            }
            if (c.optString("trap").isNotBlank()) group(card = true) {
                label("易错点", 16, blue, true)
                label(clean(c.optString("trap")), gap = 8)
            }
            val qs = bank.filter { it.optString("kpId") == id }
            if (qs.isNotEmpty()) button("配套练习   ·   ${qs.size} 题") { quiz(qs) }
            button("完成学习，返回目录") {
                if (!user.obj("read").optBoolean(id)) { user.obj("read").put(id, true); xp(10) }
                back()
            }
        }
    }

    private fun tutorial() {
        val steps = listOf(
            "编程与电脑" to "程序是一系列明确的指令。Java 源文件以什么结尾？",
            "认识工具" to "将源代码编译成字节码的命令是？",
            "第一句输出" to "哪个方法能输出一行文字？",
            "移动角色" to "角色在第 1 格，向右走两步到第几格？",
            "变量" to "哪个类型可以保存整数 42？",
            "判断" to "当 x 为 3，哪个条件成立？",
            "循环" to "从 i=0 开始，每次加一，i<3 时循环几次？",
            "毕业小测" to "Java 字节码由谁执行？",
        )
        val choices = listOf(".java|.jpg|.class", "javac|java|JVM", "println|length|size", "3|2|4", "int|boolean|void", "x > 2|x == 2|x < 1", "3|4|2", "JVM|编辑器|javac")
        var i = (user.optInt("step", 1) - 1).coerceIn(0, 7)
        push {
            label("入门学院    ${i + 1} / 8", 14, blue, true)
            label(steps[i].first, 26, ink, true, 10)
            group(card = true) { label(steps[i].second, 18, ink, true) }
            val options = choices[i].split("|")
            options.shuffled().forEach { a ->
                tile(a) {
                    if (a != options.first()) toast("再试一次")
                    else if (i == 7) {
                        if (!user.optBoolean("onboarded")) xp(40)
                        user.put("onboarded", true).put("step", 1)
                        save()
                        back()
                    } else {
                        user.put("step", ++i + 1)
                        save()
                        refresh()
                    }
                }
            }
        }
    }

    private fun Column.profile() {
        label("我的", 28, ink, true, 12)
        group(card = true) {
            group(true, gap = 0) {
                pic(avatar, 80)
                label("   " + user.optString("name", "见习魔导士") + "\n   Lv. " + (1 + kotlin.math.sqrt(user.optInt("xp") / 120.0).toInt()) + "    ·    " + user.optInt("xp") + " XP", 17, ink, true, flex = true) {
                    val e = EditText(context).apply { setText(user.optString("name", "见习魔导士")); setSingleLine() }
                    AlertDialog.Builder(context).setTitle("昵称").setView(e).setPositiveButton("保存") { _, _ ->
                        user.put("name", e.text.toString().trim().take(16).ifBlank { "见习魔导士" })
                        save()
                        refresh()
                    }.show()
                }
            }
            courses.chunked(6).forEach { row ->
                group(true, gap = 8) {
                    row.forEach { u ->
                        val path = u.getString("icon")
                        val name = Art.resolveAvatar(context, path)
                        val img = ImageView(context).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            setImageBitmap(Art.getAvatar(context, path))
                            contentDescription = name
                            clipToOutline = true
                            setPadding(dp(4), dp(4), dp(4), dp(4))
                            press(if (name == avatar) tint else 0, 18) {
                                user.put("avatar", name)
                                save()
                                refresh()
                            }
                        }
                        addView(img, LinearLayout.LayoutParams(0, dp(52), 1f))
                    }
                }
            }
        }
        label("外观与反馈", 19, ink, true, 22)
        group(true, true, 12, 5) {
            listOf("light" to "浅色", "dark" to "深色", "auto" to "跟随系统").forEach { (k, t) ->
                label(t, 14, blue, true, flex = true, fill = if (user.optString("mode") == k) tint else 0) {
                    user.put("mode", k)
                    save()
                    refresh()
                }
            }
        }
        group(card = true) {
            listOf("motion" to "动态场景与转场", "effects" to "渐进模糊与玻璃底栏", "haptic" to "触感反馈", "sound" to "按键音效").forEach { (k, t) ->
                if (k == "effects" && Build.VERSION.SDK_INT < 31) return@forEach
                val sw = Switch(context).apply {
                    text = t
                    textSize = 16f
                    setTextColor(ink)
                    minHeight = dp(54)
                    isChecked = user.optBoolean(k, true)
                    setOnCheckedChangeListener { _, value ->
                        user.put(k, value)
                        save()
                        refresh()
                    }
                }
                addView(sw, F, W)
            }
        }
        tile("JavaCombat   1.2.0", "开源许可与离线数据") {
            push { label(assets.open("NOTICE.txt").bufferedReader().use { it.readText() }, 14, sub).setTextIsSelectable(true) }
        }
    }

    private fun day() = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.ROOT).format(java.util.Date())
    private fun due(p: JSONObject?) = p != null && (p.optString("status") == "review" || p.optLong("next_review_at") <= System.currentTimeMillis())

    private fun Column.review() {
        label("复习", 28, ink, true, 12)
        val pending = bank.filter { due(user.obj("progress").optJSONObject(it.getString("id"))) }
        val favorites = user.arr("favorite").strings().mapNotNull { byId[it] }
        group(card = true) {
            label("今天待复习   ${pending.size}", 20, ink, true)
            button(if (pending.isEmpty()) "随机练习 20 题" else "开始复习") { quiz(pending.ifEmpty { bank.shuffled().take(20) }) }
        }
        tile("我的收藏", "${favorites.size} 题") { quiz(favorites) }
        tile("顺序刷题", "${bank.size} 题") { quiz(bank) }
        tile("模拟试卷", "${papers.size} 套") {
            push {
                label("模拟试卷", 24, ink, true)
                papers.forEach { p ->
                    tile(p.optString("title"), "${p.arr("questionIds").length()} 题") {
                        quiz(p.arr("questionIds").strings().mapNotNull { byId[it] }, p.getString("id"))
                    }
                }
            }
        }
        label("专项练习", 19, ink, true, 22)
        val kinds = mapOf("mcq" to "单选", "tf" to "判断", "coding" to "编程", "short_answer" to "简答", "fill" to "填空", "code_trace" to "读程序", "bug_hunt" to "挑错")
        bank.groupBy { it.optString("type") }.forEach { (k, qs) -> tile(kinds[k] ?: k, "${qs.size} 题") { quiz(qs.shuffled()) } }
    }

    private fun record(id: String, correct: Boolean) {
        val p = user.obj("progress").obj(id)
        val key = if (correct) "correct_count" else "wrong_count"
        val box = if (correct) p.optInt("box") + 1 else 0
        val days = when (box) { 0 -> 0.04; 1 -> 1.0; 2 -> 3.0; else -> minOf(365.0, p.optDouble("interval_days", 3.0) * 2.5) }
        p.put(key, p.optInt(key) + 1)
            .put("attempts", p.optInt("attempts") + 1)
            .put("box", box)
            .put("interval_days", days)
            .put("next_review_at", System.currentTimeMillis() + (days * 86400000).toLong())
            .put("last_correct", if (correct) 1 else 0)
            .put("status", if (!correct) "review" else if (box >= 2) "mastered" else "learning")
        user.put("today", if (user.optString("day") == day()) user.optInt("today") + 1 else 1).put("day", day())
        xp(if (correct) 5 else 0)
    }

    private fun quiz(qs: List<JSONObject>, paper: String = "") {
        if (qs.isEmpty()) { toast("暂无题目"); return }
        val draft = if (paper.isBlank()) JSONObject() else user.obj("nativePapers").obj(paper)
        val duration = papers.find { it.optString("id") == paper }?.optInt("durationMinutes", 90) ?: 90
        val expires = draft.optLong("expires", System.currentTimeMillis() + duration * 60000L)
        if (paper.isNotBlank()) { draft.put("expires", expires); save() }
        var pos = draft.optInt("position").coerceIn(qs.indices)
        var score = draft.optInt("score")
        var graded = draft.optBoolean("graded")
        var right = draft.optBoolean("right")
        var reply = draft.optString("reply")
        fun store() {
            draft.put("position", pos).put("score", score).put("graded", graded).put("right", right).put("reply", reply)
            save()
        }
        push {
            if (paper.isNotBlank() && pos < qs.size) {
                val timer = label("模拟练习", 14, blue, true)
                timer.post(object : Runnable {
                    override fun run() {
                        if (!timer.isAttachedToWindow || pos >= qs.size) return
                        val left = (expires - System.currentTimeMillis()) / 1000
                        if (left <= 0) {
                            toast("限时已到，已结束本次练习")
                            flush = null
                            pos = qs.size
                            user.obj("nativePapers").remove(paper)
                            save()
                            offsets[stack.size] = 0
                            version++
                        } else {
                            timer.text = "剩余时间    " + (left / 60) + ":" + (left % 60).toString().padStart(2, '0')
                            timer.postDelayed(this, 1000)
                        }
                    }
                })
            }
            if (pos >= qs.size) {
                label("练习完成", 26, ink, true)
                group(card = true) { label("答对   $score / ${qs.size}", 24, blue, true); label("答错的题目已加入复习。", gap = 8) }
                button("返回") { back() }
            } else {
                val q = qs[pos]
                val id = q.getString("id")
                val type = q.optString("type")
                val fav = user.arr("favorite")
                val idx = fav.strings().indexOf(id)
                val answer = if (type == "tf") if (q.optBoolean("answer")) "正确" else "错误" else q.optString("answer")
                group(true, gap = 0) {
                    label("第 ${pos + 1} / ${qs.size} 题", 15, blue, true, flex = true)
                    label(if (idx < 0) "☆ 收藏" else "★ 已收藏", 14, blue, true) {
                        if (idx < 0) fav.put(id) else fav.remove(idx)
                        flush?.invoke(); save(); refresh()
                    }
                }
                group(card = true) {
                    label(q.optString("stem"), 17, ink, true)
                    q.arr("images").strings().forEach { img -> pic(img, 0) { zoom(img) } }
                }
                fun grade(v: String, manual: Boolean? = null) {
                    if (graded || pos >= qs.size) return
                    fun norm(t: String) = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFKC).lowercase().filterNot { it.isWhitespace() }
                    reply = v
                    right = manual ?: if (type == "short_answer") q.arr("keywords").strings().count { norm(v).contains(norm(it)) } >= 2
                    else (listOf(answer) + q.arr("acceptedAnswers").strings()).any { norm(it) == norm(v) }
                    graded = true
                    flush = null
                    if (right) score++
                    record(id, right)
                    store()
                    refresh()
                }
                val opts = if (type == "tf") listOf("正确" to "正确", "错误" to "错误")
                else q.arr("options").objects().map { it.optString("key") to (it.optString("key") + "    " + it.optString("text")) }
                if (!graded) {
                    if (opts.isNotEmpty()) opts.forEach { (k, t) -> tile(t) { grade(k) } }
                    else {
                        val e = input(reply, "填写答案", if (type == "coding") 7 else 2)
                        flush = { reply = e.text.toString(); store() }
                        if (type == "coding") {
                            button("查看参考并自评") {
                                AlertDialog.Builder(context).setMessage("$answer\n" + q.optString("explanation"))
                                    .setPositiveButton("通过") { _, _ -> grade(e.text.toString(), true) }
                                    .setNegativeButton("需要复习") { _, _ -> grade(e.text.toString(), false) }.show()
                            }
                        } else button("提交答案") { if (e.text.isNotBlank()) grade(e.text.toString()) }
                    }
                } else {
                    group(card = true) {
                        label(if (right) "回答正确   +5 XP" else "已加入复习", 18, blue, true)
                        label("你的答案    $reply", gap = 10)
                        label("参考答案    $answer", 16, ink, true, 10)
                        label(q.optString("explanation"), 15, sub, gap = 10)
                    }
                    button(if (pos + 1 == qs.size) "查看结果" else "下一题") {
                        pos++; graded = false; reply = ""
                        if (pos == qs.size && paper.isNotEmpty()) { user.obj("nativePapers").remove(paper); save() } else store()
                        offsets[stack.size] = 0
                        version++
                    }
                }
            }
        }
    }

    private fun zoom(img: String) {
        val bmp = Art.get(this, img)
        if (bmp != null) ZoomImageDialog.show(this, bmp) else toast("图片加载失败：$img")
    }

    private fun Column.challenges() {
        label("代码战场", 27, ink, true, 12)
        label("编写指令，收集宝石，抵达传送门。", 15, sub, gap = 6)
        Art.get(context, "coco-assets/pages/courses/banners/arena-dueling-grounds.png")?.let { bmp ->
            val card = FrameLayout(context).apply {
                background = shape(tint, 18)
                clipToOutline = true
                layoutParams = LinearLayout.LayoutParams(F, dp(112)).apply { topMargin = dp(12) }
                elevation = dp(2).toFloat()
            }
            card.addView(
                ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageBitmap(bmp)
                    contentDescription = "代码战场横幅"
                },
                FrameLayout.LayoutParams(F, F),
            )
            addView(card)
        }
        levels.forEachIndexed { i, l ->
            tile((if (user.obj("passed").optBoolean(l.getString("id"))) "✓  " else "${i + 1}   ") + l.getString("title"), l.optString("subtitle")) {
                editor(l, true)
            }
        }
    }

    private fun Column.programs() {
        label("编程实训", 27, ink, true, 12)
        button("自由编程   ›") { editor(null, false) }
        labs.forEach { l ->
            tile(l.getString("title"), if (user.obj("practiced").optBoolean(l.getString("id"))) "已练习" else "单元 " + l.optInt("unitId")) {
                editor(l, false)
            }
        }
    }

    private fun blocks(puzzle: JSONObject, done: (String) -> Unit) {
        val pool = puzzle.arr("blocks").objects().shuffled().toMutableList()
        val selected = mutableListOf<Pair<JSONObject, String>>()
        val prefix = puzzle.optString("wrapperPrefix", "")
        val suffix = puzzle.optString("wrapperSuffix", "")
        fun program() = (listOf(prefix) + selected.map { it.second } + suffix).joinToString("\n")
        push {
            label("积木拼装", 24, ink, true)
            label("按顺序选择代码块，点击已选的代码块可撤回。", 14, sub, gap = 8)
            group(card = true) {
                if (prefix.isNotBlank()) label(prefix, 13, sub)
                selected.forEachIndexed { i, part ->
                    label(part.second, 14, blue, false, 6, fill = tint) {
                        pool.add(selected.removeAt(i).first); refresh()
                    }.apply { gravity = Gravity.START; typeface = Typeface.MONOSPACE }
                }
                if (suffix.isNotBlank()) label(suffix, 13, sub, gap = 6)
            }
            button("写入编辑器") {
                if (selected.isEmpty()) toast("请先选择代码块")
                else AlertDialog.Builder(context).setMessage("用拼装结果替换当前编辑器内容？")
                    .setPositiveButton("写入") { _, _ -> done(program()); back() }
                    .setNegativeButton("取消", null).show()
            }
            pool.forEach { b ->
                val line = b.optString("display", b.optString("code"))
                fun add(value: String) { if (pool.remove(b)) { selected.add(b to value); refresh() } }
                tile(line) {
                    if ("____" !in line) add(line) else {
                        val field = EditText(context).apply { setSingleLine(); hint = "补全空白部分" }
                        AlertDialog.Builder(context).setTitle("填写代码").setMessage(line).setView(field)
                            .setPositiveButton("加入") { _, _ -> add(line.replace("____", field.text.toString())) }
                            .setNegativeButton("取消", null).show()
                    }
                }
            }
        }
    }

    private fun editor(item: JSONObject?, arena: Boolean, seed: String = "") {
        val id = item?.getString("id") ?: if (seed.isEmpty()) "free" else "example" + seed.hashCode()
        val draft = user.obj("drafts").obj(id)
        val base = when {
            arena -> item!!.optString("starterCode")
            item != null -> item.optString("skeletonCode")
            seed.contains("class ") -> seed
            else -> "class Main {\n  public static void main(String[] args) {\n    " + seed.ifBlank { "System.out.println(\"Hello, Java!\");" } + "\n  }\n}"
        }
        val stdin = mapOf("lab-2-3" to "1 5", "lab-5-2" to "admin admin", "lab-6-2" to "2 4 6 8 10")[id] ?: item?.optString("stdin").orEmpty()
        push {
            label(item?.optString("title") ?: "自由编程", 22, ink, true)
            label(if (arena) item!!.optString("goal") else item?.optString("prompt") ?: "离线运行 Java 教学子集。", 15, sub, gap = 10)
            if (!arena) {
                item?.optJSONArray("images")?.strings()?.forEach { img -> pic(img, 0) { zoom(img) } }
            }
            val map = if (arena) Board(context, item!!, avatar).also { addView(it, F, dp(186)) } else null
            val code = input(draft.optString("body", base), "Java", 8)
            item?.optJSONObject("parsons")?.let { puzzle ->
                label("积木拼装   ›", 15, blue, true, 8) {
                    blocks(puzzle) { text -> draft.put("body", text); save() }
                }
            }
            val data = if (arena) null else input(draft.optString("stdin", stdin), "标准输入")
            flush = { draft.put("body", code.text.toString()).put("stdin", data?.text?.toString().orEmpty()); save() }
            val result = label("仅支持教学语法子集，不是完整 JDK。", 14, sub, gap = 12)
            val run = button("运行") { }
            run.setOnClickListener {
                val src = code.text.toString()
                val args = data?.text?.toString().orEmpty()
                flush?.invoke(); run.isEnabled = false; result.text = "运行中…"
                worker.execute {
                    val r = Engine.execute(applicationContext, src, if (arena) item else null, args)
                    runOnUiThread {
                        if (isDestroyed || !run.isAttachedToWindow) return@runOnUiThread
                        run.isEnabled = true
                        val ok = r.optBoolean("passed")
                        val text = r.optString("stdout")
                        result.text = (if (ok) if (arena) "通关成功" else "执行结束" else r.optString("error")) + "\n" + text
                        result.setTextIsSelectable(true)
                        map?.play(r.arr("frames"), motion)
                        if (map != null) scroll.smoothScrollTo(0, maxOf(0, map.top - safe.top - dp(10)))
                        if (ok && item != null) {
                            val log = user.obj(if (arena) "passed" else "practiced")
                            if (!log.optBoolean(id)) { log.put(id, true); xp(if (arena) item.optInt("xp", 50) else 5) }
                        }
                    }
                }
            }
            if (item != null) {
                val hint = if (arena) item.arr("hints").strings().joinToString("\n") else item.arr("expectedContains").strings().joinToString("\n")
                if (hint.isNotBlank()) label(hint, 14, sub, gap = 12)
                tile("查看参考代码") {
                    push { label(item.optString("solutionCode"), 14).apply { typeface = Typeface.MONOSPACE; setTextIsSelectable(true) } }
                }
            }
            label("重置代码", 15, blue, true, 10) {
                AlertDialog.Builder(context).setMessage("恢复初始代码？")
                    .setPositiveButton("恢复") { _, _ -> code.setText(base) }
                    .setNegativeButton("取消", null).show()
            }
        }
    }
}
