package cn.javacombat.adventure

import android.app.Activity
import android.content.ClipData
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.DragEvent
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

/**
 * Full native 8-step Zero-Foundation Academy porting client/src/data/tutorialData.ts & TutorialView.vue:
 *  1. 编程与电脑 (warmup flip cards + English input method law)
 *  2. 单词与符号 (16 active-recall flashcards + 10-round EN/CN symbol spotter)
 *  3. 拼出第一句 (6-chip HelloJava builder + floating info tip + live Engine run + semicolon/CN-semicolon trap)
 *  4. 手把手 2D (4x1 interactive Board + coach buttons + live Java log)
 *  5. 变量收纳盒 (5 type boxes + 8 drag-and-drop OR tap-to-place values + error explanations)
 *  6. if / else 判断 (HP SeekBar + &&/||/! chest switches + 6 comparison ops)
 *  7. for / while 循环 (N slider + Board demo + while potion sim + break vs continue corridor)
 *  8. 实战小测毕业 (4 grad quiz items + celebration confetti + +40 XP + launch arena-1-1)
 */
internal object TutorialEngine {
    private val STEP_TITLES = listOf("编程与电脑", "单词与符号", "拼出第一句", "手把手2D", "变量收纳盒", "if/else", "for/while", "小测毕业")

    private data class Vocab(val id: String, val word: String, val cat: String, val phonetic: String, val meaning: String, val d1: String, val d2: String, val metaphor: String, val code: String)
    private data class Sym(val good: String, val bad: String, val name: String, val analog: String, val tip: String, val prefix: String, val suffix: String, val goodFirst: Boolean)
    private data class Chip(val id: String, val text: String, val tag: String, val intro: String, val role: String, val usage: String)
    private data class VarItem(val id: String, val code: String, val tag: String, val target: String, val ok: String)
    private data class GradQ(val q: String, val code: String?, val opts: List<Triple<String, Boolean, String>>, val ok: String)

    private val VOCABS = listOf(
        Vocab("public", "public", "gate", "帕布利克", "公开的、大家都能看的", "偷偷藏起来的", "把代码删掉", "像商店写着欢迎光临，允许电脑进入找你的代码。", "public class HelloJava"),
        Vocab("class", "class", "gate", "克拉丝", "类（图纸 / 房子）", "关闭窗口", "让角色睡觉", "Java 所有代码必须住进叫 class 的房子里。", "public class Hero { }"),
        Vocab("static", "static", "gate", "斯塔提克", "静态的（无需对象即可用）", "随机乱跑", "加快速度", "像学校广播喇叭，不用等同学出现就能响。", "public static void main"),
        Vocab("void", "void", "gate", "沃伊德", "空的、没有返回值", "充满能量", "返回整数", "干完活直接走，不需要带东西回来给你。", "void jump() { ... }"),
        Vocab("main", "main", "gate", "梅恩", "主要的、正门入口", "最后一句话", "保存按钮", "电脑永远从 main 的第一行开跑。", "main(String[] args)"),
        Vocab("int", "int", "data", "音特", "整数", "带小数点的数", "一段中文", "只能装整数的收纳盒：1、0、-5、100。", "int hp = 100;"),
        Vocab("double", "double", "data", "达波", "双精度小数", "只能装 0/1", "血量翻倍", "能稳稳装下 3.14、99.5 这种小数。", "double price = 9.9;"),
        Vocab("boolean", "boolean", "data", "布尔连", "布尔值（真假开关）", "存放长文章", "画一个圆", "永远只有 true（亮）或 false（灭）。", "boolean hasKey = true;"),
        Vocab("true_false", "true / false", "data", "处 / 福斯", "真 / 假", "大 / 小", "开始 / 暂停", "裁判手里的绿牌 true 与红牌 false。", "if (hasKey == true)"),
        Vocab("String", "String", "data", "斯追英（S大写）", "字符串（一串文字）", "单个数字", "吉他弦", "双引号 \"\" 包起来的一串文字珠子。", "String msg = \"你好！\";"),
        Vocab("if", "if", "branch", "一夫", "如果", "重复十遍", "立刻退出", "如果下雨了，就带伞！括号里是问题。", "if (rain) { ... }"),
        Vocab("else", "else", "branch", "艾尔斯", "否则、要不然", "再做一次", "打印到屏幕", "前面 if 不成立时走这条保底路。", "else { walk(); }"),
        Vocab("return", "return", "branch", "瑞特恩", "返回、交回结果", "向右转弯", "重新开机", "结束方法并把算好的结果递回给你。", "return a + b;"),
        Vocab("for", "for", "loop", "福尔", "计次循环", "向右四步", "定义小数", "操场跑圈打卡机：起点 → 门票 → 计圈+1。", "for (int i = 0; i < 3; i++)"),
        Vocab("while", "while", "loop", "外奥", "当…的时候（一直重复）", "变成白色", "只执行一次", "只要肚子还饿就继续吃，吃饱才停。", "while (hp < 100) { ... }"),
        Vocab("break_continue", "break / continue", "loop", "不瑞克 / 康提纽", "中断退出 / 跳过本轮", "暂停音乐 / 调大音量", "放大 / 缩小字体", "break 关电视，continue 跳过本集片头。", "if (bomb) break;"),
    )

