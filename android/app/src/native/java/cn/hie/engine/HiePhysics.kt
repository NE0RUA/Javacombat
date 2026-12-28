package cn.hie.engine

import android.graphics.RectF
import android.view.animation.PathInterpolator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Analytical two-parameter damped harmonic spring model matching:
 * - Apple WWDC23 Fluid Interfaces `spring(duration:bounce:)`
 * - Xiaomi HyperOS Folme response / damping ratio mapping
 *
 * Exact closed-form integration guarantees identical physical trajectories
 * at 60Hz, 90Hz, 120Hz, and 144Hz with zero Euler numerical drift.
 */
data class HieSpring(
    val duration: Float,
    val bounce: Float = 0f,
) {
    val safeDuration: Float = duration.coerceAtLeast(0.05f)
    val safeBounce: Float = bounce.coerceIn(-0.90f, 0.90f)
    val omega0: Float = (2.0 * PI / safeDuration).toFloat()
    val dampingRatio: Float = if (safeBounce >= 0f) {
        (1f - safeBounce).coerceAtLeast(0.05f)
    } else {
        1f / (1f + safeBounce).coerceAtLeast(0.05f)
    }
    val stiffness: Float = omega0 * omega0
    val damping: Float = 2f * dampingRatio * omega0

    companion object {
        /** One-shot shared-element container expand (card -> page/split workbench). */
        val ONE_SHOT_EXPAND = HieSpring(duration = 0.44f, bounce = 0.06f)

        /** One-shot shared-element container collapse (page -> origin card). */
        val ONE_SHOT_COLLAPSE = HieSpring(duration = 0.36f, bounce = 0.0f)

        /** Fast critically-damped settle when user scrolls or interrupts a morph mid-flight. */
        val ONE_SHOT_FAST_SETTLE = HieSpring(duration = 0.20f, bounce = 0.0f)

        /** Smooth critically-damped spring (sheets, modals, layout resizes). */
        val SMOOTH = HieSpring(duration = 0.42f, bounce = 0.0f)

        /** Crisp responsive spring (dock pill, segmented controls, tab switches). */
        val SNAPPY = HieSpring(duration = 0.34f, bounce = 0.14f)

        /** Expressive spring (celebration badges, star pop-ins, tactile confirmations). */
        val BOUNCY = HieSpring(duration = 0.48f, bounce = 0.28f)

        /** Liquid Glass lens inflation / jelly stretch (iOS 26 slider thumb & HyperOS dock). */
        val LIQUID_LENS = HieSpring(duration = 0.30f, bounce = 0.18f)

        /** Near-instant 1:1 tracking spring for dragged elements. */
        val INTERACTIVE_TRACK = HieSpring(duration = 0.14f, bounce = 0.0f)
    }
}

/**
 * Shared non-linear Bezier curves for property animations where a fixed interpolator is used.
 */
object HieCurves {
    val EASE_IOS = PathInterpolator(0.32f, 0.72f, 0f, 1f)
    val EASE_SOFT_GLASS = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
    val EASE_HYPER_EXIT = PathInterpolator(0.40f, 0f, 1f, 1f)
    val EASE_SPRING_CURVE = PathInterpolator(0.22f, 1.18f, 0.36f, 1.0f)

    /** Smooth C1 Hermite interpolation between [edge0] and [edge1]. */
    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /**
     * Apple Fluid Interfaces momentum projection (WWDC18):
     * predicts the natural resting offset after a release gesture.
     */
    fun projectMomentum(position: Float, velocityPxPerSec: Float, decelerationRate: Float = 0.998f): Float {
        val d = decelerationRate.coerceIn(0.90f, 0.9999f)
        return position + (velocityPxPerSec / 1000f) * d / (1f - d)
    }

    /**
     * Apple classic logarithmic rubber-band resistance beyond scroll/drag bounds.
     */
    fun rubberBand(offset: Float, dimension: Float, coefficient: Float = 0.55f): Float {
        if (offset == 0f || dimension <= 0f) return 0f
        val absOff = abs(offset)
        val sign = if (offset >= 0f) 1f else -1f
        return sign * (1f - (1f / ((absOff * coefficient / dimension) + 1f))) * dimension
    }
}

/**
 * Interruptible 1D analytical spring accumulator.
 * Calling [retarget] mid-flight preserves live velocity for seamless velocity handoff.
 */
