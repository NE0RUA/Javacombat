package cn.javacombat.adventure

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.widget.*

/**
 * In-app Zero-Foundation Assistant bottom sheet porting all 31 symbol/keyword dictionary entries
 * and context-aware guides from client/src/components/BeginnerGuideWidget.vue.
 */
internal object AssistantSheet {
    private data class DictEntry(
        val term: String,
        val alias: String,
        val analog: String,
        val desc: String,
        val example: String,
    )

    private val DICTIONARY = listOf(
        DictEntry(";", "英文分号", "中文里的句号“。”", "Java 几乎每条命令末尾都要写 ;，注意一定切换英文输入法！", "hero.moveRight();"),
        DictEntry("{ }", "大括号", "一个独立的房间", "成对出现，把属于同一个类、方法、if 或 for 的代码关在同一个房间里。", "if (ok) { ... }"),
        DictEntry("( )", "小括号", "给命令塞参数的小口袋", "跟在方法名后面，告诉动作“怎么做/走几步”。没参数也要留空括号。", "hero.moveRight(2);"),
        DictEntry(".", "英文点号", "中文里的“的”字", "让某个对象执行它自己的本领，如 hero.moveRight() = 英雄.向右走()。", "hero.collectGem();"),
        DictEntry("=", "单个等号（赋值）", "把东西装进右边盒子", "把右边的值放进左边变量盒子，不是数学里的“是否相等”。", "int hp = 100;"),
        DictEntry("==", "双等号（比较）", "问“两边一样吗？”", "用来判断两个值是否相等，结果只有 true(是) 或 false(否)。", "if (hp == 0)"),
        DictEntry("!=", "不等于", "问“这两个不一样吗？”", "键盘没有 ≠ 键，用英文感叹号加等号表示不等于，结果是 true 或 false。", "if (pwd != 1234)"),
        DictEntry("//", "单行注释", "贴在代码旁的便利贴", "给人看的备注，电脑运行代码时会直接忽略 // 后面的文字。", "// 这行让英雄向右走"),
        DictEntry("System.out.println", "打印并换行", "让电脑大声说出这句话", "把括号里的内容显示在屏幕控制台中，并自动换行。", "System.out.println(\"你好\");"),
        DictEntry("public", "公开", "大门敞开谁都能访问", "修饰类或方法，允许外部调用；一个文件里至多一个 public class。", "public class Main"),
        DictEntry("class", "类", "造房子的设计图纸", "Java 一切代码都写在 class 里。类是图纸，new 出来的对象才是真房子。", "class Hero { }"),
        DictEntry("static", "静态", "属于整个学校而非某个学生", "不创建对象也能直接调用。main 方法必须带 static 才能直接启动。", "public static void main"),
        DictEntry("void", "空返回", "只干活不交回东西", "写在方法名前，表示这个方法执行完动作后不需要返回计算结果。", "void jump() {}"),
        DictEntry("main", "主入口方法", "游乐园的检票正门", "运行 Java 程序时 JVM 永远从 main 方法里的第一行开始执行。", "main(String[] args)"),
        DictEntry("int", "整数类型", "整数专用收纳盒", "只存整数。高频考点：两个整数相除 5 / 2 结果是 2（舍去小数）。", "int score = 95;"),
        DictEntry("double / float", "小数类型", "小数专用收纳盒", "Java 小数默认是 double；要放进 float 盒必须在末尾加 f（3.14f）。", "float pi = 3.14f;"),
        DictEntry("char / String", "字符 vs 字符串", "单字便利贴 vs 一句话纸条", "char 只能用单引号 'a' 装 1 个字；String 必须用双引号 \"你好\" 装文字。", "char c = 'A';"),
        DictEntry("boolean", "布尔（开关）", "只有开/关两种状态的电灯", "专门存真假判断的结果，取值只能是 true 或 false。", "boolean hasKey = true;"),
        DictEntry("true / false", "真 / 假", "裁判举的绿牌和红牌", "全小写拼写！if 与 while 括号里的条件算完只会变成 true 或 false。", "if (ok == true)"),
        DictEntry("new", "新建对象", "按图纸盖出真房子", "每次执行 new 都会在堆内存里造出一个崭新的对象实例。", "new Warrior(\"亚瑟\")"),
        DictEntry("if / else", "分支判断", "遇到岔路口二选一", "括号里条件为真就走 if 房间，为假就走 else 房间。", "if (a > 0) { } else { }"),
        DictEntry("else if", "否则如果", "多岔路口的中间选项", "用来判断第二、第三种情况；从上往下依次检查，命中一条就不再往下走。", "else if (hp >= 30) { }"),
        DictEntry("&& / || / !", "并且 / 或者 / 取反", "两个条件怎么组合", "&& 两边都 true 才算 true；|| 满足一个就算 true；! 把 true 和 false 对调。", "if (hasKey && hp > 0)"),
        DictEntry("for", "计次循环", "闹钟设定“重复做 N 次”", "适合明确知道要重复几圈的场景：起点 → 门票检查 → 计圈加一。", "for (int i=0; i<3; i++)"),
        DictEntry("while", "条件循环", "只要还饿就继续吃", "适合不知道几轮、只知道停止条件的场景，每次开跑前先检查括号里是否为 true。", "while (hp < 100) { }"),
        DictEntry("i++", "自增 1", "计圈器往下跳一格", "等价于 i = i + 1，循环里最常用它来推进计数。", "i++; // 0→1→2"),
        DictEntry("break", "跳出循环", "直接关掉电视不看了", "立刻终止整个 for / while 循环，不再执行后续轮次。", "if (bomb) break;"),
        DictEntry("continue", "跳过本轮", "跳过这集片头继续看", "只跳过当前这一轮剩下的代码，立刻开始下一轮循环检查。", "if (bomb) continue;"),
        DictEntry("return", "返回结果", "把算好的答案递回来", "结束当前方法，并把后面的值交回给调用它的人。", "return a + b;"),
        DictEntry("extends / implements", "继承 / 实现", "拜师学艺 / 签职业合同", "extends 继承一个父类（单继承）；implements 实现一个或多个接口规范。", "class Dog extends Pet"),
        DictEntry("try / catch", "异常捕获", "走钢丝下方的安全网", "把容易出错的代码放进 try，真出事时 catch 接住处理，程序不崩溃。", "try {} catch (Exception e) {}"),
    )

