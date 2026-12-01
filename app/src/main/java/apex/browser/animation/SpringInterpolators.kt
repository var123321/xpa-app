package apex.browser.animation

import android.view.animation.Interpolator
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Premium spring-based interpolators for tactile, responsive UI feedback.
 *
 * These replace standard Accelerate/Decelerate interpolators with spring physics
 * that feel more natural and premium. Each interpolator is tuned for a specific
 * interaction type.
 */
object SpringInterpolators {

    /**
     * Standard spring: slight overshoot, settles quickly.
     * Best for: button presses, small state changes, chip feedback.
     * Duration pairing: 180-250ms
     */
    val STANDARD: Interpolator = SpringInterpolator(
        dampingRatio = 0.75f,
        stiffness = 380f
    )

    /**
     * Gentle spring: minimal overshoot, very smooth.
     * Best for: screen transitions, card appearances, dialog entrance.
     * Duration pairing: 280-350ms
     */
    val GENTLE: Interpolator = SpringInterpolator(
        dampingRatio = 0.85f,
        stiffness = 200f
    )

    /**
     * Bouncy spring: noticeable overshoot, playful feel.
     * Best for: success states, celebratory micro-interactions.
     * Duration pairing: 400-550ms
     */
    val BOUNCY: Interpolator = SpringInterpolator(
        dampingRatio = 0.55f,
        stiffness = 300f
    )

    /**
     * Snappy spring: no overshoot, fast settle.
     * Best for: toggles, switches, quick dismissals.
     * Duration pairing: 150-200ms
     */
    val SNAPPY: Interpolator = SpringInterpolator(
        dampingRatio = 1.0f,
        stiffness = 500f
    )

    /**
     * Decelerate with slight anticipation (pull-back before main motion).
     * Best for: entrances that need to feel "pulled in" rather than just appearing.
     * Duration pairing: 250-320ms
     */
    val ANTICIPATE_DECELERATE: Interpolator = AnticipateDecelerateInterpolator()
}

/**
 * Physics-based spring interpolator using damped harmonic oscillator math.
 *
 * @param dampingRatio Damping ratio (ζ). 1.0 = critically damped (no overshoot).
 *                     < 1.0 = underdamped (overshoot). > 1.0 = overdamped (slow).
 * @param stiffness Spring stiffness (k). Higher = faster oscillation.
 */
class SpringInterpolator(
    private val dampingRatio: Float = 0.75f,
    private val stiffness: Float = 380f
) : Interpolator {

    private val omega: Float = kotlin.math.sqrt(stiffness)
    private val zeta: Float = dampingRatio.coerceIn(0.1f, 2.0f)

    override fun getInterpolation(t: Float): Float {
        val input = t.coerceIn(0f, 1f)
        if (input <= 0f) return 0f
        if (input >= 1f) return 1f

        return when {
            zeta < 1f -> underdamped(input)
            zeta == 1f -> criticallyDamped(input)
            else -> overdamped(input)
        }
    }

    private fun underdamped(t: Float): Float {
        val wd = omega * kotlin.math.sqrt(1 - zeta * zeta)
        val exponential = exp(-zeta * omega * t)
        val oscillation = cos(wd * t) + (zeta * omega / wd) * sin(wd * t)
        return 1f - exponential * oscillation
    }

    private fun criticallyDamped(t: Float): Float {
        val exponential = exp(-omega * t)
        return 1f - exponential * (1 + omega * t)
    }

    private fun overdamped(t: Float): Float {
        val r1 = -omega * (zeta + kotlin.math.sqrt(zeta * zeta - 1))
        val r2 = -omega * (zeta - kotlin.math.sqrt(zeta * zeta - 1))
        val c1 = r2 / (r2 - r1)
        val c2 = -r1 / (r2 - r1)
        return 1f - c1 * exp(r1 * t) - c2 * exp(r2 * t)
    }
}

/**
 * Interpolator that pulls back slightly (anticipates) before accelerating to the target.
 * Creates a feeling of "stored energy" being released.
 */
class AnticipateDecelerateInterpolator : Interpolator {
    override fun getInterpolation(t: Float): Float {
        val input = t.coerceIn(0f, 1f)
        // Small anticipation phase (0-0.15), then smooth decelerate
        return when {
            input < 0.15f -> -0.08f * (input / 0.15f)
            else -> {
                val normalized = (input - 0.15f) / 0.85f
                1f - (1f - normalized).pow(2.5f)
            }
        }
    }
}
