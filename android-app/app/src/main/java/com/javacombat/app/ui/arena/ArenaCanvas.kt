package com.javacombat.app.ui.arena

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.javacombat.app.engine.ArenaEvent
import com.javacombat.app.model.ArenaLevel
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val size: Float,
    val color: Color,
    val gravity: Float,
    val isRect: Boolean = false,
)

private class SlashArc(
    val x: Float,
    val y: Float,
    val angleDeg: Float,
    var life: Float,
    val maxLife: Float,
    val color: Color,
    val radius: Float,
)

private class ShockRing(
    val x: Float,
    val y: Float,
    var life: Float,
    val maxLife: Float,
    val maxRadius: Float,
    val color: Color,
)

private class FloatingPopup(
    val x: Float,
    var y: Float,
    val text: String,
    val color: Int,
    var life: Float,
    val maxLife: Float,
)

private class Firefly(
    var x: Float,
    var y: Float,
    val r: Float,
    val phase: Float,
    val color: Color,
)

private class AfterImage(
    val x: Float,
    val y: Float,
    var alpha: Float,
)

private class ArenaRenderState {
    var startX = 0f
    var startY = 0f
    var renderX = 0f
    var renderY = 0f
    var targetX = 0f
    var targetY = 0f
    var moveT = 1f
    var squashTimer = 0f
    var afterImageCooldown = 0f
    var lungeX = 0f
    var lungeY = 0f
    var lungeLife = 0f
    var shakeTime = 0f
    var shakeMag = 0f
    var portalAngle = 0f
    var clock = 0f
    var lastEventSeq = -1
    var confettiFired = false
    var tileSize = 64f
    var originX = 0f
    var originY = 0f
    val particles = mutableListOf<Particle>()
    val slashes = mutableListOf<SlashArc>()
    val rings = mutableListOf<ShockRing>()
    val popups = mutableListOf<FloatingPopup>()
    val afterImages = mutableListOf<AfterImage>()
    val reusableGemPath = Path()
    val strokeWall = Stroke(width = 1.5f)
    val strokeFloor = Stroke(width = 1f)
    val strokeDoor = Stroke(width = 3f)
    val strokeHero = Stroke(width = 2.5f)
    val strokeGem = Stroke(width = 1.8f)
    val strokeBubble = Stroke(width = 1.5f)
    val strokePortalOuter = Stroke(width = 4.5f, cap = StrokeCap.Round)
    val strokePortalInner = Stroke(width = 3.2f, cap = StrokeCap.Round)
    val fireflies = List(14) { idx ->
        Firefly(
            x = Random.nextFloat(),
            y = Random.nextFloat(),
            r = 2f + Random.nextFloat() * 3f,
            phase = Random.nextFloat() * (2f * PI.toFloat()),
            color = when (idx % 3) {
                0 -> Color(0xFFFFD60A)
                1 -> Color(0xFF64D2FF)
                else -> Color(0xFF30D158)
            },
        )
    }

    fun resetToLevel(level: ArenaLevel) {
        val sx = level.grid.indexOfFirst { it.contains('S') }.let { row ->
            if (row >= 0) level.grid[row].indexOf('S') to row else 1 to 1
        }
        startX = sx.first.toFloat()
        startY = sx.second.toFloat()
        renderX = startX
        renderY = startY
        targetX = startX
        targetY = startY
        moveT = 1f
        lungeLife = 0f
        shakeTime = 0f
        confettiFired = false
        lastEventSeq = -1
        particles.clear()
        slashes.clear()
        rings.clear()
        popups.clear()
    }

    fun centerOf(gx: Float, gy: Float): Offset =
        Offset(originX + (gx + 0.5f) * tileSize, originY + (gy + 0.5f) * tileSize)

    fun spawnBurst(cx: Float, cy: Float, count: Int, colors: List<Color>, speed: Float = 150f, gravity: Float = 220f, isRect: Boolean = false) {
        repeat(count) { i ->
            val a = (2f * PI.toFloat() * i) / count + (Random.nextFloat() - 0.5f) * 0.45f
            val s = speed * (0.45f + Random.nextFloat() * 0.8f)
            particles.add(
                Particle(
                    x = cx,
                    y = cy,
                    vx = cos(a) * s,
                    vy = sin(a) * s - if (gravity > 0f) 45f else 0f,
                    life = 0f,
                    maxLife = 0.42f + Random.nextFloat() * 0.36f,
                    size = 4f + Random.nextFloat() * 4.5f,
                    color = colors[i % colors.size],
                    gravity = gravity,
                    isRect = isRect,
                ),
            )
        }
    }

