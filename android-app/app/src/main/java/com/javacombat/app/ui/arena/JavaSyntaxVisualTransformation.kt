package com.javacombat.app.ui.arena

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.javacombat.app.ui.theme.ObsidianColors

/**
 * Zero-latency Java syntax highlighter for the mobile Lv.3 code editor.
 * Preserves exact character length and offset mapping (1:1 identity) so cursor positioning
 * and IME composition remain rock solid on Android.
 */
object JavaSyntaxHighlighter {
    private val KEYWORDS = setOf(
        "public", "private", "protected", "class", "interface", "abstract", "extends",
        "implements", "static", "final", "void", "return", "new", "this", "super",
        "if", "else", "for", "while", "do", "break", "continue", "switch", "case",
        "default", "try", "catch", "finally", "throw", "throws", "import", "package",
        "int", "double", "float", "long", "short", "byte", "char", "boolean",
        "true", "false", "null", "String", "ArrayList", "Hero", "Companion", "Elemental",
    )

    private val API_TOKENS = setOf(
        "System", "out", "println", "print", "hero", "moveRight", "moveLeft",
        "moveUp", "moveDown", "collectGem", "attack", "unlockDoor", "say",
        "summon", "logVar", "canMove", "hasEnemyAhead", "length", "size", "add",
        "get", "remove", "Override",
    )

    private val TOKEN_REGEX = Regex(
        """(//[^\n]*)|("(?:\\.|[^"\\])*")|('(?:\\.|[^'\\])*')|(@[A-Za-z_]\w*)|(\b\d+(?:\.\d+)?[fFdDlL]?\b)|(\b[A-Za-z_]\w*\b)""",
    )

    fun highlight(raw: String): AnnotatedString = buildAnnotatedString {
        append(raw)
        for (match in TOKEN_REGEX.findAll(raw)) {
            val range = match.range
            val start = range.first
            val end = range.last + 1
            val style = when {
                match.groups[1] != null -> SpanStyle(color = ObsidianColors.TextTertiary)
                match.groups[2] != null || match.groups[3] != null -> SpanStyle(color = ObsidianColors.Green)
                match.groups[4] != null -> SpanStyle(color = ObsidianColors.Amber, fontWeight = FontWeight.Medium)
                match.groups[5] != null -> SpanStyle(color = ObsidianColors.Amber)
                match.groups[6] != null -> {
                    val word = match.groups[6]!!.value
                    when (word) {
                        in KEYWORDS -> SpanStyle(color = ObsidianColors.Purple, fontWeight = FontWeight.SemiBold)
                        in API_TOKENS -> SpanStyle(color = ObsidianColors.Sky)
                        else -> null
                    }
                }
                else -> null
            }
            if (style != null) {
                addStyle(style, start, end)
            }
        }
    }
}

class JavaSyntaxVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        return TransformedText(
            text = JavaSyntaxHighlighter.highlight(text.text),
            offsetMapping = OffsetMapping.Identity,
        )
    }
}