    private val SYMBOLS = listOf(
        Sym(";", "；", "分号", "中文句号。", "每条普通命令末尾必须加英文分号 ;", "hero.moveRight()", "", true),
        Sym("\" \"", "“ ”", "双引号", "透明文字袋", "String 字符串必须用英文直双引号 \"\"", "String name = ", ";", false),
        Sym("' '", "‘ ’", "单引号", "迷你邮票", "char 字符只能用英文单引号装 1 个字", "char grade = ", ";", true),
        Sym("( )", "（ ）", "小括号", "参数口袋", "条件与参数都放英文小括号内", "if ", " { attack(); }", false),
        Sym("{ }", "｛ ｝", "大括号", "成对房门", "把属于同一个类/方法/循环的代码关起来", "if (ok) ", "", true),
        Sym(".", "。", "英文点号", "中文的“的”", "左边主角，右边动作：hero.collectGem()", "hero", "collectGem();", false),
        Sym("=", "＝", "单等号", "往盒子里装", "不是数学等于，而是赋值装进去", "int hp ", " 100;", true),
        Sym("==", "=", "双等号", "比较一样吗", "if 条件里判断是否相等必须用 ==", "if (hp ", " 0)", false),
        Sym("!=", "≠", "不等于", "问不一样吗", "用英文感叹号加等号表示不等于", "if (pwd ", " 1234)", true),
        Sym("//", "、、", "双斜杠", "代码便利贴", "电脑会忽略 // 后面的备注文字", "", " 这行让英雄右移", false),
    )

    private val CHIPS = listOf(
        Chip("println", "System.out.println", "打印并换行", "系统.输出.打印并换行", "把括号里的文字显示到屏幕并换行", "写在 main 大括号内，后接 (\"文字\");"),
        Chip("class", "class", "类（房子）", "读作克拉丝", "Java 所有代码必须住在 class 房子里", "紧跟 public 后、类名前"),
        Chip("main", "main", "正门入口", "读作梅恩", "无论多少行，JVM 永远从 main 开跑", "全小写，紧跟 public static void 后"),
        Chip("public", "public", "公开的", "读作帕布利克", "大门敞开，允许 JVM 从外部访问", "写在 class 最前面"),
        Chip("psv", "public static void", "入口三连词", "公开+静态+无返回", "无需先造对象即可启动 main 入口", "固定写在 main 之前"),
        Chip("hello", "HelloJava", "房子名字", "你自己起的类名", "标识程序身份", "public class 要求与文件名一致"),
    )
    private val EXPECTED_SLOTS = listOf("public", "class", "hello", "psv", "main", "println")

    private val VAR_BOXES = listOf(
        Triple("int", "int 整数盒", 0xFF38BDF8.toInt()),
        Triple("double", "double 小数盒", 0xFFF59E0B.toInt()),
        Triple("char", "char 单字符盒", 0xFF10B981.toInt()),
        Triple("String", "String 文字盒", 0xFFA855F7.toInt()),
        Triple("boolean", "boolean 开关盒", 0xFFFB7185.toInt()),
    )
    private val VAR_ITEMS = listOf(
        VarItem("v1", "999", "英雄血量", "int", "999 是整数，稳稳装入 int！"),
        VarItem("v2", "5 / 2", "整数相除", "int", "两个整数相除直接截断小数得 2（高频考点）！"),
        VarItem("v3", "3.14", "圆周率", "double", "小数默认 double 类型！"),
        VarItem("v4", "'A'", "单个等级", "char", "英文单引号包着 1 个字符属于 char！"),
        VarItem("v5", "\"亚瑟\"", "英雄名字", "String", "双引号包起来的一串文字属于 String！"),
        VarItem("v6", "\"100\"", "双引号100", "String", "套了双引号就是文字 String，不是数字！"),
        VarItem("v7", "false", "开关状态", "boolean", "不带引号的 true/false 专属 boolean！"),
        VarItem("v8", "\"a\"", "双引号a", "String", "哪怕只有 1 个字母，用了双引号也是 String！"),
    )

    private val GRAD_QUIZ = listOf(
        GradQ("1. 每条普通 Java 命令末尾必须加什么符号？", null, listOf(Triple("英文分号 ;", true, ""), Triple("中文分号 ；", false, "中文标点电脑不认识，切英文输入法！"), Triple("中文句号 。", false, "Java 结束语句用的是英文 ;")), "英文分号 ; 是 Java 的句号！"),
        GradQ("2. 下面哪个写法可以正确定义一个单个字符变量？", null, listOf(Triple("char c = \"A\";", false, "双引号是给 String 用的"), Triple("char c = 'A';", true, ""), Triple("char c = 'AB';", false, "char 单引号只能装 1 个字")), "单引号装单字，双引号装字符串！"),
        GradQ("3. 下面代码运行后英雄会做什么？", "int score = 45;\nif (score >= 60) { hero.cheer(); }\nelse { hero.study(); }", listOf(Triple("cheer()（庆祝）", false, "45 >= 60 是 false"), Triple("study()（继续学习）", true, "")), "if 为假时自动走 else 保底路线！"),
        GradQ("4. 这个 for 循环大括号里的动作会执行几次？", "for (int i = 0; i < 3; i++) {\n  hero.moveRight();\n}", listOf(Triple("2 次", false, "从 0 开始数：0、1、2 一共 3 次"), Triple("3 次（i = 0,1,2）", true, ""), Triple("4 次", false, "i=3 时 3<3 为 false，立刻停下")), "从 0 起算、小于 N，刚好执行 N 次！"),
    )