    fun fireConfetti(cw: Float, ch: Float) {
        val colors = listOf(
            Color(0xFFFF9F0A), Color(0xFF64D2FF), Color(0xFF30D158),
            Color(0xFFFF375F), Color(0xFFBF5AF2), Color(0xFFFFD60A),
        )
        repeat(84) { i ->
            val originX = when (i % 3) {
                0 -> cw * (0.14f + Random.nextFloat() * 0.16f)
                1 -> cw * (0.42f + Random.nextFloat() * 0.16f)
                else -> cw * (0.70f + Random.nextFloat() * 0.16f)
            }
            particles.add(
                Particle(
                    x = originX,
                    y = ch * (0.12f + Random.nextFloat() * 0.18f),
                    vx = (Random.nextFloat() - 0.5f) * 320f,
                    vy = -150f - Random.nextFloat() * 170f,
                    life = 0f,
                    maxLife = 1.15f + Random.nextFloat() * 0.90f,
                    size = 6f + Random.nextFloat() * 5.5f,
                    color = colors[i % colors.size],
                    gravity = 300f,
                    isRect = i % 4 != 0,
                ),
            )
        }
        rings.add(ShockRing(cw * 0.5f, ch * 0.42f, 0f, 0.72f, cw * 0.52f, Color(0xFFFFD60A)))
        rings.add(ShockRing(cw * 0.5f, ch * 0.42f, 0f, 0.54f, cw * 0.34f, Color(0xFF64D2FF)))
        popups.add(FloatingPopup(cw / 2f, ch * 0.36f, "通关!", 0xFFFFD60A.toInt(), 0f, 1.45f))
    }

