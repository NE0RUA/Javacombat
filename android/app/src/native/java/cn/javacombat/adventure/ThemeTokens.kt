package cn.javacombat.adventure

import android.graphics.Color
import android.graphics.Typeface
import android.text.Editable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.view.animation.PathInterpolator

/**
 * Shared HyperOS 4 x Miuix motion curves, adaptive light/dark color tokens,
 * 4-color semantic rich text renderer, and 24-rule + JS-engine Chinese error translator.
 */
internal object MotionCurves {
    val EASE_IOS = PathInterpolator(0.32f, 0.72f, 0f, 1f)
    val EASE_SPRING = PathInterpolator(0.22f, 1.18f, 0.36f, 1f)
    val EASE_EXIT = PathInterpolator(0.4f, 0f, 1f, 1f)
    val EASE_SOFT_GLASS = PathInterpolator(0.20f, 0.90f, 0.25f, 1.0f)
    /** High-tension symmetric S-curve (taut wind-up -> explosive mid-whip -> magnetic brake). */
    val EASE_S_TENSION = PathInterpolator(0.76f, 0f, 0.24f, 1f)
    /** High-tension S-curve for opening (snappy coil -> fast island-style whip -> crisp settle). */
    val EASE_S_OPEN = PathInterpolator(0.68f, 0f, 0.16f, 1f)
    /** High-tension S-curve for closing (taut detach -> rapid whip-suction -> clean snap). */
    val EASE_S_CLOSE = PathInterpolator(0.72f, 0f, 0.20f, 1f)
}

/**
 * Runtime animation curve & speed preferences synced from Settings:
 * - [useSCurve]: true = high-tension S-curve + iOS 27 Dynamic Island speed-streak motion blur;
 *                false = classic HyperOS spring curve + gentle blur.
 * - [speedPct]: 50..200 (0.5x..2.0x), default 100 (1.0x). Higher = faster.
 */
internal object MotionConfig {
    @Volatile var useSCurve: Boolean = true
    @Volatile var speedPct: Int = 100

    val speedFactor: Float get() = speedPct.coerceIn(50, 200) / 100f

    fun scaleMs(baseMs: Long): Long = (baseMs / speedFactor).toLong().coerceIn(80L, 1200L)
}

internal data class Palette(
    val dark: Boolean,
    val bgTop: Int,
    val bgBottom: Int,
    val ink: Int,
    val sub: Int,
    val panel: Int,
    val panelBorder: Int,
    val subtleCard: Int,
    val tint: Int,
    val blue: Int,
    val accent: Int,
    val amber: Int,
    val amberBg: Int,
    val emerald: Int,
    val emeraldBg: Int,
    val rose: Int,
    val roseBg: Int,
    val sky: Int,
    val skyBg: Int,
    val purple: Int,
    val purpleBg: Int,
    val codeBg: Int,
    val codeText: Int,
    val codeHeaderBg: Int,
    val codeBorder: Int,
    val codeGutterBg: Int,
    val codeGutterText: Int,
    val codeOutputFg: Int,
    val scrim: Int,
) {
    companion object {
        private val LIGHT = Palette(
            dark = false,
            bgTop = 0xFFDCECFF.toInt(),
            bgBottom = 0xFFF5F8FE.toInt(),
            ink = 0xFF142A46.toInt(),
            sub = 0xFF536B87.toInt(),
            panel = 0xFAFFFFFF.toInt(),
            panelBorder = 0x2414325C,
            subtleCard = 0xFFEDF4FF.toInt(),
            tint = 0xFFE5EFFF.toInt(),
            blue = 0xFF135FD7.toInt(),
            accent = 0xFF2169ED.toInt(),
            amber = 0xFFB86200.toInt(),
            amberBg = 0x1FFF9F0A,
            emerald = 0xFF15803D.toInt(),
            emeraldBg = 0x1A22C55E,
            rose = 0xFFCF222E.toInt(),
            roseBg = 0x18EF4444,
            sky = 0xFF0369A1.toInt(),
            skyBg = 0x1A0EA5E9,
            purple = 0xFF6D28D9.toInt(),
            purpleBg = 0x188B5CF6,
            codeBg = 0xFFF4F8FE.toInt(),
            codeText = 0xFF132640.toInt(),
            codeHeaderBg = 0xFFE8F0FC.toInt(),
            codeBorder = 0xFFCEDFF4.toInt(),
            codeGutterBg = 0xFFEDF4FD.toInt(),
            codeGutterText = 0xFF7A92B3.toInt(),
            codeOutputFg = 0xFF0F766E.toInt(),
            scrim = 0x660B1628,
        )

        private val DARK = Palette(
            dark = true,
            bgTop = 0xFF182B48.toInt(),
            bgBottom = 0xFF0C1425.toInt(),
            ink = 0xFFEEF5FF.toInt(),
            sub = 0xFFABBFDC.toInt(),
            panel = 0xF51C2A40.toInt(),
            panelBorder = 0x28FFFFFF,
            subtleCard = 0xFF162338.toInt(),
            tint = 0xFF283E61.toInt(),
            blue = 0xFF7CB9FF.toInt(),
            accent = 0xFF2A74F5.toInt(),
            amber = 0xFFFFB545.toInt(),
            amberBg = 0x29FF9F0A,
            emerald = 0xFF4ADE80.toInt(),
            emeraldBg = 0x2630D158,
            rose = 0xFFFF6B63.toInt(),
            roseBg = 0x28FF453A,
            sky = 0xFF64D2FF.toInt(),
            skyBg = 0x2664D2FF,
            purple = 0xFFC084FC.toInt(),
            purpleBg = 0x28A855F7,
            codeBg = 0xFF0C1424.toInt(),
            codeText = 0xFFEAF2FF.toInt(),
            codeHeaderBg = 0xFF141F35.toInt(),
            codeBorder = 0xFF26354E.toInt(),
            codeGutterBg = 0xFF10192C.toInt(),
            codeGutterText = 0xFF4B5F7E.toInt(),
            codeOutputFg = 0xFF6EE7B7.toInt(),
            scrim = 0x8802050A.toInt(),
        )

        fun of(dark: Boolean): Palette = if (dark) DARK else LIGHT
    }
}