    private fun guideFor(contextKey: String): Pair<String, List<String>> = when (contextKey) {
        "tutorial" -> "零基础 8 步启蒙学院" to listOf(
            "按 1 → 8 步循序渐进：先认英文词与键盘符号，再玩 2D 舞台、变量收纳盒、if/else 与 for/while 循环。",
            "第 2 步自带 16 张闪卡挑战与 10 关符号找茬；第 3 步还能故意删分号或打中文分号体验中文报错诊断！",
            "随时点上方步骤胶囊自由跳转，或切到「符号词典」搜任何单词。",
        )
        "lesson" -> "微课双页精讲" to listOf(
            "第 1 页「互动示范」可亲自点击单步、拖动滑块观察原理；第 2 页「考点精讲」含 4 色重点标注与陷阱提醒。",
            "右上角点「⭐ 收藏」会把容易混淆的知识点收进复习/魔典页面，考前集中复习。",
            "右上角「☰ 目录」可随时切换本单元任意章节。",
        )
        "arena" -> "2D 网格代码战场" to listOf(
            "新手建议先切到「Lv.1 积木拼装」，点击代码块就能拼装出完整程序！",
            "在代码模式下，编辑器上方的快捷指令条可一键在光标处插入常用 Java 语句与符号。",
            "运行后可在 2D 棋盘回放、单步调试或调整 0.5×/1×/2× 倍速，遇到报错会用 24 条中文规则帮你定位。",
        )
        "forge" -> "三阶代码锻造坊" to listOf(
            "每个实训支持三档难度：Lv.1 学徒积木 → Lv.2 骑士骨架 → Lv.3 考场白板（1.5× XP）。",
            "IO / JDBC / Swing 离线实训会自动解析代码并展示虚拟目录快照、模拟数据表与 Swing 组件树检验。",
        )
        "battle" -> "RPG 真题回合战斗" to listOf(
            "连击答对可触发暴击与法术光弹，直接削弱 Boss 血条！",
            "3 张战术法术卡：排错透镜（排除干扰项，仅限选择题）、语法圣典（看速记卡）、时光回溯（答错恢复 HP 重答）。每题限用 1 个且不误扣次数。",
            "答错或使用提示的题目会自动收录进「魔典」待复习队列。",
        )
        "grimoire", "review" -> "封印魔典与备考雷达" to listOf(
            "9×7 热力矩阵红色/灰色格子是你目前最薄弱的单元×题型，点击任意格子可直接开刷该专项。",
            "可切换「错题队列」「错题知识点」「收藏汇总」「考前速查」「模考高塔」与「专项练习」。",
        )
        "exams" -> "模考高塔 · 限时真题" to listOf(
            "完整包含 12 套综合模拟卷 + 9 份单元测试，支持原卷截图双指缩放查看。",
            "做题期间可随时打开右上角「答题卡」跳题，交卷后生成详细批改报告并将错题自动导入魔典。",
        )
        else -> "大陆地图 · 新手推荐路线" to listOf(
            "完全没学过编程？先点首页「入门学院」，从英文词与符号手把手入门。",
            "正式通关顺序：选单元 → 看双页微课 → 打 2D 代码战场 → 练实训锻造 → 挑战 RPG 试炼。",
            "随时点右上角「?」打开随身助教查阅 31 条符号与关键字词典。",
        )
    }

