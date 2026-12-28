package cn.javacombat.adventure

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.max
import kotlin.math.min

/**
 * Modern adaptive Light/Dark Java code editor replacing bare black Vim-style EditTexts.
 * Features:
 * - Live IME-safe compiler syntax coloring & Chinese fullwidth punctuation error highlight
 * - Static pre-check lint pill in the IDE header (1-tap fullwidth auto-fix or jump-to-line)
 * - Synced line-number gutter with active-line accent & compiler error-line badge
 * - Horizontal-scroll logical lines (prevents mid-signature wrapping on phones)
 * - Smart Enter auto-indent, 20-step Undo, 4-space Indent, and integrated color-coded snippet bar
 */
internal class JavaCodeEditorView(
    context: Context,
    private val fileName: String,
    initialCode: String,
    private val arena: Boolean,
    initialDark: Boolean,
    private val motion: Boolean,
    private val haptic: Boolean,
    private val onToast: (String, ToastKind) -> Unit,
) : LinearLayout(context) {

    private data class Snippet(
        val label: String,
        val insert: String,
        val cursorBack: Int,
        val lightFg: Int,
        val darkFg: Int,
        val tint: Int,
    )

    private val density = resources.displayMetrics.density
    private fun dp(v: Int): Int = (v * density + 0.5f).toInt()
    private fun dpf(v: Float): Float = v * density

    private fun roundBox(fill: Int, rDp: Int, stroke: Int = 0, strokeDp: Int = 1) =
        GradientDrawable().apply {
            cornerRadius = dpf(rDp.toFloat())
            setColor(fill)
            if (stroke != 0) setStroke(max(1, dp(strokeDp)), stroke)
        }

    private val uiHandler = Handler(Looper.getMainLooper())
    private val trackedSpans = ArrayList<Any>(64)
    private val undoStack = ArrayDeque<String>(24)
    private var editorDark = initialDark
    private var runtimeErrorLine: Int? = null
    private var lastLint = JavaSyntax.LintReport(0, "语法就绪", null)
    private var applyingProgrammatic = false
    private var pendingUndoSnapshot: String? = null
    private var lastUndoPushMs = 0L

    var onCodeChanged: ((String) -> Unit)? = null

    private val chromeBar: LinearLayout
    private val filePill: TextView
    private val statusPill: TextView
    private val statusDot: View
    private val statusText: TextView
    private val undoBtn: TextView
    private val indentBtn: TextView
    private val themeBtn: TextView
    private val gutter: LineNumberGutter
    private val codeEdit: CodeEditText
    private val codeScroll: HorizontalScrollView
    private val midDivider: View
    private val bottomDivider: View
    private val snippetBarWrap: HorizontalScrollView
    private val snippetRow: LinearLayout

    val code: String
        get() = codeEdit.text?.toString().orEmpty()

    private val recolorTask: Runnable = Runnable {
        if (!isAttachedToWindow) return@Runnable
        val editable = codeEdit.text ?: return@Runnable
        if (BaseInputConnection.getComposingSpanStart(editable) >= 0) {
            uiHandler.postDelayed(recolorTask, 90L)
            return@Runnable
        }
        applyingProgrammatic = true
        try {
            JavaSyntax.applyToEditable(editable, editorDark, trackedSpans)
        } finally {
            applyingProgrammatic = false
        }
        updateLint(editable.toString())
        gutter.invalidate()
        codeEdit.invalidate()
    }

    init {
        orientation = VERTICAL
        clipToOutline = true

        // 1. Top IDE Chrome Bar
        chromeBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(8), dp(8))
        }
        filePill = TextView(context).apply {
            text = "☕ $fileName.java"
            textSize = 11f
            typeface = Typeface.MONOSPACE
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        chromeBar.addView(filePill)

        statusDot = View(context).apply {
            layoutParams = LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(5) }
        }
        statusText = TextView(context).apply {
            text = "语法就绪"
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        statusPill = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
            addView(statusDot)
            addView(statusText, LayoutParams(-2, -2))
            attachPressSpring { motion }
            setOnClickListener { handleStatusClick() }
        }.let { pillWrap ->
            chromeBar.addView(pillWrap, LayoutParams(0, -2, 1f).apply {
                marginStart = dp(6)
                marginEnd = dp(6)
            })
            statusText
        }

        undoBtn = makeToolBtn("↩", "撤销") { performUndo() }
        indentBtn = makeToolBtn("⇥", "缩进") { insertText("    ", 0) }
        themeBtn = makeToolBtn(if (editorDark) "☀" else "🌙", "切换主题") {
            editorDark = !editorDark
            SoundFx.play(Sfx.TICK)
            if (haptic) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            applyTheme()
            scheduleRecolor(immediate = true)
        }
        chromeBar.addView(undoBtn)
        chromeBar.addView(indentBtn, LayoutParams(dp(30), dp(28)).apply { marginStart = dp(4) })
        chromeBar.addView(themeBtn, LayoutParams(dp(30), dp(28)).apply { marginStart = dp(4) })
        addView(chromeBar, LayoutParams(-1, -2))

        midDivider = View(context)
        addView(midDivider, LayoutParams(-1, max(1, dp(1))))

        // 2. Editor Body: Synced Gutter + Horizontally Scrollable Live-Highlighted EditText
        val bodyRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.TOP
        }
        codeEdit = CodeEditText(context).apply {
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            typeface = Typeface.MONOSPACE
            textSize = 13.5f
            minLines = 9
            gravity = Gravity.TOP or Gravity.START
            setHorizontallyScrolling(true)
            background = null
            setLineSpacing(dpf(4f), 1.15f)
            setPadding(dp(10), dp(12), dp(16), dp(14))
            isVerticalScrollBarEnabled = false
        }
        gutter = LineNumberGutter(context, codeEdit)
        bodyRow.addView(gutter, LayoutParams(dp(38), -1))

        codeScroll = HorizontalScrollView(context).apply {
            isFillViewport = true
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(codeEdit, FrameLayout.LayoutParams(-2, -2))
        }
        bodyRow.addView(codeScroll, LayoutParams(0, -2, 1f))
        addView(bodyRow, LayoutParams(-1, -2))

        bottomDivider = View(context)
        addView(bottomDivider, LayoutParams(-1, max(1, dp(1))))

        // 3. Integrated Bottom Symbol & Snippet Bar
        snippetBarWrap = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(dp(8), dp(8), dp(8), dp(8))
            clipToPadding = false
        }
        snippetRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        snippetBarWrap.addView(snippetRow)
        addView(snippetBarWrap, LayoutParams(-1, -2))

        // Initialize text & listeners
        codeEdit.setText(initialCode)
        codeEdit.addTextChangedListener(object : TextWatcher {
            private var insertedNewlineAt = -1
            private var beforeSnapshot = ""

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                if (applyingProgrammatic) return
                beforeSnapshot = s?.toString().orEmpty()
                pendingUndoSnapshot = beforeSnapshot
            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (applyingProgrammatic) return
                insertedNewlineAt = if (before == 0 && count == 1 && s != null && start < s.length && s[start] == '\n') {
                    start
                } else -1
            }

            override fun afterTextChanged(s: Editable?) {
                if (applyingProgrammatic || s == null) return

                val now = System.currentTimeMillis()
                pendingUndoSnapshot?.let { snap ->
                    if (snap != s.toString() && now - lastUndoPushMs > 320L) {
                        pushUndo(snap)
                        lastUndoPushMs = now
                    }
                    pendingUndoSnapshot = null
                }

                // Clear stale runtime error highlight on edit
                if (runtimeErrorLine != null) {
                    runtimeErrorLine = null
                }

                // Smart Enter auto-indent
                val nl = insertedNewlineAt
                insertedNewlineAt = -1
                if (nl >= 0 && nl < s.length) {
                    val prevStart = s.lastIndexOf('\n', nl - 1).let { if (it < 0) 0 else it + 1 }
                    val prevLine = s.subSequence(prevStart, nl).toString()
                    val leading = prevLine.takeWhile { it == ' ' || it == '\t' }
                    val extra = if (prevLine.trimEnd().endsWith("{")) "    " else ""
                    val indentStr = leading + extra
                    if (indentStr.isNotEmpty()) {
                        applyingProgrammatic = true
                        try {
                            s.insert(nl + 1, indentStr)
                        } finally {
                            applyingProgrammatic = false
                        }
                    }
                }

                onCodeChanged?.invoke(s.toString())
                gutter.requestLayout()
                gutter.invalidate()

                val delayMs = if (BaseInputConnection.getComposingSpanStart(s) < 0) 60L else 120L
                uiHandler.removeCallbacks(recolorTask)
                uiHandler.postDelayed(recolorTask, delayMs)
            }
        })

        codeEdit.onSelectionChangedCallback = {
            gutter.invalidate()
            codeEdit.invalidate()
        }

        applyTheme()
        buildSnippets()
        syncUndoBtn()
        // Immediate highlight & lint pass
        codeEdit.text?.let { ed ->
            applyingProgrammatic = true
            try {
                JavaSyntax.applyToEditable(ed, editorDark, trackedSpans)
            } finally {
                applyingProgrammatic = false
            }
            updateLint(ed.toString())
        }
    }

    private fun makeToolBtn(label: String, desc: String, onClick: () -> Unit) = TextView(context).apply {
        text = label
        contentDescription = desc
        textSize = 13f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        layoutParams = LayoutParams(dp(30), dp(28))
        attachPressSpring { motion }
        setOnClickListener {
            if (haptic) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onClick()
        }
    }

    private fun pushUndo(snapshot: String) {
        if (undoStack.lastOrNull() == snapshot) return
        if (undoStack.size >= 20) undoStack.removeFirst()
        undoStack.addLast(snapshot)
        syncUndoBtn()
    }

    private fun syncUndoBtn() {
        val enabled = undoStack.isNotEmpty()
        undoBtn.alpha = if (enabled) 1f else 0.35f
        undoBtn.isEnabled = enabled
    }

    private fun performUndo() {
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeLast()
        syncUndoBtn()
        SoundFx.play(Sfx.TICK)
        setCode(prev, recordUndo = false)
        onCodeChanged?.invoke(prev)
    }

    private fun handleStatusClick() {
        val lint = lastLint
        if (lint.hasFullwidth && lint.fixedCode != null) {
            setCode(lint.fixedCode, recordUndo = true)
            onCodeChanged?.invoke(lint.fixedCode)
            SoundFx.play(Sfx.GEM, 0.7f)
            if (haptic) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onToast("已将中文符号替换为英文半角符号", ToastKind.OK)
        } else if (lint.line != null) {
            jumpToLine(lint.line)
            SoundFx.play(Sfx.TICK)
        } else {
            SoundFx.play(Sfx.TICK)
            onToast("当前未检测到明显语法问题", ToastKind.INFO)
        }
    }

    private fun jumpToLine(line1Based: Int) {
        val text = codeEdit.text?.toString().orEmpty()
        val lines = text.split('\n')
        val targetIdx = (line1Based - 1).coerceIn(0, max(0, lines.lastIndex))
        var offset = 0
        for (i in 0 until targetIdx) offset += lines[i].length + 1
        val pos = offset.coerceIn(0, text.length)
        codeEdit.requestFocus()
        codeEdit.setSelection(pos)
    }

    private fun insertText(txt: String, cursorBack: Int) {
        val editable = codeEdit.text ?: return
        pushUndo(editable.toString())
        val len = editable.length
        val s = codeEdit.selectionStart.coerceIn(0, len)
        val e = codeEdit.selectionEnd.coerceIn(0, len)
        val start = min(s, e)
        val end = max(s, e)
        editable.replace(start, end, txt)
        val targetPos = (start + txt.length - cursorBack).coerceIn(0, editable.length)
        codeEdit.setSelection(targetPos)
        codeEdit.requestFocus()
        SoundFx.play(Sfx.TICK)
        if (haptic) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    private fun scheduleRecolor(immediate: Boolean) {
        uiHandler.removeCallbacks(recolorTask)
        if (immediate) uiHandler.post(recolorTask)
        else uiHandler.postDelayed(recolorTask, 60L)
    }

    private fun updateLint(src: String) {
        lastLint = JavaSyntax.lint(src)
        applyStatusStyle()
        gutter.invalidate()
        codeEdit.invalidate()
    }

    private fun applyStatusStyle() {
        val lint = lastLint
        val (fg, bg, dotCol) = when (lint.level) {
            2 -> Triple(0xFFFF453A.toInt(), if (editorDark) 0x2AEF4444 else 0x18EF4444, 0xFFFF453A.toInt())
            1 -> Triple(if (editorDark) 0xFFFBBF24.toInt() else 0xFFD97706.toInt(), if (editorDark) 0x28F59E0B else 0x1AF59E0B, if (editorDark) 0xFFFBBF24.toInt() else 0xFFF59E0B.toInt())
            else -> Triple(if (editorDark) 0xFF34D399.toInt() else 0xFF059669.toInt(), if (editorDark) 0x2210B981 else 0x1810B981, if (editorDark) 0xFF34D399.toInt() else 0xFF10B981.toInt())
        }
        statusText.text = lint.message
        statusText.setTextColor(fg)
        statusDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(dotCol)
        }
        (statusText.parent as? View)?.background = roundBox(bg, 99, (0x44 shl 24) or (dotCol and 0x00FFFFFF))
    }

    private fun applyTheme() {
        val cardBg = if (editorDark) 0xFF0F172A.toInt() else 0xFFFFFFFF.toInt()
        val cardBorder = if (editorDark) 0xFF26354E.toInt() else 0xFFDCE7F7.toInt()
        val chromeBg = if (editorDark) 0xFF162238.toInt() else 0xFFF3F7FD.toInt()
        val dividerCol = if (editorDark) 0xFF22314A.toInt() else 0xFFE3ECF9.toInt()
        val gutterBg = if (editorDark) 0xFF111B30.toInt() else 0xFFF7FAFE.toInt()
        val snippetBg = if (editorDark) 0xFF131D31.toInt() else 0xFFF5F8FE.toInt()
        val baseText = if (editorDark) 0xFFE2E8F0.toInt() else 0xFF0F172A.toInt()
        val toolBg = if (editorDark) 0x18FFFFFF else 0xFFEDF3FC.toInt()
        val toolFg = if (editorDark) 0xFFCBD5E1.toInt() else 0xFF334155.toInt()

        background = roundBox(cardBg, 20, cardBorder, 1)
        val rTop = dpf(20f)
        chromeBar.background = GradientDrawable().apply {
            cornerRadii = floatArrayOf(rTop, rTop, rTop, rTop, 0f, 0f, 0f, 0f)
            setColor(chromeBg)
        }
        filePill.setTextColor(if (editorDark) 0xFFFCD34D.toInt() else 0xFFB45309.toInt())
        filePill.background = roundBox(if (editorDark) 0x22F59E0B else 0x1CF59E0B, 99)

        listOf(undoBtn, indentBtn, themeBtn).forEach { btn ->
            btn.setTextColor(toolFg)
            btn.background = roundBox(toolBg, 9)
        }
        themeBtn.text = if (editorDark) "☀" else "🌙"

        midDivider.setBackgroundColor(dividerCol)
        bottomDivider.setBackgroundColor(dividerCol)
        gutter.setColors(
            bg = gutterBg,
            divider = dividerCol,
            normalFg = if (editorDark) 0xFF475569.toInt() else 0xFF94A3B8.toInt(),
            activeFg = if (editorDark) 0xFF38BDF8.toInt() else 0xFF2563EB.toInt(),
        )
        codeEdit.setTextColor(baseText)
        codeEdit.setHintTextColor(if (editorDark) 0x6694A3B8 else 0x8864748B.toInt())
        codeEdit.editorDark = editorDark
        snippetBarWrap.background = GradientDrawable().apply {
            cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, rTop, rTop, rTop, rTop)
            setColor(snippetBg)
        }
        applyStatusStyle()
        buildSnippets()
        gutter.invalidate()
        codeEdit.invalidate()
    }

    private fun buildSnippets() {
        val items = if (arena) listOf(
            Snippet(";", ";", 0, 0xFFB45309.toInt(), 0xFFFBBF24.toInt(), 0x1FF59E0B),
            Snippet("( )", "()", 1, 0xFF0284C7.toInt(), 0xFF38BDF8.toInt(), 0x1E0EA5E9),
            Snippet("{ }", "{}", 1, 0xFF7C3AED.toInt(), 0xFFC084FC.toInt(), 0x1E8B5CF6),
            Snippet("\"\"", "\"\"", 1, 0xFF059669.toInt(), 0xFF34D399.toInt(), 0x1E10B981),
            Snippet("右移", "hero.moveRight();\n", 0, 0xFF2563EB.toInt(), 0xFF60A5FA.toInt(), 0x1E3B82F6),
            Snippet("捡宝石", "hero.collectGem();\n", 0, 0xFFB45309.toInt(), 0xFFFBBF24.toInt(), 0x1FF59E0B),
            Snippet("攻击", "hero.attack(\"right\");\n", 0, 0xFFDC2626.toInt(), 0xFFF87171.toInt(), 0x1EEF4444),
            Snippet("解锁", "hero.unlockDoor();", 2, 0xFF7C3AED.toInt(), 0xFFC084FC.toInt(), 0x1E8B5CF6),
            Snippet("for", "for (int i = 0; i < 3; i++) {\n    \n}", 2, 0xFF7C3AED.toInt(), 0xFFC084FC.toInt(), 0x1E8B5CF6),
        ) else listOf(
            Snippet(";", ";", 0, 0xFFB45309.toInt(), 0xFFFBBF24.toInt(), 0x1FF59E0B),
            Snippet("{ }", "{}", 1, 0xFF7C3AED.toInt(), 0xFFC084FC.toInt(), 0x1E8B5CF6),
            Snippet("( )", "()", 1, 0xFF0284C7.toInt(), 0xFF38BDF8.toInt(), 0x1E0EA5E9),
            Snippet("\"\"", "\"\"", 1, 0xFF059669.toInt(), 0xFF34D399.toInt(), 0x1E10B981),
            Snippet("=", " = ", 0, 0xFF0891B2.toInt(), 0xFF22D3EE.toInt(), 0x1E06B6D4),
            Snippet("println", "System.out.println(\"\");", 3, 0xFF059669.toInt(), 0xFF34D399.toInt(), 0x1E10B981),
            Snippet("for", "for (int i = 0; i < 5; i++) {\n    \n}", 2, 0xFF7C3AED.toInt(), 0xFFC084FC.toInt(), 0x1E8B5CF6),
            Snippet("if", "if () {\n    \n}", 7, 0xFF7C3AED.toInt(), 0xFFC084FC.toInt(), 0x1E8B5CF6),
            Snippet("int", "int ", 0, 0xFF0284C7.toInt(), 0xFF38BDF8.toInt(), 0x1E0EA5E9),
        )

        snippetRow.removeAllViews()
        items.forEachIndexed { idx, s ->
            val fg = if (editorDark) s.darkFg else s.lightFg
            val pill = TextView(context).apply {
                text = s.label
                textSize = 12f
                typeface = Typeface.MONOSPACE
                gravity = Gravity.CENTER
                minHeight = dp(34)
                setTextColor(fg)
                setPadding(dp(11), dp(6), dp(11), dp(6))
                background = roundBox(s.tint, 10, (0x44 shl 24) or (fg and 0x00FFFFFF))
                attachPressSpring { motion }
                setOnClickListener { insertText(s.insert, s.cursorBack) }
            }
            snippetRow.addView(pill, LayoutParams(-2, -2).apply { if (idx > 0) marginStart = dp(6) })
        }
    }

    fun setCode(text: String, recordUndo: Boolean = false) {
        val current = code
        if (current == text) return
        if (recordUndo) pushUndo(current)
        applyingProgrammatic = true
        try {
            codeEdit.setText(text)
            codeEdit.setSelection(codeEdit.text?.length ?: 0)
        } finally {
            applyingProgrammatic = false
        }
        codeEdit.text?.let { ed ->
            applyingProgrammatic = true
            try {
                JavaSyntax.applyToEditable(ed, editorDark, trackedSpans)
            } finally {
                applyingProgrammatic = false
            }
            updateLint(ed.toString())
        }
        gutter.requestLayout()
        gutter.invalidate()
    }

    fun setErrorLine(line: Int?) {
        runtimeErrorLine = line?.takeIf { it >= 1 }
        gutter.invalidate()
        codeEdit.invalidate()
    }

    fun hideKeyboard() {
        runCatching {
            val imm = context.getSystemService(InputMethodManager::class.java)
            imm?.hideSoftInputFromWindow(codeEdit.windowToken, 0)
        }
    }

    private fun activeErrorLine(): Int? =
        runtimeErrorLine ?: if (lastLint.level == 2) lastLint.line else null

    override fun onDetachedFromWindow() {
        uiHandler.removeCallbacks(recolorTask)
        super.onDetachedFromWindow()
    }

    private inner class CodeEditText(ctx: Context) : EditText(ctx) {
        var editorDark = true
        var onSelectionChangedCallback: (() -> Unit)? = null
        private val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onSelectionChanged(selStart: Int, selEnd: Int) {
            super.onSelectionChanged(selStart, selEnd)
            onSelectionChangedCallback?.invoke()
        }

        override fun onDraw(canvas: Canvas) {
            val lay = layout
            if (lay != null) {
                val padTop = totalPaddingTop
                val w = width.toFloat()

                // Active cursor line highlight
                val sel = selectionStart.coerceIn(0, text?.length ?: 0)
                val activeLine = lay.getLineForOffset(sel)
                if (activeLine in 0 until lay.lineCount) {
                    val top = (lay.getLineTop(activeLine) + padTop).toFloat()
                    val bot = (lay.getLineBottom(activeLine) + padTop).toFloat()
                    bandPaint.color = if (editorDark) 0x1D38BDF8 else 0x140A84FF
                    canvas.drawRect(0f, top, w, bot, bandPaint)
                }

                // Compiler / runtime error line highlight (mirrors main:MonacoJavaEditor.vue)
                val errLine1 = activeErrorLine()
                if (errLine1 != null) {
                    val errIdx = (errLine1 - 1).coerceIn(0, max(0, lay.lineCount - 1))
                    if (errIdx in 0 until lay.lineCount) {
                        val top = (lay.getLineTop(errIdx) + padTop).toFloat()
                        val bot = (lay.getLineBottom(errIdx) + padTop).toFloat()
                        bandPaint.color = 0x26EF4444
                        canvas.drawRect(0f, top, w, bot, bandPaint)
                        barPaint.color = 0xFFEF4444.toInt()
                        canvas.drawRect(0f, top, dpf(3f), bot, barPaint)
                    }
                }
            }
            super.onDraw(canvas)
        }
    }

    private inner class LineNumberGutter(
        ctx: Context,
        private val editor: CodeEditText,
    ) : View(ctx) {
        private var bgColor = 0xFF111B30.toInt()
        private var dividerColor = 0xFF22314A.toInt()
        private var normalColor = 0xFF475569.toInt()
        private var activeColor = 0xFF38BDF8.toInt()

        private val bgPaint = Paint()
        private val divPaint = Paint()
        private val errPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33EF4444 }
        private val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11.5f * density
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }
        private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 10f * density
            typeface = Typeface.DEFAULT_BOLD
            color = 0xFFFF453A.toInt()
            textAlign = Paint.Align.LEFT
        }
        private val pillRect = RectF()

        fun setColors(bg: Int, divider: Int, normalFg: Int, activeFg: Int) {
            bgColor = bg
            dividerColor = divider
            normalColor = normalFg
            activeColor = activeFg
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            bgPaint.color = bgColor
            canvas.drawRect(0f, 0f, w, h, bgPaint)
            divPaint.color = dividerColor
            canvas.drawRect(w - max(1f, dpf(1f)), 0f, w, h, divPaint)

            val lay = editor.layout ?: return
            val padTop = editor.totalPaddingTop
            val sel = editor.selectionStart.coerceIn(0, editor.text?.length ?: 0)
            val activeLine = lay.getLineForOffset(sel)
            val errLine1 = activeErrorLine()
            val count = max(editor.minLines, lay.lineCount)

            for (i in 0 until lay.lineCount) {
                val baseY = (lay.getLineBaseline(i) + padTop).toFloat()
                val isErr = errLine1 != null && i == errLine1 - 1
                val isAct = i == activeLine
                if (isErr) {
                    val top = (lay.getLineTop(i) + padTop).toFloat() + dpf(1f)
                    val bot = (lay.getLineBottom(i) + padTop).toFloat() - dpf(1f)
                    pillRect.set(dpf(2f), top, w - dpf(3f), bot)
                    canvas.drawRoundRect(pillRect, dpf(5f), dpf(5f), errPillPaint)
                    canvas.drawText("!", dpf(5f), baseY, badgePaint)
                }
                numPaint.color = when {
                    isErr -> 0xFFFF453A.toInt()
                    isAct -> activeColor
                    else -> normalColor
                }
                numPaint.typeface = if (isAct || isErr) Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) else Typeface.MONOSPACE
                canvas.drawText("${i + 1}", w - dpf(7f), baseY, numPaint)
            }

            // Softly draw trailing empty line numbers up to minLines for clean IDE rhythm
            if (lay.lineCount in 1 until count) {
                val lastBase = (lay.getLineBaseline(lay.lineCount - 1) + padTop).toFloat()
                val step = if (lay.lineCount >= 2) {
                    (lay.getLineBaseline(1) - lay.getLineBaseline(0)).toFloat()
                } else {
                    editor.lineHeight.toFloat()
                }
                numPaint.color = (0x66 shl 24) or (normalColor and 0x00FFFFFF)
                numPaint.typeface = Typeface.MONOSPACE
                for (i in lay.lineCount until count) {
                    canvas.drawText("${i + 1}", w - dpf(7f), lastBase + (i - lay.lineCount + 1) * step, numPaint)
                }
            }
        }
    }
}