    fun applyEvent(event: ArenaEvent, seq: Int) {
        if (seq == lastEventSeq) return
        lastEventSeq = seq
        val c = centerOf(event.x.toFloat(), event.y.toFloat())
        when (event.type) {
            "spawn" -> {
                startX = event.x.toFloat(); startY = event.y.toFloat()
                renderX = startX; renderY = startY
                targetX = startX; targetY = startY
                moveT = 1f
                rings.add(ShockRing(c.x, c.y, 0f, 0.52f, tileSize * 0.95f, Color(0xFF64D2FF)))
                spawnBurst(c.x, c.y, 14, listOf(Color(0xFF64D2FF), Color(0xFFFF9F0A), Color.White), 105f, 0f)
            }
            "move" -> {
                startX = renderX; startY = renderY
                targetX = event.x.toFloat(); targetY = event.y.toFloat()
                moveT = 0f
            }
            "gem" -> {
                spawnBurst(c.x, c.y, 20, listOf(Color(0xFF64D2FF), Color(0xFFFFD60A), Color.White), 155f, 85f)
                rings.add(ShockRing(c.x, c.y, 0f, 0.48f, tileSize * 0.88f, Color(0xFF64D2FF)))
                popups.add(FloatingPopup(c.x, c.y - tileSize * 0.32f, "+1 宝石", 0xFF64D2FF.toInt(), 0f, 0.95f))
            }
            "attack", "kill" -> {
                val dx = event.x - renderX
                val dy = event.y - renderY
                val angle = atan2(if (dy == 0f) 0f else dy, if (dx == 0f) 1f else dx)
                lungeX = cos(angle) * tileSize * 0.38f
                lungeY = sin(angle) * tileSize * 0.38f
                lungeLife = 0.24f
                val isKill = event.type == "kill"
                slashes.add(
                    SlashArc(
                        x = c.x,
                        y = c.y,
                        angleDeg = Math.toDegrees(angle.toDouble()).toFloat(),
                        life = 0f,
                        maxLife = 0.30f,
                        color = if (isKill) Color(0xFFFFD60A) else Color(0xFF64D2FF),
                        radius = tileSize * 0.68f,
                    ),
                )
                spawnBurst(
                    c.x,
                    c.y,
                    if (isKill) 30 else 16,
                    if (isKill) listOf(Color(0xFFFF9F0A), Color(0xFFFF453A), Color(0xFFFFD60A), Color.White) else listOf(Color(0xFFFFD60A), Color.White),
                    if (isKill) 220f else 145f,
                    210f,
                )
                shakeTime = if (isKill) 0.28f else 0.14f
                shakeMag = if (isKill) 11f else 5.5f
                popups.add(
                    FloatingPopup(
                        c.x,
                        c.y - tileSize * 0.38f,
                        if (isKill) "KO!" else "-1",
                        (if (isKill) 0xFFFFD60A else 0xFFFF453A).toInt(),
                        0f,
                        0.9f,
                    ),
                )
                if (isKill) {
                    rings.add(ShockRing(c.x, c.y, 0f, 0.62f, tileSize * 1.15f, Color(0xFFFF9F0A)))
                    rings.add(ShockRing(c.x, c.y, 0f, 0.42f, tileSize * 0.72f, Color(0xFF64D2FF)))
                }
            }
            "unlock" -> {
                spawnBurst(c.x, c.y, 24, listOf(Color(0xFFFF9F0A), Color(0xFFFFD60A), Color.White), 175f, 220f, isRect = true)
                rings.add(ShockRing(c.x, c.y, 0f, 0.62f, tileSize * 1.05f, Color(0xFFFF9F0A)))
                rings.add(ShockRing(c.x, c.y, 0f, 0.44f, tileSize * 0.68f, Color(0xFFFFD60A)))
                shakeTime = 0.15f
                shakeMag = 5.5f
                popups.add(FloatingPopup(c.x, c.y - tileSize * 0.32f, "解锁!", 0xFFFFD60A.toInt(), 0f, 0.95f))
            }
            "summon" -> {
                val isIce = event.detail.lowercase().contains("ice") || event.detail.contains("冰")
                val aura = if (isIce) Color(0xFF64D2FF) else Color(0xFFFF453A)
                rings.add(ShockRing(c.x, c.y, 0f, 0.68f, tileSize * 1.32f, aura))
                rings.add(ShockRing(c.x, c.y, 0f, 0.46f, tileSize * 0.84f, Color.White))
                spawnBurst(c.x, c.y, 28, listOf(aura, Color(0xFFFFD60A), Color.White), 190f, 35f)
                popups.add(FloatingPopup(c.x, c.y - tileSize * 0.4f, if (isIce) "冰狼!" else "火龙!", if (isIce) 0xFF64D2FF.toInt() else 0xFFFF9F0A.toInt(), 0f, 1.05f))
            }
            "blocked" -> {
                shakeTime = 0.18f
                shakeMag = 8f
                popups.add(FloatingPopup(c.x, c.y - tileSize * 0.32f, "受阻!", 0xFFFF453A.toInt(), 0f, 0.85f))
            }
            "error" -> {
                shakeTime = 0.25f
                shakeMag = 10f
                popups.add(FloatingPopup(c.x, c.y - tileSize * 0.32f, "报错!", 0xFFFF453A.toInt(), 0f, 1.0f))
            }
        }
    }

    fun step(dt: Float) {
        clock += dt
        portalAngle = (portalAngle + dt * 110f) % 360f
        if (moveT < 1f) {
            val prevT = moveT
            moveT = (moveT + dt / 0.24f).coerceAtMost(1f)
            val eased = 1f - (1f - moveT).pow(3)
            renderX = startX + (targetX - startX) * eased
            renderY = startY + (targetY - startY) * eased
            afterImageCooldown -= dt
            if (afterImageCooldown <= 0f) {
                afterImages.add(AfterImage(renderX, renderY, 0.42f))
                if (afterImages.size > 5) afterImages.removeAt(0)
                afterImageCooldown = 0.045f
            }
            if (prevT < 1f && moveT >= 1f) {
                squashTimer = 0.16f
            }
        }
        if (squashTimer > 0f) squashTimer = (squashTimer - dt).coerceAtLeast(0f)
        if (lungeLife > 0f) lungeLife = (lungeLife - dt).coerceAtLeast(0f)
        if (shakeTime > 0f) shakeTime = (shakeTime - dt).coerceAtLeast(0f)

        val ai = afterImages.iterator()
        while (ai.hasNext()) {
            val img = ai.next()
            img.alpha -= dt * 2.2f
            if (img.alpha <= 0.02f) ai.remove()
        }
        val pi = particles.iterator()
        while (pi.hasNext()) {
            val p = pi.next()
            p.life += dt
            if (p.life >= p.maxLife) { pi.remove(); continue }
            p.vy += p.gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
        }
        val si = slashes.iterator()
        while (si.hasNext()) {
            val s = si.next()
            s.life += dt
            if (s.life >= s.maxLife) si.remove()
        }
        val ri = rings.iterator()
        while (ri.hasNext()) {
            val r = ri.next()
            r.life += dt
            if (r.life >= r.maxLife) ri.remove()
        }
        val popi = popups.iterator()
        while (popi.hasNext()) {
            val pop = popi.next()
            pop.life += dt
            pop.y -= dt * 38f
            if (pop.life >= pop.maxLife) popi.remove()
        }
    }
}