    fun create(activity: Activity, dark: Boolean, motion: Boolean, user: JSONObject, onSave: () -> Unit, onGraduate: () -> Unit, onLaunchArena1: () -> Unit, onToast: (String, ToastKind) -> Unit): View {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * density + 0.5f).toInt()
        val p = Palette.of(dark)
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

        var curStep = user.optInt("step", 1).coerceIn(1, 8)
        val stepHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val pillRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val pillScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            addView(pillRow)
        }
        val footer = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(16), 0, 0)
        }

        fun pill(label: String, active: Boolean, color: Int = p.accent, onClick: () -> Unit) = TextView(activity).apply {
            text = label; textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            setTextColor(if (active) Color.WHITE else p.ink)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply { cornerRadius = dp(99).toFloat(); setColor(if (active) color else p.tint) }
            attachPressSpring { motion }
            setOnClickListener { onClick() }
        }

        fun card(pad: Int = 14) = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(p.panel)
                setStroke(dp(1), p.panelBorder)
            }
        }

        fun infoBox(txt: String, fg: Int = p.ink, bg: Int = p.subtleCard, mono: Boolean = false) = TextView(activity).apply {
            text = txt; textSize = if (mono) 12.5f else 13.5f; setTextColor(fg)
            setLineSpacing(0f, 1.22f)
            if (mono) typeface = Typeface.MONOSPACE
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(bg); setStroke(dp(1), p.panelBorder) }
        }

        fun headerText(t: String, s: String) {
            stepHost.addView(TextView(activity).apply { text = "第 $curStep / 8 步"; textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(p.blue) })
            stepHost.addView(TextView(activity).apply { text = t; textSize = 23f; typeface = Typeface.DEFAULT_BOLD; setTextColor(p.ink); setPadding(0, dp(2), 0, 0) })
            stepHost.addView(TextView(activity).apply { text = s; textSize = 13.5f; setTextColor(p.sub); setPadding(0, dp(4), 0, dp(10)) })
        }

        lateinit var renderStep: () -> Unit

        fun buildHeaderAndFooter() {
            pillRow.removeAllViews()
            STEP_TITLES.forEachIndexed { idx, label ->
                val s = idx + 1
                pillRow.addView(pill("$s.$label", s == curStep, p.accent) {
                    if (s != curStep) {
                        curStep = s; user.put("step", s); onSave()
                        SoundFx.play(Sfx.PAGE_TURN)
                        renderStep()
                    }
                }, LinearLayout.LayoutParams(-2, -2).apply { if (idx > 0) marginStart = dp(6) })
            }
            footer.removeAllViews()
            footer.addView(pill("‹ 上一步", false, p.tint) {
                if (curStep > 1) { curStep--; user.put("step", curStep); onSave(); SoundFx.play(Sfx.PAGE_TURN); renderStep() }
            }.apply { setTextColor(if (curStep > 1) p.ink else p.sub); alpha = if (curStep > 1) 1f else 0.4f }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
            if (curStep < 8) {
                footer.addView(pill("下一步 ›", true, p.accent) {
                    curStep++; user.put("step", curStep); onSave(); SoundFx.play(Sfx.PAGE_TURN); renderStep()
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(8) })
            }
        }

        fun step1() {
            headerText("编程与电脑", "编程就是用英文口令指挥电脑。先把这 3 个生活口令翻开看看！")
            val warmups = listOf(
                Triple("💬 屏幕喊一句：你好！", "System.out.println(\"你好！\");", "双引号里写什么，屏幕就显示什么。"),
                Triple("🏃 英雄向右走一步！", "hero.moveRight();", "谁（hero）+ 的（.）+ 动作 + 英文分号（;）。"),
                Triple("🔁 重复做 3 次！", "for (int i = 0; i < 3; i++) { ... }", "交给循环闹钟自动数圈，不用复制粘贴。"),
            )
            warmups.forEach { (cn, java, note) ->
                var open = java.contains("println")
                val c = card()
                val reveal = infoBox("$java\n$note", p.codeText, p.codeBg, true).apply { visibility = if (open) View.VISIBLE else View.GONE }
                c.addView(TextView(activity).apply { text = cn; textSize = 15.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(p.ink) })
                c.addView(reveal, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
                c.setOnClickListener { open = !open; reveal.visibility = if (open) View.VISIBLE else View.GONE; SoundFx.play(Sfx.CLICK) }
                stepHost.addView(c, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            }
            stepHost.addView(infoBox("⚠ 英文输入法铁律\n写代码前请切换英文输入法！\n英文 ; ✅ vs 中文 ； ❌\n英文 \"\" ✅ vs 中文 “” ❌", p.amber, p.amberBg, false), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        }

        fun step2() {
            headerText("单词与符号", "认识 16 个高频 Java 英文单词 & 10 组必考中英文符号！")
            var subTab = 0; var vIdx = 0; var sIdx = 0; var revealed = false; var cat = "all"
            val mastered = user.arr("words").strings().toMutableSet()
            val solvedSyms = user.arr("tutorialSymbols").strings().toMutableSet()
            val inner = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            stepHost.addView(inner)

            fun saveSets() {
                user.put("words", JSONArray(mastered.toList()))
                user.put("tutorialSymbols", JSONArray(solvedSyms.toList()))
                onSave()
            }

            lateinit var draw: () -> Unit
            draw = {
                inner.removeAllViews()
                val tabs = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                tabs.addView(pill("闪卡挑战 (${mastered.size}/16)", subTab == 0) { subTab = 0; SoundFx.play(Sfx.TICK); draw() }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
                tabs.addView(pill("符号找茬 (${solvedSyms.size}/10)", subTab == 1) { subTab = 1; SoundFx.play(Sfx.TICK); draw() }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) })
                inner.addView(tabs)

                if (subTab == 0) {
                    val cats = listOf("all" to "全部", "gate" to "门牌", "data" to "数据", "branch" to "判断", "loop" to "循环")
                    val catRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, dp(6)) }
                    cats.forEachIndexed { idx, (k, l) ->
                        catRow.addView(pill(l, cat == k, p.sky) { cat = k; vIdx = 0; revealed = false; SoundFx.play(Sfx.TICK); draw() }, LinearLayout.LayoutParams(0, -2, 1f).apply { if (idx > 0) marginStart = dp(4) })
                    }
                    inner.addView(catRow)
                    val list = if (cat == "all") VOCABS else VOCABS.filter { it.cat == cat }
                    val v = list[vIdx.coerceIn(0, list.lastIndex)]
                    val isDone = mastered.contains(v.id)
                    val c = card()
                    c.addView(TextView(activity).apply { text = v.word; textSize = 26f; typeface = Typeface.MONOSPACE; setTextColor(p.blue); gravity = Gravity.CENTER })
                    c.addView(TextView(activity).apply { text = "谐音：${v.phonetic}  ${if (isDone) "· ✅ 已记住" else ""}"; textSize = 12.5f; setTextColor(p.sub); gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(10)) })
                    val opts = listOf(v.meaning to true, v.d1 to false, v.d2 to false).let {
                        val sh = (v.id[0].code + v.id.length) % 3
                        listOf(it[sh], it[(sh + 1) % 3], it[(sh + 2) % 3])
                    }
                    opts.forEach { (txt, ok) ->
                        val b = pill(txt, revealed && ok, if (ok) p.emerald else p.rose) {
                            if (ok) {
                                mastered.add(v.id); revealed = true; saveSets(); SoundFx.play(Sfx.GEM); onToast("记住啦！${v.word} = ${v.meaning}", ToastKind.OK); draw()
                            } else {
                                onToast("再想想~ 读音线索：${v.phonetic}", ToastKind.WARN)
                                inner.shakeError(motion, true)
                            }
                        }
                        c.addView(b, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
                    }
                    if (revealed || isDone) {
                        c.addView(infoBox("比喻：${v.metaphor}\n示例：${v.code}", p.emerald, p.emeraldBg, false), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
                    }
                    inner.addView(c)
                    val nav = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, 0) }
                    nav.addView(pill("上一个", false) { vIdx = (vIdx - 1 + list.size) % list.size; revealed = false; SoundFx.play(Sfx.PAGE_TURN); draw() }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
                    nav.addView(pill("直接翻看详解", false, p.amber) { mastered.add(v.id); revealed = true; saveSets(); SoundFx.play(Sfx.CLICK); draw() }, LinearLayout.LayoutParams(0, -2, 1.2f).apply { marginEnd = dp(6) })
                    nav.addView(pill("下一个", true) { vIdx = (vIdx + 1) % list.size; revealed = false; SoundFx.play(Sfx.PAGE_TURN); draw() }, LinearLayout.LayoutParams(0, -2, 1f))
                    inner.addView(nav)
                } else {
                    val s = SYMBOLS[sIdx.coerceIn(0, SYMBOLS.lastIndex)]
                    val solved = solvedSyms.contains(s.name)
                    val c = card()
                    c.addView(TextView(activity).apply { text = "符号 ${sIdx + 1} / 10 · ${s.name}"; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; setTextColor(p.amber) })
                    c.addView(infoBox("${s.prefix}  [ ? ]  ${s.suffix}", p.codeText, p.codeBg, true), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
                    val pair = if (s.goodFirst) listOf(s.good to true, s.bad to false) else listOf(s.bad to false, s.good to true)
                    val optRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, 0) }
                    pair.forEachIndexed { idx, (sym, ok) ->
                        val btn = TextView(activity).apply {
                            text = sym; textSize = 24f; typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER
                            setTextColor(if (solved && ok) Color.WHITE else p.ink)
                            setPadding(0, dp(14), 0, dp(14))
                            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(if (solved && ok) p.emerald else p.tint) }
                            attachPressSpring { motion }
                            setOnClickListener {
                                if (ok) {
                                    solvedSyms.add(s.name); saveSets(); SoundFx.play(Sfx.CRIT); onToast("火眼金睛！${s.tip}", ToastKind.OK); draw()
                                } else {
                                    onToast("那是错误符号哦！${s.tip}", ToastKind.ERROR)
                                    shakeError(motion, true)
                                }
                            }
                        }
                        optRow.addView(btn, LinearLayout.LayoutParams(0, -2, 1f).apply { if (idx > 0) marginStart = dp(8) })
                    }
                    c.addView(optRow)
                    if (solved) {
                        c.addView(infoBox("比喻：${s.analog}\n${s.tip}", p.emerald, p.emeraldBg, false), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
                    }
                    inner.addView(c, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
                    val nav = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, 0) }
                    nav.addView(pill("上一关", false) { sIdx = (sIdx - 1 + SYMBOLS.size) % SYMBOLS.size; SoundFx.play(Sfx.PAGE_TURN); draw() }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
                    nav.addView(pill("下一关", true) { sIdx = (sIdx + 1) % SYMBOLS.size; SoundFx.play(Sfx.PAGE_TURN); draw() }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) })
                    inner.addView(nav)
                }
            }
            draw()
        }

        fun step3() {
            headerText("拼出第一句", "点击词片查看介绍，再按顺序把 6 个词片填入槽位，亲手运行你的第一段 Java！")
            val slots = arrayOfNulls<String>(6)
            var tipChip: Chip? = null
            var resultMsg = ""
            var resultErr = false
            var msgText = "你好，Java 世界！"
            val inner = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            stepHost.addView(inner)

            fun placeNext(chip: Chip) {
                val nextIdx = slots.indexOfFirst { it == null }
                if (nextIdx < 0) return
                if (EXPECTED_SLOTS[nextIdx] == chip.id) {
                    slots[nextIdx] = chip.id
                    tipChip = null
                    SoundFx.play(Sfx.GEM)
                } else {
                    onToast("这一格需要「${CHIPS.first { it.id == EXPECTED_SLOTS[nextIdx] }.tag}」哦，再看一眼提示！", ToastKind.WARN)
                    inner.shakeError(motion, true)
                }
            }

            fun runHello(customCode: String) {
                val res = Engine.execute(activity.applicationContext, customCode, null, "")
                val ok = res.optBoolean("passed")
                if (ok) {
                    resultErr = false
                    resultMsg = "✅ 运行成功！控制台输出：\n${res.optString("stdout").trim()}"
                    SoundFx.play(Sfx.VICTORY)
                } else {
                    resultErr = true
                    val d = ErrorTranslator.translate(res.optString("error"), customCode)
                    resultMsg = "❌ ${d.title}\n${d.explanation}\n💡 ${d.fixHint}"
                    SoundFx.play(Sfx.ERROR)
                }
            }

            lateinit var draw: () -> Unit
            draw = {
                inner.removeAllViews()
                val assembled = slots.all { it != null }
                val codePreview = buildString {
                    append("${slots[0]?.let { id -> CHIPS.first { it.id == id }.text } ?: "[ 1.公开 ]"} ")
                    append("${slots[1]?.let { id -> CHIPS.first { it.id == id }.text } ?: "[ 2.类 ]"} ")
                    append("${slots[2]?.let { id -> CHIPS.first { it.id == id }.text } ?: "[ 3.名字 ]"} {\n")
                    append("  ${slots[3]?.let { id -> CHIPS.first { it.id == id }.text } ?: "[ 4.入口三连 ]"} ")
                    append("${slots[4]?.let { id -> CHIPS.first { it.id == id }.text } ?: "[ 5.正门 ]"}(String[] args) {\n")
                    append("    ${slots[5]?.let { id -> CHIPS.first { it.id == id }.text } ?: "[ 6.打印口令 ]"}(\"$msgText\");\n")
                    append("  }\n}")
                }
                inner.addView(infoBox(codePreview, p.codeText, p.codeBg, true))

                if (!assembled) {
                    val used = slots.filterNotNull().toSet()
                    val pool = CHIPS.filter { it.id !in used }
                    val c = card(12)
                    c.addView(TextView(activity).apply { text = "点击查看词片解释，再次点击或拖入填入第 ${slots.indexOfFirst { it == null } + 1} 格"; textSize = 12f; setTextColor(p.sub) })
                    pool.chunked(2).forEach { pair ->
                        val r = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, 0) }
                        pair.forEachIndexed { i, ch ->
                            val selected = tipChip?.id == ch.id
                            val btn = pill("${ch.text}\n${ch.tag}", selected, p.amber) {
                                if (selected) { placeNext(ch); draw() }
                                else { tipChip = ch; SoundFx.play(Sfx.TICK); draw() }
                            }
                            r.addView(btn, LinearLayout.LayoutParams(0, -2, 1f).apply { if (i > 0) marginStart = dp(8) })
                        }
                        c.addView(r)
                    }
                    tipChip?.let { tc ->
                        c.addView(infoBox("📌 ${tc.intro}\n⚡ 作用：${tc.role}\n✍️ 用法：${tc.usage}\n（再点一次该词片即可填入槽位！）", p.amber, p.amberBg, false), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
                    }
                    inner.addView(c, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
                } else {
                    val msgEdit = EditText(activity).apply {
                        setText(msgText); hint = "输入你想让电脑说的话"; isSingleLine = true; setTextColor(p.ink); setHintTextColor(p.sub)
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                        background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(p.tint) }
                    }
                    inner.addView(msgEdit, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
                    val actions = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, 0) }
                    actions.addView(pill("▶ 正常编译运行", true, p.emerald) {
                        msgText = msgEdit.text.toString().ifBlank { "Hello Java!" }
                        runHello("public class HelloJava {\n  public static void main(String[] args) {\n    System.out.println(\"$msgText\");\n  }\n}")
                        draw()
                    }, LinearLayout.LayoutParams(0, -2, 1.3f).apply { marginEnd = dp(6) })
                    actions.addView(pill("故意删 ;", false, p.rose) {
                        msgText = msgEdit.text.toString().ifBlank { "Hello Java!" }
                        runHello("public class HelloJava {\n  public static void main(String[] args) {\n    System.out.println(\"$msgText\")\n  }\n}")
                        draw()
                    }, LinearLayout.LayoutParams(0, -2, 0.9f).apply { marginEnd = dp(6) })
                    actions.addView(pill("中文 ；", false, p.rose) {
                        msgText = msgEdit.text.toString().ifBlank { "Hello Java!" }
                        runHello("public class HelloJava {\n  public static void main(String[] args) {\n    System.out.println(\"$msgText\")；\n  }\n}")
                        draw()
                    }, LinearLayout.LayoutParams(0, -2, 0.9f))
                    inner.addView(actions)
                    if (resultMsg.isNotEmpty()) {
                        inner.addView(infoBox(resultMsg, if (resultErr) p.rose else p.emerald, if (resultErr) p.roseBg else p.emeraldBg, false), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
                    }
                }
            }
            draw()
        }

        fun step4() {
            headerText("手把手 2D", "按金色提示点击动作按钮，体验 Java 的 hero.动作(); 语法！")
            val miniLevel = JSONObject("""{"id":"tut-4","grid":["######","#S*EG#","######"],"enemies":[{"x":3,"y":1,"hp":1,"kind":"guard"}],"doors":[]}""")
            val board = Board(activity, miniLevel, user.optString("avatar", Art.DEFAULT_AVATAR), dark)
            stepHost.addView(board, LinearLayout.LayoutParams(-1, dp(136)))
            val logBox = infoBox("// 等待你发出第 1 条命令...", p.codeText, p.codeBg, true)
            val cmds = mutableListOf<String>()
            var stage = 0
            val actions = listOf(
                Triple("hero.moveRight();", "向右走到宝石", JSONArray("""[{"x":2,"y":1,"event":"move","gems":["2,1"],"doors":[],"hp":{"3,1":1}}]""")),
                Triple("hero.collectGem();", "捡起宝石", JSONArray("""[{"x":2,"y":1,"event":"gem","tx":2,"ty":1,"gems":[],"doors":[],"hp":{"3,1":1}}]""")),
                Triple("hero.attack(\"right\");", "击败守卫", JSONArray("""[{"x":2,"y":1,"event":"kill","tx":3,"ty":1,"gems":[],"doors":[],"hp":{"3,1":0}}]""")),
                Triple("hero.moveRight(2);", "冲进传送门！", JSONArray("""[{"x":3,"y":1,"event":"move","gems":[],"doors":[],"hp":{"3,1":0}},{"x":4,"y":1,"event":"move","gems":[],"doors":[],"hp":{"3,1":0}}]""")),
            )
            val btnRow = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, 0) }
            lateinit var renderBtns: () -> Unit
            renderBtns = {
                btnRow.removeAllViews()
                actions.forEachIndexed { idx, (code, label, frames) ->
                    val isNext = idx == stage
                    val done = idx < stage
                    val b = pill(
                        when { done -> "✓ $code  ($label)"; isNext -> "👉 点我：$code  ($label)"; else -> "$code  ($label)" },
                        isNext,
                        if (done) p.emerald else p.amber,
                    ) {
                        if (idx == stage) {
                            cmds.add(code)
                            logBox.text = cmds.joinToString("\n")
                            board.play(frames, idx == 3, motion)
                            stage++
                            renderBtns()
                        } else if (idx > stage) {
                            onToast("先点上方金色高亮的那一步哦！", ToastKind.INFO)
                        }
                    }
                    btnRow.addView(b, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
                }
            }
            renderBtns()
            stepHost.addView(btnRow)
            stepHost.addView(logBox, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        }

        fun step5() {
            headerText("变量收纳盒", "支持拖入或先点卡片再点盒子分类！共 8 张值卡片。")
            val placed = mutableMapOf<String, String>()
            var selectedItem: VarItem? = null
            var feedback = "💡 口诀：\"100\" 有双引号是文字，'A' 单引号是单字，5/2 整数相除得 2！"
            var isErr = false
            val inner = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            stepHost.addView(inner)

            fun explainErr(item: VarItem, wrong: String): String = when {
                item.id == "v3" && wrong == "int" -> "放错啦！3.14 带小数点，int 整数盒拒收！请放 double。"
                item.id == "v2" && wrong == "double" -> "陷阱！两个整数相除 5 / 2 直接截断小数得整数 2，属于 int！"
                item.id == "v6" && wrong == "int" -> "套了双引号 \"100\" 就是 String 文字，不是数字 int！"
                item.id == "v8" && wrong == "char" -> "哪怕只有 1 个字母，用了双引号 \"a\" 也是 String，不是 char！"
                else -> "放错啦！${item.code} 应放进「${item.target}」盒，而不是「$wrong」盒。"
            }

            lateinit var draw: () -> Unit
            fun dropInto(item: VarItem, boxId: String, targetView: View) {
                if (item.target == boxId) {
                    placed[item.id] = boxId
                    selectedItem = null
                    feedback = "✅ ${item.ok}"
                    isErr = false
                    SoundFx.play(if (placed.size == VAR_ITEMS.size) Sfx.VICTORY else Sfx.GEM)
                    draw()
                } else {
                    feedback = "❌ ${explainErr(item, boxId)}"
                    isErr = true
                    targetView.shakeError(motion, true)
                    draw()
                }
            }

            draw = {
                inner.removeAllViews()
                // 5 type drop targets
                VAR_BOXES.chunked(3).forEach { rowItems ->
                    val r = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(6), 0, 0) }
                    rowItems.forEachIndexed { idx, (id, label, col) ->
                        val itemsHere = VAR_ITEMS.filter { placed[it.id] == id }.joinToString("  ") { it.code }
                        val boxView = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER
                            setPadding(dp(8), dp(10), dp(8), dp(10))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(14).toFloat()
                                setColor((0x1F shl 24) or (col and 0x00FFFFFF))
                                setStroke(dp(2), col)
                            }
                            addView(TextView(activity).apply { text = label; textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(col); gravity = Gravity.CENTER })
                            addView(TextView(activity).apply { text = itemsHere.ifEmpty { "拖入或点此放入" }; textSize = 10.5f; typeface = Typeface.MONOSPACE; setTextColor(p.ink); gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0) })
                            setOnClickListener {
                                selectedItem?.let { dropInto(it, id, this) }
                            }
                            setOnDragListener { v, ev ->
                                when (ev.action) {
                                    DragEvent.ACTION_DRAG_STARTED -> true
                                    DragEvent.ACTION_DRAG_ENTERED -> { v.scaleX = 1.05f; v.scaleY = 1.05f; true }
                                    DragEvent.ACTION_DRAG_EXITED, DragEvent.ACTION_DRAG_ENDED -> { v.scaleX = 1f; v.scaleY = 1f; true }
                                    DragEvent.ACTION_DROP -> {
                                        val itemId = ev.clipData?.getItemAt(0)?.text?.toString()
                                        VAR_ITEMS.find { it.id == itemId }?.let { dropInto(it, id, v) }
                                        true
                                    }
                                    else -> true
                                }
                            }
                        }
                        r.addView(boxView, LinearLayout.LayoutParams(0, -2, 1f).apply { if (idx > 0) marginStart = dp(6) })
                    }
                    inner.addView(r)
                }

                inner.addView(infoBox(feedback, if (isErr) p.rose else p.ink, if (isErr) p.roseBg else p.subtleCard, false), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

                val remaining = VAR_ITEMS.filter { !placed.containsKey(it.id) }
                if (remaining.isNotEmpty()) {
                    remaining.chunked(4).forEach { chunk ->
                        val r = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, 0) }
                        chunk.forEachIndexed { idx, varItem ->
                            val isSel = selectedItem?.id == varItem.id
                            val tv = TextView(activity).apply {
                                text = "${varItem.code}\n${varItem.tag}"; textSize = 11.5f; typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER
                                setTextColor(if (isSel) Color.WHITE else p.ink)
                                setPadding(dp(4), dp(9), dp(4), dp(9))
                                background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(if (isSel) p.accent else p.panel); setStroke(dp(1), p.panelBorder) }
                                setOnClickListener { selectedItem = if (isSel) null else varItem; SoundFx.play(Sfx.TICK); draw() }
                                setOnLongClickListener { v ->
                                    selectedItem = varItem
                                    val data = ClipData.newPlainText("var", varItem.id)
                                    v.startDragAndDrop(data, View.DragShadowBuilder(v), varItem.id, 0)
                                    true
                                }
                            }
                            r.addView(tv, LinearLayout.LayoutParams(0, -2, 1f).apply { if (idx > 0) marginStart = dp(6) })
                        }
                        inner.addView(r)
                    }
                } else {
                    inner.addView(infoBox("🎉 全部 8 张卡片分类通关！记住 = 是装进去，== 是问一样吗。", p.emerald, p.emeraldBg, false), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
                }
            }
            draw()
        }

        fun step6() {
            headerText("if / else 判断", "拖动血量滑块演练三分支，拨动开关体验 && / || / ! 宝箱锁！")
            var hp = 65; var hasKey = true; var isTrap = false
            val inner = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            stepHost.addView(inner)
            lateinit var draw: () -> Unit
            draw = {
                inner.removeAllViews()
                val branch = when { hp >= 70 -> 0; hp >= 30 -> 1; else -> 2 }
                val c = card()
                c.addView(TextView(activity).apply { text = "英雄血量 hp = $hp"; textSize = 15f; typeface = Typeface.DEFAULT_BOLD; setTextColor(p.ink) })
                c.addView(SeekBar(activity).apply {
                    max = 100; progress = hp
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(s: SeekBar?, v: Int, f: Boolean) { if (f) { hp = v; draw() } }
                        override fun onStartTrackingTouch(s: SeekBar?) = Unit
                        override fun onStopTrackingTouch(s: SeekBar?) = Unit
                    })
                })
                val code = buildString {
                    append(if (branch == 0) "▶ " else "  ").append("if (hp >= 70) { \"健康，冲锋！\" }\n")
                    append(if (branch == 1) "▶ " else "  ").append("else if (hp >= 30) { \"小心，喝药！\" }\n")
                    append(if (branch == 2) "▶ " else "  ").append("else { \"残血，撤退！\" }")
                }
                c.addView(infoBox(code, p.codeText, p.codeBg, true))
                inner.addView(c)

                val unlock = hasKey && hp > 0 && !isTrap
                val c2 = card()
                c2.addView(TextView(activity).apply { text = "组合条件宝箱：hasKey && hp > 0 && !isTrap"; textSize = 13.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(p.ink) })
                val swRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, dp(8)) }
                swRow.addView(pill(if (hasKey) "有钥匙 ✓" else "没钥匙 ✗", hasKey, p.emerald) { hasKey = !hasKey; SoundFx.play(Sfx.TICK); draw() }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
                swRow.addView(pill(if (isTrap) "是陷阱 ⚠" else "安全 ✓", !isTrap, p.sky) { isTrap = !isTrap; SoundFx.play(Sfx.TICK); draw() }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) })
                c2.addView(swRow)
                c2.addView(infoBox(if (unlock) "🔓 true — 宝箱打开！" else "🔒 false — 条件不满足，打不开", if (unlock) p.emerald else p.rose, if (unlock) p.emeraldBg else p.roseBg, false))
                inner.addView(c2, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
                inner.addView(infoBox("比较符号：> 大于   < 小于   >= 大于等于   <= 小于等于   == 等于   != 不等于", p.sub, p.subtleCard, false), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
            }
            draw()
        }

        fun step7() {
            headerText("for / while 循环", "拖动 N 控制连跳次数，体验 while 喝药与 break / continue 炸弹走廊！")
            var n = 3; var potionHp = 40; var isBreak = true
            val mini = JSONObject("""{"id":"tut-7","grid":["#######","#S****#","#######"],"enemies":[],"doors":[]}""")
            val board = Board(activity, mini, user.optString("avatar", Art.DEFAULT_AVATAR), dark)
            stepHost.addView(board, LinearLayout.LayoutParams(-1, dp(116)))
            val inner = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            stepHost.addView(inner, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            lateinit var draw: () -> Unit
            draw = {
                inner.removeAllViews()
                inner.addView(infoBox("① int i = 0（起点）  ② i < $n（门票）  ③ i++（计圈+1）\nfor (int i = 0; i < $n; i++) { hero.moveRight(); }", p.codeText, p.codeBg, true))
                inner.addView(SeekBar(activity).apply {
                    max = 3; progress = n - 1
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(s: SeekBar?, v: Int, f: Boolean) { if (f) { n = v + 1; draw() } }
                        override fun onStartTrackingTouch(s: SeekBar?) = Unit
                        override fun onStopTrackingTouch(s: SeekBar?) = Unit
                    })
                })
                inner.addView(pill("▶ 让英雄连跳 $n 次", true, p.emerald) {
                    val arr = JSONArray()
                    for (i in 1..n) {
                        val gems = JSONArray()
                        for (g in (i + 1)..4) gems.put("${g + 1},1")
                        arr.put(JSONObject().put("x", i + 1).put("y", 1).put("event", "gem").put("tx", i + 1).put("ty", 1).put("gems", gems).put("doors", JSONArray()).put("hp", JSONObject()))
                    }
                    board.play(arr, n == 4, motion)
                }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })

                val c2 = card()
                c2.addView(TextView(activity).apply { text = "while (hp < 100) 喝药模拟：当前 hp = $potionHp"; textSize = 13.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(p.ink) })
                c2.addView(pill(if (potionHp < 100) "喝一瓶药水 (+25 HP)" else "已满血，重置 40 HP", potionHp < 100, p.amber) {
                    potionHp = if (potionHp < 100) minOf(100, potionHp + 25) else 40
                    SoundFx.play(if (potionHp == 100) Sfx.VICTORY else Sfx.GEM); draw()
                }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
                inner.addView(c2, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

                val corridor = if (isBreak) "遇到第 3 格炸弹 → break 直接终止！执行格子：1, 2" else "遇到第 3 格炸弹 → continue 跳过本轮！执行格子：1, 2, 4, 5"
                inner.addView(pill(if (isBreak) "模式：break（关电视）" else "模式：continue（跳片头）", true, if (isBreak) p.rose else p.sky) {
                    isBreak = !isBreak; SoundFx.play(Sfx.TICK); draw()
                }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
                inner.addView(infoBox(corridor, p.ink, p.subtleCard, false), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
            }
            draw()
        }

        fun step8() {
            headerText("实战小测毕业", "答对全部 4 道信心小测即可毕业并获得 +40 XP！")
            val passed = mutableSetOf<Int>()
            val inner = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            stepHost.addView(inner)
            lateinit var draw: () -> Unit
            draw = {
                inner.removeAllViews()
                GRAD_QUIZ.forEachIndexed { idx, gq ->
                    val ok = passed.contains(idx)
                    val c = card(12)
                    c.addView(TextView(activity).apply { text = (if (ok) "✅ " else "") + gq.q; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; setTextColor(if (ok) p.emerald else p.ink) })
                    gq.code?.let { c.addView(infoBox(it, p.codeText, p.codeBg, true), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }) }
                    gq.opts.forEach { (label, right, hint) ->
                        c.addView(pill(label, ok && right, if (right) p.emerald else p.tint) {
                            if (right) {
                                passed.add(idx); SoundFx.play(Sfx.GEM); onToast(gq.ok, ToastKind.OK); draw()
                            } else {
                                onToast(hint, ToastKind.WARN)
                                c.shakeError(motion, true)
                            }
                        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
                    }
                    inner.addView(c, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
                }
                if (passed.size == GRAD_QUIZ.size) {
                    inner.addView(pill("🎓 毕业领 +40 XP，直通第一关战场 ›", true, p.emerald) {
                        onGraduate()
                        onLaunchArena1()
                    }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
                }
            }
            draw()
        }

        renderStep = {
            stepHost.removeAllViews()
            buildHeaderAndFooter()
            when (curStep) {
                1 -> step1(); 2 -> step2(); 3 -> step3(); 4 -> step4()
                5 -> step5(); 6 -> step6(); 7 -> step7(); else -> step8()
            }
            stepHost.animateStaggerEntrance(motion, 4)
        }

        root.addView(pillScroll, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        root.addView(stepHost, LinearLayout.LayoutParams(-1, -2))
        root.addView(footer, LinearLayout.LayoutParams(-1, -2))
        renderStep()
        return root
    }
}
