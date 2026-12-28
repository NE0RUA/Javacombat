package cn.javacombat.adventure

import android.app.Activity
import android.content.ClipData
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.DragEvent
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.hypot

/**
 * Full native 8-step Zero-Foundation Academy porting client/src/data/tutorialData.ts & TutorialView.vue:
 *  1. 编程与电脑 (warmup flip cards + English input method law)
 *  2. 单词与符号 (16 active-recall flashcards + 10-round EN/CN symbol spotter)
 *  3. 拼出第一句 (6-chip HelloJava drag-and-drop IDE workbench + tip popover + async Engine run)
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
    private data class Chip(val id: String, val text: String, val tag: String, val intro: String, val role: String, val usage: String, val darkColor: Int, val lightColor: Int)
    private data class HelloSlot(val placeholder: String, val expectedId: String, val hint: String)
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
        Chip("println", "System.out.println", "打印并换行", "系统.输出.打印并换行", "把括号里的文字显示到屏幕并换行", "写在 main 大括号内，后接 (\"文字\");", 0xFF22D3EE.toInt(), 0xFF0284C7.toInt()),
        Chip("class", "class", "类（房子）", "读作克拉丝", "Java 所有代码必须住在 class 房子里", "紧跟 public 后、类名前", 0xFF38BDF8.toInt(), 0xFF0369A1.toInt()),
        Chip("main", "main", "正门入口", "读作梅恩", "无论多少行，JVM 永远从 main 开跑", "全小写，紧跟 public static void 后", 0xFF34D399.toInt(), 0xFF059669.toInt()),
        Chip("public", "public", "公开的", "读作帕布利克", "大门敞开，允许 JVM 从外部访问", "写在 class 最前面", 0xFFC084FC.toInt(), 0xFF7C3AED.toInt()),
        Chip("psv", "public static void", "入口三连词", "公开+静态+无返回", "无需先造对象即可启动 main 入口", "固定写在 main 之前", 0xFFC084FC.toInt(), 0xFF7C3AED.toInt()),
        Chip("hello", "HelloJava", "房子名字", "你自己起的类名", "标识程序身份", "public class 要求与文件名一致", 0xFFFBBF24.toInt(), 0xFFB45309.toInt()),
    )
    private val HELLO_SLOTS = listOf(
        HelloSlot("1. 公开", "public", "房子大门要先敞开，放「公开的」"),
        HelloSlot("2. 类", "class", "用「类（房子）」关键词建房子"),
        HelloSlot("3. 名字", "hello", "给房子起名「HelloJava」"),
        HelloSlot("4. 入口三连", "psv", "正门前面固定写「public static void」"),
        HelloSlot("5. 正门", "main", "JVM 启动永远认准正门「main」"),
        HelloSlot("6. 打印口令", "println", "想在屏幕说话就放「System.out.println」"),
    )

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

    fun create(
        activity: Activity,
        dark: Boolean,
        motion: Boolean,
        user: JSONObject,
        isLandscape: Boolean = false,
        onSave: () -> Unit,
        onGraduate: () -> Unit,
        onLaunchArena1: () -> Unit,
        onToast: (String, ToastKind) -> Unit,
        onCelebrate: ((String, String) -> Unit)? = null,
    ): View {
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
            text = if (mono && bg == p.codeBg) JavaSyntax.highlight(txt, dark = dark) else txt
            textSize = if (mono) 12.2f else 13.5f; setTextColor(fg)
            setLineSpacing(0f, 1.26f)
            if (mono) typeface = Typeface.MONOSPACE
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(bg)
                setStroke(dp(1), if (bg == p.codeBg) p.codeBorder else p.panelBorder)
            }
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
            headerText("拼出第一句", "按住词片直接拖入下方代码槽位（或轻点看解释后再放入），亲手跑通第一段 Java！")
            val slots = arrayOfNulls<String>(6)
            var activeSlotIdx = 0
            var tipChip: Chip? = null
            var resultMsg = ""
            var resultErr = false
            var running = false
            var msgText = "你好，Java 世界！"
            val touchSlop = ViewConfiguration.get(activity).scaledTouchSlop
            val inner = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            stepHost.addView(inner)

            fun chipAccent(ch: Chip) = if (dark) ch.darkColor else ch.lightColor
            fun nextEmptySlot(): Int = slots.indexOfFirst { it == null }

            fun slotBg(filled: Boolean, isActive: Boolean, dragOver: Boolean) = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                when {
                    filled -> {
                        setColor(p.emeraldBg)
                        setStroke(dp(1), (0x99 shl 24) or (p.emerald and 0x00FFFFFF))
                    }
                    dragOver -> {
                        setColor(p.skyBg)
                        setStroke(dp(2), p.sky)
                    }
                    isActive -> {
                        setColor(p.amberBg)
                        setStroke(dp(2), p.amber, dp(5).toFloat(), dp(3).toFloat())
                    }
                    else -> {
                        setColor(if (dark) 0x0DFFFFFF else 0xFFE8F1FD.toInt())
                        setStroke(dp(1), if (dark) 0x44FFFFFF else 0xFF9AB4D6.toInt(), dp(5).toFloat(), dp(3).toFloat())
                    }
                }
            }

            fun runHello(customCode: String) {
                if (running) return
                running = true
                resultErr = false
                resultMsg = "正在离线编译运行…"
                Engine.executeAsync(activity.applicationContext, customCode, null, "") { res ->
                    activity.runOnUiThread {
                        if (activity.isDestroyed || !inner.isAttachedToWindow) return@runOnUiThread
                        running = false
                        val ok = res.optBoolean("passed")
                        if (ok) {
                            resultErr = false
                            val outStr = res.optString("stdout").trim()
                            resultMsg = "✅ 运行成功！控制台输出：\n$outStr"
                            SoundFx.play(Sfx.VICTORY)
                            onCelebrate?.invoke("🎉 第一句 Java 运行成功！", outStr)
                        } else {
                            resultErr = true
                            val d = ErrorTranslator.translate(res.optString("error"), customCode)
                            resultMsg = "❌ ${d.title}\n${d.explanation}\n💡 ${d.fixHint}"
                            SoundFx.play(Sfx.ERROR)
                        }
                        inner.findViewWithTag<TextView>("step3_result")?.apply {
                            visibility = View.VISIBLE
                            text = resultMsg
                            setTextColor(if (resultErr) p.rose else p.emerald)
                            background = GradientDrawable().apply {
                                cornerRadius = dp(14).toFloat()
                                setColor(if (resultErr) p.roseBg else p.emeraldBg)
                                setStroke(dp(1), if (resultErr) (0x66 shl 24) or (p.rose and 0x00FFFFFF) else (0x66 shl 24) or (p.emerald and 0x00FFFFFF))
                            }
                            if (ok) animateSuccessReveal(motion, true)
                            else shakeError(motion, true)
                        }
                    }
                }
            }

            lateinit var draw: () -> Unit

            fun tryPlace(chipId: String, targetIdx: Int, targetView: View?) {
                if (targetIdx !in HELLO_SLOTS.indices) return
                val chip = CHIPS.firstOrNull { it.id == chipId } ?: return
                val expected = HELLO_SLOTS[targetIdx]
                if (expected.expectedId == chipId) {
                    val prevIdx = slots.indexOf(chipId)
                    if (prevIdx >= 0) slots[prevIdx] = null
                    slots[targetIdx] = chipId
                    tipChip = null
                    activeSlotIdx = nextEmptySlot().coerceAtLeast(0)
                    resultMsg = ""
                    SoundFx.play(if (slots.all { it != null }) Sfx.VICTORY else Sfx.GEM)
                    if (slots.all { it != null }) {
                        onToast("🎉 6 个词片全部拼好！快点运行试试", ToastKind.OK)
                    }
                    draw()
                } else {
                    onToast("第 ${targetIdx + 1} 格需要「${CHIPS.first { it.id == expected.expectedId }.tag}」：${expected.hint}", ToastKind.WARN)
                    (targetView ?: inner).shakeError(motion, true)
                }
            }

            fun makeSlotView(si: Int, minWdp: Int): TextView {
                val placedId = slots[si]
                val chip = placedId?.let { id -> CHIPS.firstOrNull { it.id == id } }
                val isActive = placedId == null && si == activeSlotIdx
                return TextView(activity).apply {
                    text = chip?.text ?: HELLO_SLOTS[si].placeholder
                    textSize = if (chip != null) 12.2f else 11f
                    typeface = if (chip != null) Typeface.MONOSPACE else Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setTextColor(chip?.let { chipAccent(it) } ?: if (isActive) p.amber else p.sub)
                    minWidth = dp(minWdp)
                    minHeight = dp(34)
                    setPadding(dp(9), dp(5), dp(9), dp(5))
                    background = slotBg(filled = chip != null, isActive = isActive, dragOver = false)
                    attachPressSpring { motion }
                    setOnClickListener {
                        if (chip != null) {
                            slots[si] = null
                            activeSlotIdx = si
                            resultMsg = ""
                            SoundFx.play(Sfx.CLICK, 0.75f)
                            draw()
                        } else {
                            val selected = tipChip
                            if (selected != null) {
                                tryPlace(selected.id, si, this)
                            } else {
                                activeSlotIdx = si
                                SoundFx.play(Sfx.TICK)
                                draw()
                            }
                        }
                    }
                    setOnDragListener { v, ev ->
                        when (ev.action) {
                            DragEvent.ACTION_DRAG_STARTED -> {
                                ev.clipDescription?.label?.toString() == "hello_chip"
                            }
                            DragEvent.ACTION_DRAG_ENTERED -> {
                                if (slots[si] == null) {
                                    v.background = slotBg(filled = false, isActive = false, dragOver = true)
                                    if (motion) v.animate().scaleX(1.07f).scaleY(1.07f).setDuration(120L).start()
                                }
                                true
                            }
                            DragEvent.ACTION_DRAG_EXITED -> {
                                v.background = slotBg(filled = slots[si] != null, isActive = slots[si] == null && si == activeSlotIdx, dragOver = false)
                                if (motion) v.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
                                true
                            }
                            DragEvent.ACTION_DROP -> {
                                if (motion) v.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
                                v.background = slotBg(filled = slots[si] != null, isActive = slots[si] == null && si == activeSlotIdx, dragOver = false)
                                val cid = ev.clipData?.getItemAt(0)?.text?.toString() ?: ev.localState as? String
                                if (cid != null) tryPlace(cid, si, v)
                                true
                            }
                            DragEvent.ACTION_DRAG_ENDED -> {
                                if (motion) v.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
                                v.background = slotBg(filled = slots[si] != null, isActive = slots[si] == null && si == activeSlotIdx, dragOver = false)
                                true
                            }
                            else -> true
                        }
                    }
                }
            }

            fun makeGutter(num: Int) = TextView(activity).apply {
                text = num.toString()
                textSize = 11f
                typeface = Typeface.MONOSPACE
                gravity = Gravity.END
                setTextColor(p.codeGutterText)
                width = dp(18)
                setPadding(0, 0, dp(6), 0)
            }

            fun makeIndent(dots: String) = TextView(activity).apply {
                text = dots
                textSize = 11f
                typeface = Typeface.MONOSPACE
                setTextColor(p.codeGutterText)
                setPadding(0, 0, dp(4), 0)
            }

            fun makeAutoBadge(label: String) = TextView(activity).apply {
                text = label
                textSize = 9.8f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(p.sky)
                setPadding(dp(6), dp(2), dp(6), dp(2))
                background = GradientDrawable().apply {
                    cornerRadius = dp(6).toFloat()
                    setColor(p.skyBg)
                }
            }

            fun makeCodeToken(txt: String, col: Int = p.codeText) = TextView(activity).apply {
                text = txt
                textSize = 12.2f
                typeface = Typeface.MONOSPACE
                setTextColor(col)
                setPadding(dp(2), 0, dp(2), 0)
            }

            fun makeHeaderDot(col: Int) = View(activity).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(col)
                }
            }

            draw = {
                inner.removeAllViews()
                val placedCount = slots.count { it != null }
                val assembled = placedCount == 6
                val nextSlot = nextEmptySlot()
                val nextExpectedId = if (nextSlot >= 0) HELLO_SLOTS[nextSlot].expectedId else null
                if (nextSlot >= 0 && slots[activeSlotIdx] != null) activeSlotIdx = nextSlot

                // 1. Soft-Glass Chip Pool Card with real immediate touch-drag
                val poolCard = card(13)
                val poolHeader = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                poolHeader.addView(TextView(activity).apply {
                    text = if (assembled) "🎉 全部词片已就位（点槽位可取回）" else "🧩 词片积木池 · 按住拖入槽位"
                    textSize = 12.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(if (assembled) p.emerald else p.ink)
                }, LinearLayout.LayoutParams(0, -2, 1f))
                poolHeader.addView(TextView(activity).apply {
                    text = "$placedCount / 6"
                    textSize = 11f
                    typeface = Typeface.MONOSPACE
                    setTextColor(if (assembled) p.emerald else p.amber)
                    setPadding(dp(8), dp(3), dp(8), dp(3))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(99).toFloat()
                        setColor(if (assembled) p.emeraldBg else p.amberBg)
                    }
                })
                poolCard.addView(poolHeader)

                val used = slots.filterNotNull().toSet()
                val remaining = CHIPS.filter { it.id !in used }
                if (remaining.isNotEmpty()) {
                    val flow = FlowLayout(activity, dp(8), dp(8))
                    remaining.forEach { ch ->
                        val isTip = tipChip?.id == ch.id
                        val isGuide = !isTip && ch.id == nextExpectedId
                        val fgCol = chipAccent(ch)
                        val chipFill = when {
                            isTip -> p.skyBg
                            isGuide -> p.amberBg
                            dark -> 0xFF132038.toInt()
                            else -> 0xFFFFFFFF.toInt()
                        }
                        val strokeCol = when {
                            isTip -> p.sky
                            isGuide -> p.amber
                            else -> (0x48 shl 24) or (fgCol and 0x00FFFFFF)
                        }
                        val chipView = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(dp(12), dp(8), dp(12), dp(8))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(13).toFloat()
                                setColor(chipFill)
                                setStroke(dp(if (isTip || isGuide) 2 else 1), strokeCol)
                            }
                            addView(TextView(activity).apply {
                                text = ch.text
                                textSize = 12.2f
                                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                                setTextColor(fgCol)
                            })
                            addView(TextView(activity).apply {
                                text = ch.tag
                                textSize = 10f
                                setTextColor(p.sub)
                                setPadding(0, dp(2), 0, 0)
                            })

                            var downX = 0f
                            var downY = 0f
                            var dragged = false
                            setOnTouchListener { v, ev ->
                                when (ev.actionMasked) {
                                    MotionEvent.ACTION_DOWN -> {
                                        downX = ev.rawX
                                        downY = ev.rawY
                                        dragged = false
                                        v.alpha = 0.92f
                                        true
                                    }
                                    MotionEvent.ACTION_MOVE -> {
                                        if (!dragged && hypot((ev.rawX - downX).toDouble(), (ev.rawY - downY).toDouble()) > touchSlop) {
                                            dragged = true
                                            v.parent?.requestDisallowInterceptTouchEvent(true)
                                            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            val data = ClipData.newPlainText("hello_chip", ch.id)
                                            v.alpha = 0.35f
                                            v.startDragAndDrop(data, View.DragShadowBuilder(v), ch.id, 0)
                                        }
                                        true
                                    }
                                    MotionEvent.ACTION_UP -> {
                                        v.alpha = 1f
                                        if (!dragged) {
                                            v.performClick()
                                            if (isTip) {
                                                val target = if (slots[activeSlotIdx] == null) activeSlotIdx else nextEmptySlot()
                                                if (target >= 0) tryPlace(ch.id, target, null)
                                            } else {
                                                tipChip = ch
                                                SoundFx.play(Sfx.TICK)
                                                draw()
                                            }
                                        }
                                        true
                                    }
                                    MotionEvent.ACTION_CANCEL -> {
                                        v.alpha = 1f
                                        true
                                    }
                                    else -> false
                                }
                            }
                            setOnDragListener { v, ev ->
                                if (ev.action == DragEvent.ACTION_DRAG_ENDED && ev.localState == ch.id) {
                                    v.alpha = 1f
                                }
                                false
                            }
                        }
                        flow.addView(chipView)
                    }
                    poolCard.addView(flow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

                    // Adaptive Soft-Glass explanation popover card
                    tipChip?.let { tc ->
                        val popBg = if (dark) 0xFF111C31.toInt() else 0xFFF0F7FF.toInt()
                        val pop = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(dp(12), dp(10), dp(12), dp(10))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(14).toFloat()
                                setColor(popBg)
                                setStroke(dp(1), (0x88 shl 24) or (p.sky and 0x00FFFFFF))
                            }
                        }
                        val popHead = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                        }
                        popHead.addView(TextView(activity).apply {
                            text = tc.text
                            textSize = 12.5f
                            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                            setTextColor(chipAccent(tc))
                        })
                        popHead.addView(TextView(activity).apply {
                            text = tc.tag
                            textSize = 10f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(p.sky)
                            setPadding(dp(7), dp(2), dp(7), dp(2))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(99).toFloat()
                                setColor(p.skyBg)
                            }
                        }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6) })
                        popHead.addView(View(activity), LinearLayout.LayoutParams(0, 1, 1f))
                        popHead.addView(TextView(activity).apply {
                            text = "×"
                            textSize = 16f
                            gravity = Gravity.CENTER
                            setTextColor(p.sub)
                            setPadding(dp(8), 0, dp(2), 0)
                            setOnClickListener { tipChip = null; draw() }
                        })
                        pop.addView(popHead)
                        pop.addView(TextView(activity).apply {
                            text = "📌 介绍：${tc.intro}\n⚡ 作用：${tc.role}\n✍️ 用法：${tc.usage}"
                            textSize = 11.5f
                            setLineSpacing(0f, 1.32f)
                            setTextColor(p.ink)
                            setPadding(0, dp(6), 0, dp(4))
                        })
                        pop.addView(TextView(activity).apply {
                            text = "💡 按住词片直接拖入槽位，或再点一次该词片快速填入"
                            textSize = 10.5f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(p.amber)
                        })
                        poolCard.addView(pop, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
                    }
                } else {
                    poolCard.addView(TextView(activity).apply {
                        text = "所有词片都放好啦！可在第 3 行修改引号内的文字，然后点下方运行。"
                        textSize = 12f
                        setTextColor(p.emerald)
                        setPadding(0, dp(6), 0, 0)
                    })
                }

                // 2. Adaptive Soft-Glass HelloJava.java Assembly Workbench
                val rightCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                val bench = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(18).toFloat()
                        setColor(p.codeBg)
                        setStroke(dp(1), p.codeBorder)
                    }
                }
                val chrome = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(13), dp(9), dp(10), dp(9))
                    background = GradientDrawable().apply {
                        val r = dp(18).toFloat()
                        cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                        setColor(p.codeHeaderBg)
                    }
                }
                listOf(0xFFFF5F57.toInt(), 0xFFFEBC2E.toInt(), 0xFF28C840.toInt()).forEach { col ->
                    chrome.addView(makeHeaderDot(col), LinearLayout.LayoutParams(dp(9), dp(9)).apply { marginEnd = dp(5) })
                }
                chrome.addView(TextView(activity).apply {
                    text = "HelloJava.java"
                    textSize = 11.5f
                    typeface = Typeface.MONOSPACE
                    setTextColor(p.sub)
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) })
                if (!assembled) {
                    chrome.addView(TextView(activity).apply {
                        text = "一键填入"
                        textSize = 10.5f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(p.sky)
                        setPadding(dp(8), dp(4), dp(8), dp(4))
                        background = GradientDrawable().apply { cornerRadius = dp(99).toFloat(); setColor(p.skyBg) }
                        setOnClickListener {
                            HELLO_SLOTS.forEachIndexed { idx, s -> slots[idx] = s.expectedId }
                            tipChip = null
                            resultMsg = ""
                            SoundFx.play(Sfx.VICTORY)
                            draw()
                        }
                    })
                }
                chrome.addView(TextView(activity).apply {
                    text = "重置"
                    textSize = 10.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(p.sub)
                    setPadding(dp(8), dp(4), dp(8), dp(4))
                    background = GradientDrawable().apply { cornerRadius = dp(99).toFloat(); setColor(p.tint) }
                    setOnClickListener {
                        slots.fill(null)
                        activeSlotIdx = 0
                        tipChip = null
                        resultMsg = ""
                        SoundFx.play(Sfx.CLICK, 0.7f)
                        draw()
                    }
                }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6) })
                bench.addView(chrome)

                val lines = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(10), dp(12), dp(12), dp(14))
                }
                fun lineRow(topGap: Int = 0) = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply { if (topGap > 0) topMargin = dp(topGap) }
                }

                // Line 1: [0] [1] [2] {  补左门
                val l1 = lineRow()
                l1.addView(makeGutter(1))
                l1.addView(makeSlotView(0, 68))
                l1.addView(View(activity), LinearLayout.LayoutParams(dp(4), 1))
                l1.addView(makeSlotView(1, 60))
                l1.addView(View(activity), LinearLayout.LayoutParams(dp(4), 1))
                l1.addView(makeSlotView(2, 78))
                l1.addView(makeCodeToken(" {"))
                l1.addView(makeAutoBadge("补左门"), LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(5) })
                lines.addView(l1)

                // Line 2: ···· [3] [4] (String[] args) {  补参数
                val l2 = lineRow(10)
                l2.addView(makeGutter(2))
                l2.addView(makeIndent("··"))
                l2.addView(makeSlotView(3, 114))
                l2.addView(View(activity), LinearLayout.LayoutParams(dp(4), 1))
                l2.addView(makeSlotView(4, 62))
                l2.addView(makeCodeToken("(String[] args) {", p.sub))
                l2.addView(makeAutoBadge("补参数"), LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(5) })
                lines.addView(l2)

                // Line 3: ···· [5] (" [msgText] ");
                val l3 = lineRow(10)
                l3.addView(makeGutter(3))
                l3.addView(makeIndent("····"))
                l3.addView(makeSlotView(5, 118))
                l3.addView(makeCodeToken("(\"", p.codeOutputFg))
                l3.addView(EditText(activity).apply {
                    setText(msgText)
                    hint = "输入文字"
                    isSingleLine = true
                    textSize = 11.8f
                    typeface = Typeface.MONOSPACE
                    setTextColor(p.codeOutputFg)
                    setHintTextColor((0x88 shl 24) or (p.codeOutputFg and 0x00FFFFFF))
                    minWidth = dp(86)
                    setPadding(dp(7), dp(4), dp(7), dp(4))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(7).toFloat()
                        setColor(p.emeraldBg)
                        setStroke(dp(1), (0x66 shl 24) or (p.emerald and 0x00FFFFFF))
                    }
                    addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                        override fun afterTextChanged(s: Editable?) { msgText = s?.toString().orEmpty() }
                    })
                })
                l3.addView(makeCodeToken("\");", p.codeOutputFg))
                lines.addView(l3)

                // Line 4: ·· }
                val l4 = lineRow(10)
                l4.addView(makeGutter(4))
                l4.addView(makeIndent("··"))
                l4.addView(makeCodeToken("}"))
                lines.addView(l4)

                // Line 5: }
                val l5 = lineRow(8)
                l5.addView(makeGutter(5))
                l5.addView(makeCodeToken("}"))
                lines.addView(l5)

                bench.addView(lines.wrapAdaptiveWidth(minScale = 0.62f, motion = motion, scrollFallback = true))
                rightCol.addView(bench, LinearLayout.LayoutParams(-1, -2))

                // 3. Run buttons (async Engine execution)
                if (assembled) {
                    val actions = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, 0) }
                    actions.addView(pill("▶ 正常编译运行", true, p.emerald) {
                        val safeMsg = msgText.ifBlank { "Hello Java!" }.replace("\"", "\\\"")
                        runHello("public class HelloJava {\n  public static void main(String[] args) {\n    System.out.println(\"$safeMsg\");\n  }\n}")
                        draw()
                    }, LinearLayout.LayoutParams(0, -2, 1.3f).apply { marginEnd = dp(6) })
                    actions.addView(pill("故意删 ;", false, p.rose) {
                        val safeMsg = msgText.ifBlank { "Hello Java!" }.replace("\"", "\\\"")
                        runHello("public class HelloJava {\n  public static void main(String[] args) {\n    System.out.println(\"$safeMsg\")\n  }\n}")
                        draw()
                    }, LinearLayout.LayoutParams(0, -2, 0.9f).apply { marginEnd = dp(6) })
                    actions.addView(pill("中文 ；", false, p.rose) {
                        val safeMsg = msgText.ifBlank { "Hello Java!" }.replace("\"", "\\\"")
                        runHello("public class HelloJava {\n  public static void main(String[] args) {\n    System.out.println(\"$safeMsg\")；\n  }\n}")
                        draw()
                    }, LinearLayout.LayoutParams(0, -2, 0.9f))
                    rightCol.addView(actions)
                }

                val resView = infoBox(
                    resultMsg,
                    if (resultErr) p.rose else p.emerald,
                    if (resultErr) p.roseBg else p.emeraldBg,
                    false,
                ).apply {
                    tag = "step3_result"
                    visibility = if (resultMsg.isNotEmpty()) View.VISIBLE else View.GONE
                }
                rightCol.addView(resView, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

                if (isLandscape) {
                    val split = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.TOP
                    }
                    split.addView(poolCard, LinearLayout.LayoutParams(0, -2, 0.44f).apply { marginEnd = dp(12) })
                    split.addView(rightCol, LinearLayout.LayoutParams(0, -2, 0.56f))
                    inner.addView(split)
                } else {
                    inner.addView(poolCard)
                    inner.addView(rightCol, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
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

            val hpLabel = TextView(activity).apply {
                textSize = 15f; typeface = Typeface.DEFAULT_BOLD; setTextColor(p.ink)
            }
            val branchCodeView = infoBox("", p.codeText, p.codeBg, true)
            val keyBtn = pill("", true, p.emerald) {}
            val trapBtn = pill("", true, p.sky) {}
            val chestStatus = infoBox("", p.emerald, p.emeraldBg, false)

            fun formatBranchText(curHp: Int): CharSequence {
                val branch = when { curHp >= 70 -> 0; curHp >= 30 -> 1; else -> 2 }
                val raw = buildString {
                    append(if (branch == 0) "▶ " else "  ").append("if (hp >= 70) { \"健康，冲锋！\" }\n")
                    append(if (branch == 1) "▶ " else "  ").append("else if (hp >= 30) { \"小心，喝药！\" }\n")
                    append(if (branch == 2) "▶ " else "  ").append("else { \"残血，撤退！\" }")
                }
                return JavaSyntax.highlight(raw, dark = dark)
            }

            fun syncControls() {
                val branchColor = when { hp >= 70 -> p.emerald; hp >= 30 -> p.amber; else -> p.rose }
                hpLabel.text = "英雄血量 hp = $hp"
                hpLabel.setTextColor(branchColor)
                branchCodeView.text = formatBranchText(hp)

                val unlock = hasKey && hp > 0 && !isTrap
                keyBtn.text = if (hasKey) "有钥匙 ✓" else "没钥匙 ✗"
                keyBtn.setTextColor(if (hasKey) Color.WHITE else p.ink)
                keyBtn.background = GradientDrawable().apply { cornerRadius = dp(99).toFloat(); setColor(if (hasKey) p.emerald else p.tint) }

                trapBtn.text = if (isTrap) "是陷阱 ⚠" else "安全 ✓"
                trapBtn.setTextColor(if (!isTrap) Color.WHITE else p.ink)
                trapBtn.background = GradientDrawable().apply { cornerRadius = dp(99).toFloat(); setColor(if (!isTrap) p.sky else p.roseBg) }

                chestStatus.text = if (unlock) "🔓 true — 宝箱打开！" else "🔒 false — 条件不满足，打不开"
                chestStatus.setTextColor(if (unlock) p.emerald else p.rose)
                chestStatus.background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (unlock) p.emeraldBg else p.roseBg)
                    setStroke(dp(1), p.panelBorder)
                }
            }

            keyBtn.setOnClickListener { hasKey = !hasKey; SoundFx.play(Sfx.TICK); syncControls() }
            trapBtn.setOnClickListener { isTrap = !isTrap; SoundFx.play(Sfx.TICK); syncControls() }

            val c = card()
            c.addView(hpLabel)
            val hpSlider = LiquidGlassSlider(
                context = activity,
                minVal = 0,
                maxVal = 100,
                initialVal = hp,
                step = 1,
                dark = dark,
                motion = motion,
                valueFormatter = { v -> "hp = $v" },
                accentProvider = { v -> when { v >= 70 -> p.emerald; v >= 30 -> p.amber; else -> p.rose } },
            ) { v ->
                hp = v
                syncControls()
            }
            c.addView(hpSlider, LinearLayout.LayoutParams(-1, -2))
            c.addView(branchCodeView, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })

            val c2 = card()
            c2.addView(TextView(activity).apply { text = "组合条件宝箱：hasKey && hp > 0 && !isTrap"; textSize = 13.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(p.ink) })
            val swRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, dp(8)) }
            swRow.addView(keyBtn, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
            swRow.addView(trapBtn, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) })
            c2.addView(swRow)
            c2.addView(chestStatus)

            if (isLandscape) {
                val split = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP }
                split.addView(c, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(10) })
                split.addView(c2, LinearLayout.LayoutParams(0, -2, 1f))
                inner.addView(split)
            } else {
                inner.addView(c)
                inner.addView(c2, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
            }
            inner.addView(infoBox("比较符号：> 大于   < 小于   >= 大于等于   <= 小于等于   == 等于   != 不等于", p.sub, p.subtleCard, false), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
            syncControls()
        }

        fun step7() {
            headerText("for / while 循环", "拖动 N 控制连跳次数，体验 while 喝药与 break / continue 炸弹走廊！")
            var n = 3; var potionHp = 40; var isBreak = true
            val mini = JSONObject("""{"id":"tut-7","grid":["#######","#S****#","#######"],"enemies":[],"doors":[]}""")
            val board = Board(activity, mini, user.optString("avatar", Art.DEFAULT_AVATAR), dark)

            val loopCard = card(12)
            val loopGuideView = TextView(activity).apply {
                textSize = 11.4f
                typeface = Typeface.MONOSPACE
                setTextColor(p.sub)
                maxLines = 1
            }
            val loopCodeView = TextView(activity).apply {
                textSize = 12.2f
                typeface = Typeface.MONOSPACE
                setTextColor(p.codeText)
                setLineSpacing(0f, 1.24f)
            }
            val loopBox = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(p.codeBg)
                    setStroke(dp(1), p.codeBorder)
                }
                addView(loopGuideView)
                addView(loopCodeView, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(5) })
            }
            val jumpBtn = pill("▶ 让英雄连跳 $n 次", true, p.emerald) {}

            fun syncLoopUi() {
                loopGuideView.text = "① int i = 0 (起点)   ② i < $n (门票)   ③ i++ (计圈+1)"
                loopCodeView.text = JavaSyntax.highlight("for (int i = 0; i < $n; i++) {\n    hero.moveRight();\n}", dark = dark)
                jumpBtn.text = "▶ 让英雄连跳 $n 次"
            }
            jumpBtn.setOnClickListener {
                val arr = JSONArray()
                for (i in 1..n) {
                    val gems = JSONArray()
                    for (g in (i + 1)..4) gems.put("${g + 1},1")
                    arr.put(JSONObject().put("x", i + 1).put("y", 1).put("event", "gem").put("tx", i + 1).put("ty", 1).put("gems", gems).put("doors", JSONArray()).put("hp", JSONObject()))
                }
                board.play(arr, n == 4, motion)
            }

            loopCard.addView(loopBox.wrapAdaptiveWidth(minScale = 0.68f, motion = motion, scrollFallback = true))
            val loopSlider = LiquidGlassSlider(
                context = activity,
                minVal = 1,
                maxVal = 4,
                initialVal = n,
                step = 1,
                dark = dark,
                motion = motion,
                showTicks = true,
                valueFormatter = { v -> "N = $v 次" },
                accentProvider = { p.emerald },
            ) { v ->
                n = v
                syncLoopUi()
            }
            loopCard.addView(loopSlider, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) })
            loopCard.addView(jumpBtn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })

            val c2 = card()
            val potionLabel = TextView(activity).apply {
                text = "while (hp < 100) 喝药模拟：当前 hp = $potionHp"
                textSize = 13.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(p.ink)
            }
            val potionBtn = pill("喝一瓶药水 (+25 HP)", true, p.amber) {}
            potionBtn.setOnClickListener {
                potionHp = if (potionHp < 100) minOf(100, potionHp + 25) else 40
                SoundFx.play(if (potionHp == 100) Sfx.VICTORY else Sfx.GEM)
                potionLabel.text = "while (hp < 100) 喝药模拟：当前 hp = $potionHp"
                potionBtn.text = if (potionHp < 100) "喝一瓶药水 (+25 HP)" else "已满血，重置 40 HP"
                potionBtn.setTextColor(if (potionHp < 100) Color.WHITE else p.ink)
                potionBtn.background = GradientDrawable().apply { cornerRadius = dp(99).toFloat(); setColor(if (potionHp < 100) p.amber else p.tint) }
            }
            c2.addView(potionLabel)
            c2.addView(potionBtn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

            val corridorBtn = pill("模式：break（关电视）", true, p.rose) {}
            val corridorInfo = infoBox("遇到第 3 格炸弹 → break 直接终止！执行格子：1, 2", p.ink, p.subtleCard, false)
            corridorBtn.setOnClickListener {
                isBreak = !isBreak
                SoundFx.play(Sfx.TICK)
                corridorBtn.text = if (isBreak) "模式：break（关电视）" else "模式：continue（跳片头）"
                corridorBtn.background = GradientDrawable().apply { cornerRadius = dp(99).toFloat(); setColor(if (isBreak) p.rose else p.sky) }
                corridorInfo.text = if (isBreak) "遇到第 3 格炸弹 → break 直接终止！执行格子：1, 2" else "遇到第 3 格炸弹 → continue 跳过本轮！执行格子：1, 2, 4, 5"
            }

            val rightSide = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            rightSide.addView(c2)
            rightSide.addView(corridorBtn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
            rightSide.addView(corridorInfo, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })

            if (isLandscape) {
                val leftSide = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                leftSide.addView(board, LinearLayout.LayoutParams(-1, dp(116)))
                leftSide.addView(loopCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
                val split = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP }
                split.addView(leftSide, LinearLayout.LayoutParams(0, -2, 1.08f).apply { marginEnd = dp(10) })
                split.addView(rightSide, LinearLayout.LayoutParams(0, -2, 0.92f))
                stepHost.addView(split)
            } else {
                stepHost.addView(board, LinearLayout.LayoutParams(-1, dp(116)))
                stepHost.addView(loopCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
                stepHost.addView(rightSide, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
            }
            syncLoopUi()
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
