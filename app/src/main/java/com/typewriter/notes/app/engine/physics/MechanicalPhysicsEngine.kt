package com.typewriter.notes.app.engine.physics

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.typewriter.notes.app.engine.editor.TypewriterInputEvent
import com.typewriter.notes.app.engine.haptics.TypewriterHapticEngine
import com.typewriter.notes.app.engine.haptics.TypewriterHapticEvent
import com.typewriter.notes.app.engine.haptics.rememberTypewriterHapticEngine
import com.typewriter.notes.app.ui.components.TypewriterStudioCoordinates
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Physics-driven mechanical typewriter carriage, striker recoil, secondary tungsten spotlight lag,
 * and turbulent dust/spark particle coordinator.
 *
 * Exposes read-only lambda providers (`() -> Float`) so Compose UI layers read animated state
 * strictly inside `graphicsLayer { }` and `Canvas` draw phases without triggering recomposition.
 */
class MechanicalPhysicsEngine(
    private val scope: CoroutineScope,
    private val hapticFeedback: HapticFeedback? = null,
    private val hapticEngine: TypewriterHapticEngine? = null,
    private val onHapticTrigger: ((isDelete: Boolean) -> Unit)? = null,
    val particleSystem: ParticleSystem = ParticleSystem(),
    initialTuning: MechanicalTuningParams = MechanicalTuningParams(),
    initialReducedMotion: Boolean = false,
    initialHapticsEnabled: Boolean = true
) {
    private val capsuleXAnim = Animatable(0f)
    private val capsuleYAnim = Animatable(0f)

    private val spotlightXAnim = Animatable(0f)
    private val spotlightYAnim = Animatable(0f)
    private val spotlightBloomAnim = Animatable(1f)

    private val recoilOffsetYAnim = Animatable(0f)
    private val recoilTiltDegAnim = Animatable(0f)
    private val recoilScaleAnim = Animatable(1f)
    private val strikerThrowAnim = Animatable(0f)

    // Progressive upward paper-feed, platen roller rotation & weighted gravity droop
    private val paperFeedOffsetYAnim = Animatable(0f)
    private val platenFeedAngleRadAnim = Animatable(0f)
    private val paperGravityDroopAnim = Animatable(0f)
    private val carriageShiftXAnim = Animatable(0f)

    // Ink stamp impression flash + 3-color Carriage RGB LEDs
    private val stampFlashAnim = Animatable(0f)
    private val blueLedAnim = Animatable(0f)
    private val redLedAnim = Animatable(0f)
    private val greenLedAnim = Animatable(0f)

    // Custom visual caret coordinates decoupled from system cursor (driven strictly by TextLayoutResult)
    private val caretVisualXAnim = Animatable(0f)
    private val caretVisualYAnim = Animatable(0f)
    private val caretVisualHeightAnim = Animatable(24f)

    @Volatile
    var tuning: MechanicalTuningParams = initialTuning.clamped()
        private set

    @Volatile
    var reducedMotion: Boolean = initialReducedMotion
        private set

    @Volatile
    var hapticsEnabled: Boolean = initialHapticsEnabled
        private set

    private var hasInitialAnchor = false
    private var hasInitialCaretAnchor = false
    private var lastTargetX = 0f
    private var lastTargetY = 0f

    private var lastFrameNanos = 0L
    private var elapsedSeconds = 0f
    private var caretIdleSeconds = 0f
    private var prevCapsuleX = 0f
    private var prevVelocityX = 0f
    private var lastBloomTarget = 1f
    private var platenTargetAngleRad = 0f
    private var lastPaperWidthPx = 0f

    @Volatile
    private var activeTypebarIndex = TypewriterStudioCoordinates.TYPEBAR_COUNT / 2

    // Concurrent multi-arm swing pool so rapid distinct keystrokes animate independent typebar arms
    private val swingSlotActive = BooleanArray(MAX_CONCURRENT_SWINGS)
    private val swingSlotBarIdx = IntArray(MAX_CONCURRENT_SWINGS)
    private val swingSlotElapsed = FloatArray(MAX_CONCURRENT_SWINGS)
    private val swingSlotPeak = FloatArray(MAX_CONCURRENT_SWINGS)
    private val swingSlotThrow = FloatArray(MAX_CONCURRENT_SWINGS)
    private var swingSlotCursor = 0

    @Volatile
    private var caretBlinkAlpha = 1f

    // Single active Job per animated channel so rapid typing bursts coalesce seamlessly with O(1) backlog
    private var caretXJob: Job? = null
    private var caretYJob: Job? = null
    private var spotXJob: Job? = null
    private var spotYJob: Job? = null
    private var bloomJob: Job? = null
    private var recoilYJob: Job? = null
    private var recoilTiltJob: Job? = null
    private var recoilScaleJob: Job? = null
    private var strikerJob: Job? = null
    private var paperFeedJob: Job? = null
    private var platenAngleJob: Job? = null
    private var paperDroopJob: Job? = null
    private var carriageShiftJob: Job? = null
    private var stampFlashJob: Job? = null
    private var blueLedJob: Job? = null
    private var redLedJob: Job? = null
    private var greenLedJob: Job? = null
    private var visualCaretXJob: Job? = null
    private var visualCaretYJob: Job? = null
    private var visualCaretHJob: Job? = null
    private var lastRecoilTriggerNanos: Long = 0L

    @Volatile
    private var latestDtSeconds: Float = 0.016f

    @Volatile
    private var liveVelocityX = 0f

    @Volatile
    private var liveAccelerationX = 0f

    // Read-only draw/graphicsLayer providers (zero recomposition contract)
    val capsuleXProvider: () -> Float = { capsuleXAnim.value }
    val capsuleYProvider: () -> Float = { capsuleYAnim.value }
    val capsuleVelocityXProvider: () -> Float = { liveVelocityX }
    val capsuleAccelerationXProvider: () -> Float = { liveAccelerationX }

    val spotlightXProvider: () -> Float = { spotlightXAnim.value }
    val spotlightYProvider: () -> Float = { spotlightYAnim.value }
    val spotlightBloomProvider: () -> Float = { spotlightBloomAnim.value }

    val recoilOffsetYProvider: () -> Float = { recoilOffsetYAnim.value }
    val recoilTiltDegProvider: () -> Float = {
        recoilTiltDegAnim.value.coerceIn(
            -SpringProfiles.MAX_RECOIL_TILT_DEG,
            SpringProfiles.MAX_RECOIL_TILT_DEG
        )
    }
    val recoilScaleProvider: () -> Float = { recoilScaleAnim.value }
    val strikerThrowProvider: () -> Float = { strikerThrowAnim.value.coerceIn(0f, 1.15f) }
    // Derived proportional roller rotation angle (radians) so carriage bearings visibly spin as it travels
    val rollerAngleRadProvider: () -> Float = { capsuleXAnim.value * 0.095f }
    val paperFeedOffsetYProvider: () -> Float = { paperFeedOffsetYAnim.value }
    val platenRollerAngleRadProvider: () -> Float = { platenFeedAngleRadAnim.value }
    val paperGravityDroopProvider: () -> Float = { paperGravityDroopAnim.value }
    val carriageOffsetXProvider: () -> Float = { carriageShiftXAnim.value }
    val activeTypebarIndexProvider: () -> Int = { activeTypebarIndex }

    fun typebarThrowAt(index: Int): Float {
        var maxThrow = if (index == activeTypebarIndex) {
            strikerThrowAnim.value.coerceIn(0f, 1.15f)
        } else {
            0f
        }
        for (slot in 0 until MAX_CONCURRENT_SWINGS) {
            if (swingSlotActive[slot] && swingSlotBarIdx[slot] == index) {
                val t = swingSlotThrow[slot]
                if (t > maxThrow) maxThrow = t
            }
        }
        return maxThrow.coerceIn(0f, 1.15f)
    }

    val stampFlashProvider: () -> Float = { stampFlashAnim.value.coerceIn(0f, 1f) }
    val blueLedProvider: () -> Float = { blueLedAnim.value.coerceIn(0f, 1f) }
    val redLedProvider: () -> Float = { redLedAnim.value.coerceIn(0f, 1f) }
    val greenLedProvider: () -> Float = { greenLedAnim.value.coerceIn(0f, 1f) }

    val caretVisualXProvider: () -> Float = { caretVisualXAnim.value }
    val caretVisualYProvider: () -> Float = { caretVisualYAnim.value }
    val caretVisualHeightProvider: () -> Float = { caretVisualHeightAnim.value.coerceAtLeast(12f) }
    val caretBlinkAlphaProvider: () -> Float = { caretBlinkAlpha }
    val elapsedSecondsProvider: () -> Float = { elapsedSeconds }

    fun updateTuning(params: MechanicalTuningParams) {
        tuning = params.clamped()
    }

    fun setReducedMotion(enabled: Boolean) {
        reducedMotion = enabled
    }

    fun setHapticsEnabled(enabled: Boolean) {
        hapticsEnabled = enabled
        hapticEngine?.isEnabled = enabled
    }

    /**
     * Stops velocity momentum & resets frame clock when lifecycle leaves foreground (`ON_PAUSE`).
     */
    fun pauseFrameTicker() {
        lastFrameNanos = 0L
        liveVelocityX = 0f
        liveAccelerationX = 0f
        prevVelocityX = 0f
    }

    /**
     * Updates the physical carriage target `(targetX, targetY)` from the live text caret.
     * Automatically selects escapement, cursor-jump, or carriage-return spring dynamics,
     * while driving secondary spotlight lag.
     */
    fun updateCaretTarget(
        targetX: Float,
        targetY: Float,
        isLineWrapOrReturn: Boolean = false,
        paperWidthPx: Float = lastPaperWidthPx
    ) {
        if (paperWidthPx > 10f) {
            lastPaperWidthPx = paperWidthPx
        }
        val effectivePaperW = if (paperWidthPx > 10f) paperWidthPx else lastPaperWidthPx
        val targetCarriageShiftX = TypewriterStudioCoordinates.computeCarriageOffsetX(
            caretXInPaper = targetX,
            paperWidthPx = effectivePaperW
        )

        if (!hasInitialAnchor) {
            hasInitialAnchor = true
            lastTargetX = targetX
            lastTargetY = targetY
            prevCapsuleX = targetX
            caretXJob?.cancel()
            caretYJob?.cancel()
            spotXJob?.cancel()
            spotYJob?.cancel()
            carriageShiftJob?.cancel()
            caretXJob = scope.launch { capsuleXAnim.snapTo(targetX) }
            caretYJob = scope.launch { capsuleYAnim.snapTo(targetY) }
            spotXJob = scope.launch { spotlightXAnim.snapTo(targetX) }
            spotYJob = scope.launch { spotlightYAnim.snapTo(targetY) }
            if (effectivePaperW > 10f) {
                carriageShiftJob = scope.launch { carriageShiftXAnim.snapTo(targetCarriageShiftX) }
            }
            return
        }

        val dx = targetX - lastTargetX
        val dy = targetY - lastTargetY
        lastTargetX = targetX
        lastTargetY = targetY

        if (abs(dx) < 0.05f && abs(dy) < 0.05f && !isLineWrapOrReturn) {
            if (effectivePaperW > 10f && abs(carriageShiftXAnim.targetValue - targetCarriageShiftX) > 0.5f) {
                carriageShiftJob?.cancel()
                carriageShiftJob = scope.launch {
                    carriageShiftXAnim.animateTo(
                        targetValue = targetCarriageShiftX,
                        animationSpec = if (reducedMotion) SpringProfiles.ReducedMotionTrack else SpringProfiles.EscapementX
                    )
                }
            }
            return
        }

        val regime = SpringProfiles.classifyMotionRegime(
            dx = targetX - capsuleXAnim.value,
            dy = targetY - capsuleYAnim.value,
            isLineWrapOrReturn = isLineWrapOrReturn
        )
        val currentTuning = tuning
        val isReduced = reducedMotion

        val springX = when {
            isReduced -> SpringProfiles.ReducedMotionTrack
            regime == CarriageMotionRegime.CARRIAGE_RETURN -> SpringProfiles.tunedSpring(
                baseStiffness = SpringProfiles.CARRIAGE_RETURN_STIFFNESS,
                baseDamping = SpringProfiles.CARRIAGE_RETURN_DAMPING,
                bounceMultiplier = currentTuning.bounce,
                stiffnessMultiplier = currentTuning.stiffnessMultiplier
            )
            regime == CarriageMotionRegime.CURSOR_JUMP -> SpringProfiles.tunedSpring(
                baseStiffness = SpringProfiles.CURSOR_JUMP_STIFFNESS,
                baseDamping = SpringProfiles.CURSOR_JUMP_DAMPING,
                bounceMultiplier = currentTuning.bounce,
                stiffnessMultiplier = currentTuning.stiffnessMultiplier
            )
            else -> SpringProfiles.tunedSpring(
                baseStiffness = SpringProfiles.ESCAPEMENT_STIFFNESS,
                baseDamping = SpringProfiles.ESCAPEMENT_DAMPING,
                bounceMultiplier = currentTuning.bounce,
                stiffnessMultiplier = currentTuning.stiffnessMultiplier
            )
        }

        val springY = when {
            isReduced -> SpringProfiles.ReducedMotionTrack
            regime == CarriageMotionRegime.CARRIAGE_RETURN -> SpringProfiles.CarriageReturnY
            regime == CarriageMotionRegime.CURSOR_JUMP -> SpringProfiles.CursorJumpY
            else -> SpringProfiles.EscapementY
        }

        val travelDeltaX = targetX - capsuleXAnim.value
        val kickVelocityX = when {
            isReduced -> capsuleXAnim.velocity
            regime == CarriageMotionRegime.CARRIAGE_RETURN -> {
                if (travelDeltaX < -8f) (travelDeltaX * 3.8f).coerceIn(-3600f, -620f) else capsuleXAnim.velocity
            }
            regime == CarriageMotionRegime.ESCAPEMENT && travelDeltaX > 0.5f -> {
                // Subtle LEFT -> RIGHT escapement tooth release impulse & carrier inertia
                val escapementKick = (travelDeltaX * 5.2f * currentTuning.stiffnessMultiplier).coerceIn(75f, 380f)
                maxOf(capsuleXAnim.velocity, escapementKick)
            }
            else -> capsuleXAnim.velocity
        }

        caretXJob?.cancel()
        caretXJob = scope.launch {
            capsuleXAnim.animateTo(
                targetValue = targetX,
                animationSpec = springX,
                initialVelocity = kickVelocityX
            )
        }
        if (effectivePaperW > 10f) {
            val shiftSpring = when {
                isReduced -> SpringProfiles.ReducedMotionTrack
                regime == CarriageMotionRegime.CARRIAGE_RETURN -> SpringProfiles.CarriageReturnShift
                else -> springX
            }
            val shiftKickVel = if (isReduced) {
                carriageShiftXAnim.velocity
            } else if (regime == CarriageMotionRegime.CARRIAGE_RETURN && targetCarriageShiftX > carriageShiftXAnim.value + 8f) {
                ((targetCarriageShiftX - carriageShiftXAnim.value) * 3.4f).coerceIn(480f, 3200f)
            } else {
                -kickVelocityX * TypewriterStudioCoordinates.CARRIAGE_SHIFT_GAIN
            }
            carriageShiftJob?.cancel()
            carriageShiftJob = scope.launch {
                carriageShiftXAnim.animateTo(
                    targetValue = targetCarriageShiftX,
                    animationSpec = shiftSpring,
                    initialVelocity = shiftKickVel
                )
            }
        }
        caretYJob?.cancel()
        caretYJob = scope.launch {
            capsuleYAnim.animateTo(
                targetValue = targetY,
                animationSpec = springY
            )
        }

        // Secondary spotlight tracking with lower stiffness for organic angular lag
        val spotSpringX = if (isReduced) SpringProfiles.ReducedMotionSpotlight else SpringProfiles.SpotlightLagX
        val spotSpringY = if (isReduced) SpringProfiles.ReducedMotionSpotlight else SpringProfiles.SpotlightLagY

        spotXJob?.cancel()
        spotXJob = scope.launch {
            spotlightXAnim.animateTo(targetValue = targetX, animationSpec = spotSpringX)
        }
        spotYJob?.cancel()
        spotYJob = scope.launch {
            spotlightYAnim.animateTo(targetValue = targetY, animationSpec = spotSpringY)
        }

        if (!isReduced && regime == CarriageMotionRegime.CARRIAGE_RETURN) {
            recoilTiltJob?.cancel()
            recoilTiltJob = scope.launch {
                recoilTiltDegAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = SpringProfiles.RecoilTiltDeg,
                    initialVelocity = -28f * currentTuning.bounce.coerceIn(0.4f, 1.3f)
                )
            }
            recoilYJob?.cancel()
            recoilYJob = scope.launch {
                // Controlled mechanical stop bump at left return margin
                recoilOffsetYAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = SpringProfiles.RecoilOffsetY,
                    initialVelocity = 150f * currentTuning.bounce.coerceIn(0.4f, 1.3f)
                )
            }
            particleSystem.emitSparks(
                originX = capsuleXAnim.value,
                originY = capsuleYAnim.value,
                carriageVelocityX = liveVelocityX,
                isDelete = false,
                isCarriageReturn = true,
                intensity = currentTuning.sparkIntensity,
                reducedMotion = false
            )
        }
    }

    /**
     * Synchronizes committed input events with differentiated mechanical sequences
     * (char insert, spacebar, reverse backspace, newline bell + paper feed, selection swap, or paste)
     * and dispatches deterministic radial typebar hammer swings.
     */
    fun triggerMechanicalInputEvent(
        event: TypewriterInputEvent,
        triggerHaptic: Boolean = true,
        typedChar: Char? = null
    ) {
        when (event) {
            TypewriterInputEvent.NONE -> return
            TypewriterInputEvent.CHAR_INSERT -> {
                flashBlueLed()
                enqueueTypebarSwing(
                    TypewriterStudioCoordinates.mapInputToTypebarIndex(event, typedChar),
                    peakThrow = 1.0f
                )
                triggerKeystrokeRecoilInternal(
                    isDelete = false,
                    impulseScale = 1.0f,
                    emitSparks = true,
                    triggerHaptic = triggerHaptic,
                    hapticEvent = TypewriterHapticEvent.KEY_CLICK
                )
            }
            TypewriterInputEvent.SELECTION_REPLACEMENT -> {
                flashBlueLed()
                enqueueTypebarSwing(
                    TypewriterStudioCoordinates.mapInputToTypebarIndex(event, typedChar),
                    peakThrow = 0.85f
                )
                triggerKeystrokeRecoilInternal(
                    isDelete = false,
                    impulseScale = 0.72f,
                    emitSparks = true,
                    triggerHaptic = triggerHaptic,
                    hapticEvent = TypewriterHapticEvent.KEY_CLICK
                )
            }
            TypewriterInputEvent.SPACE -> {
                flashBlueLed()
                enqueueTypebarSwing(
                    TypewriterStudioCoordinates.mapInputToTypebarIndex(event, typedChar),
                    peakThrow = 0.62f
                )
                triggerKeystrokeRecoilInternal(
                    isDelete = false,
                    impulseScale = 0.58f,
                    emitSparks = false,
                    triggerHaptic = triggerHaptic,
                    hapticEvent = TypewriterHapticEvent.SPACE_THUMP
                )
            }
            TypewriterInputEvent.BACKSPACE -> {
                flashRedLed()
                enqueueTypebarSwing(
                    TypewriterStudioCoordinates.mapInputToTypebarIndex(event, typedChar),
                    peakThrow = 0.72f
                )
                triggerKeystrokeRecoilInternal(
                    isDelete = true,
                    impulseScale = 0.85f,
                    emitSparks = true,
                    triggerHaptic = triggerHaptic,
                    hapticEvent = TypewriterHapticEvent.BACKSPACE_DETENT
                )
            }
            TypewriterInputEvent.ENTER -> {
                flashGreenLed()
                triggerKeystrokeRecoilInternal(
                    isDelete = false,
                    impulseScale = 0.92f,
                    emitSparks = true,
                    triggerHaptic = triggerHaptic,
                    hapticEvent = TypewriterHapticEvent.CARRIAGE_RETURN_BELL
                )
                triggerPaperFeedPulse(lineStepFraction = 1.0f)
            }
            TypewriterInputEvent.BULK_PASTE -> {
                // Bulk insert: gentle platen weight settle, zero per-character striker/haptic/spark spam
                caretIdleSeconds = 0f
                caretBlinkAlpha = 1f
                if (!reducedMotion) {
                    recoilYJob?.cancel()
                    recoilYJob = scope.launch {
                        recoilOffsetYAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = SpringProfiles.RecoilOffsetY,
                            initialVelocity = 85f
                        )
                    }
                }
            }
        }
    }

    private fun enqueueTypebarSwing(barIdx: Int, peakThrow: Float) {
        val safeIdx = barIdx.coerceIn(0, TypewriterStudioCoordinates.TYPEBAR_COUNT - 1)
        activeTypebarIndex = safeIdx
        if (reducedMotion) return
        val slot = swingSlotCursor
        swingSlotCursor = (swingSlotCursor + 1) % MAX_CONCURRENT_SWINGS
        swingSlotActive[slot] = true
        swingSlotBarIdx[slot] = safeIdx
        swingSlotElapsed[slot] = 0f
        swingSlotPeak[slot] = peakThrow.coerceIn(0.4f, 1.05f)
        swingSlotThrow[slot] = 0.24f * swingSlotPeak[slot]
    }

    private fun flashBlueLed() {
        blueLedJob?.cancel()
        blueLedJob = scope.launch {
            blueLedAnim.snapTo(1f)
            blueLedAnim.animateTo(0f, animationSpec = SpringProfiles.LedFlashDecay)
        }
    }

    private fun flashRedLed() {
        redLedJob?.cancel()
        redLedJob = scope.launch {
            redLedAnim.snapTo(1f)
            redLedAnim.animateTo(0f, animationSpec = SpringProfiles.LedFlashDecay)
        }
    }

    private fun flashGreenLed() {
        greenLedJob?.cancel()
        greenLedJob = scope.launch {
            greenLedAnim.snapTo(1f)
            greenLedAnim.animateTo(0f, animationSpec = SpringProfiles.LedFlashDecay)
        }
    }

    /**
     * Drives slow, roller-controlled progressive upward paper-feed motion, dual side-gear rotation,
     * and gravity-weighted top-paper droop oscillation.
     */
    fun triggerPaperFeedPulse(lineStepFraction: Float = 1.0f) {
        val safeLines = lineStepFraction.coerceIn(0.25f, 2.0f)
        val isReduced = reducedMotion
        platenTargetAngleRad += (0.72f * safeLines)
        platenAngleJob?.cancel()
        platenAngleJob = scope.launch {
            platenFeedAngleRadAnim.animateTo(
                targetValue = platenTargetAngleRad,
                animationSpec = if (isReduced) SpringProfiles.ReducedMotionTrack else SpringProfiles.PaperFeedGlide
            )
        }
        if (!isReduced) {
            paperFeedJob?.cancel()
            paperFeedJob = scope.launch {
                paperFeedOffsetYAnim.snapTo(14f * safeLines)
                paperFeedOffsetYAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = SpringProfiles.PaperFeedGlide
                )
            }
            paperDroopJob?.cancel()
            paperDroopJob = scope.launch {
                paperGravityDroopAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = SpringProfiles.PaperGravityDroop,
                    initialVelocity = 34f * safeLines
                )
            }
        }
    }

    /**
     * Updates the custom glowing paper caret inside the scrolled text box using exact
     * [TextLayoutResult.getCursorRect] geometry.
     */
    fun updateVisualCaret(
        targetX: Float,
        targetY: Float,
        lineHeightPx: Float,
        instant: Boolean = false
    ) {
        caretIdleSeconds = 0f
        caretBlinkAlpha = 1f
        val safeH = lineHeightPx.coerceAtLeast(12f)
        if (!hasInitialCaretAnchor || instant) {
            hasInitialCaretAnchor = true
            visualCaretXJob?.cancel()
            visualCaretYJob?.cancel()
            visualCaretHJob?.cancel()
            visualCaretXJob = scope.launch { caretVisualXAnim.snapTo(targetX) }
            visualCaretYJob = scope.launch { caretVisualYAnim.snapTo(targetY) }
            visualCaretHJob = scope.launch { caretVisualHeightAnim.snapTo(safeH) }
            return
        }
        val moveSpec = if (reducedMotion) {
            SpringProfiles.ReducedMotionTrack
        } else {
            SpringProfiles.tunedSpring(
                baseStiffness = 2200f,
                baseDamping = 0.90f,
                bounceMultiplier = tuning.bounce,
                stiffnessMultiplier = tuning.stiffnessMultiplier
            )
        }
        visualCaretXJob?.cancel()
        visualCaretYJob?.cancel()
        visualCaretHJob?.cancel()
        visualCaretXJob = scope.launch { caretVisualXAnim.animateTo(targetX, animationSpec = moveSpec) }
        visualCaretYJob = scope.launch { caretVisualYAnim.animateTo(targetY, animationSpec = moveSpec) }
        visualCaretHJob = scope.launch { caretVisualHeightAnim.animateTo(safeH, animationSpec = moveSpec) }
    }

    /**
     * Triggers a physical striker recoil impulse on capsule offset, mechanical tilt (±1.5°),
     * scale compression, impact particles, and optional crisp haptic feedback.
     */
    fun triggerKeystrokeRecoil(
        isDelete: Boolean = false,
        triggerHaptic: Boolean = true
    ) {
        triggerKeystrokeRecoilInternal(
            isDelete = isDelete,
            impulseScale = 1.0f,
            emitSparks = true,
            triggerHaptic = triggerHaptic,
            hapticEvent = if (isDelete) {
                TypewriterHapticEvent.BACKSPACE_DETENT
            } else {
                TypewriterHapticEvent.KEY_CLICK
            }
        )
    }

    private fun triggerKeystrokeRecoilInternal(
        isDelete: Boolean,
        impulseScale: Float,
        emitSparks: Boolean,
        triggerHaptic: Boolean,
        hapticEvent: TypewriterHapticEvent
    ) {
        caretIdleSeconds = 0f
        caretBlinkAlpha = 1f
        if (triggerHaptic && hapticsEnabled) {
            if (hapticEngine != null) {
                hapticEngine.trigger(hapticEvent)
            } else {
                hapticFeedback?.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onHapticTrigger?.invoke(isDelete)
        }

        // Coalesce ultra-rapid keystroke recoil animations (<18ms apart) to prevent coroutine churn
        val nowNanos = System.nanoTime()
        val isCoalescedBurst = lastRecoilTriggerNanos != 0L && (nowNanos - lastRecoilTriggerNanos) < 18_000_000L
        lastRecoilTriggerNanos = nowNanos

        val currentTuning = tuning
        val isReduced = reducedMotion
        val amplitudeScale = (if (isReduced) 0.16f else currentTuning.bounce.coerceIn(0.35f, 1.4f)) *
            impulseScale.coerceIn(0.25f, 1.35f) *
            (if (isCoalescedBurst) 0.65f else 1.0f)

        val offsetYSpec = if (isReduced) {
            SpringProfiles.ReducedMotionTrack
        } else {
            SpringProfiles.tunedSpring(
                baseStiffness = SpringProfiles.RECOIL_OFFSET_Y_STIFFNESS,
                baseDamping = SpringProfiles.RECOIL_OFFSET_Y_DAMPING,
                bounceMultiplier = currentTuning.bounce,
                stiffnessMultiplier = currentTuning.stiffnessMultiplier,
                visibilityThreshold = 0.1f
            )
        }

        val tiltSpec = if (isReduced) {
            SpringProfiles.ReducedMotionTrack
        } else {
            SpringProfiles.tunedSpring(
                baseStiffness = SpringProfiles.RECOIL_TILT_STIFFNESS,
                baseDamping = SpringProfiles.RECOIL_TILT_DAMPING,
                bounceMultiplier = currentTuning.bounce,
                stiffnessMultiplier = currentTuning.stiffnessMultiplier,
                visibilityThreshold = 0.02f
            )
        }

        val offsetImpulseVel = (if (isDelete) 180f else 280f) * amplitudeScale
        val tiltImpulseVel = if (isReduced) 0f else (if (isDelete) -24f else 20f) * amplitudeScale
        val scaleImpulseVel = (if (isDelete) -0.85f else -1.25f) * amplitudeScale
        val strikerSwingVel = if (isReduced) 4f else (if (isDelete) 10f else 22f) * amplitudeScale.coerceIn(0.4f, 1.3f)

        recoilYJob?.cancel()
        recoilYJob = scope.launch {
            recoilOffsetYAnim.animateTo(
                targetValue = 0f,
                animationSpec = offsetYSpec,
                initialVelocity = offsetImpulseVel
            )
        }
        recoilTiltJob?.cancel()
        recoilTiltJob = scope.launch {
            recoilTiltDegAnim.animateTo(
                targetValue = 0f,
                animationSpec = tiltSpec,
                initialVelocity = tiltImpulseVel
            )
        }
        recoilScaleJob?.cancel()
        recoilScaleJob = scope.launch {
            recoilScaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = SpringProfiles.RecoilScale,
                initialVelocity = scaleImpulseVel
            )
        }
        strikerJob?.cancel()
        strikerJob = scope.launch {
            if (isReduced) {
                strikerThrowAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = SpringProfiles.ReducedMotionTrack,
                    initialVelocity = strikerSwingVel
                )
            } else {
                // Two-phase mechanical hammer swing: snap sharply forward to stamp paper (1.0f) -> retract cleanly (0.0f)
                strikerThrowAnim.animateTo(
                    targetValue = (if (isDelete) 0.55f else 1.0f) * impulseScale.coerceIn(0.6f, 1.0f),
                    animationSpec = SpringProfiles.HammerImpactIn
                )
                stampFlashJob?.cancel()
                stampFlashJob = scope.launch {
                    stampFlashAnim.snapTo(1f)
                    stampFlashAnim.animateTo(0f, animationSpec = SpringProfiles.LedFlashDecay)
                }
                strikerThrowAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = SpringProfiles.StrikerThrow
                )
            }
        }

        if (emitSparks) {
            particleSystem.emitSparks(
                originX = capsuleXAnim.value,
                originY = capsuleYAnim.value,
                carriageVelocityX = liveVelocityX,
                isDelete = isDelete,
                isCarriageReturn = false,
                intensity = currentTuning.sparkIntensity * impulseScale.coerceIn(0.3f, 1.2f),
                reducedMotion = isReduced
            )
        }
    }

    /**
     * Advances frame-coupled kinematics (velocity, acceleration, tungsten bloom response)
     * and turbulent dust/smoke particles.
     */
    fun stepFrame(
        frameTimeNanos: Long,
        viewportWidth: Float,
        viewportHeight: Float
    ) {
        if (lastFrameNanos == 0L) {
            lastFrameNanos = frameTimeNanos
            prevCapsuleX = capsuleXAnim.value
            return
        }

        val rawDt = (frameTimeNanos - lastFrameNanos) * 1e-9f
        lastFrameNanos = frameTimeNanos
        val dt = rawDt.coerceIn(0f, 0.05f)
        if (dt <= 0f) return

        elapsedSeconds += dt
        latestDtSeconds = dt
        caretIdleSeconds += dt

        stepTypebarSwingSlots(dt)

        caretBlinkAlpha = if (caretIdleSeconds < 0.65f) {
            1.0f
        } else {
            val phase = (caretIdleSeconds - 0.65f) * 3.1f
            0.38f + 0.62f * (0.5f + 0.5f * cos(phase))
        }

        val currentX = capsuleXAnim.value
        val animVelocityX = capsuleXAnim.velocity
        val finiteDiffVelX = (currentX - prevCapsuleX) / dt
        prevCapsuleX = currentX

        val resolvedVelX = if (abs(animVelocityX) > 0.5f) animVelocityX else finiteDiffVelX
        val rawAccelX = (resolvedVelX - prevVelocityX) / dt
        prevVelocityX = resolvedVelX

        // First-order low-pass filter on acceleration to avoid frame-step differentiation noise
        val accelSmoothing = dt / (0.045f + dt)
        liveVelocityX = resolvedVelX
        liveAccelerationX += (rawAccelX - liveAccelerationX) * accelSmoothing

        val currentTuning = tuning
        val isReduced = reducedMotion

        // Velocity-coupled tungsten spotlight bloom
        val speedNorm = (abs(resolvedVelX) / 2600f).coerceIn(0f, 0.34f)
        val velocityFlicker = if (isReduced) {
            0f
        } else {
            val activity = (abs(resolvedVelX) / 900f).coerceIn(0f, 1f)
            sin(elapsedSeconds * 29f) * 0.018f * activity
        }
        val targetBloom = (1f + speedNorm * currentTuning.lightIntensity + velocityFlicker).coerceIn(0.6f, 1.5f)

        if (abs(targetBloom - lastBloomTarget) > 0.014f || (abs(resolvedVelX) < 4f && abs(lastBloomTarget - 1f) > 0.005f)) {
            val finalTarget = if (abs(resolvedVelX) < 4f) 1f else targetBloom
            lastBloomTarget = finalTarget
            bloomJob?.cancel()
            bloomJob = scope.launch {
                spotlightBloomAnim.animateTo(
                    targetValue = finalTarget,
                    animationSpec = if (isReduced) SpringProfiles.ReducedMotionSpotlight else SpringProfiles.SpotlightBloom
                )
            }
        }

        particleSystem.step(
            dtSeconds = dt,
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
            spotlightX = spotlightXAnim.value,
            spotlightY = spotlightYAnim.value,
            carriageVelocityX = resolvedVelX,
            carriageAccelerationX = liveAccelerationX,
            gravityScale = currentTuning.gravity,
            sparkIntensity = currentTuning.sparkIntensity,
            reducedMotion = isReduced
        )
    }

    fun drawWebFilaments(
        drawScope: DrawScope,
        railLeftX: Float,
        railRightX: Float,
        railY: Float,
        strandColor: Color,
        isDarkTheme: Boolean,
        carriageXOverride: Float? = null,
        spotlightXOverride: Float? = null
    ) {
        particleSystem.drawWebFilaments(
            drawScope = drawScope,
            railLeftX = railLeftX,
            railRightX = railRightX,
            railY = railY,
            carriageX = carriageXOverride ?: capsuleXAnim.value,
            carriageY = if (carriageXOverride != null) railY + recoilOffsetYAnim.value else capsuleYAnim.value + recoilOffsetYAnim.value,
            spotlightX = spotlightXOverride ?: spotlightXAnim.value,
            bloomMultiplier = spotlightBloomAnim.value,
            strandColor = strandColor,
            isDarkTheme = isDarkTheme,
            reducedMotion = reducedMotion
        )
    }

    /**
     * Advances and renders white tangled Verlet cable bundles anchored under the left & right gears
     * and hanging into the moving carriage underside with gravity and elasticity.
     */
    fun drawWhiteTangledWires(
        drawScope: DrawScope,
        leftGearX: Float,
        rightGearX: Float,
        gearAnchorY: Float,
        carriageX: Float,
        carriageY: Float,
        wireColor: Color,
        shadowColor: Color,
        lightIntensity: Float
    ) {
        particleSystem.stepAndDrawWhiteTangledWires(
            drawScope = drawScope,
            dtSeconds = latestDtSeconds,
            leftGearX = leftGearX,
            rightGearX = rightGearX,
            gearAnchorY = gearAnchorY,
            carriageX = carriageX,
            carriageY = carriageY,
            carriageVelocityX = liveVelocityX,
            wireColor = wireColor,
            shadowColor = shadowColor,
            lightIntensity = lightIntensity,
            reducedMotion = reducedMotion
        )
    }

    /**
     * Renders spotlight-illuminated dust motes and stars inside the paper sheet Canvas.
     */
    fun drawParticles(
        drawScope: DrawScope,
        moteColor: Color,
        sparkColor: Color,
        isDarkTheme: Boolean,
        includeSparks: Boolean = true
    ) {
        particleSystem.draw(
            drawScope = drawScope,
            spotlightX = spotlightXAnim.value,
            spotlightY = spotlightYAnim.value,
            bloomMultiplier = spotlightBloomAnim.value,
            moteColor = moteColor,
            sparkColor = sparkColor,
            isDarkTheme = isDarkTheme,
            reducedMotion = reducedMotion,
            includeSparks = includeSparks
        )
    }

    /**
     * Renders keystroke and carriage-return sparks centered at the miniature deck striker point.
     */
    fun drawMachineSparks(
        drawScope: DrawScope,
        strikeX: Float,
        strikeY: Float,
        sparkColor: Color,
        isDarkTheme: Boolean
    ) {
        particleSystem.drawLocalSparks(
            drawScope = drawScope,
            strikeX = strikeX,
            strikeY = strikeY,
            bloomMultiplier = spotlightBloomAnim.value,
            sparkColor = sparkColor,
            isDarkTheme = isDarkTheme,
            reducedMotion = reducedMotion
        )
    }

    /**
     * Renders the restrained star cluster attached directly to the moving carriage.
     */
    fun drawCarriageStars(
        drawScope: DrawScope,
        carriageX: Float,
        carriageY: Float,
        lightIntensity: Float,
        starColor: Color,
        isDarkTheme: Boolean
    ) {
        particleSystem.drawCarriageAttachedStars(
            drawScope = drawScope,
            carriageX = carriageX,
            carriageY = carriageY,
            lightIntensity = lightIntensity,
            starColor = starColor,
            isDarkTheme = isDarkTheme,
            reducedMotion = reducedMotion
        )
    }

    private fun stepTypebarSwingSlots(dt: Float) {
        if (reducedMotion) {
            for (slot in 0 until MAX_CONCURRENT_SWINGS) {
                swingSlotActive[slot] = false
                swingSlotThrow[slot] = 0f
            }
            return
        }
        for (slot in 0 until MAX_CONCURRENT_SWINGS) {
            if (!swingSlotActive[slot]) continue
            val t = swingSlotElapsed[slot] + dt
            swingSlotElapsed[slot] = t
            val peak = swingSlotPeak[slot]
            when {
                t < SWING_ATTACK_SEC -> {
                    val p = (t / SWING_ATTACK_SEC).coerceIn(0f, 1f)
                    val eased = 1f - (1f - p).pow(2)
                    swingSlotThrow[slot] = peak * (0.24f + 0.76f * eased)
                }
                t < SWING_HOLD_END_SEC -> {
                    swingSlotThrow[slot] = peak
                }
                t < SWING_RETURN_END_SEC -> {
                    val p = ((t - SWING_HOLD_END_SEC) / (SWING_RETURN_END_SEC - SWING_HOLD_END_SEC)).coerceIn(0f, 1f)
                    swingSlotThrow[slot] = peak * (1f - p).pow(2)
                }
                else -> {
                    swingSlotActive[slot] = false
                    swingSlotThrow[slot] = 0f
                }
            }
        }
    }

    companion object {
        private const val MAX_CONCURRENT_SWINGS = 4
        private const val SWING_ATTACK_SEC = 0.045f
        private const val SWING_HOLD_END_SEC = 0.068f
        private const val SWING_RETURN_END_SEC = 0.175f
    }
}