class Spring1D(
    initial: Float,
    var spring: HieSpring = HieSpring.SMOOTH,
) {
    var value: Float = initial
    var target: Float = initial
    var velocity: Float = 0f

    fun snap(v: Float) {
        value = v
        target = v
        velocity = 0f
    }

    fun retarget(newTarget: Float, preserveVelocity: Boolean = true, nextSpring: HieSpring? = null) {
        if (nextSpring != null) spring = nextSpring
        target = newTarget
        if (!preserveVelocity) velocity = 0f
    }

    fun injectVelocity(vel: Float) {
        velocity = vel
    }

    fun isSettled(posEps: Float = 0.25f, velEps: Float = 2.0f): Boolean =
        abs(value - target) <= posEps && abs(velocity) <= velEps

    /**
     * Advances the spring by [dtSec] seconds using exact analytical integration.
     * @return true if the spring is still in motion; false once snapped to [target].
     */
    fun step(dtSec: Float, posEps: Float = 0.25f, velEps: Float = 2.0f): Boolean {
        if (isSettled(posEps, velEps)) {
            value = target
            velocity = 0f
            return false
        }
        val dt = dtSec.coerceIn(0.001f, 0.050f)
        val x0 = value - target
        val v0 = velocity
        val w0 = spring.omega0
        val zeta = spring.dampingRatio

        val x: Float
        val v: Float
        when {
            zeta < 0.9999f -> {
                val wd = w0 * sqrt((1f - zeta * zeta).coerceAtLeast(1e-6f))
                val e = exp(-zeta * w0 * dt)
                val c1 = x0
                val c2 = (v0 + zeta * w0 * x0) / wd
                val cosT = cos(wd * dt)
                val sinT = sin(wd * dt)
                x = e * (c1 * cosT + c2 * sinT)
                v = -zeta * w0 * x + e * (-c1 * wd * sinT + c2 * wd * cosT)
            }
            zeta <= 1.0001f -> {
                val e = exp(-w0 * dt)
                val c1 = x0
                val c2 = v0 + w0 * x0
                x = e * (c1 + c2 * dt)
                v = e * (c2 - w0 * (c1 + c2 * dt))
            }
            else -> {
                val s = sqrt((zeta * zeta - 1f).coerceAtLeast(1e-6f))
                val r1 = -w0 * (zeta - s)
                val r2 = -w0 * (zeta + s)
                val denom = (r2 - r1).takeIf { abs(it) > 1e-6f } ?: -1e-6f
                val c2 = (v0 - r1 * x0) / denom
                val c1 = x0 - c2
                val e1 = exp(r1 * dt)
                val e2 = exp(r2 * dt)
                x = c1 * e1 + c2 * e2
                v = c1 * r1 * e1 + c2 * r2 * e2
            }
        }
        value = target + x
        velocity = v

        if (isSettled(posEps, velEps)) {
            value = target
            velocity = 0f
            return false
        }
        return true
    }
}

/**
 * Coupled 5-axis analytical spring geometry (`left`, `top`, `right`, `bottom`, `cornerRadius`)
 * powering One-Shot shared-element container morphs and interactive edge swipe-back.
 */
class SpringRect(
    initial: RectF = RectF(),
    initialRadius: Float = 0f,
    spring: HieSpring = HieSpring.ONE_SHOT_EXPAND,
) {
    private val left = Spring1D(initial.left, spring)
    private val top = Spring1D(initial.top, spring)
    private val right = Spring1D(initial.right, spring)
    private val bottom = Spring1D(initial.bottom, spring)
    private val radius = Spring1D(initialRadius, spring)

    val currentRadius: Float get() = radius.value.coerceAtLeast(0f)

    /** Live horizontal center velocity in px/sec (for directional motion blur). */
    val velocityX: Float get() = (left.velocity + right.velocity) * 0.5f

    /** Live vertical center velocity in px/sec (for directional motion blur). */
    val velocityY: Float get() = (top.velocity + bottom.velocity) * 0.5f

    /** Live horizontal expansion/contraction speed in px/sec. */
    val scaleVelocityX: Float get() = abs(right.velocity - left.velocity)

    /** Live vertical expansion/contraction speed in px/sec. */
    val scaleVelocityY: Float get() = abs(bottom.velocity - top.velocity)

    fun currentRect(out: RectF): RectF {
        val l = left.value
        val t = top.value
        val r = right.value.coerceAtLeast(l + 1f)
        val b = bottom.value.coerceAtLeast(t + 1f)
        out.set(l, t, r, b)
        return out
    }

    fun snap(rect: RectF, cornerRadiusPx: Float) {
        left.snap(rect.left)
        top.snap(rect.top)
        right.snap(rect.right)
        bottom.snap(rect.bottom)
        radius.snap(cornerRadiusPx.coerceAtLeast(0f))
    }

    fun retarget(
        rect: RectF,
        cornerRadiusPx: Float,
        spring: HieSpring,
        vx: Float = 0f,
        vy: Float = 0f,
        preserveVelocity: Boolean = true,
    ) {
        left.retarget(rect.left, preserveVelocity, spring)
        top.retarget(rect.top, preserveVelocity, spring)
        right.retarget(rect.right, preserveVelocity, spring)
        bottom.retarget(rect.bottom, preserveVelocity, spring)
        radius.retarget(cornerRadiusPx.coerceAtLeast(0f), preserveVelocity, spring)
        if (vx != 0f) {
            left.injectVelocity(left.velocity + vx)
            right.injectVelocity(right.velocity + vx)
        }
        if (vy != 0f) {
            top.injectVelocity(top.velocity + vy)
            bottom.injectVelocity(bottom.velocity + vy)
        }
    }

    /** Shifts both current and target vertical bounds so a collapsing card tracks live list scroll 1:1. */
    fun shiftY(dy: Float) {
        if (dy == 0f) return
        top.value += dy
        top.target += dy
        bottom.value += dy
        bottom.target += dy
    }

    fun step(dtSec: Float): Boolean {
        val a = left.step(dtSec, posEps = 0.4f, velEps = 2.5f)
        val b = top.step(dtSec, posEps = 0.4f, velEps = 2.5f)
        val c = right.step(dtSec, posEps = 0.4f, velEps = 2.5f)
        val d = bottom.step(dtSec, posEps = 0.4f, velEps = 2.5f)
        val e = radius.step(dtSec, posEps = 0.25f, velEps = 1.5f)
        return a || b || c || d || e
    }
}
