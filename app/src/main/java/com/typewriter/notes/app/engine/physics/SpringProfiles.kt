package com.typewriter.notes.app.engine.physics

import androidx.compose.animation.core.SpringSpec
import androidx.compose.runtime.Immutable

/**
 * Motion classification derived from caret displacement between updates.
 */
enum class CarriageMotionRegime {
    ESCAPEMENT,
    CURSOR_JUMP,
    CARRIAGE_RETURN
}

/**
 * Tunable physical modifiers controlled by studio sliders or accessibility settings.
 * All defaults represent calibrated reference hardware behavior (1.0f).
 */
@Immutable
data class MechanicalTuningParams(
    val bounce: Float = 1.0f,
    val stiffnessMultiplier: Float = 1.0f,
    val gravity: Float = 1.0f,
    val sparkIntensity: Float = 1.0f,
    val lightIntensity: Float = 1.0f
) {
    fun clamped(): MechanicalTuningParams = MechanicalTuningParams(
        bounce = bounce.coerceIn(0.25f, 1.8f),
        stiffnessMultiplier = stiffnessMultiplier.coerceIn(0.45f, 1.6f),
        gravity = gravity.coerceIn(0.2f, 2.5f),
        sparkIntensity = sparkIntensity.coerceIn(0f, 2.0f),
        lightIntensity = lightIntensity.coerceIn(0f, 1.6f)
    )
}

/**
 * Tuned spring-damper constants modeling a physical typewriter carriage, striker linkage,
 * and secondary tungsten spotlight suspension.
 */
object SpringProfiles {

    // Normal typing step: crisp mechanical escapement with near-critical settle (no toy bounce)
    const val ESCAPEMENT_STIFFNESS = 1450f
    const val ESCAPEMENT_DAMPING = 0.82f

    const val ESCAPEMENT_Y_STIFFNESS = 1150f
    const val ESCAPEMENT_Y_DAMPING = 0.86f

    // Rapid horizontal jump / manual cursor move: smooth controlled deceleration
    const val CURSOR_JUMP_STIFFNESS = 720f
    const val CURSOR_JUMP_DAMPING = 0.90f

    const val CURSOR_JUMP_Y_STIFFNESS = 740f
    const val CURSOR_JUMP_Y_DAMPING = 0.90f

    // Carriage return impulse: authoritative return inertia settling cleanly at left margin stop
    const val CARRIAGE_RETURN_STIFFNESS = 560f
    const val CARRIAGE_RETURN_DAMPING = 0.86f

    const val CARRIAGE_RETURN_Y_STIFFNESS = 640f
    const val CARRIAGE_RETURN_Y_DAMPING = 0.88f

    // Slow roller-controlled progressive paper feed glide (zero overshoot)
    const val PAPER_FEED_STIFFNESS = 290f
    const val PAPER_FEED_DAMPING = 0.96f

    // Velocity-coupled spotlight physics (secondary lag)
    const val SPOTLIGHT_LAG_X_STIFFNESS = 260f
    const val SPOTLIGHT_LAG_X_DAMPING = 0.88f

    const val SPOTLIGHT_LAG_Y_STIFFNESS = 280f
    const val SPOTLIGHT_LAG_Y_DAMPING = 0.88f

    const val SPOTLIGHT_BLOOM_STIFFNESS = 190f
    const val SPOTLIGHT_BLOOM_DAMPING = 0.88f

    // Fast mechanical striker swing + tiny damped housing recoil
    const val STRIKER_THROW_STIFFNESS = 3400f
    const val STRIKER_THROW_DAMPING = 0.84f

    const val RECOIL_OFFSET_Y_STIFFNESS = 2250f
    const val RECOIL_OFFSET_Y_DAMPING = 0.78f

    const val RECOIL_TILT_STIFFNESS = 1950f
    const val RECOIL_TILT_DAMPING = 0.80f

    const val RECOIL_SCALE_STIFFNESS = 2200f
    const val RECOIL_SCALE_DAMPING = 0.84f

    // Reduced motion: critically damped exact caret tracking
    const val REDUCED_MOTION_TRACK_STIFFNESS = 1800f
    const val REDUCED_MOTION_SPOTLIGHT_STIFFNESS = 900f
    const val CRITICALLY_DAMPED = 1.0f

    const val MAX_RECOIL_TILT_DEG = 1.5f
    const val PIXEL_VISIBILITY_THRESHOLD = 0.25f

    val EscapementX = SpringSpec(
        dampingRatio = ESCAPEMENT_DAMPING,
        stiffness = ESCAPEMENT_STIFFNESS,
        visibilityThreshold = PIXEL_VISIBILITY_THRESHOLD
    )

    val EscapementY = SpringSpec(
        dampingRatio = ESCAPEMENT_Y_DAMPING,
        stiffness = ESCAPEMENT_Y_STIFFNESS,
        visibilityThreshold = PIXEL_VISIBILITY_THRESHOLD
    )

    val CursorJumpX = SpringSpec(
        dampingRatio = CURSOR_JUMP_DAMPING,
        stiffness = CURSOR_JUMP_STIFFNESS,
        visibilityThreshold = PIXEL_VISIBILITY_THRESHOLD
    )

    val CursorJumpY = SpringSpec(
        dampingRatio = CURSOR_JUMP_Y_DAMPING,
        stiffness = CURSOR_JUMP_Y_STIFFNESS,
        visibilityThreshold = PIXEL_VISIBILITY_THRESHOLD
    )

