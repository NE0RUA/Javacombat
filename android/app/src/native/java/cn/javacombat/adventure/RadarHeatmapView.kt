package cn.javacombat.adventure

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Exact Kotlin port of server/fsrs.js (FSRS-inspired review scheduler + 9x7 readiness heatmap),
 * Wrong-KP aggregator, and 8 exam pitfalls from GrimoireView.vue.
 */
internal object FsrsEngine {
    const val DAY_MS = 86_400_000L
    val MAINLINE_UNITS = listOf(1, 2, 3, 4, 5, 6, 8, 11, 12)
    val ALL_TYPES = listOf("mcq", "tf", "fill", "bug_hunt", "code_trace", "short_answer", "coding")
    val TYPE_LABELS = mapOf(
        "mcq" to "单选",
        "tf" to "判断",
        "fill" to "填空",
        "bug_hunt" to "挑错",
        "code_trace" to "读程",
        "short_answer" to "简答",
        "coding" to "编程",
    )

    val EXAM_PITFALLS = listOf(
        "javac.exe 是编译器，java.exe 是解释执行器；编译生成 .class 字节码，运行不加 .class 后缀。",
        "一个 .java 源文件可以有多个类，但至多有一个 public class 且须与文件名同名。",
        "小数 3.14 默认 double（加 f/F 才是 float）；char 固定 2 字节且用单引号 'a'。",
        "int[] a, b[]; 表示 a 是一维数组、b 是二维数组；数组用 .length 属性，String 用 .length() 方法，ArrayList 用 .size() 方法。",
        "构造方法无返回类型（连 void 也不能写）；手写有参构造后，默认无参构造消失。",
        "final 类不能继承、final 方法不能重写、final 变量值不可改；abstract 方法不能用 final/private/static 修饰。",
        "String 不可变，== 比地址，equals() 比内容；StringBuffer/Builder 可变。",
        "new JTextField(8) 中 8 表示列宽；BorderLayout 分东南西北中五区；FlowLayout 是流式布局。",
    )

    data class Cell(val total: Int, val attempted: Int, val mastery: Int?)
    data class UnitStat(val unitId: Int, val total: Int, val attempted: Int, val mastery: Int)
    data class RadarResult(
        val overallReadiness: Int,
        val units: List<UnitStat>,
        val matrix: Map<Int, Map<String, Cell>>,
    )

    data class WrongKp(
        val kpId: String,
        val unitId: Int,
        val unitTitle: String,
        val card: JSONObject,
        val totalWrongCount: Int,
        val questions: List<Pair<JSONObject, Int>>,
    )

    fun scheduleReview(
        prev: JSONObject?,
        correct: Boolean,
        usedHint: Boolean = false,
        selfRating: String? = null,
        now: Long = System.currentTimeMillis(),
    ): JSONObject {
        val attempts = (prev?.optInt("attempts") ?: 0) + 1
        val correctCount = (prev?.optInt("correct_count") ?: 0) + if (correct) 1 else 0
        val wrongCount = (prev?.optInt("wrong_count") ?: 0) + if (correct) 0 else 1
        var box = prev?.optInt("box") ?: 0
        var ease = prev?.optDouble("ease", 2.5)?.takeIf { !it.isNaN() } ?: 2.5
        var intervalDays = prev?.optDouble("interval_days", 0.0)?.takeIf { !it.isNaN() } ?: 0.0
        val status: String

        if (!correct || selfRating == "again") {
            box = 0
            ease = max(1.3, ease - 0.2)
            intervalDays = 0.04
            status = "review"
        } else if (usedHint || selfRating == "hard") {
            box = max(1, box)
            ease = max(1.3, ease - 0.08)
            intervalDays = 0.5
            status = "review"
        } else {
            box += 1
            ease = min(3.0, ease + 0.08)
            intervalDays = when (box) {
                1 -> 1.0
                2 -> 3.0
                else -> ((intervalDays * ease) * 10.0).roundToInt() / 10.0
            }
            status = if (box >= 2) "mastered" else "learning"
        }

        return JSONObject()
            .put("attempts", attempts)
            .put("correct_count", correctCount)
            .put("wrong_count", wrongCount)
            .put("last_correct", if (correct) 1 else 0)
            .put("used_hint", if (usedHint) 1 else 0)
            .put("box", box)
            .put("ease", ease)
            .put("interval_days", intervalDays)
            .put("next_review_at", now + (intervalDays * DAY_MS).roundToInt().toLong())
            .put("status", status)
            .put("updated_at", now)
    }

