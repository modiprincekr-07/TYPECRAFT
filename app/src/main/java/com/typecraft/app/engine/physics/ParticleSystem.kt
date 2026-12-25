package com.typecraft.app.engine.physics

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Pre-allocated atmospheric dust/smoke mote and striker spark simulation.
 * All state is stored in flat primitive arrays so simulation steps and Canvas draws
 * incur zero heap allocations per frame.
 */
class ParticleSystem(
    val moteCapacity: Int = DEFAULT_MOTE_CAPACITY,
    val sparkCapacity: Int = DEFAULT_SPARK_CAPACITY,
    seed: Int = 0x54595045
) {
    companion object {
        const val DEFAULT_MOTE_CAPACITY = 48
        const val DEFAULT_SPARK_CAPACITY = 24
        private const val TWO_PI = (PI * 2.0).toFloat()
        private const val BASE_AIR_DRAG = 1.85f
        private const val SPARK_AIR_DRAG = 4.2f
        private const val SPARK_GRAVITY_PX = 420f
    }

    // Primitive xorshift32 state (zero Random allocations)
    private var rngState: Int = if (seed == 0) 0x1A2B3C4D else seed

    // Ambient smoke / dust motes
    private val moteX = FloatArray(moteCapacity)
    private val moteY = FloatArray(moteCapacity)
    private val moteVx = FloatArray(moteCapacity)
    private val moteVy = FloatArray(moteCapacity)
    private val moteRadius = FloatArray(moteCapacity)
    private val moteBaseAlpha = FloatArray(moteCapacity)
    private val moteAge = FloatArray(moteCapacity)
    private val moteMaxAge = FloatArray(moteCapacity)
    private val motePhase = FloatArray(moteCapacity)
    private val moteTurbulenceFreq = FloatArray(moteCapacity)
    private val moteTurbulenceAmp = FloatArray(moteCapacity)
    private val moteParallax = FloatArray(moteCapacity)

    // Striker impact sparks / ink mist
    private val sparkX = FloatArray(sparkCapacity)
    private val sparkY = FloatArray(sparkCapacity)
    private val sparkVx = FloatArray(sparkCapacity)
    private val sparkVy = FloatArray(sparkCapacity)
    private val sparkRadius = FloatArray(sparkCapacity)
    private val sparkAge = FloatArray(sparkCapacity)
    private val sparkMaxAge = FloatArray(sparkCapacity)
    private val sparkActive = BooleanArray(sparkCapacity)
    private var nextSparkCursor = 0

    private var motesInitialized = false
    private var elapsedSeconds = 0f

    /**
     * Advances ambient motes and active impact sparks by [dtSeconds].
     */
    fun step(
        dtSeconds: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        spotlightX: Float,
        spotlightY: Float,
        carriageVelocityX: Float,
        carriageAccelerationX: Float,
        gravityScale: Float = 1f,
        sparkIntensity: Float = 1f,
        reducedMotion: Boolean = false
    ) {
        if (viewportWidth <= 1f || viewportHeight <= 1f) return
        val dt = dtSeconds.coerceIn(0f, 0.05f)
        if (dt <= 0f) return

        if (!motesInitialized) {
            seedMotes(viewportWidth, viewportHeight)
            motesInitialized = true
        }

        val motionFactor = if (reducedMotion) 0.22f else 1f
        elapsedSeconds += dt * motionFactor

        val effectiveGravity = gravityScale.coerceIn(0.2f, 2.5f)
        val dragFactor = exp(-BASE_AIR_DRAG * dt)
        val effectiveVelX = if (reducedMotion) 0f else carriageVelocityX
        val effectiveAccelX = if (reducedMotion) 0f else carriageAccelerationX
        val coneHeightRef = (viewportHeight * 0.72f).coerceAtLeast(180f)
        val maxConeHalfWidth = (viewportWidth * 0.45f).coerceAtLeast(160f)

        for (i in 0 until moteCapacity) {
            var age = moteAge[i] + dt
            val maxAge = moteMaxAge[i]
            if (age >= maxAge) {
                respawnMote(i, viewportWidth, viewportHeight, resetAge = true)
                age = 0f
            }
            moteAge[i] = age

            var px = moteX[i]
            var py = moteY[i]
            var vx = moteVx[i]
            var vy = moteVy[i]

            // Thermal buoyancy inside spotlight cone vs gentle settling outside
            val coneFactor = computeConeIllumination(
                px = px,
                py = py,
                spotlightX = spotlightX,
                spotlightY = spotlightY,
                coneHeightRef = coneHeightRef,
                maxConeHalfWidth = maxConeHalfWidth
            )
            val buoyancyAccY = (-24f * coneFactor + 7.5f * effectiveGravity) * motionFactor

            // Continuous curl/eddy turbulence
            val phase = motePhase[i]
            val freq = moteTurbulenceFreq[i]
            val amp = moteTurbulenceAmp[i] * motionFactor
            val curlX = sin(elapsedSeconds * freq + phase) * amp
            val curlY = cos(elapsedSeconds * (freq * 0.83f) + phase * 1.3f) * (amp * 0.55f)

            // Aerodynamic carriage wake near capsule/spotlight origin
            val dxSpot = px - spotlightX
            val dySpot = py - spotlightY
            val distSq = dxSpot * dxSpot + dySpot * dySpot
            val wakeProximity = exp(-distSq / (160f * 160f))
            val wakeAccX = effectiveVelX * wakeProximity * 0.55f +
                (if (dxSpot >= 0f) 1f else -1f) * abs(effectiveAccelX) * wakeProximity * 0.015f
            val wakeLiftY = -abs(effectiveVelX) * wakeProximity * 0.14f

            vx = (vx + (curlX + wakeAccX) * dt) * dragFactor
            vy = (vy + (buoyancyAccY + curlY + wakeLiftY) * dt) * dragFactor

            // Horizontal parallax opposite carriage motion for depth
            val parallaxShiftX = -effectiveVelX * moteParallax[i] * dt

            px += vx * dt + parallaxShiftX
            py += vy * dt

            // Soft viewport wrapping
            if (px < -16f) px += viewportWidth + 32f
            if (px > viewportWidth + 16f) px -= viewportWidth + 32f
            if (py < -16f) py = viewportHeight + 12f
            if (py > viewportHeight + 16f) py = -12f

            moteX[i] = px
            moteY[i] = py
            moteVx[i] = vx
            moteVy[i] = vy
        }

        // Advance striker impact sparks
        val sparkDrag = exp(-SPARK_AIR_DRAG * dt)
        val sparkGravity = SPARK_GRAVITY_PX * effectiveGravity
        val activeScale = sparkIntensity.coerceIn(0f, 2f)
        if (reducedMotion || activeScale <= 0.01f) {
            for (i in 0 until sparkCapacity) {
                sparkActive[i] = false
            }
            return
        }

        for (i in 0 until sparkCapacity) {
            if (!sparkActive[i]) continue
            val age = sparkAge[i] + dt
            if (age >= sparkMaxAge[i]) {
                sparkActive[i] = false
                continue
            }
            sparkAge[i] = age

            val vx = sparkVx[i] * sparkDrag
            val vy = (sparkVy[i] + sparkGravity * dt) * sparkDrag
            sparkVx[i] = vx
            sparkVy[i] = vy
            sparkX[i] += vx * dt
            sparkY[i] += vy * dt
        }
    }

    /**
     * Emits a short burst of striker dust/sparks at the impact point using pre-allocated slots.
     */
    fun emitSparks(
        originX: Float,
        originY: Float,
        carriageVelocityX: Float,
        isDelete: Boolean,
        isCarriageReturn: Boolean = false,
        intensity: Float = 1f,
        reducedMotion: Boolean = false
    ) {
        if (reducedMotion || intensity <= 0.05f) return
        val baseCount = when {
            isCarriageReturn -> 6
            isDelete -> 2
            else -> 4
        }
        val count = (baseCount * intensity.coerceIn(0.25f, 1.8f)).toInt().coerceIn(1, sparkCapacity)
        val lateralBias = if (isDelete) -45f else 35f

        for (n in 0 until count) {
            val idx = nextSparkCursor
            nextSparkCursor = (nextSparkCursor + 1) % sparkCapacity

            val spreadAngle = -PI.toFloat() * 0.5f + (nextRandomFloat() - 0.5f) * 1.65f
            val speed = (65f + nextRandomFloat() * 145f) * intensity.coerceIn(0.4f, 1.5f)
            sparkX[idx] = originX + (nextRandomFloat() - 0.5f) * 8f
            sparkY[idx] = originY - 2f + (nextRandomFloat() - 0.5f) * 4f
            sparkVx[idx] = cos(spreadAngle) * speed + lateralBias + carriageVelocityX * 0.16f
            sparkVy[idx] = sin(spreadAngle) * speed - (if (isCarriageReturn) 35f else 15f)
            sparkRadius[idx] = 0.9f + nextRandomFloat() * 1.6f
            sparkAge[idx] = 0f
            sparkMaxAge[idx] = 0.22f + nextRandomFloat() * 0.26f
            sparkActive[idx] = true
        }
    }

    /**
     * Draws illuminated dust motes and active impact sparks with zero allocations.
     */
    fun draw(
        drawScope: DrawScope,
        spotlightX: Float,
        spotlightY: Float,
        bloomMultiplier: Float,
        moteColor: Color,
        sparkColor: Color,
        isDarkTheme: Boolean,
        reducedMotion: Boolean
    ) {
        if (!motesInitialized) return
        val width = drawScope.size.width
        val height = drawScope.size.height
        if (width <= 1f || height <= 1f) return

        val coneHeightRef = (height * 0.72f).coerceAtLeast(180f)
        val maxConeHalfWidth = (width * 0.45f).coerceAtLeast(160f)
        val themeVisibility = if (isDarkTheme) 1.0f else 0.45f
        val motionAlphaScale = if (reducedMotion) 0.5f else 1.0f
        val safeBloom = bloomMultiplier.coerceIn(0.5f, 1.6f)

        for (i in 0 until moteCapacity) {
            val px = moteX[i]
            val py = moteY[i]
            val lifeRatio = (moteAge[i] / moteMaxAge[i]).coerceIn(0f, 1f)
            // Smooth fade-in and fade-out envelope: sin(pi * lifeRatio)
            val lifeEnvelope = sin(lifeRatio * PI.toFloat()).coerceIn(0f, 1f)
            val coneFactor = computeConeIllumination(
                px = px,
                py = py,
                spotlightX = spotlightX,
                spotlightY = spotlightY,
                coneHeightRef = coneHeightRef,
                maxConeHalfWidth = maxConeHalfWidth
            )
            val ambientFloor = if (isDarkTheme) 0.05f else 0.12f
            val alpha = (moteBaseAlpha[i] * lifeEnvelope * (ambientFloor + coneFactor * 0.95f) *
                themeVisibility * motionAlphaScale * safeBloom).coerceIn(0f, 0.75f)

            if (alpha > 0.005f) {
                drawScope.drawCircle(
                    color = moteColor.copy(alpha = alpha),
                    radius = moteRadius[i],
                    center = Offset(px, py)
                )
            }
        }

        if (reducedMotion) return
        for (i in 0 until sparkCapacity) {
            if (!sparkActive[i]) continue
            val lifeRatio = (sparkAge[i] / sparkMaxAge[i]).coerceIn(0f, 1f)
            val inv = 1f - lifeRatio
            val alpha = (inv * inv * themeVisibility * safeBloom).coerceIn(0f, 0.95f)
            if (alpha > 0.01f) {
                drawScope.drawCircle(
                    color = sparkColor.copy(alpha = alpha),
                    radius = sparkRadius[i] * (0.55f + 0.45f * inv),
                    center = Offset(sparkX[i], sparkY[i])
                )
            }
        }
    }

    /**
     * Exposes mote X coordinate for inspection in unit tests without exposing mutable arrays.
     */
    internal fun moteXAt(index: Int): Float = moteX[index]

    internal fun activeSparkCount(): Int {
        var count = 0
        for (i in 0 until sparkCapacity) {
            if (sparkActive[i]) count++
        }
        return count
    }

    private fun seedMotes(viewportWidth: Float, viewportHeight: Float) {
        for (i in 0 until moteCapacity) {
            respawnMote(i, viewportWidth, viewportHeight, resetAge = false)
        }
    }

    private fun respawnMote(index: Int, viewportWidth: Float, viewportHeight: Float, resetAge: Boolean) {
        moteX[index] = nextRandomFloat() * viewportWidth
        moteY[index] = nextRandomFloat() * viewportHeight
        moteVx[index] = (nextRandomFloat() - 0.5f) * 14f
        moteVy[index] = -6f - nextRandomFloat() * 16f
        moteRadius[index] = 0.85f + nextRandomFloat() * 1.9f
        moteBaseAlpha[index] = 0.14f + nextRandomFloat() * 0.28f
        val maxAge = 4.5f + nextRandomFloat() * 6.5f
        moteMaxAge[index] = maxAge
        moteAge[index] = if (resetAge) 0f else nextRandomFloat() * maxAge
        motePhase[index] = nextRandomFloat() * TWO_PI
        moteTurbulenceFreq[index] = 0.65f + nextRandomFloat() * 1.35f
        moteTurbulenceAmp[index] = 10f + nextRandomFloat() * 18f
        moteParallax[index] = 0.03f + nextRandomFloat() * 0.09f
    }

    private fun computeConeIllumination(
        px: Float,
        py: Float,
        spotlightX: Float,
        spotlightY: Float,
        coneHeightRef: Float,
        maxConeHalfWidth: Float
    ): Float {
        val dyAboveOrigin = spotlightY - py
        if (dyAboveOrigin < -48f) return 0f
        val heightNorm = ((dyAboveOrigin + 48f) / coneHeightRef).coerceIn(0f, 1.25f)
        val halfWidth = 36f + heightNorm * maxConeHalfWidth
        val lateralRatio = abs(px - spotlightX) / halfWidth
        if (lateralRatio >= 1f) return 0f
        val lateralFalloff = 1f - lateralRatio * lateralRatio
        val verticalFalloff = (1f - (heightNorm - 0.18f).coerceAtLeast(0f) * 0.65f).coerceIn(0.15f, 1f)
        return (lateralFalloff * verticalFalloff).coerceIn(0f, 1f)
    }

    private fun nextRandomFloat(): Float {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rngState = x
        val positive = x and 0x7FFFFFFF
        return positive.toFloat() / 0x7FFFFFFF.toFloat()
    }
}
