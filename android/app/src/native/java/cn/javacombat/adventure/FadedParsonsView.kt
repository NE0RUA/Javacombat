package cn.javacombat.adventure

import android.animation.LayoutTransition
import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

/**
 * Lightweight horizontal wrapping layout for Faded Parsons candidate chips.
 */
internal class FlowLayout(
    context: Context,
    private val hGapPx: Int,
    private val vGapPx: Int,
) : ViewGroup(context) {

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val availW = MeasureSpec.getSize(widthMeasureSpec)
        val widthMode = MeasureSpec.getMode(widthMeasureSpec)
        val maxRowW = if (widthMode == MeasureSpec.UNSPECIFIED || availW <= 0) Int.MAX_VALUE
        else (availW - paddingLeft - paddingRight).coerceAtLeast(1)

        var x = 0
        var y = 0
        var rowH = 0
        var maxUsedW = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == GONE) continue
            val cwSpec = MeasureSpec.makeMeasureSpec(maxRowW, MeasureSpec.AT_MOST)
            val chSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            child.measure(cwSpec, chSpec)
            val cw = child.measuredWidth
            val ch = child.measuredHeight
            if (x > 0 && x + cw > maxRowW) {
                y += rowH + vGapPx
                x = 0
                rowH = 0
            }
            x += cw + hGapPx
            rowH = max(rowH, ch)
            maxUsedW = max(maxUsedW, x - hGapPx)
        }
        val totalW = if (widthMode == MeasureSpec.EXACTLY) availW
        else maxUsedW + paddingLeft + paddingRight
        val totalH = y + rowH + paddingTop + paddingBottom
        setMeasuredDimension(
            resolveSize(totalW, widthMeasureSpec),
            resolveSize(totalH, heightMeasureSpec),
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val maxRowW = (r - l - paddingLeft - paddingRight).coerceAtLeast(1)
        var x = paddingLeft
        var y = paddingTop
        var rowH = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == GONE) continue
            val cw = child.measuredWidth
            val ch = child.measuredHeight
            if (x > paddingLeft && x - paddingLeft + cw > maxRowW) {
                y += rowH + vGapPx
                x = paddingLeft
                rowH = 0
            }
            child.layout(x, y, x + cw, y + ch)
            x += cw + hGapPx
            rowH = max(rowH, ch)
        }
    }
}

/**
 * Lively native port of main's FadedParsons.vue embedded right under the 2D Arena Board:
 * - Loads both `blocks` AND `distractors` (reading `distractor` & `reason`)
 * - Animated LayoutTransition assembly tray with semantic color accent bars & indent guides
 * - Inline `EditText` blanks inside code lines with preserved state across ↑/↓ reorders
 * - Shaking distractor trap alert banner + rose-styled trap tag inside the tray
 * - Wrapping tactile chip pool with staggered spring entrance & 360° shuffle button spin
 */