    fun show(
        activity: Activity,
        contextKey: String,
        dark: Boolean,
        motion: Boolean,
        onJump: (String) -> Unit,
    ) {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * density + 0.5f).toInt()
        val p = Palette.of(dark)

        GlassSheetDialog.showSheet(
            activity = activity,
            title = "零基础随身助教",
            subtitle = "31 条符号与关键字词典 · 本页指引",
            dark = dark,
            motion = motion,
        ) { host, dialog ->
            var activeTab = 0
            val tabRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(4), dp(4), dp(4), dp(4))
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(p.subtleCard)
                }
            }
            val contentBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            val tabBtns = mutableListOf<TextView>()

            fun renderContent() {
                contentBox.removeAllViews()
                tabBtns.forEachIndexed { idx, tv ->
                    val on = idx == activeTab
                    tv.setTextColor(if (on) Color.WHITE else p.sub)
                    tv.background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(if (on) p.accent else Color.TRANSPARENT)
                    }
                }
                when (activeTab) {
                    0 -> {
                        val (title, steps) = guideFor(contextKey)
                        val card = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(dp(16), dp(14), dp(16), dp(14))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(18).toFloat()
                                setColor(p.subtleCard)
                                setStroke(dp(1), p.panelBorder)
                            }
                        }
                        card.addView(TextView(activity).apply {
                            text = "📍 $title"
                            textSize = 15f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(p.amber)
                        })
                        steps.forEachIndexed { i, step ->
                            val row = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL
                                setPadding(0, dp(10), 0, 0)
                            }
                            row.addView(TextView(activity).apply {
                                text = "${i + 1}"
                                textSize = 11.5f
                                typeface = Typeface.DEFAULT_BOLD
                                gravity = Gravity.CENTER
                                setTextColor(p.blue)
                                background = GradientDrawable().apply {
                                    shape = GradientDrawable.OVAL
                                    setColor(p.tint)
                                }
                            }, LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(10) })
                            row.addView(TextView(activity).apply {
                                text = step
                                textSize = 13.5f
                                setLineSpacing(0f, 1.2f)
                                setTextColor(p.ink)
                            }, LinearLayout.LayoutParams(0, -2, 1f))
                            card.addView(row)
                        }
                        contentBox.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

                        contentBox.addView(TextView(activity).apply {
                            text = "💡 写代码不怕报错！看到红字别慌，App 内置 24 条中文报错规则会自动告诉你哪行出错和怎么改。"
                            textSize = 12.5f
                            setLineSpacing(0f, 1.22f)
                            setTextColor(p.sub)
                            setPadding(dp(14), dp(12), dp(14), dp(12))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(14).toFloat()
                                setColor(p.skyBg)
                            }
                        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
                    }
                    1 -> {
                        val search = EditText(activity).apply {
                            hint = "搜符号或单词，如 ;  void  for  char ..."
                            setHintTextColor(p.sub)
                            setTextColor(p.ink)
                            textSize = 14f
                            isSingleLine = true
                            setPadding(dp(14), dp(10), dp(14), dp(10))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(14).toFloat()
                                setColor(p.subtleCard)
                                setStroke(dp(1), p.panelBorder)
                            }
                        }
                        contentBox.addView(search, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
                        val listHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                        contentBox.addView(listHost, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

                        fun populate(query: String) {
                            listHost.removeAllViews()
                            val q = query.trim().lowercase()
                            val items = if (q.isEmpty()) DICTIONARY else DICTIONARY.filter {
                                it.term.lowercase().contains(q) ||
                                    it.alias.lowercase().contains(q) ||
                                    it.analog.lowercase().contains(q) ||
                                    it.desc.lowercase().contains(q)
                            }
                            if (items.isEmpty()) {
                                listHost.addView(TextView(activity).apply {
                                    text = "未找到匹配的词条"
                                    textSize = 13.5f
                                    setTextColor(p.sub)
                                    gravity = Gravity.CENTER
                                    setPadding(0, dp(24), 0, dp(24))
                                })
                                return
                            }
                            for (item in items) {
                                val card = LinearLayout(activity).apply {
                                    orientation = LinearLayout.VERTICAL
                                    setPadding(dp(14), dp(10), dp(14), dp(10))
                                    background = GradientDrawable().apply {
                                        cornerRadius = dp(16).toFloat()
                                        setColor(p.subtleCard)
                                        setStroke(dp(1), p.panelBorder)
                                    }
                                }
                                val top = LinearLayout(activity).apply {
                                    orientation = LinearLayout.HORIZONTAL
                                    gravity = Gravity.CENTER_VERTICAL
                                }
                                top.addView(TextView(activity).apply {
                                    text = item.term
                                    textSize = 13f
                                    typeface = Typeface.MONOSPACE
                                    setTextColor(p.amber)
                                    setPadding(dp(8), dp(2), dp(8), dp(2))
                                    background = GradientDrawable().apply {
                                        cornerRadius = dp(8).toFloat()
                                        setColor(p.amberBg)
                                    }
                                })
                                top.addView(TextView(activity).apply {
                                    text = item.alias
                                    textSize = 12f
                                    typeface = Typeface.DEFAULT_BOLD
                                    setTextColor(p.emerald)
                                    gravity = Gravity.END
                                }, LinearLayout.LayoutParams(0, -2, 1f))
                                card.addView(top)
                                card.addView(TextView(activity).apply {
                                    text = "类比：${item.analog}"
                                    textSize = 12.5f
                                    typeface = Typeface.DEFAULT_BOLD
                                    setTextColor(p.ink)
                                    setPadding(0, dp(6), 0, 0)
                                })
                                card.addView(TextView(activity).apply {
                                    text = item.desc
                                    textSize = 12f
                                    setLineSpacing(0f, 1.18f)
                                    setTextColor(p.sub)
                                    setPadding(0, dp(3), 0, 0)
                                })
                                card.addView(TextView(activity).apply {
                                    text = item.example
                                    textSize = 12f
                                    typeface = Typeface.MONOSPACE
                                    setTextColor(p.sky)
                                    setPadding(dp(10), dp(6), dp(10), dp(6))
                                    background = GradientDrawable().apply {
                                        cornerRadius = dp(10).toFloat()
                                        setColor(p.codeBg)
                                    }
                                }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
                                listHost.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
                            }
                        }

                        populate("")
                        search.addTextChangedListener(object : TextWatcher {
                            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                            override fun afterTextChanged(s: Editable?) { populate(s?.toString().orEmpty()) }
                        })
                    }
                    else -> {
                        val actions = listOf(
                            Triple("tutorial", "重温零基础 8 步启蒙学院", p.accent),
                            Triple("arena-1-1", "进入第一关 2D 战场（积木模式）", 0xFF15803D.toInt()),
                            Triple("grimoire", "查看考前 1 分钟高频易错清单", 0xFFCF222E.toInt()),
                        )
                        actions.forEach { (key, label, col) ->
                            val btn = TextView(activity).apply {
                                text = "$label   ›"
                                textSize = 14.5f
                                typeface = Typeface.DEFAULT_BOLD
                                gravity = Gravity.CENTER_VERTICAL
                                setTextColor(Color.WHITE)
                                setPadding(dp(16), dp(14), dp(16), dp(14))
                                background = GradientDrawable().apply {
                                    cornerRadius = dp(16).toFloat()
                                    setColor(col)
                                }
                                attachPressSpring { motion }
                                setOnClickListener {
                                    SoundFx.play(Sfx.CLICK)
                                    dialog.dismissAnimated { onJump(key) }
                                }
                            }
                            contentBox.addView(btn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
                        }
                    }
                }
            }

            listOf("本页指引", "符号词典 (31)", "快速直达").forEachIndexed { idx, label ->
                val tv = TextView(activity).apply {
                    text = label
                    textSize = 12.5f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setPadding(0, dp(9), 0, dp(9))
                    setOnClickListener {
                        if (activeTab != idx) {
                            activeTab = idx
                            SoundFx.play(Sfx.TICK)
                            renderContent()
                        }
                    }
                }
                tabBtns.add(tv)
                tabRow.addView(tv, LinearLayout.LayoutParams(0, -2, 1f))
            }

            host.addView(tabRow, LinearLayout.LayoutParams(-1, -2))
            host.addView(contentBox, LinearLayout.LayoutParams(-1, -2))
            renderContent()
        }
    }
}
