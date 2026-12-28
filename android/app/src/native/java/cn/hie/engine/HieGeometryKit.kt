package cn.hie.engine

import android.content.Context
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.view.RoundedCorner
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Runtime optical capability tier inspired by HyperCeiler's OS-version adaptive styling.
 * Allows host apps to adapt glass complexity cleanly without scattering SDK checks across UI code.
 */
enum class HieRenderTier {
    /** API 26–30 or effects disabled: translucent Miuix luminous mist + Fresnel rim */
    TIER_1_LUMINOUS_MIST,
    /** API 31–32: hardware RenderNode dual-tier Gaussian blur + cached zoom lens */
    TIER_2_SOFT_GLASS_BLUR,
    /** API 33+: full AGSL RuntimeShader SDF refraction, touch bloom & metaball fusion */
    TIER_3_LIQUID_AGSL;

    companion object {
        fun detect(effectsEnabled: Boolean = true): HieRenderTier {
            if (!effectsEnabled) return TIER_1_LUMINOUS_MIST
            return when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> TIER_3_LIQUID_AGSL
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> TIER_2_SOFT_GLASS_BLUR
                else -> TIER_1_LUMINOUS_MIST
            }
        }
    }
}

/**
 * Device geometry, physical screen corner matching (bdFun), and continuous-curvature
 * Squircle path generation (NexioSchedule / HyperOS 4 / iOS).
 */
object HieGeometryKit {

    /**
     * Strict tablet/foldable breakpoint (`sw >= 595dp`, leaving 5dp tolerance for compact
     * tablets reporting slightly below 600dp). Never uses rotated `screenWidthDp`.
     */
    const val TABLET_MIN_SMALLEST_WIDTH_DP = 595

    fun isTabletDevice(context: Context): Boolean =
        context.resources.configuration.smallestScreenWidthDp >= TABLET_MIN_SMALLEST_WIDTH_DP

    /**
     * Reads the hardware display's physical corner radius on Android 12+ (API 31+) so
     * full-screen One-Shot morphs expand seamlessly into the OLED panel's real curvature
     * instead of snapping to sharp 0px corners.
     */
    fun resolveScreenCornerRadiusPx(view: View): Float {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val insets = view.rootWindowInsets ?: return 0f
            val rTL = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
            val rTR = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0
            val rBL = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0
            val rBR = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0
            val maxR = maxOf(rTL, rTR, rBL, rBR)
            if (maxR > 0) return maxR.toFloat()
        }
        return 0f
    }

    /**
     * Checks whether [candidate] lives inside [ancestor]'s view hierarchy.
     * Used by [HieProgressiveBlurFrame] to prevent self-sampling RenderNode recursion (SIGSEGV).
     */
    fun isDescendantOf(candidate: View?, ancestor: View?): Boolean {
        if (candidate == null || ancestor == null) return false
        var cur: Any? = candidate
        while (cur is View) {
            if (cur === ancestor) return true
            cur = cur.parent
        }
        return false
    }

    /**
     * Builds a G2 continuous-curvature Squircle (superellipse-blended rounded rect) path
     * into [outPath]. Matches the organic corner flow of HyperOS 4 / iOS / NexioSchedule.
     *
     * @param smoothness 0f = standard circular arc, 0.6f = Apple/HyperOS squircle (default), 1f = ultra-smooth
     */
    fun buildSquirclePath(
        rect: RectF,
        cornerRadiusPx: Float,
        outPath: Path,
        smoothness: Float = 0.6f,
    ) {
        outPath.reset()
        val w = rect.width()
        val h = rect.height()
        if (w <= 0f || h <= 0f) return
        val maxR = min(w, h) * 0.5f
        val r = cornerRadiusPx.coerceIn(0f, maxR)
        if (r < 0.5f || smoothness <= 0.01f) {
            outPath.addRoundRect(rect, r, r, Path.Direction.CW)
            return
        }

        // Superellipse exponent n in [2.6, 4.4] gives crisp G2 continuity without pinching flat edges
        val s = smoothness.coerceIn(0f, 1f)
        val p = min(maxR, r * (1f + 0.28f * s))
        val c = p * (0.448f - 0.16f * s) // cubic control handle length

        val l = rect.left
        val t = rect.top
        val ri = rect.right
        val b = rect.bottom

        outPath.moveTo(l + p, t)
        // Top edge -> Top-Right squircle corner
        outPath.lineTo(ri - p, t)
        outPath.cubicTo(ri - c, t, ri, t + c, ri, t + p)
        // Right edge -> Bottom-Right squircle corner
        outPath.lineTo(ri, b - p)
        outPath.cubicTo(ri, b - c, ri - c, b, ri - p, b)
        // Bottom edge -> Bottom-Left squircle corner
        outPath.lineTo(l + p, b)
        outPath.cubicTo(l + c, b, l, b - c, l, b - p)
        // Left edge -> Top-Left squircle corner
        outPath.lineTo(l, t + p)
        outPath.cubicTo(l, t + c, l + c, t, l + p, t)
        outPath.close()
    }

    /**
     * Evaluates a pure superellipse point (for unit/geometry parity with Web).
     */
    fun superellipsePoint(thetaRad: Double, a: Double, b: Double, n: Double = 4.0): Pair<Double, Double> {
        val ct = cos(thetaRad)
        val st = sin(thetaRad)
        val exp = 2.0 / n
        val x = a * sign(ct) * abs(ct).pow(exp)
        val y = b * sign(st) * abs(st).pow(exp)
        return x to y
    }
}