internal class FadedParsonsView(
    context: Context,
    private val puzzle: JSONObject,
    private val dark: Boolean,
    private val motion: Boolean,
    private val haptic: Boolean,
    private val onRun: (String) -> Unit,
    private val onSyncToCode: (String) -> Unit,
) : LinearLayout(context) {

    private data class BlockItem(
        val id: String,
        val display: String,
        val cleanDisplay: String,
        val code: String,
        val indent: Int,
        val blankAnswer: String?,
        val distractor: Boolean,
        val reason: String,
        var blankVal: String = "",
    )

    private inner class IndentGuideView(
        ctx: Context,
        private val depth: Int,
    ) : View(ctx) {
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 1.6f * density
            strokeCap = Paint.Cap.ROUND
            color = if (dark) 0x4A64D2FF else 0x402169ED
        }
        private val branchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 1.5f * density
            strokeCap = Paint.Cap.ROUND
            color = if (dark) 0x6264D2FF else 0x552169ED
        }

        override fun onDraw(canvas: android.graphics.Canvas) {
            if (depth <= 0) return
            val stepPx = 12f * density
            val h = height.toFloat()
            val cy = h / 2f
            for (lvl in 0 until depth) {
                val x = lvl * stepPx + 5f * density
                canvas.drawLine(x, 0f, x, h, linePaint)
                if (lvl == depth - 1) {
                    canvas.drawLine(x, cy, width.toFloat() - 2f * density, cy, branchPaint)
                }
            }
        }
    }

    private val density = resources.displayMetrics.density
    private val p = Palette.of(dark)
    private fun dp(v: Int) = (v * density + 0.5f).toInt()
    private fun shape(fill: Int, r: Int, stroke: Int = 0, strokeDp: Int = 1) = GradientDrawable().apply {
        cornerRadius = dp(r).toFloat()
        setColor(fill)
        if (stroke != 0) setStroke(max(1, dp(strokeDp)), stroke)
    }

    private val pool = ArrayList<BlockItem>()
    private val chosen = ArrayList<BlockItem>()
    private var showBlankHint = false
    private var warnMsg = ""
    private var lastAddedId: String? = null
    private var lastSwappedId: String? = null

    private val wrapperPrefix = puzzle.optString("wrapperPrefix", "")
    private val wrapperSuffix = puzzle.optString("wrapperSuffix", "")

    private val hintBtn: TextView
    private val resetBtn: TextView
    private val warnBanner: TextView
    private val chosenCard: LinearLayout
    private val chosenList: LinearLayout
    private val emptyPlaceholder: TextView
    private val poolFlow: FlowLayout
    private val runBtn: TextView
    private val syncBtn: TextView

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

        // Header bar
        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(context).apply {
            text = "✨ Lv.1 半消退积木拼装"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.amber)
        }
        header.addView(title, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        hintBtn = TextView(context).apply {
            text = "💡 提示"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.sky)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = shape(p.skyBg, 99)
            attachPressSpring { motion }
            setOnClickListener {
                showBlankHint = !showBlankHint
                SoundFx.play(Sfx.TICK)
                hintBtn.text = if (showBlankHint) "🙈 隐藏提示" else "💡 提示"
                renderChosen(animateNew = false)
            }
        }
        header.addView(hintBtn)

        resetBtn = TextView(context).apply {
            text = "↻ 重置"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.sub)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = shape(p.tint, 99)
            attachPressSpring { motion }
            setOnClickListener {
                if (motion) {
                    animate().rotationBy(360f).setDuration(380L).setInterpolator(MotionCurves.EASE_IOS).start()
                }
                SoundFx.play(Sfx.PAGE_TURN)
                resetPool(stagger = true)
            }
        }
        header.addView(resetBtn, LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = dp(6)
        })
        addView(header, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // Distractor warning alert banner
        warnBanner = TextView(context).apply {
            visibility = GONE
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.rose)
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = shape(p.roseBg, 14, (0x77 shl 24) or (p.rose and 0x00FFFFFF))
        }
        addView(warnBanner, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
        })

        // Assembly tray card
        chosenCard = LinearLayout(context).apply {
            orientation = VERTICAL
            background = shape(p.panel, 18, p.panelBorder)
            setPadding(dp(12), dp(11), dp(12), dp(11))
        }
        val trayLabel = TextView(context).apply {
            text = "📜 我的程序拼装区（按 { } 自动呈现层级缩进）"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.sub)
        }
        chosenCard.addView(trayLabel)

        if (wrapperPrefix.isNotBlank()) {
            chosenCard.addView(makeWrapperLine(wrapperPrefix), LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6)
            })
        }

        emptyPlaceholder = TextView(context).apply {
            text = "点击下方「待选积木池」中的代码块加入此处"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(p.sub)
            setPadding(dp(12), dp(22), dp(12), dp(22))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.TRANSPARENT)
                setStroke(max(1, dp(1)), p.panelBorder, dp(5).toFloat(), dp(4).toFloat())
            }
        }
        chosenCard.addView(emptyPlaceholder, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(6)
        })

        chosenList = LinearLayout(context).apply {
            orientation = VERTICAL
            if (motion) {
                layoutTransition = LayoutTransition().apply {
                    setDuration(210L)
                    enableTransitionType(LayoutTransition.CHANGING)
                    setInterpolator(LayoutTransition.APPEARING, MotionCurves.EASE_SPRING)
                    setInterpolator(LayoutTransition.DISAPPEARING, MotionCurves.EASE_EXIT)
                    setInterpolator(LayoutTransition.CHANGE_APPEARING, MotionCurves.EASE_IOS)
                    setInterpolator(LayoutTransition.CHANGE_DISAPPEARING, MotionCurves.EASE_IOS)
                }
            }
        }
        chosenCard.addView(chosenList, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(4)
        })

        if (wrapperSuffix.isNotBlank()) {
            chosenCard.addView(makeWrapperLine(wrapperSuffix), LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6)
            })
        }

        addView(chosenCard, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
        })

        // Candidate Pool Card
        val poolCard = LinearLayout(context).apply {
            orientation = VERTICAL
            background = shape(p.subtleCard, 18, p.panelBorder)
            setPadding(dp(12), dp(11), dp(12), dp(11))
        }
        val poolLabel = TextView(context).apply {
            text = "🧩 待选积木池（点击选入，注意避开干扰陷阱）"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.sub)
        }
        poolCard.addView(poolLabel)

        poolFlow = FlowLayout(context, dp(7), dp(7))
        poolCard.addView(poolFlow, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
        })
        addView(poolCard, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(10)
        })

        // Action row: primary Run + secondary Sync to Code
        val actionRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        runBtn = TextView(context).apply {
            text = "▶ 拼装并运行"
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minHeight = dp(46)
            setTextColor(Color.WHITE)
            background = shape(p.accent, 99)
            attachPressSpring { motion }
            setOnClickListener {
                if (chosen.isEmpty()) {
                    warnMsg = "请先从下方积木池点选至少一块代码！"
                    syncWarn(shake = true)
                    return@setOnClickListener
                }
                SoundFx.play(Sfx.COMPILE_RUN)
                onRun(assembleCode())
            }
        }
        actionRow.addView(runBtn, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.8f))

        syncBtn = TextView(context).apply {
            text = "写入代码区"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minHeight = dp(46)
            setTextColor(p.blue)
            background = shape(p.tint, 99, p.panelBorder)
            attachPressSpring { motion }
            setOnClickListener {
                if (chosen.isEmpty()) {
                    warnMsg = "拼装区还是空的，先选几块积木吧～"
                    syncWarn(shake = true)
                    return@setOnClickListener
                }
                SoundFx.play(Sfx.CLICK)
                onSyncToCode(assembleCode())
            }
        }
        actionRow.addView(syncBtn, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(8)
        })
        addView(actionRow, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(10)
        })

        resetPool(stagger = false)
    }

    private fun dedentCode(raw: String): String {
        val lines = raw.replace("\t", "    ").lines()
        val minSpaces = lines
            .filter { it.isNotBlank() }
            .minOfOrNull { line -> line.takeWhile { it == ' ' }.length }
            ?: 0
        if (minSpaces <= 0) return lines.joinToString("\n")
        return lines.joinToString("\n") { line ->
            if (line.length >= minSpaces && line.substring(0, minSpaces).all { it == ' ' }) {
                line.substring(minSpaces)
            } else {
                line.trimStart()
            }
        }
    }

    private fun countBraces(line: String): Triple<Int, Int, Int> {
        var inStr = false
        var inChr = false
        var escaped = false
        var opens = 0
        var closes = 0
        var leadClose = 0
        var seenCode = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            val next = if (i + 1 < line.length) line[i + 1] else '\u0000'
            if (!inStr && !inChr && ch == '/' && next == '/') break
            if (escaped) { escaped = false; i++; continue }
            if (ch == '\\' && (inStr || inChr)) { escaped = true; i++; continue }
            if (ch == '"' && !inChr) { inStr = !inStr; seenCode = true; i++; continue }
            if (ch == '\'' && !inStr) { inChr = !inChr; seenCode = true; i++; continue }
            if (!inStr && !inChr) {
                if (ch == '{') { opens++; seenCode = true }
                else if (ch == '}') {
                    closes++
                    if (!seenCode) leadClose++
                } else if (!ch.isWhitespace()) {
                    seenCode = true
                }
            }
            i++
        }
        return Triple(leadClose, opens, closes)
    }

    private fun computeLogicalDepths(items: List<BlockItem>, hasWrapper: Boolean): List<Int> {
        var curDepth = if (hasWrapper) 1 else 0
        val out = ArrayList<Int>(items.size)
        for (item in items) {
            val lines = item.cleanDisplay.lines()
            var blockBase = Int.MAX_VALUE
            var runningDepth = curDepth
            for (line in lines) {
                if (line.isBlank()) continue
                val (leadClose, opens, closes) = countBraces(line)
                val lineDepth = (runningDepth - leadClose).coerceAtLeast(0)
                val relLevel = line.takeWhile { it == ' ' }.length / 4
                val candidate = (lineDepth - relLevel).coerceAtLeast(0)
                if (candidate < blockBase) blockBase = candidate
                runningDepth = (runningDepth + opens - closes).coerceAtLeast(0)
            }
            val depth = if (blockBase == Int.MAX_VALUE) curDepth else blockBase
            out.add(depth.coerceAtLeast(0))
            curDepth = runningDepth
        }
        return out
    }

    private fun makeWrapperLine(text: String): View {
        val tv = TextView(context).apply {
            this.text = JavaSyntax.highlight(text.trimEnd('\n', '\r'), dark = dark)
            textSize = 11.2f
            typeface = Typeface.MONOSPACE
            setTextColor(p.codeText)
            setLineSpacing(0f, 1.24f)
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = shape(p.codeBg, 10, p.codeBorder)
        }
        return tv.wrapAdaptiveWidth(minScale = 0.72f, motion = motion, scrollFallback = true)
    }

    private fun categoryColor(b: BlockItem): Int = when {
        b.distractor -> p.rose
        b.cleanDisplay.contains("for ") || b.cleanDisplay.contains("while ") || b.cleanDisplay.contains("if ") || b.cleanDisplay.contains("if(") || b.cleanDisplay.contains("else") -> p.purple
        b.cleanDisplay.contains("move") -> p.sky
        b.cleanDisplay.contains("collectGem") || b.cleanDisplay.contains("unlockDoor") -> p.amber
        b.cleanDisplay.contains("attack") || b.cleanDisplay.contains("summon") -> p.emerald
        b.cleanDisplay.contains("println") || b.cleanDisplay.contains("logVar") || b.cleanDisplay.contains("say(") -> if (dark) 0xFF2DD4BF.toInt() else 0xFF0F766E.toInt()
        else -> p.blue
    }

    private fun parseItems(): List<BlockItem> {
        val list = ArrayList<BlockItem>()
        puzzle.optJSONArray("blocks")?.objects()?.forEachIndexed { idx, obj ->
            val rawAns = if (obj.isNull("blankAnswer")) null else obj.optString("blankAnswer").takeIf { it.isNotEmpty() }
            val disp = obj.optString("display", obj.optString("code"))
            list.add(
                BlockItem(
                    id = obj.optString("id", "b_$idx"),
                    display = disp,
                    cleanDisplay = dedentCode(disp),
                    code = obj.optString("code", disp),
                    indent = obj.optInt("indent", 2),
                    blankAnswer = rawAns,
                    distractor = obj.optBoolean("distractor", obj.optBoolean("isDistractor", false)),
                    reason = obj.optString("reason", "这行代码存在语法或逻辑错误，不建议放入！"),
                ),
            )
        }
        puzzle.optJSONArray("distractors")?.objects()?.forEachIndexed { idx, obj ->
            val rawAns = if (obj.isNull("blankAnswer")) null else obj.optString("blankAnswer").takeIf { it.isNotEmpty() }
            val disp = obj.optString("display", obj.optString("code"))
            list.add(
                BlockItem(
                    id = obj.optString("id", "d_$idx"),
                    display = disp,
                    cleanDisplay = dedentCode(disp),
                    code = obj.optString("code", disp),
                    indent = obj.optInt("indent", 2),
                    blankAnswer = rawAns,
                    distractor = true,
                    reason = obj.optString("reason", "这行代码存在语法或逻辑错误，不建议放入！"),
                ),
            )
        }
        return list
    }

    private fun resetPool(stagger: Boolean) {
        pool.clear()
        pool.addAll(parseItems().shuffled())
        chosen.clear()
        warnMsg = ""
        lastAddedId = null
        lastSwappedId = null
        syncWarn(shake = false)
        renderChosen(animateNew = false)
        renderPool(stagger = stagger)
    }

    private fun syncWarn(shake: Boolean) {
        if (warnMsg.isBlank()) {
            warnBanner.visibility = GONE
        } else {
            warnBanner.text = warnMsg
            warnBanner.visibility = VISIBLE
            if (shake) warnBanner.shakeError(motion, haptic)
        }
    }

    private fun syncRunAlpha() {
        runBtn.alpha = if (chosen.isEmpty()) 0.55f else 1f
        syncBtn.alpha = if (chosen.isEmpty()) 0.55f else 1f
    }

    private fun assembleCode(): String {
        val hasWrapper = wrapperPrefix.isNotBlank()
        val depths = computeLogicalDepths(chosen, hasWrapper)
        val lines = chosen.mapIndexed { idx, b ->
            val fileIndent = if (hasWrapper) depths[idx] + 1 else depths[idx]
            val pad = "    ".repeat(fileIndent.coerceAtLeast(0))
            val substituted = if (b.blankAnswer != null && "____" in b.cleanDisplay) {
                b.cleanDisplay.replace("____", b.blankVal.trim())
            } else {
                b.cleanDisplay
            }
            substituted.lines().joinToString("\n") { ln ->
                if (ln.isBlank()) "" else pad + ln
            }
        }
        val mid = lines.joinToString("\n")
        return if (hasWrapper) {
            "$wrapperPrefix\n$mid\n$wrapperSuffix"
        } else mid
    }

    private fun addBlock(b: BlockItem) {
        if (b.distractor) {
            warnMsg = "⚠️ 干扰陷阱提醒：${b.reason}"
            syncWarn(shake = true)
        } else {
            warnMsg = ""
            syncWarn(shake = false)
            if (haptic) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            SoundFx.play(Sfx.GEM, 0.55f)
        }
        pool.remove(b)
        lastAddedId = b.id
        chosen.add(b)
        renderChosen(animateNew = true)
        renderPool(stagger = false)
    }

    private fun removeBlock(idx: Int) {
        if (idx !in chosen.indices) return
        SoundFx.play(Sfx.CLICK, 0.7f)
        if (haptic) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        val item = chosen.removeAt(idx)
        pool.add(item)
        if (chosen.none { it.distractor }) {
            warnMsg = ""
            syncWarn(shake = false)
        }
        lastAddedId = null
        lastSwappedId = null
        renderChosen(animateNew = false)
        renderPool(stagger = false)
    }

    private fun moveBlock(idx: Int, dir: Int) {
        val target = idx + dir
        if (target !in chosen.indices) return
        SoundFx.play(Sfx.TICK)
        if (haptic) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        val tmp = chosen[idx]
        chosen[idx] = chosen[target]
        chosen[target] = tmp
        lastAddedId = null
        lastSwappedId = tmp.id
        renderChosen(animateNew = false)
    }

    private fun renderChosen(animateNew: Boolean) {
        emptyPlaceholder.visibility = if (chosen.isEmpty()) VISIBLE else GONE
        chosenList.removeAllViews()
        syncRunAlpha()

        val depths = computeLogicalDepths(chosen, wrapperPrefix.isNotBlank())

        chosen.forEachIndexed { idx, b ->
            val depth = depths[idx]
            val visualDepth = depth.coerceAtMost(4)
            val accentCol = categoryColor(b)

            val outer = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            if (visualDepth > 0) {
                outer.addView(
                    IndentGuideView(context, visualDepth),
                    LayoutParams(dp(visualDepth * 12), ViewGroup.LayoutParams.MATCH_PARENT),
                )
            }

            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val fill = if (b.distractor) p.roseBg else if (dark) 0xFF0E192D.toInt() else 0xFFF4F8FF.toInt()
                val stroke = if (b.distractor) (0x99 shl 24) or (p.rose and 0x00FFFFFF) else (0x55 shl 24) or (accentCol and 0x00FFFFFF)
                background = shape(fill, 13, stroke)
                setPadding(0, dp(6), dp(5), dp(6))
            }

            // Left semantic color bar
            val bar = View(context).apply {
                background = shape(accentCol, 99)
            }
            row.addView(bar, LayoutParams(dp(3), dp(26)).apply {
                marginStart = dp(4)
                marginEnd = dp(5)
            })

            // Step number badge
            val numCol = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER
            }
            numCol.addView(TextView(context).apply {
                text = "${idx + 1}"
                textSize = 10f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(accentCol)
                background = shape((0x20 shl 24) or (accentCol and 0x00FFFFFF), 99)
            }, LayoutParams(dp(18), dp(18)))
            if (depth > 4) {
                numCol.addView(TextView(context).apply {
                    text = "L$depth"
                    textSize = 8.5f
                    typeface = Typeface.MONOSPACE
                    setTextColor(p.sub)
                    gravity = Gravity.CENTER
                })
            }
            row.addView(numCol, LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(5) })

            // Multi-line aware + AdaptiveWidthLayout code body with JavaSyntax highlight
            val codeContainer = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val codeLines = b.cleanDisplay.lines()
            codeLines.forEachIndexed { lineIdx, lineStr ->
                val lineRow = LinearLayout(context).apply {
                    orientation = HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val blankIdx = if (b.blankAnswer != null) lineStr.indexOf("____") else -1
                if (blankIdx >= 0) {
                    val pre = lineStr.substring(0, blankIdx)
                    val post = lineStr.substring(blankIdx + 4)
                    if (pre.isNotEmpty()) lineRow.addView(makeCodeText(pre, b.distractor))
                    val ed = EditText(context).apply {
                        setText(b.blankVal)
                        hint = if (showBlankHint && !b.blankAnswer.isNullOrEmpty()) b.blankAnswer else "填入"
                        setHintTextColor((0xAA shl 24) or (p.amber and 0x00FFFFFF))
                        setTextColor(p.amber)
                        typeface = Typeface.MONOSPACE
                        textSize = 11.5f
                        isSingleLine = true
                        minWidth = dp(52)
                        setPadding(dp(6), dp(2), dp(6), dp(2))
                        background = shape(p.amberBg, 7, (0xAA shl 24) or (p.amber and 0x00FFFFFF))
                        addTextChangedListener(object : TextWatcher {
                            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                            override fun afterTextChanged(s: Editable?) { b.blankVal = s?.toString().orEmpty() }
                        })
                    }
                    lineRow.addView(ed, LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        marginStart = dp(2); marginEnd = dp(2)
                    })
                    if (post.isNotEmpty()) lineRow.addView(makeCodeText(post, b.distractor))
                } else {
                    lineRow.addView(makeCodeText(lineStr, b.distractor))
                }
                if (b.distractor && lineIdx == codeLines.lastIndex) {
                    val tag = TextView(context).apply {
                        text = "⚠ 陷阱"
                        textSize = 9.5f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(p.rose)
                        setPadding(dp(5), dp(1), dp(5), dp(1))
                        background = shape(p.roseBg, 99)
                    }
                    lineRow.addView(tag, LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        marginStart = dp(5)
                    })
                }
                codeContainer.addView(lineRow, LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    if (lineIdx > 0) topMargin = dp(2)
                })
            }

            val adaptiveCode = codeContainer.wrapAdaptiveWidth(
                minScale = 0.72f,
                motion = motion,
                scrollFallback = true,
            )
            row.addView(adaptiveCode, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

            // Compact tactile ↑ ↓ × controls
            row.addView(makeMiniBtn("↑", idx > 0, p.sub) { moveBlock(idx, -1) }, LayoutParams(dp(26), dp(26)).apply { marginStart = dp(3) })
            row.addView(makeMiniBtn("↓", idx < chosen.lastIndex, p.sub) { moveBlock(idx, 1) }, LayoutParams(dp(26), dp(26)).apply { marginStart = dp(2) })
            row.addView(makeMiniBtn("×", true, p.rose) { removeBlock(idx) }, LayoutParams(dp(26), dp(26)).apply { marginStart = dp(2) })

            outer.addView(row, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val lp = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(5)
            }
            chosenList.addView(outer, lp)

            if (motion && animateNew && b.id == lastAddedId) {
                outer.alpha = 0f
                outer.scaleX = 0.90f
                outer.scaleY = 0.90f
                outer.translationY = dp(12).toFloat()
                outer.animate()
                    .alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                    .setDuration(250L)
                    .setInterpolator(MotionCurves.EASE_SPRING)
                    .start()
            } else if (motion && b.id == lastSwappedId) {
                outer.scaleX = 0.97f
                outer.scaleY = 0.97f
                outer.animate().scaleX(1f).scaleY(1f).setDuration(180L).setInterpolator(MotionCurves.EASE_SPRING).start()
            }
        }
    }

    private fun makeCodeText(text: String, isTrap: Boolean) = TextView(context).apply {
        this.text = if (isTrap) text else JavaSyntax.highlight(text, dark = dark)
        textSize = 11.6f
        typeface = Typeface.MONOSPACE
        setTextColor(if (isTrap) p.rose else p.codeText)
        setLineSpacing(0f, 1.18f)
        maxLines = if ('\n' in text) 12 else 1
    }

    private fun makeMiniBtn(label: String, enabled: Boolean, col: Int, fn: () -> Unit) = TextView(context).apply {
        text = label
        textSize = 13f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setTextColor(col)
        alpha = if (enabled) 1f else 0.28f
        background = shape(if (enabled) p.tint else Color.TRANSPARENT, 8)
        if (enabled) {
            attachPressSpring { motion }
            setOnClickListener { fn() }
        }
    }

    private fun renderPool(stagger: Boolean) {
        poolFlow.removeAllViews()
        if (pool.isEmpty()) {
            val done = TextView(context).apply {
                text = "🎉 积木池已全部选入，点「拼装并运行」验证吧！"
                textSize = 12f
                setTextColor(p.emerald)
                setPadding(dp(4), dp(6), dp(4), dp(6))
            }
            poolFlow.addView(done)
            return
        }
        pool.forEachIndexed { idx, b ->
            val accentCol = categoryColor(b)
            val chip = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val borderCol = (0x55 shl 24) or (accentCol and 0x00FFFFFF)
                background = shape(p.panel, 12, borderCol)
                setPadding(dp(9), dp(7), dp(10), dp(7))
                minimumHeight = dp(36)
                attachPressSpring { motion }
                setOnClickListener { addBlock(b) }
            }
            val plus = TextView(context).apply {
                text = "+"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(p.emerald)
                setPadding(0, 0, dp(5), 0)
            }
            chip.addView(plus)

            val chipLines = b.cleanDisplay.lines()
            val preview = if (chipLines.size > 2) {
                chipLines.take(2).joinToString("\n") + "\n…"
            } else {
                b.cleanDisplay
            }
            val txt = if (b.distractor) SpannableStringBuilder(preview) else JavaSyntax.highlight(preview, dark = dark)
            val blankAt = preview.indexOf("____")
            if (blankAt >= 0) {
                txt.setSpan(ForegroundColorSpan(p.amber), blankAt, blankAt + 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                txt.setSpan(BackgroundColorSpan(p.amberBg), blankAt, blankAt + 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                txt.setSpan(StyleSpan(Typeface.BOLD), blankAt, blankAt + 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            val tv = TextView(context).apply {
                text = txt
                textSize = 11.2f
                typeface = Typeface.MONOSPACE
                setTextColor(if (b.distractor) p.rose else p.codeText)
                setLineSpacing(0f, 1.16f)
                maxLines = 3
            }
            chip.addView(tv)
            poolFlow.addView(chip)

            if (stagger && motion) {
                chip.alpha = 0f
                chip.scaleX = 0.86f
                chip.scaleY = 0.86f
                chip.translationY = dp(8).toFloat()
                chip.animate()
                    .alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                    .setStartDelay((idx * 26L).coerceAtMost(180L))
                    .setDuration(230L)
                    .setInterpolator(MotionCurves.EASE_SPRING)
                    .start()
            }
        }
    }
}
