package com.typewriter.notes.app.engine.physics

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Pre-allocated mechanical particle, 4-point star, and web-filament simulation.
 *
 * Particles are mechanically coupled to the carriage and horizontal rail rather than
 * scattered randomly across the full screen. All arrays and reusable [Path] objects are
 * pre-allocated for zero heap allocations inside simulation and draw loops.
 */
class ParticleSystem(
    val moteCapacity: Int = DEFAULT_MOTE_CAPACITY,
    val sparkCapacity: Int = DEFAULT_SPARK_CAPACITY,
    seed: Int = 0x54595045
) {
    companion object {
        const val DEFAULT_MOTE_CAPACITY = 36
        const val DEFAULT_SPARK_CAPACITY = 20
        private const val CARRIAGE_ATTACHED_COUNT = 10
        private const val RAIL_ATTACHED_COUNT = 14
        private const val CARRIAGE_STAR_COUNT = 7
        private const val STRAND_COUNT_PER_SIDE = 5
        private const val WHITE_WIRE_STRANDS = 6
        private const val WHITE_WIRE_NODES = 4
        private const val TWO_PI = (PI * 2.0).toFloat()
        private const val BASE_AIR_DRAG = 2.1f
        private const val SPARK_AIR_DRAG = 4.4f
        private const val SPARK_GRAVITY_PX = 380f
    }

    private var rngState: Int = if (seed == 0) 0x1A2B3C4D else seed

    // Mechanically coupled motes & stars
    // 0 until CARRIAGE_ATTACHED_COUNT -> tethered around carriage (local dx, dy relative to carriage)
    // CARRIAGE_ATTACHED_COUNT until CARRIAGE_ATTACHED_COUNT + RAIL_ATTACHED_COUNT -> tethered along rail
    // remainder -> restrained atmospheric motes rising gently in the carriage spotlight cone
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
    private val moteIsStar = BooleanArray(moteCapacity)
    private val moteAnchorFraction = FloatArray(moteCapacity)
    private val moteOffsetX = FloatArray(moteCapacity)
    private val moteOffsetY = FloatArray(moteCapacity)

    // Striker impact sparks / trails
    private val sparkX = FloatArray(sparkCapacity)
    private val sparkY = FloatArray(sparkCapacity)
    private val sparkOriginX = FloatArray(sparkCapacity)
    private val sparkOriginY = FloatArray(sparkCapacity)
    private val sparkVx = FloatArray(sparkCapacity)
    private val sparkVy = FloatArray(sparkCapacity)
    private val sparkRadius = FloatArray(sparkCapacity)
    private val sparkAge = FloatArray(sparkCapacity)
    private val sparkMaxAge = FloatArray(sparkCapacity)
    private val sparkActive = BooleanArray(sparkCapacity)
    private var nextSparkCursor = 0

    // Pre-allocated strand paths & metadata (zero draw allocations)
    private val leftStrandPaths = Array(STRAND_COUNT_PER_SIDE) { Path() }
    private val rightStrandPaths = Array(STRAND_COUNT_PER_SIDE) { Path() }
    private val carriageLoopPaths = Array(4) { Path() }
    private val strandSagOffsets = floatArrayOf(-10f, -4f, 3f, 9f, 16f)
    private val strandPhases = floatArrayOf(0.2f, 1.3f, 2.6f, 3.9f, 5.1f)
    private val strandStrokeThin = Stroke(width = 0.75f, cap = StrokeCap.Round)
    private val strandStrokeFine = Stroke(width = 0.55f, cap = StrokeCap.Round)

    // Pre-allocated Verlet gravity + elasticity state for white tangled gear-to-carriage wires
    private val wirePaths = Array(WHITE_WIRE_STRANDS) { Path() }
    private val wireNodeX = FloatArray(WHITE_WIRE_STRANDS * WHITE_WIRE_NODES)
    private val wireNodeY = FloatArray(WHITE_WIRE_STRANDS * WHITE_WIRE_NODES)
    private val wirePrevX = FloatArray(WHITE_WIRE_STRANDS * WHITE_WIRE_NODES)
    private val wirePrevY = FloatArray(WHITE_WIRE_STRANDS * WHITE_WIRE_NODES)
    private val wireSlackFactor = floatArrayOf(1.06f, 1.18f, 1.28f, 1.08f, 1.20f, 1.32f)
    private val wireSagBiasY = floatArrayOf(5.5f, 9.0f, 13.0f, 6.0f, 9.5f, 13.5f)
    private var wiresInitialized = false
    private val whiteWireStroke = Stroke(width = 1.25f, cap = StrokeCap.Round)
    private val whiteWireThinStroke = Stroke(width = 0.85f, cap = StrokeCap.Round)
    // Pre-allocated carriage-attached micro-star cluster (relative offsets around carriage)
    private val carriageStarRelX = floatArrayOf(-30f, -19f, -9f, 4f, 16f, 27f, -24f)
    private val carriageStarRelY = floatArrayOf(-16f, -24f, -13f, -22f, -18f, -12f, 11f)
    private val carriageStarLagWeights = floatArrayOf(0.022f, 0.030f, 0.016f, 0.019f, 0.027f, 0.034f, 0.025f)
    private val carriageStarPhases = floatArrayOf(0.3f, 1.4f, 2.5f, 3.6f, 4.7f, 5.4f, 0.9f)
    private val carriageStarSizes = floatArrayOf(1.1f, 1.45f, 0.95f, 1.3f, 1.15f, 0.9f, 1.0f)
    private val carriageStarTrailX = FloatArray(CARRIAGE_STAR_COUNT)

    private var motesInitialized = false
    private var elapsedSeconds = 0f
    private var smoothedVelocityLag = 0f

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
            seedMotes(viewportWidth, viewportHeight, spotlightX, spotlightY)
            motesInitialized = true
        }

        val motionFactor = if (reducedMotion) 0.2f else 1f
        elapsedSeconds += dt * motionFactor

        val effectiveVelX = if (reducedMotion) 0f else carriageVelocityX
        val effectiveAccelX = if (reducedMotion) 0f else carriageAccelerationX
        val lagSmoothing = (dt * 7.5f).coerceIn(0f, 1f)
        smoothedVelocityLag += (effectiveVelX - smoothedVelocityLag) * lagSmoothing

        // Advance lightweight carriage-attached star inertia trails (exponential decay toward rest)
        val starSpringBlend = (dt * 11f).coerceIn(0f, 1f)
        for (i in 0 until CARRIAGE_STAR_COUNT) {
            val targetTrailX = if (reducedMotion) {
                0f
            } else {
                (-smoothedVelocityLag * carriageStarLagWeights[i]).coerceIn(-24f, 24f)
            }
            carriageStarTrailX[i] += (targetTrailX - carriageStarTrailX[i]) * starSpringBlend
        }

        val effectiveGravity = gravityScale.coerceIn(0.2f, 2.5f)
        val dragFactor = exp(-BASE_AIR_DRAG * dt)
        val railLeft = viewportWidth * 0.06f
        val railSpan = (viewportWidth * 0.88f).coerceAtLeast(40f)
        val railEndIndex = (CARRIAGE_ATTACHED_COUNT + RAIL_ATTACHED_COUNT).coerceAtMost(moteCapacity)

        for (i in 0 until moteCapacity) {
            var age = moteAge[i] + dt
            if (age >= moteMaxAge[i]) {
                respawnMote(i, viewportWidth, viewportHeight, spotlightX, spotlightY, resetAge = true)
                age = 0f
            }
            moteAge[i] = age

            val phase = motePhase[i]
            val freq = moteTurbulenceFreq[i]
            val amp = moteTurbulenceAmp[i] * motionFactor

            when {
                // Group 1: Mechanically attached to the carriage housing (orbit & trail behind velocity)
                i < CARRIAGE_ATTACHED_COUNT -> {
                    val swayX = sin(elapsedSeconds * freq + phase) * (amp * 0.35f)
                    val swayY = cos(elapsedSeconds * (freq * 0.9f) + phase) * (amp * 0.28f)
                    val targetX = spotlightX + moteOffsetX[i] - smoothedVelocityLag * 0.018f + swayX
                    val targetY = spotlightY + moteOffsetY[i] + swayY
                    val pull = (dt * 9.5f).coerceIn(0f, 1f)
                    moteX[i] += (targetX - moteX[i]) * pull
                    moteY[i] += (targetY - moteY[i]) * pull
                }
                // Group 2: Mechanically settled along the horizontal carriage rail
                i < railEndIndex -> {
                    val baseRailX = railLeft + moteAnchorFraction[i] * railSpan
                    val swayX = sin(elapsedSeconds * (freq * 0.7f) + phase) * (amp * 0.22f)
                    val swayY = cos(elapsedSeconds * freq + phase) * (amp * 0.20f)
                    val wakeShiftX = if (abs(baseRailX - spotlightX) < 120f) {
                        effectiveVelX * 0.012f
                    } else {
                        0f
                    }
                    moteX[i] = baseRailX + swayX + wakeShiftX
                    moteY[i] = spotlightY + moteOffsetY[i] + swayY
                }
                // Group 3: Restrained atmospheric motes rising within the lit zone above the carriage
                else -> {
                    var px = moteX[i]
                    var py = moteY[i]
                    var vx = moteVx[i]
                    var vy = moteVy[i]

                    val curlX = sin(elapsedSeconds * freq + phase) * amp
                    val curlY = cos(elapsedSeconds * (freq * 0.85f) + phase * 1.2f) * (amp * 0.5f)
                    val dxSpot = px - spotlightX
                    val dySpot = py - spotlightY
                    val proximity = exp(-(dxSpot * dxSpot + dySpot * dySpot) / (135f * 135f))

                    val buoyancyY = (-20f * proximity + 5f * effectiveGravity) * motionFactor
                    val wakeX = effectiveVelX * proximity * 0.42f +
                        (if (dxSpot >= 0f) 1f else -1f) * abs(effectiveAccelX) * proximity * 0.01f

                    vx = (vx + (curlX + wakeX) * dt) * dragFactor
                    vy = (vy + (buoyancyY + curlY) * dt) * dragFactor

                    px += vx * dt - effectiveVelX * moteParallax[i] * dt
                    py += vy * dt

                    // Keep restrained within local carriage illumination region
                    val maxRadiusX = (viewportWidth * 0.42f).coerceAtLeast(120f)
                    if (abs(px - spotlightX) > maxRadiusX || py < spotlightY - viewportHeight * 0.58f || py > spotlightY + 72f) {
                        respawnMote(i, viewportWidth, viewportHeight, spotlightX, spotlightY, resetAge = true)
                    } else {
                        moteX[i] = px
                        moteY[i] = py
                        moteVx[i] = vx
                        moteVy[i] = vy
                    }
                }
            }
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
            isCarriageReturn -> 5
            isDelete -> 2
            else -> 3
        }
        val count = (baseCount * intensity.coerceIn(0.25f, 1.6f)).toInt().coerceIn(1, sparkCapacity)
        val lateralBias = if (isDelete) -36f else 28f

        for (n in 0 until count) {
            val idx = nextSparkCursor
            nextSparkCursor = (nextSparkCursor + 1) % sparkCapacity

            val spreadAngle = -PI.toFloat() * 0.5f + (nextRandomFloat() - 0.5f) * 1.55f
            val speed = (48f + nextRandomFloat() * 115f) * intensity.coerceIn(0.4f, 1.4f)
            sparkX[idx] = originX + (nextRandomFloat() - 0.5f) * 10f
            sparkY[idx] = originY - 4f + (nextRandomFloat() - 0.5f) * 4f
            sparkOriginX[idx] = originX
            sparkOriginY[idx] = originY
            sparkVx[idx] = cos(spreadAngle) * speed + lateralBias + carriageVelocityX * 0.14f
            sparkVy[idx] = sin(spreadAngle) * speed - (if (isCarriageReturn) 28f else 12f)
            sparkRadius[idx] = 0.8f + nextRandomFloat() * 1.3f
            sparkAge[idx] = 0f
            sparkMaxAge[idx] = 0.20f + nextRandomFloat() * 0.22f
            sparkActive[idx] = true
        }
    }

    /**
     * Renders translucent web-like silk filaments anchored between the rail brackets and the
     * moving carriage, deforming smoothly with velocity and responding to nearby light.
     */
    fun drawWebFilaments(
        drawScope: DrawScope,
        railLeftX: Float,
        railRightX: Float,
        railY: Float,
        carriageX: Float,
        carriageY: Float,
        spotlightX: Float,
        bloomMultiplier: Float,
        strandColor: Color,
        isDarkTheme: Boolean,
        reducedMotion: Boolean
    ) {
        val clampedCarriageX = carriageX.coerceIn(railLeftX + 6f, (railRightX - 6f).coerceAtLeast(railLeftX + 6f))
        val baseAlpha = (if (isDarkTheme) 0.22f else 0.14f) * bloomMultiplier.coerceIn(0.5f, 1.4f)
        val motionScale = if (reducedMotion) 0.15f else 1f
        val velocityFlex = (smoothedVelocityLag * 0.015f).coerceIn(-18f, 18f) * motionScale

        // Left rail bracket -> Carriage strands
        for (i in 0 until STRAND_COUNT_PER_SIDE) {
            val path = leftStrandPaths[i]
            path.reset()
            val yOff = strandSagOffsets[i]
            val sway = sin(elapsedSeconds * (1.2f + i * 0.25f) + strandPhases[i]) * 4.5f * motionScale
            val startX = railLeftX + (i % 2) * 8f
            val startY = railY + (i - 2) * 1.4f
            val endX = clampedCarriageX - 14f
            val endY = carriageY + (i - 2) * 1.8f

            val spanRatio = ((endX - startX) / (railRightX - railLeftX).coerceAtLeast(1f)).coerceIn(0.05f, 1f)
            val slack = (1.15f - spanRatio * 0.65f).coerceIn(0.35f, 1.25f)
            val c1x = startX + (endX - startX) * 0.34f
            val c1y = startY + yOff * slack + sway + velocityFlex * 0.4f
            val c2x = startX + (endX - startX) * 0.72f
            val c2y = endY + yOff * 0.75f * slack - sway * 0.6f - velocityFlex * 0.3f

            path.moveTo(startX, startY)
            path.cubicTo(c1x, c1y, c2x, c2y, endX, endY)

            val distFromSpot = abs((startX + endX) * 0.5f - spotlightX)
            val litBoost = (1f - (distFromSpot / 260f).coerceIn(0f, 0.75f))
            val alpha = (baseAlpha * (0.45f + litBoost * 0.75f)).coerceIn(0.02f, 0.42f)
            drawScope.drawPath(
                path = path,
                color = strandColor.copy(alpha = alpha),
                style = if (i % 2 == 0) strandStrokeThin else strandStrokeFine
            )
        }

        // Carriage -> Right rail bracket strands
        for (i in 0 until STRAND_COUNT_PER_SIDE) {
            val path = rightStrandPaths[i]
            path.reset()
            val yOff = strandSagOffsets[(i + 2) % STRAND_COUNT_PER_SIDE]
            val sway = cos(elapsedSeconds * (1.1f + i * 0.22f) + strandPhases[i]) * 4.2f * motionScale
            val startX = clampedCarriageX + 14f
            val startY = carriageY + (i - 2) * 1.6f
            val endX = railRightX - (i % 2) * 8f
            val endY = railY + (i - 2) * 1.3f

            val spanRatio = ((endX - startX) / (railRightX - railLeftX).coerceAtLeast(1f)).coerceIn(0.05f, 1f)
            val slack = (1.15f - spanRatio * 0.65f).coerceIn(0.35f, 1.25f)
            val c1x = startX + (endX - startX) * 0.28f
            val c1y = startY + yOff * 0.8f * slack + sway + velocityFlex * 0.35f
            val c2x = startX + (endX - startX) * 0.68f
            val c2y = endY + yOff * slack - sway * 0.5f

            path.moveTo(startX, startY)
            path.cubicTo(c1x, c1y, c2x, c2y, endX, endY)

            val distFromSpot = abs((startX + endX) * 0.5f - spotlightX)
            val litBoost = (1f - (distFromSpot / 260f).coerceIn(0f, 0.75f))
            val alpha = (baseAlpha * (0.42f + litBoost * 0.75f)).coerceIn(0.02f, 0.40f)
            drawScope.drawPath(
                path = path,
                color = strandColor.copy(alpha = alpha),
                style = if (i % 2 == 1) strandStrokeThin else strandStrokeFine
            )
        }

        // Fine threads draped immediately around the carriage housing
        for (i in 0 until carriageLoopPaths.size) {
            val path = carriageLoopPaths[i]
            path.reset()
            val dir = if (i < 2) -1f else 1f
            val spread = 16f + (i % 2) * 14f
            val dip = 10f + (i % 2) * 7f
            val sway = sin(elapsedSeconds * 1.9f + i * 1.7f) * 2.5f * motionScale
            val sx = clampedCarriageX + dir * 8f
            val sy = carriageY + 2f
            val ex = clampedCarriageX + dir * (spread + 18f)
            val ey = railY + (if (i % 2 == 0) 1.5f else -1.5f)
            path.moveTo(sx, sy)
            path.quadraticTo(
                clampedCarriageX + dir * (spread * 0.9f) - velocityFlex * 0.25f,
                carriageY + dip + sway,
                ex,
                ey
            )
            drawScope.drawPath(
                path = path,
                color = strandColor.copy(alpha = (baseAlpha * 0.95f).coerceIn(0.03f, 0.45f)),
                style = strandStrokeFine
            )
        }
    }

    /**
     * Renders restrained glowing motes, 4-point star points of light, and active striker trails.
     */
    fun draw(
        drawScope: DrawScope,
        spotlightX: Float,
        spotlightY: Float,
        bloomMultiplier: Float,
        moteColor: Color,
        sparkColor: Color,
        isDarkTheme: Boolean,
        reducedMotion: Boolean,
        includeSparks: Boolean = true
    ) {
        if (!motesInitialized) return
        val width = drawScope.size.width
        val height = drawScope.size.height
        if (width <= 1f || height <= 1f) return

        val themeVisibility = if (isDarkTheme) 1.0f else 0.50f
        val motionAlphaScale = if (reducedMotion) 0.55f else 1.0f
        val safeBloom = bloomMultiplier.coerceIn(0.45f, 1.55f)
        val litRadiusSq = (230f * 230f)

        for (i in 0 until moteCapacity) {
            val px = moteX[i]
            val py = moteY[i]
            val lifeRatio = (moteAge[i] / moteMaxAge[i]).coerceIn(0f, 1f)
            val lifeEnvelope = sin(lifeRatio * PI.toFloat()).coerceIn(0.25f, 1f)
            val shimmer = 0.72f + 0.28f * sin(elapsedSeconds * (2.2f + moteTurbulenceFreq[i]) + motePhase[i])

            val dx = px - spotlightX
            val dy = py - spotlightY
            val proximity = exp(-(dx * dx + dy * dy) / litRadiusSq)
            val floor = if (i < CARRIAGE_ATTACHED_COUNT) 0.42f else 0.14f
            val alpha = (moteBaseAlpha[i] * lifeEnvelope * shimmer * (floor + proximity * 0.86f) *
                themeVisibility * motionAlphaScale * safeBloom).coerceIn(0f, 0.88f)

            if (alpha <= 0.01f) continue

            if (moteIsStar[i]) {
                val needleLen = moteRadius[i] * (2.5f + shimmer * 1.1f)
                val starColor = moteColor.copy(alpha = alpha)
                drawScope.drawLine(
                    color = starColor,
                    start = Offset(px - needleLen, py),
                    end = Offset(px + needleLen, py),
                    strokeWidth = 0.9f,
                    cap = StrokeCap.Round
                )
                drawScope.drawLine(
                    color = starColor,
                    start = Offset(px, py - needleLen),
                    end = Offset(px, py + needleLen),
                    strokeWidth = 0.9f,
                    cap = StrokeCap.Round
                )
                drawScope.drawCircle(
                    color = moteColor.copy(alpha = (alpha * 1.1f).coerceAtMost(0.95f)),
                    radius = moteRadius[i] * 0.75f,
                    center = Offset(px, py)
                )
            } else {
                drawScope.drawCircle(
                    color = moteColor.copy(alpha = alpha),
                    radius = moteRadius[i],
                    center = Offset(px, py)
                )
            }
        }

        if (reducedMotion || !includeSparks) return
        for (i in 0 until sparkCapacity) {
            if (!sparkActive[i]) continue
            val lifeRatio = (sparkAge[i] / sparkMaxAge[i]).coerceIn(0f, 1f)
            val inv = 1f - lifeRatio
            val alpha = (inv * inv * themeVisibility * safeBloom).coerceIn(0f, 0.92f)
            if (alpha > 0.01f) {
                drawScope.drawCircle(
                    color = sparkColor.copy(alpha = alpha),
                    radius = sparkRadius[i] * (0.5f + 0.5f * inv),
                    center = Offset(sparkX[i], sparkY[i])
                )
            }
        }
    }

    /**
     * Draws active striker/return micro-sparks anchored relative to the miniature machine deck's
     * striker hit point without duplicating motes.
     */
    fun drawLocalSparks(
        drawScope: DrawScope,
        strikeX: Float,
        strikeY: Float,
        bloomMultiplier: Float,
        sparkColor: Color,
        isDarkTheme: Boolean,
        reducedMotion: Boolean
    ) {
        if (reducedMotion) return
        val themeVisibility = if (isDarkTheme) 1.0f else 0.65f
        val safeBloom = bloomMultiplier.coerceIn(0.45f, 1.55f)
        for (i in 0 until sparkCapacity) {
            if (!sparkActive[i]) continue
            val lifeRatio = (sparkAge[i] / sparkMaxAge[i]).coerceIn(0f, 1f)
            val inv = 1f - lifeRatio
            val alpha = (inv * inv * themeVisibility * safeBloom).coerceIn(0f, 0.94f)
            if (alpha > 0.01f) {
                val dx = sparkX[i] - sparkOriginX[i]
                val dy = sparkY[i] - sparkOriginY[i]
                drawScope.drawCircle(
                    color = sparkColor.copy(alpha = alpha),
                    radius = sparkRadius[i] * (0.5f + 0.55f * inv),
                    center = Offset(strikeX + dx, strikeY + dy)
                )
            }
        }
    }

    /**
     * Draws a restrained cluster of tiny 4-point glowing stars tethered directly to the moving
     * carriage inside the Machine Deck. Stars follow carriage motion with relative inertial trail,
     * fade naturally, and never enter readable paper text regions.
     */
    fun drawCarriageAttachedStars(
        drawScope: DrawScope,
        carriageX: Float,
        carriageY: Float,
        lightIntensity: Float,
        starColor: Color,
        isDarkTheme: Boolean,
        reducedMotion: Boolean
    ) {
        val safeLight = lightIntensity.coerceIn(0.1f, 1.35f)
        val themeScale = if (isDarkTheme) 0.92f else 0.48f
        val motionScale = if (reducedMotion) 0.15f else 1.0f
        val maxY = (drawScope.size.height - 4f).coerceAtLeast(8f)
        val minY = 4f
        val maxX = (drawScope.size.width - 4f).coerceAtLeast(8f)

        for (i in 0 until CARRIAGE_STAR_COUNT) {
            val driftX = sin(elapsedSeconds * 1.4f + carriageStarPhases[i]) * 2.2f * motionScale
            val driftY = cos(elapsedSeconds * 1.15f + carriageStarPhases[i] * 1.3f) * 1.6f * motionScale
            val sx = (carriageX + carriageStarRelX[i] + carriageStarTrailX[i] + driftX).coerceIn(4f, maxX)
            val sy = (carriageY + carriageStarRelY[i] + driftY).coerceIn(minY, maxY)

            val shimmer = 0.55f + 0.45f * sin(elapsedSeconds * (1.8f + i * 0.25f) + carriageStarPhases[i])
            val trailBoost = (abs(carriageStarTrailX[i]) / 18f).coerceIn(0f, 0.28f)
            val alpha = ((0.32f + shimmer * 0.42f + trailBoost) * themeScale * safeLight).coerceIn(0.05f, 0.82f)
            val needle = carriageStarSizes[i] * (2.2f + shimmer * 0.9f)

            val sc = starColor.copy(alpha = alpha)
            drawScope.drawLine(
                color = sc,
                start = Offset(sx - needle, sy),
                end = Offset(sx + needle, sy),
                strokeWidth = 0.85f,
                cap = StrokeCap.Round
            )
            drawScope.drawLine(
                color = sc,
                start = Offset(sx, sy - needle),
                end = Offset(sx, sy + needle),
                strokeWidth = 0.85f,
                cap = StrokeCap.Round
            )
            drawScope.drawCircle(
                color = starColor.copy(alpha = (alpha * 1.1f).coerceAtMost(0.95f)),
                radius = carriageStarSizes[i] * 0.65f,
                center = Offset(sx, sy)
            )
        }
    }

    /**
     * Simulates gravity + Hookean elasticity on 6 tangled off-white cable loops anchored directly
     * beneath the left and right platen gears into the moving carriage underside, with zero heap allocations.
     */
    fun stepAndDrawWhiteTangledWires(
        drawScope: DrawScope,
        dtSeconds: Float,
        leftGearX: Float,
        rightGearX: Float,
        gearAnchorY: Float,
        carriageX: Float,
        carriageY: Float,
        carriageVelocityX: Float,
        wireColor: Color,
        shadowColor: Color,
        lightIntensity: Float,
        reducedMotion: Boolean
    ) {
        val dt = dtSeconds.coerceIn(0.004f, 0.032f)
        val motionScale = if (reducedMotion) 0.10f else 1.0f
        val maxY = (drawScope.size.height - 2f).coerceAtLeast(gearAnchorY + 6f)

        if (!wiresInitialized) {
            for (s in 0 until WHITE_WIRE_STRANDS) {
                val isLeft = s < 3
                val idxLocal = s % 3
                val startX = if (isLeft) leftGearX + (idxLocal - 1) * 2.5f else rightGearX + (idxLocal - 1) * 2.5f
                val endX = carriageX + if (isLeft) (-8f - idxLocal * 3f) else (8f + idxLocal * 3f)
                val endY = carriageY + 5f + idxLocal * 1.2f
                val base = s * WHITE_WIRE_NODES
                for (n in 0 until WHITE_WIRE_NODES) {
                    val t = n / (WHITE_WIRE_NODES - 1).toFloat()
                    val x = startX + (endX - startX) * t
                    val sag = sin(t * PI.toFloat()) * wireSagBiasY[s]
                    val y = (gearAnchorY + (endY - gearAnchorY) * t + sag).coerceAtMost(maxY)
                    wireNodeX[base + n] = x
                    wireNodeY[base + n] = y
                    wirePrevX[base + n] = x
                    wirePrevY[base + n] = y
                }
            }
            wiresInitialized = true
        }

        val gravity = 820f * dt * dt
        val lateralInertia = (-carriageVelocityX * 0.00055f * motionScale).coerceIn(-2.4f, 2.4f)
        val damping = if (reducedMotion) 0.70f else 0.88f

        for (s in 0 until WHITE_WIRE_STRANDS) {
            val isLeft = s < 3
            val idxLocal = s % 3
            val startX = if (isLeft) leftGearX + (idxLocal - 1) * 2.5f else rightGearX + (idxLocal - 1) * 2.5f
            val startY = gearAnchorY + (idxLocal * 0.9f)
            val endX = carriageX + if (isLeft) (-8f - idxLocal * 3.2f) else (8f + idxLocal * 3.2f)
            val endY = carriageY + 5.5f + idxLocal * 1.0f
            val base = s * WHITE_WIRE_NODES

            // Pin gear anchor (0) and moving carriage terminal (3)
            wireNodeX[base] = startX
            wireNodeY[base] = startY
            wireNodeX[base + 3] = endX
            wireNodeY[base + 3] = endY

            // Verlet integration on free middle nodes (1, 2)
            for (n in 1..2) {
                val i = base + n
                val curX = wireNodeX[i]
                val curY = wireNodeY[i]
                val vx = (curX - wirePrevX[i]) * damping
                val vy = (curY - wirePrevY[i]) * damping
                wirePrevX[i] = curX
                wirePrevY[i] = curY
                val gentleSway = sin(elapsedSeconds * (1.8f + idxLocal * 0.4f) + s * 1.3f) * 0.18f * motionScale
                wireNodeX[i] = curX + vx + lateralInertia + gentleSway
                wireNodeY[i] = (curY + vy + gravity).coerceIn(gearAnchorY - 4f, maxY)
            }

            // Distance / elastic constraint relaxation (3 iterations)
            val chord = kotlin.math.hypot((endX - startX).toDouble(), (endY - startY).toDouble()).toFloat()
            val restSeg = (maxOf(chord * wireSlackFactor[s], 28f) / 3f)
            for (iter in 0 until 3) {
                for (n in 0 until WHITE_WIRE_NODES - 1) {
                    val i0 = base + n
                    val i1 = base + n + 1
                    val dx = wireNodeX[i1] - wireNodeX[i0]
                    val dy = wireNodeY[i1] - wireNodeY[i0]
                    val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(0.001f)
                    val diff = (dist - restSeg) / dist
                    val stiffness = 0.58f
                    if (n == 0) {
                        wireNodeX[i1] -= dx * diff * stiffness
                        wireNodeY[i1] = (wireNodeY[i1] - dy * diff * stiffness).coerceIn(gearAnchorY - 4f, maxY)
                    } else if (n == WHITE_WIRE_NODES - 2) {
                        wireNodeX[i0] += dx * diff * stiffness
                        wireNodeY[i0] = (wireNodeY[i0] + dy * diff * stiffness).coerceIn(gearAnchorY - 4f, maxY)
                    } else {
                        val half = 0.5f * diff * stiffness
                        wireNodeX[i0] += dx * half
                        wireNodeY[i0] = (wireNodeY[i0] + dy * half).coerceIn(gearAnchorY - 4f, maxY)
                        wireNodeX[i1] -= dx * half
                        wireNodeY[i1] = (wireNodeY[i1] - dy * diff * 0.5f * stiffness).coerceIn(gearAnchorY - 4f, maxY)
                    }
                }
                wireNodeX[base] = startX
                wireNodeY[base] = startY
                wireNodeX[base + 3] = endX
                wireNodeY[base + 3] = endY
            }

            // Build smooth spline through simulated Verlet cable nodes
            val path = wirePaths[s]
            path.reset()
            path.moveTo(wireNodeX[base], wireNodeY[base])
            val mx1 = (wireNodeX[base] + wireNodeX[base + 1]) * 0.5f
            val my1 = (wireNodeY[base] + wireNodeY[base + 1]) * 0.5f
            val mx2 = (wireNodeX[base + 1] + wireNodeX[base + 2]) * 0.5f
            val my2 = (wireNodeY[base + 1] + wireNodeY[base + 2]) * 0.5f
            val mx3 = (wireNodeX[base + 2] + wireNodeX[base + 3]) * 0.5f
            val my3 = (wireNodeY[base + 2] + wireNodeY[base + 3]) * 0.5f
            path.lineTo(mx1, my1)
            path.quadraticTo(wireNodeX[base + 1], wireNodeY[base + 1], mx2, my2)
            path.quadraticTo(wireNodeX[base + 2], wireNodeY[base + 2], mx3, my3)
            path.lineTo(wireNodeX[base + 3], wireNodeY[base + 3])

            val alpha = ((0.55f + 0.30f * lightIntensity) * if (s % 2 == 0) 0.92f else 0.72f).coerceIn(0.28f, 0.88f)
            val strokeStyle = if (s % 2 == 0) whiteWireStroke else whiteWireThinStroke
            drawScope.drawPath(
                path = path,
                color = shadowColor.copy(alpha = 0.38f),
                style = strokeStyle
            )
            drawScope.drawPath(
                path = path,
                color = wireColor.copy(alpha = alpha),
                style = strokeStyle
            )
        }
    }

    internal fun moteXAt(index: Int): Float = moteX[index]

    internal fun activeSparkCount(): Int {
        var count = 0
        for (i in 0 until sparkCapacity) {
            if (sparkActive[i]) count++
        }
        return count
    }

    private fun seedMotes(
        viewportWidth: Float,
        viewportHeight: Float,
        spotlightX: Float,
        spotlightY: Float
    ) {
        val anchorX = if (spotlightX > 1f) spotlightX else viewportWidth * 0.25f
        val anchorY = if (spotlightY > 1f) spotlightY else viewportHeight * 0.45f
        for (i in 0 until moteCapacity) {
            respawnMote(i, viewportWidth, viewportHeight, anchorX, anchorY, resetAge = false)
        }
    }

    private fun respawnMote(
        index: Int,
        viewportWidth: Float,
        viewportHeight: Float,
        spotlightX: Float,
        spotlightY: Float,
        resetAge: Boolean
    ) {
        val railEndIndex = (CARRIAGE_ATTACHED_COUNT + RAIL_ATTACHED_COUNT).coerceAtMost(moteCapacity)
        when {
            index < CARRIAGE_ATTACHED_COUNT -> {
                val angle = nextRandomFloat() * TWO_PI
                val dist = 14f + nextRandomFloat() * 34f
                moteOffsetX[index] = cos(angle) * dist * 1.35f
                moteOffsetY[index] = sin(angle) * dist * 0.72f - 4f
                moteX[index] = spotlightX + moteOffsetX[index]
                moteY[index] = spotlightY + moteOffsetY[index]
                moteRadius[index] = 1.0f + nextRandomFloat() * 1.2f
                moteBaseAlpha[index] = 0.35f + nextRandomFloat() * 0.45f
                moteIsStar[index] = index % 2 == 0
            }
            index < railEndIndex -> {
                moteAnchorFraction[index] = nextRandomFloat()
                moteOffsetY[index] = (nextRandomFloat() - 0.5f) * 18f
                moteX[index] = viewportWidth * (0.06f + moteAnchorFraction[index] * 0.88f)
                moteY[index] = spotlightY + moteOffsetY[index]
                moteRadius[index] = 0.85f + nextRandomFloat() * 1.15f
                moteBaseAlpha[index] = 0.25f + nextRandomFloat() * 0.35f
                moteIsStar[index] = index % 3 == 0
            }
            else -> {
                val spreadX = (viewportWidth * 0.32f).coerceAtLeast(90f)
                moteX[index] = spotlightX + (nextRandomFloat() - 0.5f) * spreadX * 2f
                moteY[index] = spotlightY - nextRandomFloat() * (viewportHeight * 0.40f).coerceAtLeast(100f)
                moteVx[index] = (nextRandomFloat() - 0.5f) * 10f
                moteVy[index] = -5f - nextRandomFloat() * 14f
                moteRadius[index] = 0.8f + nextRandomFloat() * 1.3f
                moteBaseAlpha[index] = 0.20f + nextRandomFloat() * 0.30f
                moteIsStar[index] = index % 4 == 0
            }
        }

        val maxAge = 4.5f + nextRandomFloat() * 6.0f
        moteMaxAge[index] = maxAge
        moteAge[index] = if (resetAge) 0f else nextRandomFloat() * maxAge
        motePhase[index] = nextRandomFloat() * TWO_PI
        moteTurbulenceFreq[index] = 0.7f + nextRandomFloat() * 1.25f
        moteTurbulenceAmp[index] = 8f + nextRandomFloat() * 14f
        moteParallax[index] = 0.025f + nextRandomFloat() * 0.07f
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
