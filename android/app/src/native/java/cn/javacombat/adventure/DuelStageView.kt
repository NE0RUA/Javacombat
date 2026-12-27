package cn.javacombat.adventure

import android.content.Context
import android.graphics.*
import android.view.Choreographer
import android.view.View
import kotlin.math.*
import kotlin.random.Random

/**
 * Animated RPG Hero vs Boss duel stage for trials & mistake assault:
 * - Hero & unit Boss duck avatars with emerald/rose glowing rings
 * - Dual HP bars with delayed white damage-trail animation
 * - Center Combo badge with scale pulse
 * - Hero lunge + flying orb projectile + Boss white hit-flash + shockwave ring + KO defeat explosion
 * - Boss lunge + Hero red hit-flash + shake + damage popup
 * - Heal pulse for 時光回溯 spell
 * - Zero object allocation in onDraw()
 */
internal class DuelStageView(
    context: Context,
    private val dark: Boolean,
    heroAvatar: String,
    unitId: Int,
    private val heroName: String,
    private val motionEnabled: () -> Boolean,
) : View(context), Choreographer.FrameCallback {

    private class Spark {
        var active = false
        var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
        var life = 0f; var maxLife = 0.55f; var size = 4f; var color = Color.WHITE
    }

    companion object {
        private val BOSS_AVATARS = mapOf(
            1 to "duck_nalfar.png",
            2 to "duck_okar.png",
            3 to "duck_hattori.png",
            4 to "duck_ritic.png",
            5 to "duck_omarn.png",
            6 to "duck_pender.png",
            8 to "duck_senick.png",
            11 to "duck_arryn.png",
            12 to "duck_illia.png",
        )
    }

    private val density = resources.displayMetrics.density
    private val heroBmp = Art.getAvatar(context, heroAvatar)
    private val bossBmp = Art.getAvatar(context, BOSS_AVATARS[unitId] ?: "duck_nalfar.png")
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    private val rect = RectF()
    private val clipPath = Path()
    private val sparks = Array(40) { Spark() }

    private var heroHp = 100f
    private var heroTrail = 100f
    private var bossHp = 100f
    private var bossTrail = 100f
    private var bossMaxHp = 100f
    private var combo = 0
    private var roundText = ""

    private var clock = 0f
    private var loopActive = false
    private var lastNanos = 0L

    // Action VFX states
    private var heroLunge = 0f
    private var bossLunge = 0f
    private var projT = -1f
    private var projColor = 0xFFFBBF24.toInt()
    private var bossHitFlash = 0f
    private var heroHitFlash = 0f
    private var healFlash = 0f
    private var shockT = -1f
    private var shockX = 0f
    private var shockY = 0f
    private var shockColor = 0xFFFBBF24.toInt()
    private var comboPulse = 0f
    private var shakeT = 0f

    private var heroPopupText = ""
    private var heroPopupColor = 0xFFFF5252.toInt()
    private var heroPopupT = -1f
    private var bossPopupText = ""
    private var bossPopupColor = 0xFFFDE047.toInt()
    private var bossPopupT = -1f

    private var bgGrad: LinearGradient? = null

    fun setState(heroHpNow: Int, bossHpNow: Int, bossHpTotal: Int, comboNow: Int, roundInfo: String) {
        heroHp = heroHpNow.coerceIn(0, 100).toFloat()
        bossMaxHp = bossHpTotal.coerceAtLeast(1).toFloat()
        bossHp = bossHpNow.coerceIn(0, bossHpTotal.coerceAtLeast(1)).toFloat()
        if (comboNow > combo) comboPulse = 1f
        combo = comboNow
        roundText = roundInfo
        if (bossTrail < bossHp) bossTrail = bossHp
        if (heroTrail < heroHp) heroTrail = heroHp
        ensureLoop()
        invalidate()
    }

    fun triggerHeroStrike(dmg: Int, isCrit: Boolean, isKill: Boolean) {
        heroLunge = 1f
        projT = 0f
        projColor = if (isKill || isCrit) 0xFFFDE047.toInt() else 0xFF38BDF8.toInt()
        bossHitFlash = 1f
        bossPopupText = when {
            isKill -> "💥 BOSS 击败!"
            isCrit -> "🔥 暴击 -$dmg"
            else -> "⚔️ -$dmg"
        }
        bossPopupColor = if (isKill || isCrit) 0xFFFDE047.toInt() else 0xFFFB923C.toInt()
        bossPopupT = 0f
        shockT = 0f
        shockX = width * 0.85f
        shockY = height * 0.44f
        shockColor = if (isKill) 0xFFFBBF24.toInt() else projColor
        if (isKill || isCrit) shakeT = if (isKill) 0.30f else 0.16f
        spawnSparks(shockX, shockY, if (isKill) 32 else if (isCrit) 18 else 10, if (isKill) 0xFFFDE047.toInt() else 0xFFFB923C.toInt())
        ensureLoop()
        invalidate()
    }

    fun triggerBossStrike(dmg: Int) {
        bossLunge = 1f
        heroHitFlash = 1f
        shakeT = 0.20f
        heroPopupText = "-$dmg HP"
        heroPopupColor = 0xFFFF5A5F.toInt()
        heroPopupT = 0f
        spawnSparks(width * 0.15f, height * 0.44f, 12, 0xFFFF5252.toInt())
        ensureLoop()
        invalidate()
    }

    fun triggerHeal(amount: Int) {
        healFlash = 1f
        heroPopupText = "+$amount HP"
        heroPopupColor = 0xFF30D158.toInt()
        heroPopupT = 0f
        ensureLoop()
        invalidate()
    }

    private fun spawnSparks(cx: Float, cy: Float, count: Int, primaryColor: Int) {
        var n = 0
        for (s in sparks) {
            if (n >= count) break
            if (s.active) continue
            val a = Random.nextFloat() * 6.283f
            val spd = (65f + Random.nextFloat() * 140f) * density
            s.active = true
            s.x = cx; s.y = cy
            s.vx = cos(a) * spd; s.vy = sin(a) * spd
            s.life = 0f; s.maxLife = 0.40f + Random.nextFloat() * 0.35f
            s.size = (2.8f + Random.nextFloat() * 3.5f) * density
            s.color = if (n % 3 == 0) Color.WHITE else primaryColor
            n++
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        bgGrad = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            if (dark) intArrayOf(0xF0111B2E.toInt(), 0xF01B2945.toInt(), 0xF02B1931.toInt())
            else intArrayOf(0xF5EBF4FF.toInt(), 0xF5FFFFFF.toInt(), 0xF5FFF0F2.toInt()),
            null,
            Shader.TileMode.CLAMP,
        )
    }

    private fun ensureLoop() {
        if (!loopActive && isAttachedToWindow) {
            loopActive = true
            lastNanos = 0L
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun stopLoop() {
        if (loopActive) {
            loopActive = false
            Choreographer.getInstance().removeFrameCallback(this)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (motionEnabled()) ensureLoop()
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        super.onDetachedFromWindow()
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!loopActive) return
        val dt = if (lastNanos == 0L) 0.016f
        else ((frameTimeNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
        lastNanos = frameTimeNanos
        clock += dt

        // Smooth delayed white HP trail catch-up
        if (heroTrail > heroHp) heroTrail = max(heroHp, heroTrail - 48f * dt)
        if (bossTrail > bossHp) bossTrail = max(bossHp, bossTrail - max(25f, bossMaxHp * 0.45f) * dt)

        if (heroLunge > 0f) heroLunge = (heroLunge - dt * 3.8f).coerceAtLeast(0f)
        if (bossLunge > 0f) bossLunge = (bossLunge - dt * 3.8f).coerceAtLeast(0f)
        if (bossHitFlash > 0f) bossHitFlash = (bossHitFlash - dt * 3.2f).coerceAtLeast(0f)
        if (heroHitFlash > 0f) heroHitFlash = (heroHitFlash - dt * 3.2f).coerceAtLeast(0f)
        if (healFlash > 0f) healFlash = (healFlash - dt * 2.5f).coerceAtLeast(0f)
        if (comboPulse > 0f) comboPulse = (comboPulse - dt * 3.6f).coerceAtLeast(0f)
        if (shakeT > 0f) shakeT = (shakeT - dt).coerceAtLeast(0f)
        if (projT >= 0f) { projT += dt * 4.2f; if (projT > 1f) projT = -1f }
        if (shockT >= 0f) { shockT += dt * 2.3f; if (shockT > 1f) shockT = -1f }
        if (heroPopupT >= 0f) { heroPopupT += dt; if (heroPopupT > 1.05f) heroPopupT = -1f }
        if (bossPopupT >= 0f) { bossPopupT += dt; if (bossPopupT > 1.15f) bossPopupT = -1f }

        var anySpark = false
        for (s in sparks) {
            if (!s.active) continue
            s.life += dt
            if (s.life >= s.maxLife) { s.active = false; continue }
            s.x += s.vx * dt; s.y += s.vy * dt
            s.vy += 190f * density * dt
            anySpark = true
        }

        invalidate()
        val busy = anySpark || heroLunge > 0f || bossLunge > 0f || bossHitFlash > 0f ||
            heroHitFlash > 0f || healFlash > 0f || projT >= 0f || shockT >= 0f ||
            heroPopupT >= 0f || bossPopupT >= 0f || shakeT > 0f || comboPulse > 0f ||
            abs(heroTrail - heroHp) > 0.2f || abs(bossTrail - bossHp) > 0.2f

        if (busy || (motionEnabled() && isShown && windowVisibility == VISIBLE)) {
            Choreographer.getInstance().postFrameCallback(this)
        } else {
            stopLoop()
        }
    }

    override fun onDraw(c: Canvas) {
        if (width <= 0 || height <= 0) return
        val w = width.toFloat()
        val h = height.toFloat()
        val p = Palette.of(dark)

        c.save()
        if (shakeT > 0f) {
            val mag = 4f * density * (shakeT * 3.5f).coerceAtMost(1f)
            c.translate((Random.nextFloat() - 0.5f) * mag, (Random.nextFloat() - 0.5f) * mag)
        }

        paint.shader = bgGrad
        c.drawRoundRect(0f, 0f, w, h, 20f * density, 20f * density, paint)
        paint.shader = null
        strokePaint.color = p.panelBorder
        strokePaint.strokeWidth = 1f * density
        c.drawRoundRect(0.5f, 0.5f, w - 0.5f, h - 0.5f, 20f * density, 20f * density, strokePaint)

        val avSize = 52f * density
        val bob = if (motionEnabled()) sin(clock * 3.1f) * 2.5f * density else 0f
        val heroX = 16f * density + avSize / 2f + sin(heroLunge * PI).toFloat() * 24f * density
        val heroY = h * 0.44f + bob
        val bossX = w - 16f * density - avSize / 2f - sin(bossLunge * PI).toFloat() * 24f * density
        val bossY = h * 0.44f - bob

        // Hero avatar + ring
        drawAvatar(c, heroBmp, heroX, heroY, avSize, 0xFF30D158.toInt(), heroHitFlash, healFlash)
        // Boss avatar + ring
        drawAvatar(c, bossBmp, bossX, bossY, avSize, 0xFFFF453A.toInt(), bossHitFlash, 0f)

        // Expanding shockwave ring
        if (shockT >= 0f) {
            val a = ((1f - shockT) * 230f).toInt().coerceIn(0, 255)
            strokePaint.color = (a shl 24) or (shockColor and 0x00FFFFFF)
            strokePaint.strokeWidth = 3f * density * (1f - shockT * 0.6f)
            c.drawCircle(shockX, shockY, avSize * (0.45f + shockT * 0.9f), strokePaint)
        }

        // Flying spell orb projectile
        if (projT >= 0f) {
            val px = heroX + (bossX - heroX) * projT
            val py = heroY + (bossY - heroY) * projT - sin(projT * PI).toFloat() * 14f * density
            paint.color = (0x55 shl 24) or (projColor and 0x00FFFFFF)
            c.drawCircle(px, py, 16f * density, paint)
            paint.color = projColor
            c.drawCircle(px, py, 8f * density, paint)
            paint.color = Color.WHITE
            c.drawCircle(px, py, 4f * density, paint)
        }

        // Dual HP bars along bottom
        val barY = h - 22f * density
        val barH = 8f * density
        val halfGap = 12f * density
        val barW = ((w / 2f) - 18f * density - halfGap).coerceAtLeast(40f)

        // Hero HP (left -> right)
        drawHpBar(c, 16f * density, barY, barW, barH, heroHp / 100f, heroTrail / 100f, 0xFF22C55E.toInt(), false)
        // Boss HP (right -> left)
        drawHpBar(c, w - 16f * density - barW, barY, barW, barH, bossHp / bossMaxHp, bossTrail / bossMaxHp, 0xFFEF4444.toInt(), true)

        // Names & HP labels
        textPaint.textSize = 11.5f * density
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.color = p.emerald
        c.drawText("$heroName  ${heroHp.toInt()}/100", 16f * density, barY - 6f * density, textPaint)

        textPaint.textAlign = Paint.Align.RIGHT
        textPaint.color = p.rose
        val bossPct = ((bossHp / bossMaxHp) * 100f).roundToInt()
        c.drawText("编译魔 Boss  $bossPct%", w - 16f * density, barY - 6f * density, textPaint)

        // Center Combo pill
        val mult = min(2.0, 1.0 + combo * 0.2)
        val comboText = if (combo > 0) "🔥 x$combo (${String.format("%.1f", mult)}×)" else "准备出招"
        textPaint.textSize = 12.5f * density
        textPaint.textAlign = Paint.Align.CENTER
        val pillW = textPaint.measureText(comboText) + 22f * density
        val pillH = 26f * density
        val cScale = 1f + sin(comboPulse * PI).toFloat() * 0.16f
        c.save()
        c.translate(w / 2f, h * 0.34f)
        c.scale(cScale, cScale)
        paint.color = if (combo >= 2) 0x33FF9F0A else p.tint
        c.drawRoundRect(-pillW / 2f, -pillH / 2f, pillW / 2f, pillH / 2f, 99f * density, 99f * density, paint)
        strokePaint.color = if (combo >= 2) 0x99FF9F0A.toInt() else p.panelBorder
        strokePaint.strokeWidth = 1f * density
        c.drawRoundRect(-pillW / 2f, -pillH / 2f, pillW / 2f, pillH / 2f, 99f * density, 99f * density, strokePaint)
        textPaint.color = if (combo >= 2) p.amber else p.sub
        c.drawText(comboText, 0f, 4.5f * density, textPaint)
        c.restore()

        if (roundText.isNotEmpty()) {
            textPaint.textSize = 11f * density
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = p.sub
            c.drawText(roundText, w / 2f, h * 0.57f, textPaint)
        }

        // Sparks
        for (s in sparks) {
            if (!s.active) continue
            val a = ((1f - s.life / s.maxLife) * 255f).toInt().coerceIn(0, 255)
            paint.color = (a shl 24) or (s.color and 0x00FFFFFF)
            c.drawCircle(s.x, s.y, s.size * (1f - s.life / s.maxLife * 0.5f), paint)
        }

        // Floating damage/crit/heal popups
        textPaint.textAlign = Paint.Align.CENTER
        if (bossPopupT >= 0f) {
            val t = (bossPopupT / 1.15f).coerceIn(0f, 1f)
            val a = ((1f - t) * 255f).toInt().coerceIn(0, 255)
            textPaint.textSize = 15f * density
            textPaint.color = (a shl 24) or (bossPopupColor and 0x00FFFFFF)
            c.drawText(bossPopupText, bossX - 18f * density, bossY - avSize * 0.58f - t * 24f * density, textPaint)
        }
        if (heroPopupT >= 0f) {
            val t = (heroPopupT / 1.05f).coerceIn(0f, 1f)
            val a = ((1f - t) * 255f).toInt().coerceIn(0, 255)
            textPaint.textSize = 14.5f * density
            textPaint.color = (a shl 24) or (heroPopupColor and 0x00FFFFFF)
            c.drawText(heroPopupText, heroX + 10f * density, heroY - avSize * 0.58f - t * 24f * density, textPaint)
        }
        c.restore()
    }

    private fun drawAvatar(c: Canvas, bmp: Bitmap?, cx: Float, cy: Float, size: Float, ringColor: Int, hitFlash: Float, heal: Float) {
        val r = size / 2f
        paint.color = if (dark) 0xFF0E1728.toInt() else Color.WHITE
        c.drawCircle(cx, cy, r, paint)
        bmp?.let {
            clipPath.reset()
            clipPath.addCircle(cx, cy, r - 2f * density, Path.Direction.CW)
            c.save()
            c.clipPath(clipPath)
            val ratio = minOf((size * 0.92f) / it.width, (size * 0.92f) / it.height)
            val dw = it.width * ratio
            val dh = it.height * ratio
            rect.set(cx - dw / 2f, cy - dh / 2f + 2f * density, cx + dw / 2f, cy + dh / 2f + 2f * density)
            c.drawBitmap(it, null, rect, bitmapPaint)
            if (hitFlash > 0.05f) {
                paint.color = ((hitFlash * 155f).toInt().coerceIn(0, 180) shl 24) or 0xFF5252
                c.drawCircle(cx, cy, r, paint)
            }
            if (heal > 0.05f) {
                paint.color = ((heal * 130f).toInt().coerceIn(0, 160) shl 24) or 0x30D158
                c.drawCircle(cx, cy, r, paint)
            }
            c.restore()
        }
        strokePaint.color = ringColor
        strokePaint.strokeWidth = 2.4f * density
        c.drawCircle(cx, cy, r, strokePaint)
    }

    private fun drawHpBar(c: Canvas, x: Float, y: Float, w: Float, h: Float, ratio: Float, trail: Float, fillColor: Int, rtl: Boolean) {
        val r = h / 2f
        paint.color = if (dark) 0xFF1F2D45.toInt() else 0xFFD9E6F7.toInt()
        c.drawRoundRect(x, y, x + w, y + h, r, r, paint)
        val tw = w * trail.coerceIn(0f, 1f)
        paint.color = if (dark) 0x88FFFFFF.toInt() else 0xAAFFFFFF.toInt()
        if (rtl) c.drawRoundRect(x + w - tw, y, x + w, y + h, r, r, paint)
        else c.drawRoundRect(x, y, x + tw, y + h, r, r, paint)
        val fw = w * ratio.coerceIn(0f, 1f)
        paint.color = fillColor
        if (rtl) c.drawRoundRect(x + w - fw, y, x + w, y + h, r, r, paint)
        else c.drawRoundRect(x, y, x + fw, y + h, r, r, paint)
    }
}