    fun computeRadar(bank: List<JSONObject>, progress: JSONObject): RadarResult {
        val counts = MAINLINE_UNITS.associateWith {
            ALL_TYPES.associateWith { intArrayOf(0, 0) }.toMutableMap()
        }
        val scores = MAINLINE_UNITS.associateWith {
            ALL_TYPES.associateWith { 0.0 }.toMutableMap()
        }
        var totalM = 0
        var masteredM = 0.0

        for (q in bank) {
            if (q.optBoolean("isExtension")) continue
            val uid = q.optInt("unitId")
            val tp = q.optString("type")
            val c = counts[uid]?.get(tp) ?: continue
            c[0] += 1
            totalM += 1
            val p = progress.optJSONObject(q.getString("id"))
            if (p != null && p.optInt("attempts") > 0) {
                c[1] += 1
                val s = when {
                    p.optString("status") == "mastered" -> 1.0
                    p.optInt("last_correct") == 1 -> if (p.optInt("used_hint") == 1) 0.65 else 0.85
                    else -> 0.15
                }
                scores[uid]!![tp] = scores[uid]!![tp]!! + s
                masteredM += s
            }
        }

        val matrix = mutableMapOf<Int, Map<String, Cell>>()
        val units = mutableListOf<UnitStat>()
        for (uid in MAINLINE_UNITS) {
            var ut = 0; var ua = 0; var uc = 0.0
            val row = mutableMapOf<String, Cell>()
            for (tp in ALL_TYPES) {
                val c = counts[uid]!![tp]!!
                val sc = scores[uid]!![tp]!!
                val m = if (c[0] > 0) ((sc / c[0]) * 100.0).roundToInt() else null
                row[tp] = Cell(c[0], c[1], m)
                ut += c[0]; ua += c[1]; uc += sc
            }
            matrix[uid] = row
            units.add(UnitStat(uid, ut, ua, if (ut > 0) ((uc / ut) * 100.0).roundToInt() else 0))
        }
        val overall = if (totalM > 0) ((masteredM / totalM) * 100.0).roundToInt() else 0
        return RadarResult(overall, units, matrix)
    }

    fun computeWrongKps(user: JSONObject, bank: List<JSONObject>, courses: List<JSONObject>): List<WrongKp> {
        val progress = user.optJSONObject("progress") ?: return emptyList()
        val cardIndex = mutableMapOf<String, Triple<Int, String, JSONObject>>()
        for (u in courses) {
            val uid = u.optInt("id")
            val ut = u.optString("title")
            val cards = u.optJSONArray("cards") ?: continue
            for (i in 0 until cards.length()) {
                val c = cards.getJSONObject(i)
                cardIndex[c.optString("id")] = Triple(uid, ut, c)
            }
        }
        val grouped = mutableMapOf<String, MutableList<Pair<JSONObject, Int>>>()
        for (q in bank) {
            val p = progress.optJSONObject(q.getString("id")) ?: continue
            val wc = p.optInt("wrong_count")
            if (wc <= 0) continue
            val kpId = q.optString("kpId")
            if (kpId.isBlank() || !cardIndex.containsKey(kpId)) continue
            grouped.getOrPut(kpId) { mutableListOf() }.add(q to wc)
        }
        return grouped.map { (kpId, list) ->
            val (uid, ut, card) = cardIndex[kpId]!!
            val sorted = list.sortedByDescending { it.second }
            WrongKp(kpId, uid, ut, card, sorted.sumOf { it.second }, sorted)
        }.sortedByDescending { it.totalWrongCount }
    }
}