internal fun lerpColor(a: Int, b: Int, t: Float): Int {
    val f = t.coerceIn(0f, 1f)
    val aa = (a ushr 24) and 0xFF
    val ar = (a ushr 16) and 0xFF
    val ag = (a ushr 8) and 0xFF
    val ab = a and 0xFF
    val ba = (b ushr 24) and 0xFF
    val br = (b ushr 16) and 0xFF
    val bg = (b ushr 8) and 0xFF
    val bb = b and 0xFF
    val oa = (aa + (ba - aa) * f).toInt()
    val or = (ar + (br - ar) * f).toInt()
    val og = (ag + (bg - ag) * f).toInt()
    val ob = (ab + (bb - ab) * f).toInt()
    return (oa shl 24) or (or shl 16) or (og shl 8) or ob
}

internal object RichText {
    private val CODE_RE = Regex("`([^`]+)`")
    private val BOLD_RE = Regex("\\*\\*(.+?)\\*\\*")
    private val WARN_RE = Regex("==(.+?)==")
    private val OK_RE = Regex("\\+\\+(.+?)\\+\\+")

    fun strip(raw: String?): String =
        raw.orEmpty().replace("**", "").replace("==", "").replace("++", "").replace("`", "")

    /**
     * Parses 4-color semantic markers in Java exam notes:
     *  - `code`   -> sky monospace + subtle highlight
     *  - **key**  -> amber bold (must-know exam point)
     *  - ++ok++   -> emerald bold (correct rule)
     *  - ==warn== -> rose bold (common trap)
     */
    fun render(raw: String?, dark: Boolean, density: Float = 1f): SpannableStringBuilder {
        val src = raw.orEmpty()
        val p = Palette.of(dark)
        val codes = ArrayList<String>()
        val placeholdered = CODE_RE.replace(src) { m ->
            val idx = codes.size
            codes.add(m.groupValues[1])
            "\uE000C$idx\uE001"
        }

        val sb = SpannableStringBuilder()
        data class StyleRange(val start: Int, val end: Int, val kind: Int)
        val styles = ArrayList<StyleRange>()

        fun appendStyled(text: String, depth: Int = 0) {
            var cursor = 0
            while (cursor < text.length) {
                val mBold = BOLD_RE.find(text, cursor)
                val mWarn = WARN_RE.find(text, cursor)
                val mOk = OK_RE.find(text, cursor)
                val mCode = CODE_PLACEHOLDER_RE.find(text, cursor)

                val candidates = listOfNotNull(
                    mBold?.let { Triple(it, 1, it.groupValues[1]) },
                    mWarn?.let { Triple(it, 2, it.groupValues[1]) },
                    mOk?.let { Triple(it, 3, it.groupValues[1]) },
                    mCode?.let { Triple(it, 4, codes.getOrNull(it.groupValues[1].toIntOrNull() ?: -1).orEmpty()) },
                ).minByOrNull { it.first.range.first }

                if (candidates == null) {
                    sb.append(text.substring(cursor))
                    break
                }
                val (match, kind, inner) = candidates
                if (match.range.first > cursor) {
                    sb.append(text.substring(cursor, match.range.first))
                }
                val start = sb.length
                if (kind != 4 && depth < 3) {
                    appendStyled(inner, depth + 1)
                } else {
                    sb.append(inner)
                }
                styles.add(StyleRange(start, sb.length, kind))
                cursor = match.range.last + 1
            }
        }

        appendStyled(placeholdered)
        for (sr in styles) {
            if (sr.end <= sr.start) continue
            when (sr.kind) {
                1 -> { // **key** amber
                    sb.setSpan(ForegroundColorSpan(p.amber), sr.start, sr.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(BackgroundColorSpan(p.amberBg), sr.start, sr.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(StyleSpan(Typeface.BOLD), sr.start, sr.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                2 -> { // ==warn== rose
                    sb.setSpan(ForegroundColorSpan(p.rose), sr.start, sr.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(BackgroundColorSpan(p.roseBg), sr.start, sr.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(StyleSpan(Typeface.BOLD), sr.start, sr.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                3 -> { // ++ok++ emerald
                    sb.setSpan(ForegroundColorSpan(p.emerald), sr.start, sr.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(BackgroundColorSpan(p.emeraldBg), sr.start, sr.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(StyleSpan(Typeface.BOLD), sr.start, sr.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                4 -> { // `code` sky monospace (slightly compact for balanced inline height)
                    sb.setSpan(ForegroundColorSpan(p.sky), sr.start, sr.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(BackgroundColorSpan(p.skyBg), sr.start, sr.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(TypefaceSpan("monospace"), sr.start, sr.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(RelativeSizeSpan(0.92f), sr.start, sr.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        return sb
    }

    private val CODE_PLACEHOLDER_RE = Regex("\uE000C(\\d+)\uE001")
}

/**
 * Lightweight single-pass Java syntax highlighter for dark IDE lesson cards.
 * Uses strict token precedence (comments -> strings/chars -> annotations -> keywords -> types -> numbers -> method calls).
 */
internal object JavaSyntax {
    data class LintReport(
        val level: Int, // 0=ok, 1=warn, 2=error
        val message: String,
        val line: Int?,
        val hasFullwidth: Boolean = false,
        val fixedCode: String? = null,
    )

    private val KEYWORDS = setOf(
        "public", "private", "protected", "class", "interface", "abstract", "extends", "implements",
        "static", "final", "void", "int", "double", "float", "long", "short", "byte", "char", "boolean",
        "if", "else", "switch", "case", "default", "for", "while", "do", "break", "continue", "return",
        "new", "this", "super", "try", "catch", "finally", "throw", "throws", "import", "package",
        "record", "true", "false", "null", "instanceof",
    )

    private val TYPES = setOf(
        "String", "System", "Scanner", "Hero", "Object", "Integer", "Double", "Float", "Boolean",
        "Math", "Arrays", "List", "ArrayList", "Map", "HashMap", "Set", "HashSet",
        "Exception", "RuntimeException", "IOException", "ArithmeticException", "NullPointerException",
        "File", "FileInputStream", "FileOutputStream", "BufferedReader", "FileReader", "FileWriter",
        "Connection", "PreparedStatement", "ResultSet", "DriverManager",
        "JFrame", "JButton", "JTextField", "JLabel", "JPanel",
        "StringBuilder", "StringBuffer", "LocalDateTime", "DateTimeFormatter", "Thread", "Runnable",
        "HeroAction",
    )

    private val FULLWIDTH_MAP = mapOf(
        '；' to ';',
        '（' to '(',
        '）' to ')',
        '｛' to '{',
        '｝' to '}',
        '“' to '"',
        '”' to '"',
        '‘' to '\'',
        '’' to '\'',
    )

    private val TOKEN_RE = Regex(
        """(/\*[\s\S]*?\*/|//[^\n]*)|("(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*')|(@[A-Za-z_]\w*)|(\b\d+(?:\.\d+)?[fFdDlL]?\b)|(\b[A-Za-z_]\w*\b)|([；（）｛｝“”‘’])|([\{\}()\[\];])""",
    )

    private val TODO_RE = Regex("""\bTODO\b""")
    private val STMT_HEADER_PREFIX_RE = Regex(
        """^(if|else|for|while|try|catch|finally|class|interface|public|private|protected|switch|case|default|record|abstract|do)\b""",
    )

    private fun isUserTypeName(word: String): Boolean {
        if (word.length < 2 || !word[0].isUpperCase()) return false
        return word.any { it.isLowerCase() || it.isDigit() }
    }

    private fun applySpans(
        target: SpannableStringBuilder?,
        editable: Editable?,
        code: String,
        dark: Boolean,
        tracked: MutableList<Any>?,
    ) {
        fun addSpan(span: Any, start: Int, end: Int) {
            if (start >= end || start < 0 || end > code.length) return
            if (editable != null) {
                editable.setSpan(span, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else {
                target?.setSpan(span, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            tracked?.add(span)
        }

        val colComment = if (dark) 0xFF64748B.toInt() else 0xFF6B7280.toInt()
        val colTodo = if (dark) 0xFFF59E0B.toInt() else 0xFFD97706.toInt()
        val colString = if (dark) 0xFF6EE7B7.toInt() else 0xFF047857.toInt()
        val colKeyword = if (dark) 0xFFC084FC.toInt() else 0xFF7C3AED.toInt()
        val colType = if (dark) 0xFFFBBF24.toInt() else 0xFFB45309.toInt()
        val colNumber = if (dark) 0xFFFB923C.toInt() else 0xFFC2410C.toInt()
        val colMethod = if (dark) 0xFF38BDF8.toInt() else 0xFF0284C7.toInt()
        val colPunct = if (dark) 0xFF94A3B8.toInt() else 0xFF64748B.toInt()
        val colErrFg = 0xFFFF453A.toInt()
        val colErrBg = 0x38EF4444

        for (m in TOKEN_RE.findAll(code)) {
            val start = m.range.first
            val end = m.range.last + 1
            when {
                m.groups[1] != null -> {
                    addSpan(ForegroundColorSpan(colComment), start, end)
                    addSpan(StyleSpan(Typeface.ITALIC), start, end)
                    if (m.value.startsWith("//")) {
                        for (tm in TODO_RE.findAll(m.value)) {
                            val ts = start + tm.range.first
                            val te = start + tm.range.last + 1
                            addSpan(ForegroundColorSpan(colTodo), ts, te)
                            addSpan(StyleSpan(Typeface.BOLD), ts, te)
                        }
                    }
                }
                m.groups[2] != null -> {
                    addSpan(ForegroundColorSpan(colString), start, end)
                }
                m.groups[3] != null -> {
                    addSpan(ForegroundColorSpan(colType), start, end)
                }
                m.groups[4] != null -> {
                    addSpan(ForegroundColorSpan(colNumber), start, end)
                }
                m.groups[5] != null -> {
                    val word = m.value
                    when {
                        word in KEYWORDS -> {
                            addSpan(ForegroundColorSpan(colKeyword), start, end)
                            addSpan(StyleSpan(Typeface.BOLD), start, end)
                        }
                        word in TYPES || isUserTypeName(word) -> {
                            addSpan(ForegroundColorSpan(colType), start, end)
                        }
                        else -> {
                            var look = end
                            while (look < code.length && code[look] == ' ') look++
                            if (look < code.length && code[look] == '(') {
                                addSpan(ForegroundColorSpan(colMethod), start, end)
                            }
                        }
                    }
                }
                m.groups[6] != null -> {
                    addSpan(ForegroundColorSpan(colErrFg), start, end)
                    addSpan(BackgroundColorSpan(colErrBg), start, end)
                    addSpan(StyleSpan(Typeface.BOLD), start, end)
                }
                m.groups[7] != null -> {
                    addSpan(ForegroundColorSpan(colPunct), start, end)
                }
            }
        }
    }

    fun highlight(code: String, dark: Boolean = true): SpannableStringBuilder {
        val sb = SpannableStringBuilder(code)
        applySpans(target = sb, editable = null, code = code, dark = dark, tracked = null)
        return sb
    }

    /**
     * Applies compiler syntax & error spans directly onto an active Editable
     * while removing only previously tracked spans (never touches IME composing spans).
     */
    fun applyToEditable(editable: Editable, dark: Boolean, trackedSpans: MutableList<Any>) {
        if (trackedSpans.isNotEmpty()) {
            for (sp in trackedSpans) {
                editable.removeSpan(sp)
            }
            trackedSpans.clear()
        }
        applySpans(target = null, editable = editable, code = editable.toString(), dark = dark, tracked = trackedSpans)
    }

    /**
     * Single-pass lightweight compiler pre-check detecting fullwidth symbols in code zones,
     * unclosed strings, mismatched/unclosed brackets, and likely missing semicolons.
     */
    fun lint(code: String): LintReport {
        if (code.isBlank()) return LintReport(0, "语法就绪", null)

        var inStr = false
        var inChr = false
        var inLineComment = false
        var inBlockComment = false
        var escaped = false
        var line = 1
        var firstFwLine: Int? = null
        var firstFwChar: Char? = null
        var unclosedStrLine: Int? = null
        val bracketStack = ArrayDeque<Pair<Char, Int>>()
        var bracketErrorLine: Int? = null
        val fixed = StringBuilder(code.length)

        var i = 0
        while (i < code.length) {
            val ch = code[i]
            val next = if (i + 1 < code.length) code[i + 1] else '\u0000'

            if (inLineComment) {
                fixed.append(ch)
                if (ch == '\n') { line++; inLineComment = false }
                i++; continue
            }
            if (inBlockComment) {
                fixed.append(ch)
                if (ch == '\n') line++
                if (ch == '*' && next == '/') {
                    fixed.append('/')
                    inBlockComment = false
                    i += 2; continue
                }
                i++; continue
            }
            if (inStr) {
                fixed.append(ch)
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inStr = false
                } else if (ch == '\n') {
                    if (unclosedStrLine == null) unclosedStrLine = line
                    inStr = false
                    line++
                }
                i++; continue
            }
            if (inChr) {
                fixed.append(ch)
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '\'') {
                    inChr = false
                } else if (ch == '\n') {
                    inChr = false
                    line++
                }
                i++; continue
            }

            if (ch == '/' && next == '/') {
                inLineComment = true
                fixed.append("//")
                i += 2; continue
            }
            if (ch == '/' && next == '*') {
                inBlockComment = true
                fixed.append("/*")
                i += 2; continue
            }
            if (ch == '"') {
                inStr = true
                fixed.append(ch)
                i++; continue
            }
            if (ch == '\'') {
                inChr = true
                fixed.append(ch)
                i++; continue
            }
            if (ch == '\n') {
                line++
                fixed.append(ch)
                i++; continue
            }

            val mapped = FULLWIDTH_MAP[ch]
            if (mapped != null) {
                if (firstFwLine == null) {
                    firstFwLine = line
                    firstFwChar = ch
                }
                fixed.append(mapped)
                i++; continue
            }

            when (ch) {
                '{', '(', '[' -> bracketStack.addLast(ch to line)
                '}', ')', ']' -> {
                    val expectedOpen = when (ch) { '}' -> '{'; ')' -> '('; else -> '[' }
                    if (bracketStack.isEmpty() || bracketStack.last().first != expectedOpen) {
                        if (bracketErrorLine == null) bracketErrorLine = line
                    } else {
                        bracketStack.removeLast()
                    }
                }
            }
            fixed.append(ch)
            i++
        }

        if (inStr && unclosedStrLine == null) unclosedStrLine = line
        if (firstFwLine != null && firstFwChar != null) {
            return LintReport(
                level = 2,
                message = "第 $firstFwLine 行有中文符号「$firstFwChar」· 点此修复",
                line = firstFwLine,
                hasFullwidth = true,
                fixedCode = fixed.toString(),
            )
        }
        if (unclosedStrLine != null) {
            return LintReport(
                level = 2,
                message = "第 $unclosedStrLine 行双引号 \" 未闭合",
                line = unclosedStrLine,
            )
        }
        if (bracketErrorLine != null) {
            return LintReport(
                level = 2,
                message = "第 $bracketErrorLine 行括号未闭合",
                line = bracketErrorLine,
            )
        }
        if (bracketStack.isNotEmpty()) {
            val openLine = bracketStack.last().second
            return LintReport(
                level = 2,
                message = "第 $openLine 行括号未闭合",
                line = openLine,
            )
        }

        // Lightweight missing-semicolon hint
        val rawLines = code.lines()
        var blockC = false
        for (idx in rawLines.indices) {
            var s = rawLines[idx]
            if (blockC) {
                val endIdx = s.indexOf("*/")
                if (endIdx < 0) continue
                s = s.substring(endIdx + 2)
                blockC = false
            }
            val startBlock = s.indexOf("/*")
            if (startBlock >= 0) {
                val endBlock = s.indexOf("*/", startBlock + 2)
                s = if (endBlock >= 0) s.removeRange(startBlock, endBlock + 2)
                else {
                    blockC = true
                    s.substring(0, startBlock)
                }
            }
            val lineC = s.indexOf("//")
            if (lineC >= 0) s = s.substring(0, lineC)
            val t = s.trim()
            if (t.isEmpty() || t.startsWith("@")) continue
            val lastOk = t.endsWith(";") || t.endsWith("{") || t.endsWith("}") || t.endsWith(":") ||
                t.endsWith(",") || t.endsWith("(") || t.endsWith(")") || t.endsWith("+") ||
                t.endsWith("-") || t.endsWith("*") || t.endsWith("/") || t.endsWith("&&") || t.endsWith("||")
            if (lastOk || STMT_HEADER_PREFIX_RE.containsMatchIn(t)) continue
            if (t.contains("=") || t.contains("(") || t.startsWith("return") || t.startsWith("break") || t.startsWith("continue")) {
                return LintReport(
                    level = 1,
                    message = "第 ${idx + 1} 行可能缺少分号 ;",
                    line = idx + 1,
                )
            }
        }

        return LintReport(0, "语法就绪", null)
    }
}

internal data class Diagnostic(
    val line: Int?,
    val title: String,
    val explanation: String,
    val fixHint: String,
    val raw: String,
)

/**
 * Translates both JDK javac/runtime errors (all 24 rules ported from server/judge/errorTranslator.js)
 * and the offline Rhino Java-subset interpreter messages into beginner-friendly Chinese diagnostics.
 */
internal object ErrorTranslator {
    private data class Rule(val regex: Regex?, val title: String, val explanation: String, val fixHint: String)

    private fun safeRegex(pattern: String): Regex? = runCatching { Regex(pattern) }.getOrNull()

    private val JDK_RULES = listOf(
        Rule(safeRegex("illegal character: '\\\\uff1b'|illegal character: '；'"), "混入了中文全角分号 ；", "Java 只识别英文半角分号 ;，中文输入法敲出的 ； 会导致编译失败。", "把报错位置的 ； 改成英文 ;（切换英文输入法）。"),
        Rule(safeRegex("illegal character: '\\\\uff08'|illegal character: '\\\\uff09'|illegal character: '（'|illegal character: '）'"), "混入了中文全角括号", "Java 的小括号必须是英文半角 ()。", "把 （ ） 替换为 ( )。"),
        Rule(safeRegex("illegal character: '\\\\u201c'|illegal character: '\\\\u201d'|illegal character: '“'|illegal character: '”'"), "混入了中文弯引号", "字符串必须用英文直双引号 \"...\"，字符必须用英文直单引号 'a'。", "把 “ ” 替换为英文 \" \"。"),
        Rule(safeRegex("';' expected"), "语句末尾少了分号 ;", "Java 中每条普通语句结束时都必须写一个英文分号 ;。", "检查报错行或上一行末尾，补上 ;。"),
        Rule(safeRegex("reached end of file while parsing|'\\}' expected"), "大括号 { } 没有成对闭合", "某处开了 { 但忘了写对应的 }，导致编译器一直读到文件结尾。", "检查类、方法、if/for 的大括号是否一一配对。"),
        Rule(safeRegex("is public, should be declared in a file named (\\S+\\.java)"), "public 类名与文件名不一致", "Java 规定：如果一个类被 public 修饰，文件名必须和类名完全一致（区分大小写）。", "去掉非主类的 public 修饰符，或将类名改成与主类名相同。"),
        Rule(safeRegex("non-static (variable|method) (\\S+) cannot be referenced from a static context"), "静态方法不能直接访问非静态成员", "main 等 static 方法属于类本身，在没有创建对象时无法直接访问普通属性/方法。", "先用 new 创建对象再调用，或给对应成员加上 static。"),
        Rule(safeRegex("package (\\S+) does not exist"), "找不到包或类名拼写错误（常见：system 写成了小写）", "Java 区分大小写。例如写成 system.out.println 时，编译器会误把小写 system 当成包名。", "检查是否把 System 首字母写小写了，或者检查 import 的包名是否拼写正确。"),
        Rule(safeRegex("cannot find symbol"), "找不到符号（拼写错误 / 漏定义 / 漏 import）", "编译器不认识这个变量、方法或类名。常见原因：大小写拼错、没声明变量、忘了写 import。", "核对变量/方法名拼写与大小写（如 String 首字母大写）。"),
        Rule(safeRegex("incompatible types"), "类型不匹配", "把一种类型的值直接赋给了不兼容的变量（例如把 double 3.14 赋给 float/int，或把 String 给 char）。", "float 常量加 f（3.14f），字符用单引号 'a'，必要时做强制类型转换。"),
        Rule(safeRegex("missing return statement"), "缺少 return 返回语句", "方法声明了非 void 的返回类型，但某条执行路径结束时没有 return 值。", "确保 if/else 所有分支都有 return，或把返回类型改为 void。"),
        Rule(safeRegex("cannot assign a value to final variable"), "不能修改 final 常量", "被 final 修饰的变量一旦赋值就成为常量，不允许再次修改。", "如果需要修改，请去掉 final，或新建另一个变量。"),
        Rule(safeRegex("cannot inherit from final"), "不能继承 final 类", "被 final 修饰的类不允许有子类（例如 String 类）。", "去掉父类上的 final 修饰符。"),
        Rule(safeRegex("is abstract; cannot be instantiated"), "抽象类或接口不能直接 new 实例化", "abstract class 和 interface 只是规范/蓝图，不能直接 new。", "改用 new 它的具体子类或实现类（向上转型）。"),
        Rule(safeRegex("attempting to assign weaker access privileges"), "重写方法时缩小了访问权限", "子类重写父类/接口方法时，访问权限必须大于等于父类（接口方法默认 public）。", "在子类实现的方法前加上 public。"),
        Rule(safeRegex("unclosed character literal"), "单引号字符写法错误", "单引号 ' ' 里只能放一个字符；放多个字符（字符串）必须用双引号 \" \"。", "把 'abc' 改为 \"abc\"。"),
        Rule(safeRegex("unclosed string literal"), "字符串双引号没有闭合", "开头的 \" 缺少对应的结束 \"，或把中文引号混进来了。", "补全末尾的英文双引号 \"。"),
        Rule(safeRegex("NullPointerException"), "空指针异常（NullPointerException）", "某个对象引用当前为 null（没 new 初始化），却调用了它的方法或属性。", "检查报错行里的对象变量，确保使用前已通过 new 正确赋值。"),
        Rule(safeRegex("ArrayIndexOutOfBoundsException"), "数组下标越界", "访问了不存在的数组下标。长度为 n 的数组合法下标只有 0 到 n-1。", "把循环条件 i <= arr.length 改成 i < arr.length。"),
        Rule(safeRegex("ArithmeticException.*/ by zero"), "除零异常（ArithmeticException）", "整数运算中除数变成了 0。", "在做除法 / 或取余 % 前，先判断除数 != 0。"),
        Rule(safeRegex("InputMismatchException"), "Scanner 输入类型不匹配", "期望读取数字（nextInt），但实际输入了非数字文本。", "检查测试输入数据是否与 nextInt()/nextDouble() 匹配。"),
        Rule(safeRegex("ClassNotFoundException|NoClassDefFoundError"), "找不到指定的类", "类名拼写不对，或者运行目录/classpath 缺少对应类文件。", "检查 mainClass 类名拼写与大小写是否一致。"),
        Rule(safeRegex("variable .* might not have been initialized"), "局部变量未初始化就使用", "Java 的局部变量不会自动赋默认值，读取前必须先赋值。", "在声明时赋初值，例如 int sum = 0;。"),
        Rule(safeRegex("unreported exception .* must be caught or declared to be thrown"), "受检异常未处理", "调用了可能抛出受检异常（如 IOException / SQLException）的方法，必须捕获或声明抛出。", "用 try { ... } catch (Exception e) { ... } 包裹，或在方法后加 throws Exception。"),
    )

    private val ENGINE_RULES = listOf(
        Rule(safeRegex("请在行末加英文分号"), "语句末尾少了英文分号 ;", "Java 中每条普通命令末尾都要写英文半角分号 ;。", "检查报错行或上一行末尾，切换英文输入法补上 ;。"),
        Rule(safeRegex("除数不能为零"), "除零异常（ArithmeticException）", "整数或小数运算中除数变成了 0。", "在除法 / 或取余 % 之前，先确保除数不为 0。"),
        Rule(safeRegex("数组越界"), "数组下标越界", "长度为 n 的数组合法下标只有 0 到 n - 1。", "检查数组下标与循环条件，把 <= 改成 <。"),
        Rule(safeRegex("超过执行步数上限|动作过多"), "可能出现死循环", "代码运行步数或英雄动作超过安全上限，已自动中止以防卡顿。", "检查 while / for 的结束条件与 i++ 步进是否正确。"),
        Rule(safeRegex("未找到方法或参数数量不符"), "找不到方法或参数数量不匹配", "调用的方法名称拼错、大小写不一致，或者括号里传入的参数个数不对。", "核对方法名大小写与括号内的参数（如 hero.attack(\"right\");）。"),
        Rule(safeRegex("暂不支持或无法识别"), "无法识别的符号或类名", "可能是变量未先声明、大小写拼错（如 system 应大写为 System），或使用了暂不支持的离线子集语法。", "先核对拼写与大小写，或对照提示/参考代码调整。"),
        Rule(safeRegex("前方有墙壁、守卫或锁住的门"), "英雄前方受阻", "移动目标格是墙壁 #、还没击败的守卫，或尚未解锁的密码门。", "调整移动方向/步数；遇守卫先 attack，遇锁门先 unlockDoor(密码)。"),
        Rule(safeRegex("脚下没有宝石"), "当前格子没有宝石", "调用了 hero.collectGem()，但英雄站的位置并没有宝石。", "确认英雄先移动到宝石所在格子后再收集。"),
        Rule(safeRegex("相邻格没有守卫"), "攻击范围内没有守卫", "hero.attack(\"方向\") 只能攻击上下左右相邻 1 格内的守卫。", "检查攻击方向（\"right\"/\"left\"/\"up\"/\"down\"）或先走近守卫。"),
        Rule(safeRegex("靠近门并检查密码"), "解锁密码门失败", "必须站在密码门相邻 1 格内，并传入正确的数字密码。", "确认英雄紧挨着门，并核对门上显示的数字密码。"),
        Rule(safeRegex("请补充标准输入"), "缺少标准输入 stdin", "代码中使用了 Scanner 读取输入，但下方输入框已空或数据不够。", "在「标准输入」栏填入测试数据（多项用空格隔开）。"),
        Rule(safeRegex("输入格式有误"), "Scanner 输入类型不匹配", "nextInt()/nextDouble() 期望读取数字，但实际读到了非数字内容。", "检查标准输入中的数值格式。"),
        Rule(safeRegex("请保留 main|请保留 HeroAction"), "缺少程序入口", "控制台实训需要 main(String[] args) 入口，代码战场需要 HeroAction.run(Hero hero) 入口。", "保留模板中的类与入口方法签名，只在方法体内编写逻辑。"),
        Rule(safeRegex("代码未写完"), "大括号 { } 或括号未闭合", "解析到代码末尾仍缺少闭合符号（常见为漏写了 } 或 ) 或 ;）。", "逐层检查 class、main、for、if 的 { 与 } 是否成对出现。"),
        Rule(safeRegex("还没抵达终点"), "还没到达传送门", "英雄已执行完毕，但最终位置不在金色传送门上。", "再补充几步移动指令让英雄走上终点传送门。"),
        Rule(safeRegex("还有宝石未收集"), "漏捡了宝石", "虽然走到了终点，但地图上还有未收集的宝石。", "在经过宝石的格子上补写 hero.collectGem();。"),
        Rule(safeRegex("请打开所有门"), "还有未开启的门", "关卡目标要求打开所有密码门。", "靠近门后调用 hero.unlockDoor(密码);。"),
        Rule(safeRegex("还有守卫未击败"), "还有守卫存活", "地图上仍有未被击败的守卫。", "靠近守卫并按其血量调用 hero.attack(方向);。"),
        Rule(safeRegex("请输出欢迎语"), "需要输出欢迎语", "第 1 关还要求用 System.out.println(\"...\") 或 hero.say(\"...\") 打招呼。", "加上 System.out.println(\"Hello Java\"); 再试一次。"),
    )

    private fun detectFullWidthIssue(source: String): Triple<String, String, String>? {
        if (source.isBlank()) return null
        val checks = listOf(
            Triple('；', "混入了中文全角分号 ；", "请按 Shift 切换英文输入法，把中文 ； 改成英文半角 ;。"),
            Triple('（', "混入了中文全角括号 （", "请把中文 （ ） 替换为英文半角 ( )。"),
            Triple('）', "混入了中文全角括号 ）", "请把中文 （ ） 替换为英文半角 ( )。"),
            Triple('｛', "混入了中文全角大括号 ｛", "请把中文 ｛ ｝ 替换为英文半角 { }。"),
            Triple('｝', "混入了中文全角大括号 ｝", "请把中文 ｛ ｝ 替换为英文半角 { }。"),
        )
        // Only check non-string, non-comment code characters
        var inStr = false
        var inChr = false
        var inLineComment = false
        var escaped = false
        var lineNo = 1
        for (idx in source.indices) {
            val ch = source[idx]
            if (ch == '\n') { lineNo++; inLineComment = false; escaped = false; continue }
            if (inLineComment) continue
            if (escaped) { escaped = false; continue }
            if (ch == '\\' && (inStr || inChr)) { escaped = true; continue }
            if (!inStr && !inChr && ch == '/' && idx + 1 < source.length && source[idx + 1] == '/') {
                inLineComment = true; continue
            }
            if (ch == '"' && !inChr) { inStr = !inStr; continue }
            if (ch == '\'' && !inStr) { inChr = !inChr; continue }
            if (!inStr && !inChr) {
                for ((bad, title, fix) in checks) {
                    if (ch == bad) {
                        return Triple(title, "第 $lineNo 行代码区检测到中文全角符号「$bad」，Java 编译器只认识英文半角符号。", fix)
                    }
                }
                if (ch == '“' || ch == '”') {
                    return Triple("混入了中文弯引号", "第 $lineNo 行代码区检测到中文弯引号「$ch」，字符串请用英文直双引号 \"\"。", "把中文弯引号替换为英文直双引号 \" \"。")
                }
                if (ch == '‘' || ch == '’') {
                    return Triple("混入了中文单引号", "第 $lineNo 行代码区检测到中文单引号「$ch」，字符请用英文直单引号 ''。", "把中文单引号替换为英文直单引号 ' '。")
                }
            }
        }
        return null
    }

    fun translate(rawError: String?, sourceCode: String = ""): Diagnostic {
        val raw = rawError.orEmpty().trim()
        val lineMatch = safeRegex("第\\s*(\\d+)\\s*行|\\.java:(\\d+):")?.find(raw)
        val line = lineMatch?.let { (it.groupValues[1].ifEmpty { it.groupValues[2] }).toIntOrNull()?.coerceAtLeast(1) }

        if (sourceCode.isNotEmpty() && raw.isNotEmpty()) {
            detectFullWidthIssue(sourceCode)?.let { (title, exp, fix) ->
                if (raw.contains("无法识别") || raw.contains("需要") || raw.contains("分号") || raw.contains("illegal character")) {
                    return Diagnostic(line, title, exp, fix, raw)
                }
            }
        }
        for (rule in JDK_RULES) {
            if (rule.regex?.containsMatchIn(raw) == true) {
                return Diagnostic(line, rule.title, rule.explanation, rule.fixHint, raw)
            }
        }
        for (rule in ENGINE_RULES) {
            if (rule.regex?.containsMatchIn(raw) == true) {
                return Diagnostic(line, rule.title, rule.explanation, rule.fixHint, raw)
            }
        }
        return Diagnostic(
            line = line,
            title = if (raw.isEmpty()) "执行未通过" else "代码需要检查一下",
            explanation = if (raw.isEmpty()) "运行结果未满足目标条件，请核对输出与关卡要求。" else raw,
            fixHint = "先检查报错行附近的英文分号 ;、大小写与成对大括号 { }。",
            raw = raw,
        )
    }
}
