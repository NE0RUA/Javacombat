package com.javacombat.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip

/**
 * Core dark-obsidian squircle card with 1dp white(9%) inner highlight border
 * and subtle top specular edge sheen inspired by iOS/HyperOS materials.
 */
@Composable
fun ObsidianCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    containerColor: Color = ObsidianColors.Card,
    borderColor: Color = ObsidianColors.InnerHighlight,
    borderWidth: Dp = 1.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val clickMod = if (onClick != null) {
        Modifier.bouncyClickable(onClick = onClick)
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .squircleClip(cornerRadius)
            .squircleBackground(containerColor, cornerRadius)
            .drawBehind {
                // Soft top specular gradient for glass depth
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.045f), Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.35f,
                    ),
                )
            }
            .squircleBorder(borderWidth, borderColor, cornerRadius)
            .then(clickMod)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun ObsidianSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = ObsidianColors.TextMuted,
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = ObsidianColors.TextTertiary,
            )
        }
    }
}

@Composable
fun PillTag(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    backgroundColor: Color = color.copy(alpha = 0.16f),
    borderColor: Color = color.copy(alpha = 0.32f),
    fontSize: TextUnit = 11.sp,
    onClick: (() -> Unit)? = null,
) {
    val clickMod = if (onClick != null) Modifier.bouncyClickable(pressedScale = 0.94f, onClick = onClick) else Modifier
    Box(
        modifier = modifier
            .squircleClip(99.dp)
            .squircleBackground(backgroundColor, 99.dp)
            .squircleBorder(1.dp, borderColor, 99.dp)
            .then(clickMod)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun FilterChipPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = ObsidianColors.Blue,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.24f) else ObsidianColors.CardHigh,
        animationSpec = ObsidianMotion.standardTween(220),
        label = "chipBg",
    )
    val border by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.65f) else ObsidianColors.InnerHighlight,
        animationSpec = ObsidianMotion.standardTween(220),
        label = "chipBorder",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) accent else ObsidianColors.TextSecondary,
        animationSpec = ObsidianMotion.standardTween(220),
        label = "chipText",
    )
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .squircleClip(99.dp)
            .squircleBackground(bg, 99.dp)
            .squircleBorder(1.dp, border, 99.dp)
            .bouncyClickable(pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ObsidianButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = ObsidianColors.Blue,
    textColor: Color = Color.White,
    enabled: Boolean = true,
    minHeight: Dp = 46.dp,
) {
    val bg = if (enabled) accent else ObsidianColors.CardHigh
    val fg = if (enabled) textColor else ObsidianColors.TextTertiary
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = minHeight)
            .squircleClip(16.dp)
            .squircleBackground(bg, 16.dp)
            .squircleBorder(1.dp, if (enabled) Color.White.copy(alpha = 0.14f) else ObsidianColors.InnerHighlight, 16.dp)
            .shimmerSheen(
                enabled = enabled && accent != ObsidianColors.Card && accent != ObsidianColors.CardHigh,
                tint = Color.White.copy(alpha = 0.24f),
                durationMillis = 4200,
            )
            .bouncyClickable(enabled = enabled, pressedScale = 0.955f, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ObsidianProgressBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    trackColor: Color = Color.White.copy(alpha = 0.08f),
    height: Dp = 6.dp,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animated by androidx.compose.animation.core.animateFloatAsState(
        targetValue = clamped,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 260f),
        label = "obsProg",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(99.dp))
            .background(trackColor),
    ) {
        if (animated > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated.coerceIn(0f, 1f))
                    .height(height)
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(color.copy(alpha = 0.78f), color, Color.White.copy(alpha = 0.65f)),
                        ),
                    ),
            )
        }
    }
}

@Composable
fun CodeBlockCard(
    code: String,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .squircleClip(14.dp)
            .squircleBackground(ObsidianColors.CodeBg, 14.dp)
            .squircleBorder(1.dp, ObsidianColors.InnerHighlight, 14.dp)
            .padding(12.dp),
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = ObsidianColors.TextTertiary,
            )
            Spacer(Modifier.height(6.dp))
        }
        Text(
            text = code,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            fontFamily = FontFamily.Monospace,
            color = ObsidianColors.Sky,
        )
    }
}

/**
 * 4-color semantic highlighter mirroring client/src/utils/richText.ts:
 *  - **key**   -> Amber (#FF9F0A)
 *  - ++ok++    -> Green (#30D158)
 *  - ==warn==  -> Red   (#FF453A)
 *  - `code`    -> Sky   (#64D2FF) monospace
 */
fun parseRichText(raw: String): AnnotatedString {
    val pattern = Regex("""`([^`]+)`|\*\*(.+?)\*\*|==(.+?)==|\+\+(.+?)\+\+""")
    return buildAnnotatedString {
        var cursor = 0
        for (match in pattern.findAll(raw)) {
            if (match.range.first > cursor) {
                append(raw.substring(cursor, match.range.first))
            }
            when {
                match.groups[1] != null -> {
                    val inner = match.groups[1]!!.value
                    val start = length
                    append(inner)
                    addStyle(
                        SpanStyle(
                            color = ObsidianColors.Sky,
                            background = ObsidianColors.Sky.copy(alpha = 0.14f),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                        ),
                        start,
                        length,
                    )
                }
                match.groups[2] != null -> {
                    val inner = match.groups[2]!!.value
                    val start = length
                    append(inner)
                    addStyle(
                        SpanStyle(
                            color = ObsidianColors.Amber,
                            background = ObsidianColors.Amber.copy(alpha = 0.14f),
                            fontWeight = FontWeight.Bold,
                        ),
                        start,
                        length,
                    )
                }
                match.groups[3] != null -> {
                    val inner = match.groups[3]!!.value
                    val start = length
                    append(inner)
                    addStyle(
                        SpanStyle(
                            color = ObsidianColors.Red,
                            background = ObsidianColors.Red.copy(alpha = 0.15f),
                            fontWeight = FontWeight.Bold,
                        ),
                        start,
                        length,
                    )
                }
                match.groups[4] != null -> {
                    val inner = match.groups[4]!!.value
                    val start = length
                    append(inner)
                    addStyle(
                        SpanStyle(
                            color = ObsidianColors.Green,
                            background = ObsidianColors.Green.copy(alpha = 0.14f),
                            fontWeight = FontWeight.Bold,
                        ),
                        start,
                        length,
                    )
                }
            }
            cursor = match.range.last + 1
        }
        if (cursor < raw.length) {
            append(raw.substring(cursor))
        }
    }
}

@Composable
fun RichText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = ObsidianColors.TextSecondary,
    fontSize: TextUnit = 13.sp,
    lineHeight: TextUnit = 20.sp,
) {
    val annotated = remember(text) { parseRichText(text) }
    Text(
        text = annotated,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = fontSize,
            lineHeight = lineHeight,
        ),
    )
}

@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .drawBehind {
                drawLine(
                    color = ObsidianColors.SubtleDivider,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1f,
                )
            },
    )
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    ObsidianCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = ObsidianColors.TextPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = ObsidianColors.TextMuted,
            )
            if (actionText != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                ObsidianButton(text = actionText, onClick = onAction)
            }
        }
    }
}