    val CarriageReturnX = SpringSpec(
        dampingRatio = CARRIAGE_RETURN_DAMPING,
        stiffness = CARRIAGE_RETURN_STIFFNESS,
        visibilityThreshold = PIXEL_VISIBILITY_THRESHOLD
    )

    val CarriageReturnY = SpringSpec(
        dampingRatio = CARRIAGE_RETURN_Y_DAMPING,
        stiffness = CARRIAGE_RETURN_Y_STIFFNESS,
        visibilityThreshold = PIXEL_VISIBILITY_THRESHOLD
    )

    // Smooth platen + paper rod horizontal slide back to line-start with slight end-stop inertia
    val CarriageReturnShift = SpringSpec(
        dampingRatio = 0.76f,
        stiffness = 440f,
        visibilityThreshold = PIXEL_VISIBILITY_THRESHOLD
    )

    val PaperFeedGlide = SpringSpec(
        dampingRatio = PAPER_FEED_DAMPING,
        stiffness = PAPER_FEED_STIFFNESS,
        visibilityThreshold = 0.1f
    )

    val StrikerThrow = SpringSpec(
        dampingRatio = STRIKER_THROW_DAMPING,
        stiffness = STRIKER_THROW_STIFFNESS,
        visibilityThreshold = 0.005f
    )

    val HammerImpactIn = SpringSpec(
        dampingRatio = 0.90f,
        stiffness = 6200f,
        visibilityThreshold = 0.02f
    )

    val PaperGravityDroop = SpringSpec(
        dampingRatio = 0.72f,
        stiffness = 190f,
        visibilityThreshold = 0.05f
    )

    val LedFlashDecay = SpringSpec(
        dampingRatio = 0.95f,
        stiffness = 580f,
        visibilityThreshold = 0.01f
    )

    val SpotlightLagX = SpringSpec(
        dampingRatio = SPOTLIGHT_LAG_X_DAMPING,
        stiffness = SPOTLIGHT_LAG_X_STIFFNESS,
        visibilityThreshold = PIXEL_VISIBILITY_THRESHOLD
    )

    val SpotlightLagY = SpringSpec(
        dampingRatio = SPOTLIGHT_LAG_Y_DAMPING,
        stiffness = SPOTLIGHT_LAG_Y_STIFFNESS,
        visibilityThreshold = PIXEL_VISIBILITY_THRESHOLD
    )

    val SpotlightBloom = SpringSpec(
        dampingRatio = SPOTLIGHT_BLOOM_DAMPING,
        stiffness = SPOTLIGHT_BLOOM_STIFFNESS,
        visibilityThreshold = 0.005f
    )

    val RecoilOffsetY = SpringSpec(
        dampingRatio = RECOIL_OFFSET_Y_DAMPING,
        stiffness = RECOIL_OFFSET_Y_STIFFNESS,
        visibilityThreshold = 0.1f
    )

    val RecoilTiltDeg = SpringSpec(
        dampingRatio = RECOIL_TILT_DAMPING,
        stiffness = RECOIL_TILT_STIFFNESS,
        visibilityThreshold = 0.02f
    )

    val RecoilScale = SpringSpec(
        dampingRatio = RECOIL_SCALE_DAMPING,
        stiffness = RECOIL_SCALE_STIFFNESS,
        visibilityThreshold = 0.001f
    )

    val ReducedMotionTrack = SpringSpec(
        dampingRatio = CRITICALLY_DAMPED,
        stiffness = REDUCED_MOTION_TRACK_STIFFNESS,
        visibilityThreshold = PIXEL_VISIBILITY_THRESHOLD
    )

    val ReducedMotionSpotlight = SpringSpec(
        dampingRatio = CRITICALLY_DAMPED,
        stiffness = REDUCED_MOTION_SPOTLIGHT_STIFFNESS,
        visibilityThreshold = PIXEL_VISIBILITY_THRESHOLD
    )

    fun tunedSpring(
        baseStiffness: Float,
        baseDamping: Float,
        bounceMultiplier: Float,
        stiffnessMultiplier: Float = 1.0f,
        visibilityThreshold: Float = PIXEL_VISIBILITY_THRESHOLD
    ): SpringSpec<Float> {
        val safeBounce = bounceMultiplier.coerceIn(0.25f, 1.8f)
        val safeStiffness = (baseStiffness * stiffnessMultiplier.coerceIn(0.45f, 1.6f))
            .coerceIn(120f, 3500f)
        val dampingAdjustment = (1f - safeBounce) * 0.22f
        val tunedDamping = (baseDamping + dampingAdjustment).coerceIn(0.45f, 1.0f)
        return SpringSpec(
            dampingRatio = tunedDamping,
            stiffness = safeStiffness,
            visibilityThreshold = visibilityThreshold
        )
    }

    /**
     * Classifies caret displacement into escapement step, manual cursor jump, or carriage return.
     */
    fun classifyMotionRegime(
        dx: Float,
        dy: Float,
        isLineWrapOrReturn: Boolean,
        jumpThresholdPx: Float = 56f,
        lineJumpThresholdPx: Float = 18f,
        carriageReturnThresholdPx: Float = 64f
    ): CarriageMotionRegime {
        if (isLineWrapOrReturn || (dy > lineJumpThresholdPx && dx < -carriageReturnThresholdPx)) {
            return CarriageMotionRegime.CARRIAGE_RETURN
        }
        if (kotlin.math.abs(dx) > jumpThresholdPx || kotlin.math.abs(dy) > lineJumpThresholdPx) {
            return CarriageMotionRegime.CURSOR_JUMP
        }
        return CarriageMotionRegime.ESCAPEMENT
    }
}
