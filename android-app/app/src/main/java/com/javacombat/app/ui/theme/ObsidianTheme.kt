package com.javacombat.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme

object ObsidianColors {
    // Core Obsidian spatial palette
    val Background = Color(0xFF05060B)
    val Elevated = Color(0xFF0D0F18)
    val Card = Color(0xFF13151E)
    val CardHigh = Color(0xFF1A1D29)
    val CardPressed = Color(0xFF202434)
    val GlassBar = Color(0xD910121C)
    val SheetBg = Color(0xFF11131D)
    val CodeBg = Color(0xFF080A12)

    // Borders & hairline highlights
    val InnerHighlight = Color.White.copy(alpha = 0.09f)
    val SpecularTop = Color.White.copy(alpha = 0.16f)
    val SubtleDivider = Color.White.copy(alpha = 0.07f)

    // iOS system semantic accents
    val Blue = Color(0xFF0A84FF)
    val Amber = Color(0xFFFF9F0A)
    val Green = Color(0xFF30D158)
    val Red = Color(0xFFFF453A)
    val Sky = Color(0xFF64D2FF)
    val Purple = Color(0xFFBF5AF2)
    val Pink = Color(0xFFFF375F)
    val Indigo = Color(0xFF5E5CE6)

    // Text hierarchy
    val TextPrimary = Color(0xFFF5F6FA)
    val TextSecondary = Color(0xB8EBEBF5)
    val TextMuted = Color(0x78EBEBF5)
    val TextTertiary = Color(0x4CEBEBF5)
}

object ObsidianMotion {
    val IosDampingEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

    fun <T> standardTween(durationMillis: Int = 340) = tween<T>(
        durationMillis = durationMillis,
        easing = IosDampingEasing,
    )
}

private val JavaCombatDarkColors = darkColorScheme(
    primary = ObsidianColors.Blue,
    onPrimary = Color.White,
    primaryVariant = Color(0xFF0070E0),
    onPrimaryVariant = Color(0xFF9AC8FF),
    error = ObsidianColors.Red,
    onError = Color.White,
    errorContainer = Color(0xFF331110),
    onErrorContainer = Color(0xFFFFC9C5),
    primaryContainer = Color(0xFF163256),
    onPrimaryContainer = Color(0xFFB5D8FF),
    secondary = Color(0xFF25293A),
    onSecondary = ObsidianColors.TextPrimary,
    secondaryVariant = Color(0xFF1E2231),
    onSecondaryVariant = ObsidianColors.TextSecondary,
    secondaryContainer = Color(0xFF1B1E2B),
    onSecondaryContainer = ObsidianColors.TextSecondary,
    tertiaryContainer = Color(0xFF2B2214),
    onTertiaryContainer = ObsidianColors.Amber,
    background = ObsidianColors.Background,
    onBackground = ObsidianColors.TextPrimary,
    onBackgroundVariant = ObsidianColors.TextMuted,
    surface = ObsidianColors.Background,
    onSurface = ObsidianColors.TextPrimary,
    surfaceVariant = ObsidianColors.Elevated,
    onSurfaceSecondary = ObsidianColors.TextSecondary,
    onSurfaceVariantSummary = ObsidianColors.TextMuted,
    onSurfaceVariantActions = Color(0x8AEBEBF5),
    surfaceContainer = ObsidianColors.Card,
    onSurfaceContainer = ObsidianColors.TextPrimary,
    onSurfaceContainerVariant = ObsidianColors.TextMuted,
    surfaceContainerHigh = ObsidianColors.CardHigh,
    onSurfaceContainerHigh = ObsidianColors.TextSecondary,
    surfaceContainerHighest = ObsidianColors.CardPressed,
    onSurfaceContainerHighest = ObsidianColors.TextPrimary,
    outline = Color(0x1EFFFFFF),
    dividerLine = Color(0x14FFFFFF),
    windowDimming = Color.Black.copy(alpha = 0.65f),
)

@Composable
fun JavaCombatTheme(content: @Composable () -> Unit) {
    MiuixTheme(
        colors = JavaCombatDarkColors,
        content = content,
    )
}

fun parseHexColor(hex: String?, fallback: Color = ObsidianColors.Blue): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching {
        Color(android.graphics.Color.parseColor(hex.trim()))
    }.getOrDefault(fallback)
}