/**
 * Remembers a [MechanicalPhysicsEngine] and drives its frame-synchronized physics ticker
 * without causing Compose recompositions.
 */
@Composable
fun rememberMechanicalPhysicsEngine(
    viewportWidthProvider: () -> Float,
    viewportHeightProvider: () -> Float,
    tuning: MechanicalTuningParams = MechanicalTuningParams(),
    reducedMotion: Boolean = false,
    hapticsEnabled: Boolean = true,
    onHapticTrigger: ((isDelete: Boolean) -> Unit)? = null
): MechanicalPhysicsEngine {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val hapticEngine = rememberTypewriterHapticEngine(enabled = hapticsEnabled)
    val lifecycleOwner = LocalLifecycleOwner.current

    val engine = remember(scope, haptic, hapticEngine) {
        MechanicalPhysicsEngine(
            scope = scope,
            hapticFeedback = haptic,
            hapticEngine = hapticEngine,
            onHapticTrigger = onHapticTrigger,
            initialTuning = tuning,
            initialReducedMotion = reducedMotion,
            initialHapticsEnabled = hapticsEnabled
        )
    }

    LaunchedEffect(tuning) {
        engine.updateTuning(tuning)
    }

    LaunchedEffect(reducedMotion) {
        engine.setReducedMotion(reducedMotion)
    }

    LaunchedEffect(hapticsEnabled) {
        engine.setHapticsEnabled(hapticsEnabled)
    }

    // Lifecycle-scoped frame loop: pauses completely when backgrounded/paused to protect battery & GPU
    LaunchedEffect(engine, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                while (true) {
                    withFrameNanos { frameTimeNanos ->
                        engine.stepFrame(
                            frameTimeNanos = frameTimeNanos,
                            viewportWidth = viewportWidthProvider(),
                            viewportHeight = viewportHeightProvider()
                        )
                    }
                }
            } finally {
                engine.pauseFrameTicker()
            }
        }
    }

    return engine
}