@Composable
fun ArenaCanvas(
    level: ArenaLevel,
    collectedGems: Set<String>,
    openedDoors: Set<String>,
    defeatedEnemies: Set<String>,
    enemiesHp: Map<String, Int>,
    speech: String,
    activeEvent: ArenaEvent?,
    eventSeq: Int,
    passed: Boolean,
    modifier: Modifier = Modifier,
) {
    val state = remember(level.id) {
        ArenaRenderState().apply { resetToLevel(level) }
    }
    var frameTick by remember { mutableLongStateOf(0L) }
    val lifecycleOwner = LocalLifecycleOwner.current

    val textPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    LaunchedEffect(level.id) {
        state.resetToLevel(level)
    }

    LaunchedEffect(eventSeq, activeEvent) {
        if (activeEvent != null) state.applyEvent(activeEvent, eventSeq)
    }

    LaunchedEffect(level.id, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { nanos ->
                    val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    lastNanos = nanos
                    state.step(dt)
                    frameTick = nanos
                }
            }
        }
    }

    var cachedSize = remember { Size.Zero }
    var cachedBgBrush = remember {
        Brush.radialGradient(listOf(Color(0xFF151C33), Color(0xFF070912)))
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Subscribe to frameTick for 60/120fps invalidation while STARTED
        @Suppress("UNUSED_EXPRESSION")
        frameTick

        val cw = size.width
        val ch = size.height
        val rows = level.grid.size.coerceAtLeast(1)
        val cols = level.grid.maxOfOrNull { it.length }?.coerceAtLeast(1) ?: 1

        val pad = 16f
        val tile = min((cw - pad * 2) / cols, (ch - pad * 2) / rows).coerceAtLeast(28f)
        state.tileSize = tile
        state.originX = (cw - cols * tile) / 2f
        state.originY = (ch - rows * tile) / 2f + 6f

        if (passed && !state.confettiFired) {
            state.confettiFired = true
            state.fireConfetti(cw, ch)
        }

        if (size != cachedSize) {
            cachedSize = size
            cachedBgBrush = Brush.radialGradient(
                colors = listOf(Color(0xFF151C33), Color(0xFF070912)),
                center = Offset(cw * 0.5f, ch * 0.45f),
                radius = maxOf(cw, ch) * 0.72f,
            )
        }

        // Background obsidian chamber gradient (size-cached)
        drawRect(brush = cachedBgBrush)

        // Ambient fireflies
        state.fireflies.forEach { f ->
            val alpha = 0.16f + 0.18f * (0.5f + 0.5f * sin(state.clock * 1.8f + f.phase))
            val fx = f.x * cw + sin(state.clock * 0.6f + f.phase) * 14f
            val fy = f.y * ch + cos(state.clock * 0.7f + f.phase) * 10f
            drawCircle(f.color.copy(alpha = alpha), radius = f.r, center = Offset(fx, fy))
        }

        val shakeDx = if (state.shakeTime > 0f) (sin(state.clock * 65f) * state.shakeMag * (state.shakeTime / 0.25f).coerceIn(0f, 1f)) else 0f
        val shakeDy = if (state.shakeTime > 0f) (cos(state.clock * 55f) * state.shakeMag * 0.6f * (state.shakeTime / 0.25f).coerceIn(0f, 1f)) else 0f

        translate(left = shakeDx, top = shakeDy) {
            // Draw grid tiles
            for (y in 0 until rows) {
                val row = level.grid[y]
                for (x in 0 until cols) {
                    val c = if (x < row.length) row[x] else '#'
                    val tx = state.originX + x * tile
                    val ty = state.originY + y * tile
                    val k = "$x,$y"

                    if (c == '#') {
                        drawRoundRect(
                            color = Color(0xFF1A1F30),
                            topLeft = Offset(tx + 2f, ty + 2f),
                            size = Size(tile - 4f, tile - 4f),
                            cornerRadius = CornerRadius(tile * 0.16f, tile * 0.16f),
                        )
                        drawRoundRect(
                            color = Color(0xFF283049),
                            topLeft = Offset(tx + 2f, ty + 2f),
                            size = Size(tile - 4f, (tile - 4f) * 0.42f),
                            cornerRadius = CornerRadius(tile * 0.16f, tile * 0.16f),
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.08f),
                            topLeft = Offset(tx + 2f, ty + 2f),
                            size = Size(tile - 4f, tile - 4f),
                            cornerRadius = CornerRadius(tile * 0.16f, tile * 0.16f),
                            style = state.strokeWall,
                        )
                    } else {
                        val floorColor = if ((x + y) % 2 == 0) Color(0xFF0E1322) else Color(0xFF11182A)
                        drawRoundRect(
                            color = floorColor,
                            topLeft = Offset(tx + 1.5f, ty + 1.5f),
                            size = Size(tile - 3f, tile - 3f),
                            cornerRadius = CornerRadius(tile * 0.12f, tile * 0.12f),
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.04f),
                            topLeft = Offset(tx + 1.5f, ty + 1.5f),
                            size = Size(tile - 3f, tile - 3f),
                            cornerRadius = CornerRadius(tile * 0.12f, tile * 0.12f),
                            style = state.strokeFloor,
                        )
                    }

                    // Goal Portal
                    if (c == 'G') {
                        val center = Offset(tx + tile / 2f, ty + tile / 2f)
                        drawCircle(
                            color = Color(0x33FF9F0A),
                            radius = tile * 0.50f,
                            center = center,
                        )
                        rotate(degrees = state.portalAngle, pivot = center) {
                            drawArc(
                                color = Color(0xFFFFD60A),
                                startAngle = 0f,
                                sweepAngle = 220f,
                                useCenter = false,
                                topLeft = Offset(center.x - tile * 0.30f, center.y - tile * 0.30f),
                                size = Size(tile * 0.60f, tile * 0.60f),
                                style = state.strokePortalOuter,
                            )
                        }
                        rotate(degrees = -state.portalAngle * 1.4f, pivot = center) {
                            drawArc(
                                color = Color(0xFF64D2FF),
                                startAngle = 60f,
                                sweepAngle = 190f,
                                useCenter = false,
                                topLeft = Offset(center.x - tile * 0.18f, center.y - tile * 0.18f),
                                size = Size(tile * 0.36f, tile * 0.36f),
                                style = state.strokePortalInner,
                            )
                        }
                    }

                    // Gems (zero-allocation reusable Path)
                    if (c == '*' && !collectedGems.contains(k)) {
                        val floatY = sin(state.clock * 4f + x) * tile * 0.06f
                        val cx = tx + tile / 2f
                        val cy = ty + tile / 2f + floatY
                        val r = tile * 0.24f
                        val gemPath = state.reusableGemPath.apply {
                            reset()
                            moveTo(cx, cy - r)
                            lineTo(cx + r * 0.85f, cy)
                            lineTo(cx, cy + r)
                            lineTo(cx - r * 0.85f, cy)
                            close()
                        }
                        val pulse = 1.45f + 0.25f * sin(state.clock * 4.5f + y)
                        drawCircle(Color(0x3B64D2FF), radius = r * pulse, center = Offset(cx, cy))
                        drawPath(gemPath, color = Color(0xFF64D2FF))
                        drawPath(gemPath, color = Color.White.copy(alpha = 0.78f), style = state.strokeGem)
                    }
                }
            }

            // Locked Doors
            for (d in level.doors) {
                val k = "${d.x},${d.y}"
                if (openedDoors.contains(k)) continue
                val tx = state.originX + d.x * tile
                val ty = state.originY + d.y * tile
                drawRoundRect(
                    color = Color(0xFF5A3712),
                    topLeft = Offset(tx + tile * 0.10f, ty + tile * 0.10f),
                    size = Size(tile * 0.80f, tile * 0.80f),
                    cornerRadius = CornerRadius(tile * 0.14f, tile * 0.14f),
                )
                drawRoundRect(
                    color = Color(0xFFFF9F0A),
                    topLeft = Offset(tx + tile * 0.10f, ty + tile * 0.10f),
                    size = Size(tile * 0.80f, tile * 0.80f),
                    cornerRadius = CornerRadius(tile * 0.14f, tile * 0.14f),
                    style = state.strokeDoor,
                )
                textPaint.color = android.graphics.Color.parseColor("#FFD60A")
                textPaint.textSize = tile * 0.23f
                drawContext.canvas.nativeCanvas.drawText("${d.code}", tx + tile / 2f, ty + tile * 0.58f, textPaint)
            }

            // Enemies
            for (e in level.enemies) {
                val k = "${e.x},${e.y}"
                if (defeatedEnemies.contains(k)) continue
                val cx = state.originX + (e.x + 0.5f) * tile
                val cy = state.originY + (e.y + 0.5f) * tile
                val bob = sin(state.clock * 4.5f + e.x) * 3f
                val enemyColor = when (e.kind) {
                    "boss" -> Color(0xFFFF453A)
                    "knight" -> Color(0xFFBF5AF2)
                    "golem" -> Color(0xFF8E8E93)
                    else -> Color(0xFF30D158)
                }
                drawCircle(enemyColor.copy(alpha = 0.28f), radius = tile * 0.40f, center = Offset(cx, cy + bob))
                drawCircle(enemyColor, radius = tile * 0.29f, center = Offset(cx, cy + bob))
                // Eyes
                drawCircle(Color.White, radius = tile * 0.06f, center = Offset(cx - tile * 0.10f, cy - tile * 0.04f + bob))
                drawCircle(Color.White, radius = tile * 0.06f, center = Offset(cx + tile * 0.10f, cy - tile * 0.04f + bob))
                drawCircle(Color.Black, radius = tile * 0.03f, center = Offset(cx - tile * 0.10f, cy - tile * 0.04f + bob))
                drawCircle(Color.Black, radius = tile * 0.03f, center = Offset(cx + tile * 0.10f, cy - tile * 0.04f + bob))

                // HP bar above enemy
                val curHp = (enemiesHp[k] ?: e.hp).coerceAtLeast(0)
                val barW = tile * 0.62f
                val barH = 6f
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.65f),
                    topLeft = Offset(cx - barW / 2f, cy - tile * 0.44f),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(3f, 3f),
                )
                drawRoundRect(
                    color = Color(0xFFFF453A),
                    topLeft = Offset(cx - barW / 2f, cy - tile * 0.44f),
                    size = Size(barW * (curHp.toFloat() / e.hp.coerceAtLeast(1)), barH),
                    cornerRadius = CornerRadius(3f, 3f),
                )
            }

            // Motion afterimages behind hero
            state.afterImages.forEach { img ->
                val ac = Offset(state.originX + (img.x + 0.5f) * tile, state.originY + (img.y + 0.5f) * tile)
                drawCircle(
                    color = Color(0xFF64D2FF).copy(alpha = img.alpha * 0.55f),
                    radius = tile * 0.24f,
                    center = ac,
                )
            }

            // Hero with parabolic hop arc, lunge offset & landing squash-stretch
            val hopArc = if (state.moveT < 1f) -sin(state.moveT * PI.toFloat()) * tile * 0.34f else 0f
            val lungeFactor = if (state.lungeLife > 0f) sin((state.lungeLife / 0.24f) * PI.toFloat()) else 0f
            val squash = if (state.squashTimer > 0f) sin((state.squashTimer / 0.16f) * PI.toFloat()) * 0.16f else 0f
            val heroScaleX = 1f + squash
            val heroScaleY = 1f - squash
            val heroCenter = Offset(
                state.originX + (state.renderX + 0.5f) * tile + state.lungeX * lungeFactor,
                state.originY + (state.renderY + 0.5f) * tile + state.lungeY * lungeFactor + hopArc,
            )
            val groundY = state.originY + (state.renderY + 0.78f) * tile
            drawOval(
                color = Color.Black.copy(alpha = 0.45f),
                topLeft = Offset(heroCenter.x - tile * 0.24f, groundY - 4f),
                size = Size(tile * 0.48f, tile * 0.14f),
            )
            // Outer energy aura
            drawCircle(
                color = Color(0x2A0A84FF),
                radius = tile * 0.44f,
                center = heroCenter,
            )
            scale(scaleX = heroScaleX, scaleY = heroScaleY, pivot = heroCenter) {
                // Hero body (obsidian knight medallion + golden visor)
                drawCircle(Color(0xFF0A84FF), radius = tile * 0.29f, center = heroCenter)
                drawCircle(Color.White.copy(alpha = 0.35f), radius = tile * 0.29f, center = heroCenter, style = state.strokeHero)
                drawRoundRect(
                    color = Color(0xFFFFD60A),
                    topLeft = Offset(heroCenter.x - tile * 0.15f, heroCenter.y - tile * 0.08f),
                    size = Size(tile * 0.30f, tile * 0.11f),
                    cornerRadius = CornerRadius(6f, 6f),
                )
                // Tiny glowing eyes inside visor
                drawCircle(Color(0xFF05060B), radius = tile * 0.032f, center = Offset(heroCenter.x - tile * 0.06f, heroCenter.y - tile * 0.025f))
                drawCircle(Color(0xFF05060B), radius = tile * 0.032f, center = Offset(heroCenter.x + tile * 0.06f, heroCenter.y - tile * 0.025f))
            }

            // Speech bubble above hero
            if (speech.isNotBlank()) {
                val displaySpeech = if (speech.length > 16) speech.take(15) + "…" else speech
                textPaint.textSize = 26f
                val bubbleW = (textPaint.measureText(displaySpeech) + 28f).coerceAtLeast(86f)
                val bx = (heroCenter.x - bubbleW / 2f).coerceIn(8f, cw - bubbleW - 8f)
                val by = (heroCenter.y - tile * 0.85f).coerceAtLeast(8f)
                drawRoundRect(
                    color = Color(0xE6161B2E),
                    topLeft = Offset(bx, by),
                    size = Size(bubbleW, 42f),
                    cornerRadius = CornerRadius(14f, 14f),
                )
                drawRoundRect(
                    color = Color(0x88FF9F0A),
                    topLeft = Offset(bx, by),
                    size = Size(bubbleW, 42f),
                    cornerRadius = CornerRadius(14f, 14f),
                    style = Stroke(width = 1.5f),
                )
                textPaint.color = android.graphics.Color.WHITE
                drawContext.canvas.nativeCanvas.drawText(displaySpeech, bx + bubbleW / 2f, by + 29f, textPaint)
            }

            // Shock rings
            state.rings.forEach { r ->
                val p = r.life / r.maxLife
                drawCircle(
                    color = r.color.copy(alpha = (1f - p).coerceIn(0f, 1f)),
                    radius = r.maxRadius * p,
                    center = Offset(r.x, r.y),
                    style = Stroke(width = (6f * (1f - p)).coerceAtLeast(1.5f)),
                )
            }

            // Sword Slash arcs
            state.slashes.forEach { s ->
                val p = s.life / s.maxLife
                rotate(degrees = s.angleDeg, pivot = Offset(s.x, s.y)) {
                    drawArc(
                        color = s.color.copy(alpha = (1f - p).coerceIn(0f, 1f)),
                        startAngle = -65f,
                        sweepAngle = 130f,
                        useCenter = false,
                        topLeft = Offset(s.x - s.radius, s.y - s.radius),
                        size = Size(s.radius * 2f, s.radius * 2f),
                        style = Stroke(width = (12f * (1f - p)).coerceAtLeast(2f), cap = StrokeCap.Round),
                    )
                }
            }

            // Particles & Confetti
            state.particles.forEach { p ->
                val alpha = (1f - p.life / p.maxLife).coerceIn(0f, 1f)
                if (p.isRect) {
                    drawRect(
                        color = p.color.copy(alpha = alpha),
                        topLeft = Offset(p.x - p.size / 2f, p.y - p.size / 2f),
                        size = Size(p.size, p.size * 0.65f),
                    )
                } else {
                    drawCircle(color = p.color.copy(alpha = alpha), radius = p.size * 0.65f, center = Offset(p.x, p.y))
                }
            }

            // Floating popups
            state.popups.forEach { pop ->
                val alpha = ((1f - pop.life / pop.maxLife) * 255f).toInt().coerceIn(0, 255)
                textPaint.color = (pop.color and 0x00FFFFFF) or (alpha shl 24)
                textPaint.textSize = 32f
                drawContext.canvas.nativeCanvas.drawText(pop.text, pop.x, pop.y, textPaint)
            }
        }
    }
}