internal object RadarHeatmapView {
    fun create(
        context: Context,
        radar: FsrsEngine.RadarResult,
        dark: Boolean,
        motion: Boolean,
        onCellClick: (unitId: Int, type: String) -> Unit,
    ): View {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density + 0.5f).toInt()
        val p = Palette.of(dark)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(p.panel)
                setStroke(dp(1), p.panelBorder)
            }
        }
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(context).apply {
            text = "9×7 备考掌握度热力矩阵"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.ink)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(TextView(context).apply {
            text = "总备考度 ${radar.overallReadiness}%"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.emerald)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(99).toFloat()
                setColor(p.emeraldBg)
            }
        })
        root.addView(header)

        root.addView(TextView(context).apply {
            text = "点击任意有题格子可直接专项刷题"
            textSize = 11.5f
            setTextColor(p.sub)
            setPadding(0, dp(4), 0, dp(8))
        })

        val table = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val unitColW = dp(52)
        val cellW = dp(52)
        val cellH = dp(40)
        val gap = dp(4)

        // Header row
        val hRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        hRow.addView(TextView(context).apply {
            text = "单元"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(p.sub)
        }, LinearLayout.LayoutParams(unitColW, dp(24)))
        for (tp in FsrsEngine.ALL_TYPES) {
            hRow.addView(TextView(context).apply {
                text = FsrsEngine.TYPE_LABELS[tp]
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(p.sub)
            }, LinearLayout.LayoutParams(cellW, dp(24)).apply { marginStart = gap })
        }
        hRow.addView(TextView(context).apply {
            text = "均分"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(p.amber)
        }, LinearLayout.LayoutParams(dp(44), dp(24)).apply { marginStart = gap })
        table.addView(hRow)

        for (uStat in radar.units) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, gap, 0, 0)
            }
            row.addView(TextView(context).apply {
                text = "U${uStat.unitId}"
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(p.ink)
            }, LinearLayout.LayoutParams(unitColW, cellH))

            val rowMap = radar.matrix[uStat.unitId]!!
            for (tp in FsrsEngine.ALL_TYPES) {
                val cell = rowMap[tp]!!
                val bgCol: Int
                val fgCol: Int
                when {
                    cell.total == 0 -> { bgCol = if (dark) 0x331F2D45 else 0x44CBD5E1; fgCol = p.sub }
                    (cell.mastery ?: 0) >= 80 -> { bgCol = p.emeraldBg; fgCol = p.emerald }
                    (cell.mastery ?: 0) >= 40 -> { bgCol = p.amberBg; fgCol = p.amber }
                    (cell.mastery ?: 0) > 0 -> { bgCol = p.roseBg; fgCol = p.rose }
                    else -> { bgCol = p.subtleCard; fgCol = p.sub }
                }
                val tv = TextView(context).apply {
                    text = if (cell.total == 0) "-" else "${cell.mastery ?: 0}%\n${cell.total}题"
                    textSize = 10f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setTextColor(fgCol)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(9).toFloat()
                        setColor(bgCol)
                    }
                    if (cell.total > 0) {
                        attachPressSpring { motion }
                        setOnClickListener {
                            SoundFx.play(Sfx.CLICK)
                            onCellClick(uStat.unitId, tp)
                        }
                    }
                }
                row.addView(tv, LinearLayout.LayoutParams(cellW, cellH).apply { marginStart = gap })
            }
            row.addView(TextView(context).apply {
                text = "${uStat.mastery}%"
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(p.amber)
            }, LinearLayout.LayoutParams(dp(44), cellH).apply { marginStart = gap })
            table.addView(row)
        }
        root.addView(
            table.wrapAdaptiveWidth(
                minScale = 0.62f,
                motion = motion,
                center = true,
                scrollFallback = true,
            ),
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT),
        )
        return root
    }
}
