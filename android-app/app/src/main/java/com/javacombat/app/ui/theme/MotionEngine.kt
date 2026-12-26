package com.javacombat.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Spring-damped tactile press feedback matching iOS/HyperOS micro-interactions.
 */
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = 520f,
        ),
        label = "bouncyScale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
}

/**
 * Smoothly animated numeric readout using tabular numerals (tnum) so digits never jitter horizontally.
 */
@Composable
fun AnimatedCounterText(
    value: Int,
    modifier: Modifier = Modifier,
    prefix: String = "",
    suffix: String = "",
    color: Color = ObsidianColors.TextPrimary,
    fontSize: TextUnit = 16.sp,
    fontWeight: FontWeight = FontWeight.Black,
    durationMillis: Int = 380,
) {
    val animated by animateIntAsState(
        targetValue = value,
        animationSpec = ObsidianMotion.standardTween(durationMillis),
        label = "counter",
    )
    Text(
        text = "$prefix$animated$suffix",
        modifier = modifier,
        maxLines = 1,
        style = TextStyle(
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFeatureSettings = "tnum",
        ),
    )
}

/**
 * Dual-layer RPG health bar: instant primary fill plus delayed trailing damage bar
 * catching up smoothly with iOS damping easing.
 */
@Composable
fun DualLayerHealthBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    trailColor: Color = Color(0xCCFFE082),
    trackColor: Color = Color.White.copy(alpha = 0.09f),
    height: Dp = 8.dp,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val foreground by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "hpFg",
    )
    val trailAnim = remember { Animatable(clamped) }
    LaunchedEffect(clamped) {
        if (clamped < trailAnim.value) {
            delay(210)
            trailAnim.animateTo(clamped, animationSpec = ObsidianMotion.standardTween(420))
        } else {
            trailAnim.animateTo(clamped, animationSpec = ObsidianMotion.standardTween(260))
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(99.dp))
            .background(trackColor),
    ) {
        val trailVal = trailAnim.value.coerceIn(0f, 1f)
        if (trailVal > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(trailVal)
                    .height(height)
                    .clip(RoundedCornerShape(99.dp))
                    .background(trailColor),
            )
        }
        if (foreground > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(foreground)
                    .height(height)
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(color.copy(alpha = 0.82f), color),
                        ),
                    ),
            )
        }
    }
}

/**
 * Damped horizontal sine-wave shake container triggered whenever [shakeTrigger] increments.
 */
@Composable
fun ShakeBox(
    shakeTrigger: Int,
    modifier: Modifier = Modifier,
    amplitudePx: Float = 16f,
    content: @Composable () -> Unit,
) {
    val phase = remember { Animatable(0f) }
    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            phase.snapTo(0f)
            phase.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 380),
            )
        }
    }
    Box(
        modifier = modifier.graphicsLayer {
            val t = phase.value
            translationX = if (t in 0.001f..0.999f) {
                sin(t * 5f * PI.toFloat()) * (1f - t) * amplitudePx
            } else {
                0f
            }
        },
    ) {
        content()
    }
}

/**
 * Glowing circular readiness gauge with animated sweep angle, luminous endcap dot,
 * and tabular percentage readout.
 */
@Composable
fun ReadinessArcGauge(
    percent: Int,
    modifier: Modifier = Modifier,
    size: Dp = 74.dp,
    strokeWidth: Dp = 7.dp,
    accent: Color = if (percent >= 60) ObsidianColors.Green else ObsidianColors.Amber,
    label: String = "准备度",
) {
    val clamped = percent.coerceIn(0, 100)
    val sweep by animateFloatAsState(
        targetValue = (clamped / 100f) * 270f,
        animationSpec = ObsidianMotion.standardTween(620),
        label = "gaugeSweep",
    )
    val activeColor by animateColorAsState(
        targetValue = accent,
        animationSpec = ObsidianMotion.standardTween(320),
        label = "gaugeColor",
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f + 2f
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            val startAngle = 135f

            // Track
            drawArc(
                color = Color.White.copy(alpha = 0.09f),
                startAngle = startAngle,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            // Soft outer glow under active arc
            if (sweep > 1f) {
                drawArc(
                    color = activeColor.copy(alpha = 0.25f),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx * 1.9f, cap = StrokeCap.Round),
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to activeColor.copy(alpha = 0.72f),
                        0.7f to activeColor,
                        1f to Color.White.copy(alpha = 0.92f),
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
                val endRad = Math.toRadians((startAngle + sweep).toDouble())
                val radius = arcSize.width / 2f
                val cx = this.size.width / 2f + cos(endRad).toFloat() * radius
                val cy = this.size.height / 2f + sin(endRad).toFloat() * radius
                drawCircle(
                    color = Color.White,
                    radius = strokePx * 0.42f,
                    center = Offset(cx, cy),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedCounterText(
                value = clamped,
                suffix = "%",
                color = activeColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = label,
                fontSize = 9.sp,
                color = ObsidianColors.TextMuted,
                maxLines = 1,
            )
        }
    }
}

/**
 * Lightweight GPU-friendly ambient radial glow backdrop cross-fading per tab accent.
 */
@Composable
fun ObsidianAmbientBackdrop(
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val glow by animateColorAsState(
        targetValue = accentColor,
        animationSpec = ObsidianMotion.standardTween(550),
        label = "ambientGlow",
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = ObsidianColors.Background)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.04f),
                radius = size.width * 0.85f,
            ),
            radius = size.width * 0.85f,
            center = Offset(size.width * 0.5f, size.height * 0.04f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.09f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.96f),
                radius = size.width * 0.7f,
            ),
            radius = size.width * 0.7f,
            center = Offset(size.width * 0.5f, size.height * 0.96f),
        )
    }
}
