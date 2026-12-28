package cn.javacombat.adventure

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

/**
 * Self-contained native interactive demonstration engine implementing all 12 micro-labs
 * from client/src/components/InteractiveMicroLab.vue. Updates its own inner views in-place
 * with zero full-page rebuilds.
 */
internal object MicroLabView {

    fun create(context: Context, card: JSONObject, unitId: Int, dark: Boolean, motion: Boolean): View {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density + 0.5f).toInt()
        val p = Palette.of(dark)
        val id = card.optString("id")
        val mode = when {
            id == "u2-c1" || id == "u2-c2" || id == "u2-c3" || id == "u2-c6" -> "types_ops"
            id == "u2-c4" -> "control_flow"
            id == "e3-c2" -> "binary_search"
            else -> card.optString("diagramType", "jvm_flow")
        }

        val cardWrap = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(16))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(p.subtleCard)
                setStroke(dp(1), p.panelBorder)
            }
        }
        val titleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(TextView(context).apply {
            text = "🎮 交互教学示范"
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.amber)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        val modeLabel = when (mode) {
            "jvm_flow" -> "JVM 流程"
            "types_ops" -> "类型运算"
            "control_flow" -> "流程控制"
            "array_dims" -> "数组集合"
            "binary_search" -> "二分查找"
            "memory_stack_heap" -> "栈与堆"
            "oop_polymorphism" -> "多态分派"
            "string_pool" -> "常量池"
            "exception_flow" -> "异常捕获"
            "io_stream" -> "IO 流"
            "jdbc_flow" -> "JDBC 查询"
            "swing_event" -> "Swing 事件"
            else -> "交互图解"
        }
        titleRow.addView(TextView(context).apply {
            text = modeLabel
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.sub)
            setPadding(dp(8), dp(2), dp(8), dp(2))
            background = GradientDrawable().apply {
                cornerRadius = dp(99).toFloat()
                setColor(p.tint)
            }
        })
        cardWrap.addView(titleRow)

        val host = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        cardWrap.addView(host)

        fun chip(label: String, active: Boolean = false, accent: Int = p.accent, onClick: () -> Unit): TextView {
            return TextView(context).apply {
                text = label
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(if (active) Color.WHITE else p.ink)
                setPadding(dp(11), dp(7), dp(11), dp(7))
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(if (active) accent else p.tint)
                }
                attachPressSpring { motion }
                setOnClickListener { onClick() }
            }
        }

        fun box(text: String, fg: Int = p.ink, bg: Int = p.panel, mono: Boolean = false): TextView {
            return TextView(context).apply {
                this.text = if (mono && bg == p.codeBg) JavaSyntax.highlight(text, dark = dark) else text
                textSize = if (mono) 12.2f else 13f
                setLineSpacing(0f, 1.24f)
                setTextColor(fg)
                if (mono) typeface = Typeface.MONOSPACE
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = GradientDrawable().apply {
                    cornerRadius = dp(13).toFloat()
                    setColor(bg)
                    setStroke(dp(1), if (bg == p.codeBg) p.codeBorder else p.panelBorder)
                }
            }
        }

        fun rowOf(vararg views: View, gap: Int = 6): LinearLayout {
            return LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                views.forEachIndexed { idx, v ->
                    addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply {
                        if (idx > 0) marginStart = dp(gap)
                    })
                }
            }
        }

        when (mode) {
            "jvm_flow" -> buildJvmFlow(context, host, p, motion, ::chip, ::box, ::rowOf, ::dp)
            "types_ops" -> buildTypesOps(context, host, p, motion, id, ::chip, ::box, ::rowOf, ::dp)
            "control_flow" -> buildControlFlow(context, host, p, motion, ::chip, ::box, ::rowOf, ::dp)
            "array_dims" -> buildArrayOrCollection(context, host, p, motion, unitId >= 100 || id.startsWith("e1"), ::chip, ::box, ::rowOf, ::dp)
            "binary_search" -> buildBinarySearch(context, host, p, motion, ::chip, ::box, ::rowOf, ::dp)
            "memory_stack_heap" -> buildMemory(context, host, p, motion, ::chip, ::box, ::rowOf, ::dp)
            "oop_polymorphism" -> buildPolymorphism(context, host, p, motion, ::chip, ::box, ::rowOf, ::dp)
            "exception_flow" -> buildExceptionFlow(context, host, p, motion, ::chip, ::box, ::rowOf, ::dp)
            "string_pool" -> buildStringPool(context, host, p, motion, ::chip, ::box, ::rowOf, ::dp)
            "io_streams" -> buildIoStreams(context, host, p, motion, ::chip, ::box, ::rowOf, ::dp)
            "jdbc_pipeline" -> buildJdbcPipeline(context, host, p, motion, ::chip, ::box, ::rowOf, ::dp)
            "swing_layouts" -> buildSwingLayouts(context, host, p, motion, ::chip, ::box, ::rowOf, ::dp)
            else -> buildJvmFlow(context, host, p, motion, ::chip, ::box, ::rowOf, ::dp)
        }
        return cardWrap
    }

    private fun buildJvmFlow(
        ctx: Context, host: LinearLayout, p: Palette, motion: Boolean,
        chip: (String, Boolean, Int, () -> Unit) -> TextView,
        box: (String, Int, Int, Boolean) -> TextView,
        rowOf: (Array<out View>, Int) -> LinearLayout,
        dp: (Int) -> Int,
    ) {
        val stages = listOf(
            Triple("Hello.java", "人写的源码", "class Hello { public static void main(String[] args) { ... } }"),
            Triple("javac.exe", "编译器翻译", "javac Hello.java  →  生成跨平台字节码 Hello.class"),
            Triple("Hello.class", "通用字节码", "与操作系统无关，任何装有 JVM 的电脑都能读懂"),
            Triple("JVM 执行", "虚拟机运行", "java Hello  →  输出: Hello Java!"),
        )
        var step = 0
        var os = "Windows"
        var badSuffix = false
        val handler = Handler(Looper.getMainLooper())
        var autoRunning = false

        lateinit var render: () -> Unit
        val autoTick = object : Runnable {
            override fun run() {
                if (!autoRunning || !host.isAttachedToWindow) { autoRunning = false; return }
                if (step >= 3) {
                    autoRunning = false
                    SoundFx.play(Sfx.VICTORY)
                    render()
                    return
                }
                step++
                SoundFx.play(Sfx.TICK)
                render()
                handler.postDelayed(this, 780L)
            }
        }
        host.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                autoRunning = false
                handler.removeCallbacks(autoTick)
            }
        })

        render = {
            host.removeAllViews()
            host.addView(rowOf(arrayOf(
                chip("Windows", os == "Windows", p.accent) { os = "Windows"; SoundFx.play(Sfx.TICK); render() },
                chip("macOS", os == "macOS", p.accent) { os = "macOS"; SoundFx.play(Sfx.TICK); render() },
                chip("Linux", os == "Linux", p.accent) { os = "Linux"; SoundFx.play(Sfx.TICK); render() },
            ), 6))
            val pipe = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(10), 0, dp(10))
            }
            stages.forEachIndexed { idx, (label, sub, _) ->
                val active = idx == step
                val done = idx < step
                pipe.addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    minimumWidth = dp(78)
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(when { active -> p.amberBg; done -> p.emeraldBg; else -> p.panel })
                        setStroke(dp(if (active) 2 else 1), when { active -> p.amber; done -> p.emerald; else -> p.panelBorder })
                    }
                    addView(TextView(ctx).apply {
                        text = label; textSize = 11f; typeface = Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER; maxLines = 1
                        setTextColor(when { active -> p.amber; done -> p.emerald; else -> p.ink })
                    })
                    addView(TextView(ctx).apply {
                        text = sub; textSize = 9.5f; gravity = Gravity.CENTER; maxLines = 1; setTextColor(p.sub)
                    })
                    setOnClickListener { step = idx; badSuffix = false; SoundFx.play(Sfx.TICK); render() }
                }, LinearLayout.LayoutParams(-2, -2).apply { if (idx > 0) marginStart = dp(5) })
            }
            host.addView(pipe.wrapAdaptiveWidth(minScale = 0.70f, motion = motion, center = true))
            val msg = if (badSuffix) {
                "❌ 错误: java Hello.class\n找不到或无法加载主类 Hello.class！\n正确写法：运行不加 .class 后缀 → java Hello"
            } else {
                "[$os JVM] 当前阶段 ${step + 1}/4 · ${stages[step].first}\n${stages[step].third}"
            }
            host.addView(box(msg, if (badSuffix) p.rose else p.codeText, if (badSuffix) p.roseBg else p.codeBg, true))
            host.addView(rowOf(arrayOf(
                chip("下一步", false, p.accent) { badSuffix = false; step = (step + 1) % 4; SoundFx.play(Sfx.CLICK); render() },
                chip("自动演示", autoRunning, p.emerald) {
                    badSuffix = false; step = 0; autoRunning = true; SoundFx.play(Sfx.CLICK); render()
                    handler.removeCallbacks(autoTick); handler.postDelayed(autoTick, 780L)
                },
                chip("故意加 .class", badSuffix, p.rose) { badSuffix = true; autoRunning = false; SoundFx.play(Sfx.ERROR); render() },
            ), 6), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        }
        render()
    }

    private fun buildTypesOps(
        ctx: Context, host: LinearLayout, p: Palette, motion: Boolean, cardId: String,
        chip: (String, Boolean, Int, () -> Unit) -> TextView,
        box: (String, Int, Int, Boolean) -> TextView,
        rowOf: (Array<out View>, Int) -> LinearLayout,
        dp: (Int) -> Int,
    ) {
        val idents = listOf(
            Triple("_score", true, "下划线开头 + 字母，合法！"),
            Triple("\$id", true, "美元符开头 + 字母，合法！"),
            Triple("2abc", false, "禁止以数字开头！"),
            Triple("class", false, "class 是关键字，不可作变量名！"),
            Triple("my-var", false, "禁止包含减号 -！"),
            Triple("String", true, "String 是类名不是关键字，语法合法（高频考点）。"),
        )
        var tab = when (cardId) { "u2-c2" -> 1; "u2-c3", "u2-c6" -> 2; else -> 0 }
        var selIdent = idents[0]
        var castVal = 3.9
        var floatBad = false
        var incMode = 0 // 0=post i++, 1=pre ++i
        var incStep = 0

        lateinit var render: () -> Unit
        render = {
            host.removeAllViews()
            host.addView(rowOf(arrayOf(
                chip("标识符", tab == 0, p.accent) { tab = 0; SoundFx.play(Sfx.TICK); render() },
                chip("强转/float", tab == 1, p.accent) { tab = 1; SoundFx.play(Sfx.TICK); render() },
                chip("i++ / ++i", tab == 2, p.accent) { tab = 2; SoundFx.play(Sfx.TICK); render() },
            ), 6))
            when (tab) {
                0 -> {
                    val grid1 = rowOf(Array(3) { i ->
                        val it = idents[i]
                        chip(it.first, selIdent.first == it.first, if (it.second) p.emerald else p.rose) {
                            selIdent = it; SoundFx.play(if (it.second) Sfx.GEM else Sfx.ERROR); render()
                        }
                    }, 6)
                    val grid2 = rowOf(Array(3) { i ->
                        val it = idents[i + 3]
                        chip(it.first, selIdent.first == it.first, if (it.second) p.emerald else p.rose) {
                            selIdent = it; SoundFx.play(if (it.second) Sfx.GEM else Sfx.ERROR); render()
                        }
                    }, 6)
                    host.addView(grid1, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
                    host.addView(grid2, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
                    host.addView(
                        box("${if (selIdent.second) "✅ 合法" else "❌ 非法"}：${selIdent.first}\n${selIdent.third}", if (selIdent.second) p.emerald else p.rose, if (selIdent.second) p.emeraldBg else p.roseBg, false),
                        LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) },
                    )
                }
                1 -> {
                    val castLabel = TextView(ctx).apply {
                        text = "拖动滑块：double d = ${String.format("%.1f", castVal)}  →  (int) d = ${castVal.toInt()}（直接截断小数！）"
                        textSize = 12.5f; setTextColor(p.ink); setPadding(0, dp(10), 0, dp(2))
                    }
                    host.addView(castLabel)
                    val slider = LiquidGlassSlider(
                        context = ctx,
                        minVal = 10,
                        maxVal = 90,
                        initialVal = (castVal * 10).toInt(),
                        step = 1,
                        dark = p.dark,
                        motion = motion,
                        valueFormatter = { v -> String.format("%.1f → %d", v / 10.0, v / 10) },
                        accentProvider = { p.amber },
                    ) { v ->
                        castVal = v / 10.0
                        castLabel.text = "拖动滑块：double d = ${String.format("%.1f", castVal)}  →  (int) d = ${castVal.toInt()}（直接截断小数！）"
                    }
                    host.addView(slider, LinearLayout.LayoutParams(-1, -2))
                    host.addView(rowOf(arrayOf(
                        chip("float pi = 3.14;", floatBad, p.rose) { floatBad = true; SoundFx.play(Sfx.ERROR); render() },
                        chip("float pi = 3.14f;", !floatBad, p.emerald) { floatBad = false; SoundFx.play(Sfx.GEM); render() },
                    ), 6), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
                    host.addView(
                        box(if (floatBad) "❌ 编译报错：incompatible types: double 转 float 可能损失精度" else "✅ 正确！小数默认 double，加 f 后可放入 float 盒", if (floatBad) p.rose else p.emerald, if (floatBad) p.roseBg else p.emeraldBg, false),
                        LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) },
                    )
                }
                else -> {
                    host.addView(rowOf(arrayOf(
                        chip("后置 a = i++", incMode == 0, p.accent) { incMode = 0; incStep = 0; SoundFx.play(Sfx.TICK); render() },
                        chip("前置 a = ++i", incMode == 1, p.accent) { incMode = 1; incStep = 0; SoundFx.play(Sfx.TICK); render() },
                    ), 6), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
                    val iVal = if (incStep == 0 || (incMode == 0 && incStep == 1)) 5 else 6
                    val aVal = when {
                        incStep == 0 -> "?"
                        incMode == 0 -> "5（先取值再自增）"
                        incStep == 1 -> "?（先自增再取值）"
                        else -> "6"
                    }
                    host.addView(
                        box("int i = 5;\nint a = ${if (incMode == 0) "i++" else "++i"};\n\n第 ${incStep}/2 步 →  i = $iVal    a = $aVal\n口诀：\"1\" + 2 + 3 = \"123\"，1 + 2 + \"3\" = \"33\"", p.codeText, p.codeBg, true),
                        LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) },
                    )
                    host.addView(
                        chip("单步执行 (${incStep}/2)", false, p.emerald) { incStep = (incStep + 1) % 3; SoundFx.play(Sfx.CLICK); render() },
                        LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) },
                    )
                }
            }
        }
        render()
    }

    private fun buildControlFlow(
        ctx: Context, host: LinearLayout, p: Palette, motion: Boolean,
        chip: (String, Boolean, Int, () -> Unit) -> TextView,
        box: (String, Int, Int, Boolean) -> TextView,
        rowOf: (Array<out View>, Int) -> LinearLayout,
        dp: (Int) -> Int,
    ) {
        var swBreak = false
        var swNum = 9
        var line = 0
        var logs = listOf<String>()
        lateinit var render: () -> Unit
        render = {
            host.removeAllViews()
            host.addView(rowOf(arrayOf(
                chip("x = 9", swNum == 9, p.accent) { swNum = 9; line = 0; logs = emptyList(); SoundFx.play(Sfx.TICK); render() },
                chip("x = 10", swNum == 10, p.accent) { swNum = 10; line = 0; logs = emptyList(); SoundFx.play(Sfx.TICK); render() },
                chip(if (swBreak) "有 break ✓" else "漏写 break ⚠", swBreak, if (swBreak) p.emerald else p.rose) {
                    swBreak = !swBreak; line = 0; logs = emptyList(); SoundFx.play(Sfx.CLICK); render()
                },
            ), 6))
            val code = buildString {
                append("switch ($swNum) {\n")
                append(if (line == 1) "▶ case 9:  输出 \"A\";" else "  case 9:  输出 \"A\";")
                append(if (swBreak) " break;\n" else "\n")
                append(if (line == 2) "▶ case 10: 输出 \"B\";" else "  case 10: 输出 \"B\";")
                append(if (swBreak) " break;\n" else "\n")
                append(if (line == 3) "▶ default: 输出 \"C\";\n" else "  default: 输出 \"C\";\n")
                append("}")
            }
            host.addView(box(code, p.codeText, p.codeBg, true), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            host.addView(
                box(if (logs.isEmpty()) "点击「单步执行」观察 switch 穿透效应！\n小贴士：do-while 至少执行 1 次，while 可能 0 次。" else logs.joinToString("\n"), p.ink, p.panel, false),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) },
            )
            host.addView(rowOf(arrayOf(
                chip("单步执行", false, p.emerald) {
                    SoundFx.play(Sfx.CLICK)
                    when (line) {
                        0 -> {
                            line = if (swNum == 9) 1 else 2
                            logs = listOf("命中 case $swNum → 输出 \"${if (swNum == 9) "A" else "B"}\"")
                        }
                        1 -> if (swBreak) { line = 4; logs = logs + "遇到 break → 退出 switch！" }
                        else { line = 2; logs = logs + "⚠ 漏写 break！穿透进入 case 10 → 输出 \"B\"" }
                        2 -> if (swBreak) { line = 4; logs = logs + "遇到 break → 退出 switch！" }
                        else { line = 3; logs = logs + "⚠ 继续穿透进入 default → 输出 \"C\"" }
                        else -> { line = 0; logs = emptyList() }
                    }
                    render()
                },
                chip("重置", false, p.sub) { line = 0; logs = emptyList(); SoundFx.play(Sfx.TICK); render() },
            ), 6), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }
        render()
    }

    private fun buildArrayOrCollection(
        ctx: Context, host: LinearLayout, p: Palette, motion: Boolean, isCollection: Boolean,
        chip: (String, Boolean, Int, () -> Unit) -> TextView,
        box: (String, Int, Int, Boolean) -> TextView,
        rowOf: (Array<out View>, Int) -> LinearLayout,
        dp: (Int) -> Int,
    ) {
        if (isCollection) {
            val list = mutableListOf("宝石", "药水")
            val map = mutableMapOf("亚瑟" to 95)
            val pool = listOf("长剑", "圣盾", "符文", "金币")
            lateinit var render: () -> Unit
            render = {
                host.removeAllViews()
                host.addView(box("ArrayList<String> bag (${list.size} 项)\n$list\n\nHashMap<String, Integer> power\n$map", p.codeText, p.codeBg, true))
                host.addView(rowOf(arrayOf(
                    chip("bag.add()", false, p.emerald) { list.add(pool[list.size % pool.size]); SoundFx.play(Sfx.GEM); render() },
                    chip("删除末尾", false, p.rose) { if (list.isNotEmpty()) list.removeAt(list.lastIndex); SoundFx.play(Sfx.TICK); render() },
                    chip("亚瑟战力 +10", false, p.amber) { map["亚瑟"] = (map["亚瑟"] ?: 0) + 10; SoundFx.play(Sfx.GEM); render() },
                ), 6), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            }
            render()
            return
        }

        val grid = arrayOf(intArrayOf(1, 2, 3), intArrayOf(4, 5, 6))
        var selR = 0; var selC = 1
        var err = ""
        lateinit var render: () -> Unit
        render = {
            host.removeAllViews()
            for (r in 0..1) {
                val cells = Array<View>(3) { c ->
                    val on = r == selR && c == selC
                    TextView(ctx).apply {
                        text = "a[$r][$c] = ${grid[r][c]}"
                        textSize = 13f; typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER
                        setTextColor(if (on) Color.WHITE else p.ink)
                        setPadding(0, dp(11), 0, dp(11))
                        background = GradientDrawable().apply {
                            cornerRadius = dp(12).toFloat()
                            setColor(if (on) p.accent else p.panel)
                            setStroke(dp(1), p.panelBorder)
                        }
                        attachPressSpring { motion }
                        setOnClickListener { selR = r; selC = c; err = ""; SoundFx.play(Sfx.TICK); render() }
                    }
                }
                host.addView(rowOf(cells, 6), LinearLayout.LayoutParams(-1, -2).apply { if (r > 0) topMargin = dp(6) })
            }
            host.addView(
                box(if (err.isNotEmpty()) "❌ $err" else "已选 a[$selR][$selC] = ${grid[selR][selC]} · 行数 a.length=2，列数 a[0].length=3", if (err.isNotEmpty()) p.rose else p.ink, if (err.isNotEmpty()) p.roseBg else p.panel, false),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) },
            )
            host.addView(rowOf(arrayOf(
                chip("当前格 +10", false, p.emerald) { grid[selR][selC] += 10; err = ""; SoundFx.play(Sfx.GEM); render() },
                chip("试访问 a[0][3]", false, p.rose) { err = "ArrayIndexOutOfBoundsException: 长度 3 的合法下标只有 0~2"; SoundFx.play(Sfx.ERROR); render() },
            ), 6), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }
        render()
    }

    private fun buildBinarySearch(
        ctx: Context, host: LinearLayout, p: Palette, motion: Boolean,
        chip: (String, Boolean, Int, () -> Unit) -> TextView,
        box: (String, Int, Int, Boolean) -> TextView,
        rowOf: (Array<out View>, Int) -> LinearLayout,
        dp: (Int) -> Int,
    ) {
        val arr = intArrayOf(7, 15, 23, 31, 42, 56, 88)
        var target = 42
        var l = 0; var r = arr.lastIndex; var mid: Int? = null; var status = "点击「折半查找」逐步缩小区间"
        lateinit var render: () -> Unit
        render = {
            host.removeAllViews()
            host.addView(rowOf(arrayOf(
                chip("找 15", target == 15, p.accent) { target = 15; l = 0; r = arr.lastIndex; mid = null; status = "目标 15"; render() },
                chip("找 42", target == 42, p.accent) { target = 42; l = 0; r = arr.lastIndex; mid = null; status = "目标 42"; render() },
                chip("找 88", target == 88, p.accent) { target = 88; l = 0; r = arr.lastIndex; mid = null; status = "目标 88"; render() },
            ), 6))
            val strip = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, dp(8)) }
            arr.forEachIndexed { idx, v ->
                val inRange = idx in l..r
                val isMid = idx == mid
                strip.addView(TextView(ctx).apply {
                    text = "$v\n[$idx]" + when { isMid -> " M"; idx == l -> " L"; idx == r -> " R"; else -> "" }
                    textSize = 10.5f; gravity = Gravity.CENTER; typeface = Typeface.MONOSPACE
                    setTextColor(when { isMid -> Color.WHITE; inRange -> p.ink; else -> p.sub })
                    minimumWidth = dp(44)
                    setPadding(dp(4), dp(8), dp(4), dp(8))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(when { isMid && v == target -> p.emerald; isMid -> p.amber; inRange -> p.panel; else -> p.tint })
                        alpha = if (inRange || isMid) 255 else 110
                    }
                }, LinearLayout.LayoutParams(-2, -2).apply { if (idx > 0) marginStart = dp(4) })
            }
            host.addView(strip.wrapAdaptiveWidth(minScale = 0.70f, motion = motion, center = true))
            host.addView(box(status, p.ink, p.panel, false))
            host.addView(rowOf(arrayOf(
                chip("折半一步", false, p.emerald) {
                    if (l > r || (mid != null && arr[mid!!] == target)) {
                        l = 0; r = arr.lastIndex; mid = null; status = "已重置，继续查找 $target"
                    } else {
                        val m = l + (r - l) / 2
                        mid = m
                        when {
                            arr[m] == target -> { status = "✅ 命中 $target！下标 mid = $m"; SoundFx.play(Sfx.VICTORY) }
                            arr[m] < target -> { status = "arr[$m]=${arr[m]} < $target → 左指针 L 移到 ${m + 1}"; l = m + 1; SoundFx.play(Sfx.CLICK) }
                            else -> { status = "arr[$m]=${arr[m]} > $target → 右指针 R 移到 ${m - 1}"; r = m - 1; SoundFx.play(Sfx.CLICK) }
                        }
                    }
                    render()
                },
                chip("重置", false, p.sub) { l = 0; r = arr.lastIndex; mid = null; status = "已重置"; SoundFx.play(Sfx.TICK); render() },
            ), 6), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }
        render()
    }

    private fun buildMemory(
        ctx: Context, host: LinearLayout, p: Palette, motion: Boolean,
        chip: (String, Boolean, Int, () -> Unit) -> TextView,
        box: (String, Int, Int, Boolean) -> TextView,
        rowOf: (Array<out View>, Int) -> LinearLayout,
        dp: (Int) -> Int,
    ) {
        var h1: String? = null; var h2: String? = null; var total = 0
        val heap = linkedMapOf<String, Pair<String, Int>>()
        var log = "点击按钮逐步观察栈（引用地址）与堆（对象实体）"
        lateinit var render: () -> Unit
        render = {
            host.removeAllViews()
            val stackText = "栈 Stack\nh1 → ${h1 ?: "null"}\nh2 → ${h2 ?: "null"}\nstatic total = $total"
            val heapText = if (heap.isEmpty()) "堆 Heap\n（空）" else "堆 Heap\n" + heap.entries.joinToString("\n") { "${it.key}: ${it.value.first}(hp=${it.value.second})" }
            host.addView(rowOf(arrayOf(box(stackText, p.sky, p.codeBg, true), box(heapText, p.emerald, p.codeBg, true)), 6))
            host.addView(box(log, p.ink, p.panel, false), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            host.addView(rowOf(arrayOf(
                chip("1.new h1", false, p.accent) { heap["@1A4"] = "亚瑟" to 100; h1 = "@1A4"; total = 1; log = "堆创建 @1A4，h1 存地址"; SoundFx.play(Sfx.CLICK); render() },
                chip("2.h2=h1", false, p.accent) { if (h1 != null) { h2 = h1; log = "h2 复制地址！和 h1 指向同一对象" }; SoundFx.play(Sfx.CLICK); render() },
                chip("3.h2.hp=50", false, p.amber) { h2?.let { k -> heap[k]?.let { heap[k] = it.first to 50 }; log = "改 h2.hp → 同地址的 h1.hp 也变成 50！" }; SoundFx.play(Sfx.GEM); render() },
                chip("4.new h2", false, p.emerald) { heap["@2B8"] = "安琪拉" to 80; h2 = "@2B8"; total = max(total, 2); log = "h2 指向新对象，旧对象不受影响"; SoundFx.play(Sfx.CLICK); render() },
            ), 5), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }
        render()
    }

    private fun buildPolymorphism(
        ctx: Context, host: LinearLayout, p: Palette, motion: Boolean,
        chip: (String, Boolean, Int, () -> Unit) -> TextView,
        box: (String, Int, Int, Boolean) -> TextView,
        rowOf: (Array<out View>, Int) -> LinearLayout,
        dp: (Int) -> Int,
    ) {
        val pets = mapOf("Dog" to "汪汪！（执行 Dog.speak）", "Cat" to "喵呜！（执行 Cat.speak）", "Bird" to "叽喳！（执行 Bird.speak）")
        var pet = "Dog"
        var stage = 0 // 0=idle, 1=called, 2=trap
        lateinit var render: () -> Unit
        render = {
            host.removeAllViews()
            host.addView(rowOf(arrayOf(
                chip("Dog", pet == "Dog", p.accent) { pet = "Dog"; stage = 0; SoundFx.play(Sfx.TICK); render() },
                chip("Cat", pet == "Cat", p.accent) { pet = "Cat"; stage = 0; SoundFx.play(Sfx.TICK); render() },
                chip("Bird", pet == "Bird", p.accent) { pet = "Bird"; stage = 0; SoundFx.play(Sfx.TICK); render() },
            ), 6))
            host.addView(box("Animal a = new $pet();\na.speak();", p.codeText, p.codeBg, true), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            val msg = when (stage) {
                1 -> "① 编译看左边 Animal：检查有 speak() ✓\n② 运行看右边 $pet：${pets[pet]}"
                2 -> "❌ 编译报错：Animal 是抽象类，不能直接 new 实例化！"
                else -> "多态口诀：编译看左，运行看右（方法动态绑定）。"
            }
            host.addView(box(msg, if (stage == 2) p.rose else if (stage == 1) p.emerald else p.ink, if (stage == 2) p.roseBg else if (stage == 1) p.emeraldBg else p.panel, false), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            host.addView(rowOf(arrayOf(
                chip("调用 a.speak()", stage == 1, p.emerald) { stage = 1; SoundFx.play(Sfx.GEM); render() },
                chip("试 new Animal()", stage == 2, p.rose) { stage = 2; SoundFx.play(Sfx.ERROR); render() },
            ), 6), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }
        render()
    }

    private fun buildExceptionFlow(
        ctx: Context, host: LinearLayout, p: Palette, motion: Boolean,
        chip: (String, Boolean, Int, () -> Unit) -> TextView,
        box: (String, Int, Int, Boolean) -> TextView,
        rowOf: (Array<out View>, Int) -> LinearLayout,
        dp: (Int) -> Int,
    ) {
        val seqs = mapOf(
            "正常" to listOf("try: int x = 10 / 2; → 5 ✓", "try: 正常执行后续语句", "finally: 一定会执行（释放资源）！"),
            "除零" to listOf("try: int x = 10 / 0; → 💥 抛出 ArithmeticException", "catch: 跳过 try 剩余代码并接住异常", "finally: 一定会执行（释放资源）！"),
            "return" to listOf("try: 暂存 return 1 的返回值", "finally: 即使有 return 也要先执行我！", "最终把 1 返回给调用方 ✓"),
        )
        var kind = "除零"; var step = 0
        lateinit var render: () -> Unit
        render = {
            host.removeAllViews()
            host.addView(rowOf(arrayOf(
                chip("正常", kind == "正常", p.emerald) { kind = "正常"; step = 0; SoundFx.play(Sfx.TICK); render() },
                chip("除零异常", kind == "除零", p.rose) { kind = "除零"; step = 0; SoundFx.play(Sfx.TICK); render() },
                chip("带 return", kind == "return", p.amber) { kind = "return"; step = 0; SoundFx.play(Sfx.TICK); render() },
            ), 6))
            val list = seqs[kind]!!
            val out = if (step == 0) "点击「下一步」单步跟踪 try → catch → finally 轨迹" else list.take(step).joinToString("\n")
            host.addView(box(out, p.codeText, p.codeBg, true), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            host.addView(chip("下一步 ($step/${list.size})", false, p.accent) {
                step = if (step >= list.size) 0 else step + 1
                SoundFx.play(if (kind == "除零" && step == 2) Sfx.SHIELD_BREAK else Sfx.CLICK)
                render()
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }
        render()
    }

    private fun buildStringPool(
        ctx: Context, host: LinearLayout, p: Palette, motion: Boolean,
        chip: (String, Boolean, Int, () -> Unit) -> TextView,
        box: (String, Int, Int, Boolean) -> TextView,
        rowOf: (Array<out View>, Int) -> LinearLayout,
        dp: (Int) -> Int,
    ) {
        var useNew = false
        var start = 0; var end = 2
        val word = "Hello"
        lateinit var render: () -> Unit
        render = {
            host.removeAllViews()
            host.addView(rowOf(arrayOf(
                chip("字面量 \"Java\"", !useNew, p.emerald) { useNew = false; SoundFx.play(Sfx.TICK); render() },
                chip("new String(\"Java\")", useNew, p.rose) { useNew = true; SoundFx.play(Sfx.TICK); render() },
            ), 6))
            val code = if (useNew) {
                "String s1 = \"Java\";\nString s2 = new String(\"Java\");\ns1 == s2      → false (地址不同！)\ns1.equals(s2) → true  (内容相同！)"
            } else {
                "String s1 = \"Java\";\nString s2 = \"Java\";\ns1 == s2      → true (共享常量池同一地址)\ns1.equals(s2) → true"
            }
            host.addView(box(code, p.codeText, p.codeBg, true), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            val subLabel = TextView(ctx).apply {
                text = "\"Hello\".substring($start, $end) = \"${word.substring(start, max(start, end))}\"（左闭右开 [start, end)）"
                textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(p.amber)
                setPadding(0, dp(10), 0, dp(2))
            }
            host.addView(subLabel)
            host.addView(
                LiquidGlassSlider(
                    context = ctx,
                    minVal = 0,
                    maxVal = 5,
                    initialVal = end,
                    step = 1,
                    dark = p.dark,
                    motion = motion,
                    showTicks = true,
                    valueFormatter = { v -> "end = $v" },
                    accentProvider = { p.amber },
                ) { v ->
                    end = max(start, v)
                    val s = word.substring(start, end)
                    subLabel.text = "\"Hello\".substring($start, $end) = \"$s\"（左闭右开 [start, end)）"
                },
                LinearLayout.LayoutParams(-1, -2),
            )
        }
        render()
    }

    private fun buildIoStreams(
        ctx: Context, host: LinearLayout, p: Palette, motion: Boolean,
        chip: (String, Boolean, Int, () -> Unit) -> TextView,
        box: (String, Int, Int, Boolean) -> TextView,
        rowOf: (Array<out View>, Int) -> LinearLayout,
        dp: (Int) -> Int,
    ) {
        var mode = 0; var idx = 0; var closed = false
        val byteChunks = listOf("0x48 ('H')", "0x69 ('i')", "0xE4 0xBD 0xA0 ('你')", "-1 (EOF 结束)")
        val charChunks = listOf("\"Hi 你好\"", "\"Java IO\"", "null (读到末尾)")
        lateinit var render: () -> Unit
        render = {
            host.removeAllViews()
            host.addView(rowOf(arrayOf(
                chip("字节流", mode == 0, p.accent) { mode = 0; idx = 0; closed = false; SoundFx.play(Sfx.TICK); render() },
                chip("字符缓冲流", mode == 1, p.accent) { mode = 1; idx = 0; closed = false; SoundFx.play(Sfx.TICK); render() },
            ), 6))
            val list = if (mode == 0) byteChunks else charChunks
            val text = buildString {
                append(if (idx == 0) "点击「读取下一块」开始流式读取" else list.take(idx).joinToString("  →  "))
                append(if (closed) "\n\n🔒 close() 已调用，资源已安全释放！" else "\n\n🔓 流处于打开状态，读完记得 close()")
            }
            host.addView(box(text, if (closed) p.emerald else p.codeText, p.codeBg, true), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            host.addView(chip(if (idx < list.size) "读取下一块" else if (!closed) "调用 close() 释放" else "重新演示", false, if (closed) p.sub else p.emerald) {
                when {
                    idx < list.size -> { idx++; SoundFx.play(Sfx.CLICK) }
                    !closed -> { closed = true; SoundFx.play(Sfx.VICTORY) }
                    else -> { idx = 0; closed = false; SoundFx.play(Sfx.TICK) }
                }
                render()
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }
        render()
    }

    private fun buildJdbcPipeline(
        ctx: Context, host: LinearLayout, p: Palette, motion: Boolean,
        chip: (String, Boolean, Int, () -> Unit) -> TextView,
        box: (String, Int, Int, Boolean) -> TextView,
        rowOf: (Array<out View>, Int) -> LinearLayout,
        dp: (Int) -> Int,
    ) {
        var auto = true; var ca = 1000; var cb = 1000; var pa = 1000; var pb = 1000; var rs = 0
        var msg = "当前 autoCommit = true。先点「开启事务」体验 commit / rollback！"
        lateinit var render: () -> Unit
        render = {
            host.removeAllViews()
            host.addView(box("数据库已落盘：A = ¥$ca  |  B = ¥$cb\n待提交暂存区：A = ¥$pa  |  B = ¥$pb\nResultSet 游标：${if (rs == 0) "表头前 (需调 next())" else "第 $rs 行"}", p.codeText, p.codeBg, true))
            host.addView(box(msg, p.ink, p.panel, false), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
            host.addView(rowOf(arrayOf(
                chip("开启事务", !auto, p.accent) { auto = false; pa = ca; pb = cb; msg = "已 setAutoCommit(false)"; SoundFx.play(Sfx.CLICK); render() },
                chip("转账¥200", false, p.amber) {
                    if (auto) { ca -= 200; cb += 200; pa = ca; pb = cb; msg = "自动提交已落盘（不可回滚）" }
                    else { pa -= 200; pb += 200; msg = "已暂存内存，可 commit 或 rollback" }
                    SoundFx.play(Sfx.GEM); render()
                },
            ), 6), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            host.addView(rowOf(arrayOf(
                chip("commit()", false, p.emerald) { ca = pa; cb = pb; auto = true; msg = "✅ 已永久提交到数据库！"; SoundFx.play(Sfx.VICTORY); render() },
                chip("rollback()", false, p.rose) { pa = ca; pb = cb; auto = true; msg = "↩ 已回滚至转账前状态！"; SoundFx.play(Sfx.SHIELD_BREAK); render() },
                chip("rs.next()", false, p.sky) { rs = if (rs >= 3) 0 else rs + 1; SoundFx.play(Sfx.TICK); render() },
            ), 6), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        }
        render()
    }

    private fun buildSwingLayouts(
        ctx: Context, host: LinearLayout, p: Palette, motion: Boolean,
        chip: (String, Boolean, Int, () -> Unit) -> TextView,
        box: (String, Int, Int, Boolean) -> TextView,
        rowOf: (Array<out View>, Int) -> LinearLayout,
        dp: (Int) -> Int,
    ) {
        var layoutMode = "BorderLayout"
        var cols = 8
        var log = "点击按钮触发 ActionListener 事件日志"
        lateinit var render: () -> Unit
        render = {
            host.removeAllViews()
            host.addView(rowOf(arrayOf(
                chip("Border", layoutMode == "BorderLayout", p.accent) { layoutMode = "BorderLayout"; SoundFx.play(Sfx.TICK); render() },
                chip("Flow", layoutMode == "FlowLayout", p.accent) { layoutMode = "FlowLayout"; SoundFx.play(Sfx.TICK); render() },
                chip("Grid", layoutMode == "GridLayout", p.accent) { layoutMode = "GridLayout"; SoundFx.play(Sfx.TICK); render() },
            ), 6))
            val preview = when (layoutMode) {
                "BorderLayout" -> "┌──── NORTH ────┐\n│ W │ CENTER │ E │\n└──── SOUTH ────┘"
                "FlowLayout" -> "[ 按钮1 ] [ 输入框($cols) ] [ 确定 ]"
                else -> "┌─ 1 ─┬─ 2 ─┐\n├─ 3 ─┼─ 4 ─┤\n└─────┴─────┘"
            }
            val previewBox = box("new JTextField($cols)  // $cols 表示列宽！\n$preview", p.codeText, p.codeBg, true)
            host.addView(previewBox, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            host.addView(
                LiquidGlassSlider(
                    context = ctx,
                    minVal = 4,
                    maxVal = 16,
                    initialVal = cols,
                    step = 1,
                    dark = p.dark,
                    motion = motion,
                    showTicks = true,
                    valueFormatter = { v -> "$v 列" },
                    accentProvider = { p.sky },
                ) { v ->
                    cols = v
                    val nextPrev = when (layoutMode) {
                        "BorderLayout" -> "┌──── NORTH ────┐\n│ W │ CENTER │ E │\n└──── SOUTH ────┘"
                        "FlowLayout" -> "[ 按钮1 ] [ 输入框($cols) ] [ 确定 ]"
                        else -> "┌─ 1 ─┬─ 2 ─┐\n├─ 3 ─┼─ 4 ─┤\n└─────┴─────┘"
                    }
                    previewBox.text = JavaSyntax.highlight("new JTextField($cols)  // $cols 表示列宽！\n$nextPrev", dark = p.dark)
                },
                LinearLayout.LayoutParams(-1, -2),
            )
            host.addView(chip("触发 JButton 点击事件", false, p.emerald) {
                log = "ActionEvent: 读取 JTextField($cols) = \"Hello\""
                SoundFx.play(Sfx.GEM); render()
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
            host.addView(box(log, p.ink, p.panel, false), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        }
        render()
    }
}
