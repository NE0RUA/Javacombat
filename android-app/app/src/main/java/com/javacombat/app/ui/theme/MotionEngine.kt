package com.javacombat.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Returns a live [LayerBackdrop] backed by AGSL RuntimeShader on Android 13+ (API 33+),
 * or `null` on older devices so callers automatically fall back without crashing.
 */
@Composable
fun rememberBlurBackdrop(
    backgroundColor: Color = ObsidianColors.Background,
): LayerBackdrop? {
    if (!isRuntimeShaderSupported()) return null
    return rememberLayerBackdrop(backgroundColor = backgroundColor)
}

/**
 * Reusable Miuix progressive-blur top overlay for custom compact headers
 * (MicroLessonScreen, TrialScreen) so scrolled content dissolves seamlessly
 * into the status bar & header without a hard horizontal clip edge.
 */
@Composable
fun ProgressiveBlurTopScrim(
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    overhang: Dp = 22.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val overhangPx = with(density) { overhang.toPx().roundToInt().coerceAtLeast(0) }
    val progressiveGradient = remember { ProgressiveBlur.Top.copy(startFraction = 0f, curve = 0.6f) }
    val scrimBrush = remember {
        Brush.verticalGradient(
            0f to ObsidianColors.Background.copy(alpha = 0.88f),
            0.38f to ObsidianColors.Background.copy(alpha = 0.62f),
            0.70f to ObsidianColors.Background.copy(alpha = 0.26f),
            0.90f to ObsidianColors.Background.copy(alpha = 0.06f),
            1f to Color.Transparent,
        )
    }

    SubcomposeLayout(modifier = modifier.fillMaxWidth()) { constraints ->
        val loose = constraints.copy(minHeight = 0)
        val fgPlaceables = subcompose("fg") {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }.map { it.measure(loose) }
        val width = constraints.constrainWidth(fgPlaceables.maxOfOrNull { it.width } ?: 0)
        val fgHeight = fgPlaceables.maxOfOrNull { it.height } ?: 0
        val bandHeight = fgHeight + overhangPx

        val bgPlaceables = subcompose("bg") {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (backdrop != null) {
                            Modifier.progressiveTextureBlur(
                                backdrop = backdrop,
                                shape = RectangleShape,
                                blurRadius = 28f,
                                gradient = progressiveGradient,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .background(scrimBrush),
            )
        }.map { it.measure(Constraints.fixed(width, bandHeight)) }

        layout(width, fgHeight) {
            bgPlaceables.forEach { it.placeRelative(0, 0) }
            fgPlaceables.forEach { it.placeRelative(0, 0) }
        }
    }
}

/**
 * Spring-damped tactile press feedback matching iOS/HyperOS 4 micro-interactions.
 */
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.955f,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.54f,
            stiffness = 480f,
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
 * Cascaded spring rise + scale + fade entrance for cards and major sections.
 */
fun Modifier.staggeredEntrance(
    index: Int,
    key: Any? = Unit,
): Modifier = composed {
    val progress = remember(key, index) { Animatable(0f) }
    val density = LocalDensity.current
    val slidePx = with(density) { 26.dp.toPx() }
    LaunchedEffect(key, index) {
        progress.snapTo(0f)
        delay((index.coerceIn(0, 6)) * 42L)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 290f),
        )
    }
    this.graphicsLayer {
        val p = progress.value.coerceIn(0f, 1.1f)
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - p) * slidePx
        val s = 0.94f + 0.06f * p
        scaleX = s
        scaleY = s
    }
}

/**
 * Subtle diagonal specular shimmer gliding across hero surfaces without extra layout passes.
 */
fun Modifier.shimmerSheen(
    enabled: Boolean = true,
    tint: Color = Color.White,
    durationMillis: Int = 3800,
): Modifier = composed {
    if (!enabled) return@composed this
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerShift",
    )
    this.drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        if (w > 0f && h > 0f) {
            val startX = w * shift
            val band = w * 0.42f
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, tint.copy(alpha = tint.alpha * 0.55f), Color.Transparent),
                    start = Offset(startX - band, 0f),
                    end = Offset(startX + band, h),
                ),
                blendMode = BlendMode.SrcAtop,
            )
        }
    }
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
    durationMillis: Int = 420,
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
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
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
                            listOf(color.copy(alpha = 0.78f), color, Color.White.copy(alpha = 0.55f)),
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
 * Glowing circular readiness gauge with spring-damped sweep angle, breathing halo pulse,
 * luminous endcap dot, and tabular percentage readout.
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
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 180f),
        label = "gaugeSweep",
    )
    val activeColor by animateColorAsState(
        targetValue = accent,
        animationSpec = ObsidianMotion.standardTween(320),
        label = "gaugeColor",
    )
    val pulseTransition = rememberInfiniteTransition(label = "gaugePulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.18f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "gaugeHalo",
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f + 3f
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
            if (sweep > 1f) {
                // Breathing outer halo under active arc
                drawArc(
                    color = activeColor.copy(alpha = pulse),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx * 2.1f, cap = StrokeCap.Round),
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to activeColor.copy(alpha = 0.72f),
                        0.7f to activeColor,
                        1f to Color.White.copy(alpha = 0.94f),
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
                    color = activeColor.copy(alpha = pulse * 1.4f),
                    radius = strokePx * 0.95f,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = Color.White,
                    radius = strokePx * 0.44f,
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
 * Breathing orbital aurora backdrop cross-fading per tab accent so both top progressive blur
 * and the HyperOS 4 bottom liquid-glass bar shimmer with live spatial depth.
 */
@Composable
fun ObsidianAmbientBackdrop(
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val glow by animateColorAsState(
        targetValue = accentColor,
        animationSpec = ObsidianMotion.standardTween(620),
        label = "ambientGlow",
    )
    val harmonic = remember(accentColor) {
        when (accentColor) {
            ObsidianColors.Blue -> ObsidianColors.Purple
            ObsidianColors.Sky -> ObsidianColors.Blue
            ObsidianColors.Green -> ObsidianColors.Sky
            ObsidianColors.Amber -> ObsidianColors.Pink
            else -> ObsidianColors.Sky
        }
    }
    val glowSecondary by animateColorAsState(
        targetValue = harmonic,
        animationSpec = ObsidianMotion.standardTween(720),
        label = "ambientSecondary",
    )
    val transition = rememberInfiniteTransition(label = "auroraOrbit")
    val phaseA by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbitA",
    )
    val phaseB by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 15000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbitB",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = ObsidianColors.Background)
        val topCenter = Offset(
            x = size.width * (0.48f + 0.20f * cos(phaseA)),
            y = size.height * (0.06f + 0.05f * sin(phaseA)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.24f), Color.Transparent),
                center = topCenter,
                radius = size.width * 0.90f,
            ),
            radius = size.width * 0.90f,
            center = topCenter,
        )

        val midCenter = Offset(
            x = size.width * (0.82f + 0.16f * sin(phaseB)),
            y = size.height * (0.48f + 0.12f * cos(phaseB)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowSecondary.copy(alpha = 0.14f), Color.Transparent),
                center = midCenter,
                radius = size.width * 0.78f,
            ),
            radius = size.width * 0.78f,
            center = midCenter,
        )

        val bottomCenter = Offset(
            x = size.width * (0.34f - 0.18f * cos(phaseB)),
            y = size.height * (0.94f - 0.04f * sin(phaseA)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.18f), Color.Transparent),
                center = bottomCenter,
                radius = size.width * 0.80f,
            ),
            radius = size.width * 0.80f,
            center = bottomCenter,
        )
    }
}
