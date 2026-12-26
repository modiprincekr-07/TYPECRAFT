package com.typecraft.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.typecraft.app.data.local.EditorControlSettings
import com.typecraft.app.engine.physics.MechanicalPhysicsEngine
import com.typecraft.app.ui.theme.TypecraftColorPalette
import com.typecraft.app.ui.theme.TypecraftTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Paper Atmosphere Lighting Layer (Strictly clipped behind text ink, zero standing cursor):
 * - Applies a soft moody studio dimming over unlit paper regions so paper never looks flatly over-bright.
 * - Projects a clearly visible, soft warm golden upward light cone & platen shadow emerging directly
 *   from the front of the moving typewriter carriage/lamp housing.
 */
@Composable
fun PaperAtmosphereLightingLayer(
    physicsEngine: MechanicalPhysicsEngine,
    controlsProvider: () -> EditorControlSettings,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors

    Canvas(modifier = modifier.fillMaxSize()) {
        val controls = controlsProvider()
        val sx = physicsEngine.spotlightXProvider()
        val sy = physicsEngine.spotlightYProvider()
        val cx = physicsEngine.capsuleXProvider()
        val bloom = physicsEngine.spotlightBloomProvider()
        val strike = physicsEngine.strikerThrowProvider()
        val flash = physicsEngine.stampFlashProvider()

        // 1. Moody studio ambient dimming on unlit paper (stronger in Dark mode so light/shadow pop)
        val darknessAlpha = if (colors.isDark) {
            (0.26f + controls.low * 0.30f).coerceIn(0.18f, 0.56f)
        } else {
            (0.03f + controls.low * 0.08f).coerceIn(0.02f, 0.14f)
        }
        drawRect(color = Color(0xFF0A0806).copy(alpha = darknessAlpha))

        // 2. Crisp platen-slot shadow band at bottom paper entry where sheet exits behind roller
        val throatShadowH = 18.dp.toPx().coerceAtMost(size.height * 0.35f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = if (colors.isDark) 0.42f else 0.16f)
                ),
                startY = (size.height - throatShadowH).coerceAtLeast(0f),
                endY = size.height
            ),
            topLeft = Offset(0f, (size.height - throatShadowH).coerceAtLeast(0f)),
            size = Size(size.width, throatShadowH)
        )

        // 3. Clearly visible warm golden upward light cone/beam emerging from carriage front
        drawWarmPaperLightBeam(
            sx = sx,
            sy = sy,
            cx = cx,
            bloom = bloom,
            strikerThrow = strike,
            stampFlash = flash,
            controls = controls,
            colors = colors
        )
    }
}

/**
 * Dedicated Miniature Typewriter Machine Deck (Layers 6, Dual Rotating Side Gears, Cylindrical Platen,
 * Stationary Carriage Rail, Layer 7 Gravity-Driven White Tangled Wire Bundle, Layer 4 Moving Carriage
 * with RGB Typing LEDs, Layer 5 Hammer/Stamp Striker, and Layer 8b Machine Sparks & Stars).
 */
@Composable
fun TypewriterMachineDeck(
    physicsEngine: MechanicalPhysicsEngine,
    controlsProvider: () -> EditorControlSettings,
    paperWidthPxProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Mechanical typewriter carriage assembly" }
    ) {
        val controls = controlsProvider()
        val w = size.width
        val h = size.height
        if (w <= 8f || h <= 8f) return@Canvas

        val measuredPaperW = paperWidthPxProvider()
        val paperWidth = if (measuredPaperW > 10f) measuredPaperW else w * TypewriterStudioCoordinates.PAPER_WIDTH_FRACTION
        val paperLeft = ((w - paperWidth) * 0.5f).coerceAtLeast(16.dp.toPx())
        val paperRight = (paperLeft + paperWidth).coerceAtMost(w - 16.dp.toPx())

        val railMarginInPaper = 26.dp.toPx()
        val railLeftX = (paperLeft + 8.dp.toPx()).coerceAtLeast(14.dp.toPx())
        val railRightX = (paperRight - 8.dp.toPx()).coerceAtMost(w - 14.dp.toPx())
        if (railRightX - railLeftX < 32f) return@Canvas

        val deckCarriageX = TypewriterStudioCoordinates.mapPaperXToDeckX(
            paperCaretX = physicsEngine.capsuleXProvider(),
            paperWidthPx = paperWidth,
            deckWidthPx = w,
            railMarginPx = railMarginInPaper
        )
        val deckSpotlightX = TypewriterStudioCoordinates.mapPaperXToDeckX(
            paperCaretX = physicsEngine.spotlightXProvider(),
            paperWidthPx = paperWidth,
            deckWidthPx = w,
            railMarginPx = railMarginInPaper
        )

        val bloom = physicsEngine.spotlightBloomProvider()
        val recoilY = physicsEngine.recoilOffsetYProvider()
        val recoilTilt = physicsEngine.recoilTiltDegProvider()
        val recoilScale = physicsEngine.recoilScaleProvider()
        val strikerThrow = physicsEngine.strikerThrowProvider()
        val stampFlash = physicsEngine.stampFlashProvider()
        val rollerAngleRad = physicsEngine.rollerAngleRadProvider()
        val platenRollerAngleRad = physicsEngine.platenRollerAngleRadProvider()
        val blueLed = physicsEngine.blueLedProvider()
        val redLed = physicsEngine.redLedProvider()
        val greenLed = physicsEngine.greenLedProvider()
        val carriageSizeScale = (recoilScale * controls.size).coerceIn(0.65f, 1.55f)
        val lightIntensity = (controls.light * bloom).coerceIn(0f, 1.5f)

        val platenCenterY = h * 0.25f
        val platenRadius = (h * 0.145f).coerceIn(6.dp.toPx(), 11.dp.toPx())
        val railY = h * 0.63f

        val frameLeft = (paperLeft - 10.dp.toPx()).coerceAtLeast(6.dp.toPx())
        val frameRight = (paperRight + 10.dp.toPx()).coerceAtMost(w - 6.dp.toPx())
        val leftGearX = (frameLeft - 3.dp.toPx()).coerceAtLeast(10.dp.toPx())
        val rightGearX = (frameRight + 3.dp.toPx()).coerceAtMost(w - 10.dp.toPx())

        // 1. Seamless paper tongue emerging upward from platen slot
        drawEmergingPaperThroat(
            paperLeft = paperLeft,
            paperRight = paperRight,
            platenBottomY = platenCenterY + platenRadius * 0.55f,
            colors = colors
        )

        // 2. Machine Chassis Frame, Platen Roller, Dual Rotating Toothed Side Gears & Stationary Rail
        drawMachineChassisAndPlaten(
            deckWidth = w,
            deckHeight = h,
            frameLeft = frameLeft,
            frameRight = frameRight,
            paperLeft = paperLeft,
            paperRight = paperRight,
            leftGearX = leftGearX,
            rightGearX = rightGearX,
            platenCenterY = platenCenterY,
            platenRadius = platenRadius,
            railLeftX = railLeftX,
            railRightX = railRightX,
            railY = railY,
            platenRollerAngleRad = platenRollerAngleRad,
            colors = colors
        )

        // 3. White/Off-White Tangled Wire Loops anchored under LEFT & RIGHT gears with Verlet gravity + elasticity
        physicsEngine.drawWhiteTangledWires(
            drawScope = this,
            leftGearX = leftGearX,
            rightGearX = rightGearX,
            gearAnchorY = platenCenterY + platenRadius * 1.1f,
            carriageX = deckCarriageX,
            carriageY = railY + recoilY * 0.35f,
            wireColor = Color(0xFFEDE7DC),
            shadowColor = Color(0xFF070709),
            lightIntensity = lightIntensity
        )

        // Translucent silk rail filaments
        physicsEngine.drawWebFilaments(
            drawScope = this,
            railLeftX = railLeftX,
            railRightX = railRightX,
            railY = railY,
            strandColor = if (colors.isDark) Color(0xFFE7DFD0) else colors.railMetalHighlight,
            isDarkTheme = colors.isDark,
            carriageXOverride = deckCarriageX,
            spotlightXOverride = deckSpotlightX
        )

        // 4. Machine Front-Emitter Warm Light Halo + Upward Cast Reflection on Platen
        if (lightIntensity > 0.02f) {
            val emitterOrigin = Offset(deckSpotlightX, platenCenterY + platenRadius * 0.35f)
            val focusScale = (controls.spread.coerceIn(0.4f, 1.4f) * controls.size.coerceIn(0.65f, 1.4f))
            val glowRadius = (46.dp.toPx() * focusScale).coerceAtLeast(30.dp.toPx())
            val flashBoost = 1f + stampFlash * 0.55f
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to colors.spotlightCore.copy(
                        alpha = ((if (colors.isDark) 0.44f else 0.22f) * lightIntensity * flashBoost).coerceIn(0f, 0.72f)
                    ),
                    0.48f to colors.spotlightMid.copy(
                        alpha = ((if (colors.isDark) 0.22f else 0.10f) * lightIntensity).coerceIn(0f, 0.36f)
                    ),
                    1.0f to Color.Transparent,
                    center = emitterOrigin,
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = emitterOrigin
            )
        }

        // 5. Real Hammer / Typebar Swinging Forward to Stamp Paper + Ink Impression Flash
        val strikeTargetY = platenCenterY + platenRadius * 0.20f
        drawTypebarHammerStrike(
            carriageX = deckCarriageX,
            carriageBaseY = railY + recoilY * 0.35f,
            strikeTargetY = strikeTargetY,
            strikerThrow = strikerThrow,
            stampFlash = stampFlash,
            scaleFactor = carriageSizeScale,
            lightIntensity = lightIntensity,
            colors = colors
        )

        // 6. Detailed Moving Mechanical Carriage with Front RGB Indicator LEDs (Blue, Red, Green)
        drawDetailedMechanicalCarriage(
            carriageX = deckCarriageX,
            railY = railY,
            recoilOffsetY = recoilY * 0.35f,
            recoilTiltDeg = recoilTilt,
            totalScale = carriageSizeScale,
            rollerAngleRad = rollerAngleRad,
            lightIntensity = lightIntensity,
            blueLedFlash = blueLed,
            redLedFlash = redLed,
            greenLedFlash = greenLed,
            colors = colors
        )

        // 7. Carriage-Tethered Micro-Stars
        physicsEngine.drawCarriageStars(
            drawScope = this,
            carriageX = deckCarriageX,
            carriageY = railY + recoilY * 0.35f,
            lightIntensity = lightIntensity,
            starColor = if (colors.isDark) Color(0xFFFFF3DC) else colors.capsuleAccent,
            isDarkTheme = colors.isDark
        )

        // 8. Hammer Strike Impact Sparks at Platen Stamp Point
        physicsEngine.drawMachineSparks(
            drawScope = this,
            strikeX = deckCarriageX,
            strikeY = strikeTargetY,
            sparkColor = colors.spotlightCore,
            isDarkTheme = colors.isDark
        )
    }
}

private fun DrawScope.drawWarmPaperLightBeam(
    sx: Float,
    sy: Float,
    cx: Float,
    bloom: Float,
    strikerThrow: Float,
    stampFlash: Float,
    controls: EditorControlSettings,
    colors: TypecraftColorPalette
) {
    val lightFactor = (controls.light * bloom).coerceIn(0f, 1.45f)
    if (lightFactor <= 0.01f) return

    val spreadScale = controls.spread.coerceIn(0.35f, 1.6f)
    val reachScale = controls.reach.coerceIn(0.35f, 2.0f)
    val fallPower = controls.fall.coerceIn(0.30f, 1.8f).pow(0.48f)
    val midStop = (0.42f / fallPower).coerceIn(0.18f, 0.72f)
    val beamPivotX = sx.coerceIn(20f, (size.width - 20f).coerceAtLeast(20f))

    // 1. Primary visible upward golden light beam originating from the carriage lamp housing directly onto paper
    val beamOrigin = Offset(beamPivotX, size.height + 6.dp.toPx())
    val beamHeightRadius = (size.height * 0.92f * reachScale).coerceIn(96.dp.toPx(), size.maxDimension * 1.15f)
    val beamPeakAlpha = (if (colors.isDark) 0.42f else 0.18f) * lightFactor * (1f + stampFlash * 0.18f)

    withTransform({
        scale(
            scaleX = 0.72f * spreadScale,
            scaleY = 1.28f,
            pivot = beamOrigin
        )
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to colors.spotlightCore.copy(alpha = beamPeakAlpha.coerceIn(0f, 0.64f)),
                midStop to colors.spotlightMid.copy(alpha = (beamPeakAlpha * 0.56f).coerceIn(0f, 0.36f)),
                0.84f to colors.spotlightMid.copy(alpha = (beamPeakAlpha * 0.14f).coerceIn(0f, 0.12f)),
                1.0f to Color.Transparent,
                center = beamOrigin,
                radius = beamHeightRadius
            ),
            radius = beamHeightRadius,
            center = beamOrigin
        )
    }

    // 2. Soft mid-beam golden illumination pool over active typing region
    val activeY = sy.coerceIn(20f, (size.height - 16f).coerceAtLeast(20f))
    val poolCenter = Offset(beamPivotX, activeY)
    val poolRadius = (74.dp.toPx() * spreadScale * controls.size.coerceIn(0.7f, 1.4f)).coerceAtLeast(44.dp.toPx())
    val poolAlpha = (if (colors.isDark) 0.24f else 0.10f) * lightFactor
    withTransform({
        scale(scaleX = 1.25f, scaleY = 0.75f, pivot = poolCenter)
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to colors.spotlightCore.copy(alpha = poolAlpha.coerceIn(0f, 0.38f)),
                0.55f to colors.spotlightMid.copy(alpha = (poolAlpha * 0.38f).coerceIn(0f, 0.16f)),
                1.0f to Color.Transparent,
                center = poolCenter,
                radius = poolRadius
            ),
            radius = poolRadius,
            center = poolCenter
        )
    }

    // 3. Incandescent lamp emitter hotspot right at platen throat + strike flash tick
    val stampCenter = Offset(cx.coerceIn(16f, (size.width - 16f).coerceAtLeast(16f)), size.height - 2.dp.toPx())
    val stampRadius = (28.dp.toPx() * (1f + strikerThrow * 0.28f + stampFlash * 0.35f)).coerceAtLeast(18.dp.toPx())
    val stampAlpha = ((if (colors.isDark) 0.56f else 0.26f) * lightFactor * (1f + stampFlash * 0.45f)).coerceIn(0f, 0.85f)
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to Color(0xFFFFF6E2).copy(alpha = stampAlpha),
            0.42f to colors.spotlightCore.copy(alpha = stampAlpha * 0.58f),
            1.0f to Color.Transparent,
            center = stampCenter,
            radius = stampRadius
        ),
        radius = stampRadius,
        center = stampCenter
    )
}

private fun DrawScope.drawEmergingPaperThroat(
    paperLeft: Float,
    paperRight: Float,
    platenBottomY: Float,
    colors: TypecraftColorPalette
) {
    val span = (paperRight - paperLeft).coerceAtLeast(24f)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(colors.paperSheetSecondary, colors.paperSheetEdgeShadow.copy(alpha = 0.78f)),
            startY = 0f,
            endY = platenBottomY
        ),
        topLeft = Offset(paperLeft, 0f),
        size = Size(span, platenBottomY)
    )
}

private fun DrawScope.drawMachineChassisAndPlaten(
    deckWidth: Float,
    deckHeight: Float,
    frameLeft: Float,
    frameRight: Float,
    paperLeft: Float,
    paperRight: Float,
    leftGearX: Float,
    rightGearX: Float,
    platenCenterY: Float,
    platenRadius: Float,
    railLeftX: Float,
    railRightX: Float,
    railY: Float,
    platenRollerAngleRad: Float,
    colors: TypecraftColorPalette
) {
    val frameW = (frameRight - frameLeft).coerceAtLeast(40f)
    val bedTop = platenCenterY + platenRadius * 0.5f
    val bedHeight = (deckHeight - bedTop - 2.dp.toPx()).coerceAtLeast(18f)
    val frameCorner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

    // Cast-metal main bedplate chassis shadow + housing
    drawRoundRect(
        color = colors.railMetalShadow.copy(alpha = if (colors.isDark) 0.88f else 0.36f),
        topLeft = Offset(frameLeft + 1.dp.toPx(), bedTop + 2.dp.toPx()),
        size = Size(frameW, bedHeight),
        cornerRadius = frameCorner
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            0.0f to colors.railMetalBase.copy(alpha = 0.96f),
            0.45f to colors.surfaceInset,
            1.0f to colors.railMetalShadow.copy(alpha = 0.96f),
            startY = bedTop,
            endY = bedTop + bedHeight
        ),
        topLeft = Offset(frameLeft, bedTop),
        size = Size(frameW, bedHeight),
        cornerRadius = frameCorner
    )
    drawLine(
        color = colors.railMetalHighlight.copy(alpha = 0.45f),
        start = Offset(frameLeft + 6.dp.toPx(), bedTop + 0.8.dp.toPx()),
        end = Offset(frameRight - 6.dp.toPx(), bedTop + 0.8.dp.toPx()),
        strokeWidth = 0.9.dp.toPx()
    )

    // Cylindrical Platen Paper Roller across paper width
    val platenLeft = paperLeft - 4.dp.toPx()
    val platenRight = paperRight + 4.dp.toPx()
    val platenW = (platenRight - platenLeft).coerceAtLeast(24f)
    val platenTop = platenCenterY - platenRadius
    val platenH = platenRadius * 2f

    // Platen axle shaft connecting LEFT and RIGHT rotating gears
    drawLine(
        color = colors.railMetalHighlight,
        start = Offset(leftGearX, platenCenterY),
        end = Offset(rightGearX, platenCenterY),
        strokeWidth = 2.6.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Rubber/slate platen cylinder with rotating longitudinal feed ribs synced to platenRollerAngleRad
    drawRoundRect(
        brush = Brush.verticalGradient(
            0.0f to colors.railMetalShadow,
            0.25f to colors.railMetalHighlight.copy(alpha = 0.72f),
            0.48f to colors.railMetalBase,
            0.85f to colors.railMetalShadow,
            1.0f to colors.carriageHousingShadow,
            startY = platenTop,
            endY = platenTop + platenH
        ),
        topLeft = Offset(platenLeft, platenTop),
        size = Size(platenW, platenH),
        cornerRadius = CornerRadius(platenRadius, platenRadius)
    )
    // Specular roller highlight ridge
    drawLine(
        color = Color.White.copy(alpha = if (colors.isDark) 0.16f else 0.24f),
        start = Offset(platenLeft + 6.dp.toPx(), platenTop + platenH * 0.25f),
        end = Offset(platenRight - 6.dp.toPx(), platenTop + platenH * 0.25f),
        strokeWidth = 1.dp.toPx(),
        cap = StrokeCap.Round
    )
    // Visible rotating longitudinal roller tread line scrolling upward as gears turn
    val treadPhase = ((platenRollerAngleRad % (PI.toFloat() * 0.5f)) / (PI.toFloat() * 0.5f))
    val treadY = platenTop + platenH * (0.20f + 0.60f * (1f - treadPhase))
    drawLine(
        color = colors.carriageHousingShadow.copy(alpha = 0.55f),
        start = Offset(platenLeft + 4.dp.toPx(), treadY),
        end = Offset(platenRight - 4.dp.toPx(), treadY),
        strokeWidth = 0.9.dp.toPx()
    )

    // Paper bail bar + twin pinch rollers
    val bailY = platenTop + platenH * 0.22f
    drawLine(
        color = colors.railMetalHighlight.copy(alpha = 0.85f),
        start = Offset(paperLeft + 10.dp.toPx(), bailY),
        end = Offset(paperRight - 10.dp.toPx(), bailY),
        strokeWidth = 1.1.dp.toPx(),
        cap = StrokeCap.Round
    )
    val pinchLeftX = paperLeft + (paperRight - paperLeft) * 0.18f
    val pinchRightX = paperLeft + (paperRight - paperLeft) * 0.82f
    drawPinchRollerAt(pinchLeftX, bailY, colors)
    drawPinchRollerAt(pinchRightX, bailY, colors)

    // Dual Toothed Rotating Platen Side Gears (Left & Right rotate synchronously during paper feed!)
    val gearOuterR = (platenRadius * 1.18f).coerceIn(8.dp.toPx(), 13.dp.toPx())
    drawToothedPlatenGearAt(
        cx = leftGearX,
        cy = platenCenterY,
        outerRadius = gearOuterR,
        angleRad = platenRollerAngleRad,
        colors = colors
    )
    drawToothedPlatenGearAt(
        cx = rightGearX,
        cy = platenCenterY,
        outerRadius = gearOuterR,
        angleRad = -platenRollerAngleRad,
        colors = colors
    )

    // Stationary Metallic Horizontal Carriage Rail (stays rock-steady while carriage glides)
    val railWidth = (railRightX - railLeftX).coerceAtLeast(24f)
    val railHeight = 7.dp.toPx()
    val railTop = railY - railHeight * 0.5f
    val railCorner = CornerRadius(railHeight * 0.5f, railHeight * 0.5f)

    drawRoundRect(
        color = colors.railMetalShadow.copy(alpha = if (colors.isDark) 0.85f else 0.36f),
        topLeft = Offset(railLeftX, railTop + 2.5.dp.toPx()),
        size = Size(railWidth, railHeight + 1.dp.toPx()),
        cornerRadius = railCorner
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            0.0f to colors.railMetalHighlight,
            0.34f to colors.railMetalBase,
            0.78f to colors.railMetalShadow,
            1.0f to colors.railMetalHighlight.copy(alpha = 0.55f),
            startY = railTop,
            endY = railTop + railHeight
        ),
        topLeft = Offset(railLeftX, railTop),
        size = Size(railWidth, railHeight),
        cornerRadius = railCorner
    )
    drawLine(
        color = Color.White.copy(alpha = if (colors.isDark) 0.16f else 0.25f),
        start = Offset(railLeftX + 6.dp.toPx(), railTop + 1.dp.toPx()),
        end = Offset(railRightX - 6.dp.toPx(), railTop + 1.dp.toPx()),
        strokeWidth = 0.85.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawLine(
        color = colors.railMetalShadow.copy(alpha = 0.88f),
        start = Offset(railLeftX + 8.dp.toPx(), railY),
        end = Offset(railRightX - 8.dp.toPx(), railY),
        strokeWidth = 1.15.dp.toPx()
    )

    val tickStep = 14.dp.toPx()
    var tx = railLeftX + 14.dp.toPx()
    while (tx < railRightX - 14.dp.toPx()) {
        drawLine(
            color = colors.railMetalHighlight.copy(alpha = 0.45f),
            start = Offset(tx, railTop + 1.5.dp.toPx()),
            end = Offset(tx, railTop + 2.8.dp.toPx()),
            strokeWidth = 0.75.dp.toPx()
        )
        tx += tickStep
    }

    val bracketW = 8.5.dp.toPx()
    val bracketH = 14.dp.toPx()
    val bracketTop = railY - bracketH * 0.5f
    drawStanchionBracketAt(railLeftX - 2.dp.toPx(), bracketTop, bracketW, bracketH, colors)
    drawStanchionBracketAt(railRightX - bracketW + 2.dp.toPx(), bracketTop, bracketW, bracketH, colors)
}

private fun DrawScope.drawToothedPlatenGearAt(
    cx: Float,
    cy: Float,
    outerRadius: Float,
    angleRad: Float,
    colors: TypecraftColorPalette
) {
    val center = Offset(cx, cy)
    val innerRadius = outerRadius * 0.72f
    // Shadow beneath gear wheel
    drawCircle(
        color = colors.carriageHousingShadow.copy(alpha = 0.65f),
        radius = outerRadius + 0.8.dp.toPx(),
        center = Offset(cx, cy + 1.5.dp.toPx())
    )
    // 10 machined gear teeth rotating smoothly with platenRollerAngleRad
    val toothCount = 10
    val toothStep = (PI.toFloat() * 2f) / toothCount
    for (t in 0 until toothCount) {
        val theta = angleRad + t * toothStep
        val c = cos(theta)
        val s = sin(theta)
        drawLine(
            color = colors.railMetalHighlight,
            start = Offset(cx + c * (innerRadius * 0.85f), cy + s * (innerRadius * 0.85f)),
            end = Offset(cx + c * outerRadius, cy + s * outerRadius),
            strokeWidth = 2.1.dp.toPx(),
            cap = StrokeCap.Butt
        )
    }
    // Machined brass/steel gear body disc
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(colors.railMetalHighlight, colors.carriageHousingTop, colors.carriageHousingShadow),
            center = Offset(cx - 1.dp.toPx(), cy - 1.dp.toPx()),
            radius = innerRadius
        ),
        radius = innerRadius,
        center = center
    )
    // Rotating radial spoke index mark so rotation is clearly visible at a glance
    val spokeEnd = innerRadius * 0.82f
    drawLine(
        color = colors.capsuleAccent.copy(alpha = 0.85f),
        start = center,
        end = Offset(cx + cos(angleRad) * spokeEnd, cy + sin(angleRad) * spokeEnd),
        strokeWidth = 1.2.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawCircle(color = colors.railMetalShadow, radius = innerRadius * 0.28f, center = center)
}

private fun DrawScope.drawPinchRollerAt(px: Float, bailY: Float, colors: TypecraftColorPalette) {
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(colors.carriageHousingTop, colors.carriageHousingBase, colors.carriageHousingShadow),
            startY = bailY - 2.2.dp.toPx(),
            endY = bailY + 2.2.dp.toPx()
        ),
        topLeft = Offset(px - 5.dp.toPx(), bailY - 2.2.dp.toPx()),
        size = Size(10.dp.toPx(), 4.4.dp.toPx()),
        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
    )
}

private fun DrawScope.drawStanchionBracketAt(
    bx: Float,
    bracketTop: Float,
    bracketW: Float,
    bracketH: Float,
    colors: TypecraftColorPalette
) {
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(colors.railMetalHighlight, colors.railMetalBase, colors.railMetalShadow),
            startY = bracketTop,
            endY = bracketTop + bracketH
        ),
        topLeft = Offset(bx, bracketTop),
        size = Size(bracketW, bracketH),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
    )
    val sx = bx + bracketW * 0.5f
    drawSlottedScrewAt(sx, bracketTop + 2.8.dp.toPx(), 1.4.dp.toPx(), colors.carriageHousingTop, colors.carriageHousingShadow)
    drawSlottedScrewAt(sx, bracketTop + bracketH - 2.8.dp.toPx(), 1.4.dp.toPx(), colors.carriageHousingTop, colors.carriageHousingShadow)
}

private fun DrawScope.drawSlottedScrewAt(
    cx: Float,
    cy: Float,
    radius: Float,
    headColor: Color,
    slotColor: Color
) {
    drawCircle(color = headColor, radius = radius, center = Offset(cx, cy))
    drawLine(
        color = slotColor,
        start = Offset(cx - radius * 0.65f, cy - radius * 0.25f),
        end = Offset(cx + radius * 0.65f, cy + radius * 0.25f),
        strokeWidth = 0.6.dp.toPx()
    )
}

private fun DrawScope.drawTypebarHammerStrike(
    carriageX: Float,
    carriageBaseY: Float,
    strikeTargetY: Float,
    strikerThrow: Float,
    stampFlash: Float,
    scaleFactor: Float,
    lightIntensity: Float,
    colors: TypecraftColorPalette
) {
    val restY = carriageBaseY - 7.5.dp.toPx() * scaleFactor
    val clampedThrow = strikerThrow.coerceIn(0f, 1.15f)
    // Full swing from rest position forward up to paper stamp strike point on platen!
    val tipY = restY + (strikeTargetY - restY) * clampedThrow

    val pivotY = carriageBaseY - 2.5.dp.toPx() * scaleFactor
    val fulcrumW = 11.dp.toPx() * scaleFactor
    val fulcrumH = 5.5.dp.toPx() * scaleFactor

    // Brass typebar fulcrum fork
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(colors.carriageHousingTop, colors.carriageHousingBase),
            startY = pivotY - fulcrumH,
            endY = pivotY
        ),
        topLeft = Offset(carriageX - fulcrumW * 0.5f, pivotY - fulcrumH),
        size = Size(fulcrumW, fulcrumH),
        cornerRadius = CornerRadius(1.8.dp.toPx(), 1.8.dp.toPx())
    )

    // Forged steel typebar hammer arm extending cleanly toward paper platen
    val armW = 3.2.dp.toPx() * scaleFactor
    val armTop = tipY
    val armHeight = (pivotY - tipY).coerceAtLeast(5.dp.toPx())
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = listOf(colors.railMetalHighlight, colors.carriageHousingBase, colors.railMetalShadow),
            startX = carriageX - armW * 0.5f,
            endX = carriageX + armW * 0.5f
        ),
        topLeft = Offset(carriageX - armW * 0.5f, armTop),
        size = Size(armW, armHeight),
        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
    )

    // Forged brass-and-steel stamp hammer head (enlarges subtly with perspective on platen contact)
    val stampPerspective = 1f + clampedThrow * 0.22f
    val headW = 10.5.dp.toPx() * scaleFactor * stampPerspective
    val headH = 3.6.dp.toPx() * scaleFactor
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(colors.railMetalHighlight, colors.carriageHousingTop, colors.carriageHousingShadow),
            startY = armTop,
            endY = armTop + headH
        ),
        topLeft = Offset(carriageX - headW * 0.5f, armTop),
        size = Size(headW, headH),
        cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx())
    )

    // Crisp ink-ribbon stamp impression flash right at the platen contact edge
    val impressionGlow = maxOf(clampedThrow * 0.65f, stampFlash)
    if (impressionGlow > 0.04f) {
        val stampPoint = Offset(carriageX, armTop + 0.5.dp.toPx())
        drawCircle(
            color = colors.spotlightCore.copy(alpha = (impressionGlow * 0.85f * lightIntensity.coerceIn(0.4f, 1.3f)).coerceIn(0f, 0.95f)),
            radius = (2.6.dp.toPx() + impressionGlow * 4.5.dp.toPx()) * scaleFactor,
            center = stampPoint
        )
        drawCircle(
            color = colors.paperInkPrimary.copy(alpha = (stampFlash * 0.45f).coerceIn(0f, 0.5f)),
            radius = 1.6.dp.toPx() * scaleFactor,
            center = stampPoint
        )
    }
}

private fun DrawScope.drawDetailedMechanicalCarriage(
    carriageX: Float,
    railY: Float,
    recoilOffsetY: Float,
    recoilTiltDeg: Float,
    totalScale: Float,
    rollerAngleRad: Float,
    lightIntensity: Float,
    blueLedFlash: Float,
    redLedFlash: Float,
    greenLedFlash: Float,
    colors: TypecraftColorPalette
) {
    val cy = railY + recoilOffsetY
    val pivot = Offset(carriageX, cy)

    withTransform({
        rotate(degrees = recoilTiltDeg, pivot = pivot)
        scale(scaleX = totalScale, scaleY = totalScale, pivot = pivot)
    }) {
        val bodyW = 44.dp.toPx()
        val bodyH = 15.5.dp.toPx()
        val bodyLeft = carriageX - bodyW * 0.5f
        val bodyTop = cy - bodyH * 0.5f

        val yokeW = 52.dp.toPx()
        val yokeH = 8.5.dp.toPx()
        val yokeLeft = carriageX - yokeW * 0.5f
        val yokeTop = cy - yokeH * 0.5f

        // Contact shadow cast onto chassis bed beneath carriage
        drawRoundRect(
            color = colors.carriageHousingShadow.copy(alpha = if (colors.isDark) 0.90f else 0.46f),
            topLeft = Offset(yokeLeft + 1.dp.toPx(), bodyTop + 2.8.dp.toPx()),
            size = Size(yokeW - 2.dp.toPx(), bodyH + 1.8.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )

        // Pivoting yoke clamping around stationary guide rail
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(colors.railMetalHighlight, colors.railMetalBase, colors.railMetalShadow),
                startY = yokeTop,
                endY = yokeTop + yokeH
            ),
            topLeft = Offset(yokeLeft, yokeTop),
            size = Size(yokeW, yokeH),
            cornerRadius = CornerRadius(2.4.dp.toPx(), 2.4.dp.toPx())
        )

        // 4 Rotating Brass Rail Bearing Rollers
        val rollerRadius = 3.0.dp.toPx()
        val rollerDx = 19.5.dp.toPx()
        val rollerDy = 5.8.dp.toPx()
        val spokeLen = rollerRadius * 0.65f
        val spokeX = cos(rollerAngleRad) * spokeLen
        val spokeY = sin(rollerAngleRad) * spokeLen
        drawBearingRollerAt(carriageX - rollerDx, cy - rollerDy, rollerRadius, spokeX, spokeY, colors)
        drawBearingRollerAt(carriageX + rollerDx, cy - rollerDy, rollerRadius, spokeX, spokeY, colors)
        drawBearingRollerAt(carriageX - rollerDx, cy + rollerDy, rollerRadius, spokeX, spokeY, colors)
        drawBearingRollerAt(carriageX + rollerDx, cy + rollerDy, rollerRadius, spokeX, spokeY, colors)

        // Stepped charcoal / olive-brass motor carriage housing
        val bodyCorner = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx())
        drawRoundRect(
            brush = Brush.verticalGradient(
                0.0f to colors.carriageHousingTop,
                0.46f to colors.carriageHousingBase,
                1.0f to colors.carriageHousingShadow,
                startY = bodyTop,
                endY = bodyTop + bodyH
            ),
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = bodyCorner
        )

        // Metallic top specular ridge + lamp lens glow along upper hood
        drawLine(
            color = Color.White.copy(alpha = (0.22f + 0.14f * lightIntensity).coerceIn(0.15f, 0.42f)),
            start = Offset(bodyLeft + 3.dp.toPx(), bodyTop + 1.1.dp.toPx()),
            end = Offset(bodyLeft + bodyW - 3.dp.toPx(), bodyTop + 1.1.dp.toPx()),
            strokeWidth = 0.9.dp.toPx(),
            cap = StrokeCap.Round
        )

        val seamOffset = 13.dp.toPx()
        drawCarriageSeamAt(carriageX - seamOffset, bodyTop, bodyH, colors)
        drawCarriageSeamAt(carriageX + seamOffset, bodyTop, bodyH, colors)

        // 4 Slotted screws
        val screwX = bodyW * 0.5f - 4.0.dp.toPx()
        val screwY = bodyH * 0.5f - 3.2.dp.toPx()
        val screwHeadColor = colors.railMetalHighlight.copy(alpha = 0.85f)
        val screwSlotColor = colors.carriageHousingShadow.copy(alpha = 0.85f)
        val screwRadius = 1.05.dp.toPx()
        drawSlottedScrewAt(carriageX - screwX, cy - screwY, screwRadius, screwHeadColor, screwSlotColor)
        drawSlottedScrewAt(carriageX + screwX, cy - screwY, screwRadius, screwHeadColor, screwSlotColor)
        drawSlottedScrewAt(carriageX - screwX, cy + screwY, screwRadius, screwHeadColor, screwSlotColor)
        drawSlottedScrewAt(carriageX + screwX, cy + screwY, screwRadius, screwHeadColor, screwSlotColor)

        // Recessed LED status window & 3 Carriage RGB LEDs:
        // Left: Blue (Normal typing/space) | Center: Red (Delete/Backspace) | Right: Green (Enter/Newline)
        val bezelW = 21.dp.toPx()
        val bezelH = 6.8.dp.toPx()
        drawRoundRect(
            color = Color(0xFF060709),
            topLeft = Offset(carriageX - bezelW * 0.5f, cy - bezelH * 0.5f),
            size = Size(bezelW, bezelH),
            cornerRadius = CornerRadius(2.2.dp.toPx(), 2.2.dp.toPx())
        )

        val spacing = 5.4.dp.toPx()
        drawCarriageRgbLedAt(
            x = carriageX - spacing,
            y = cy,
            dormantColor = Color(0xFF1A2B45),
            activeColor = Color(0xFF3FA4FF),
            flashAmount = blueLedFlash
        )
        drawCarriageRgbLedAt(
            x = carriageX,
            y = cy,
            dormantColor = Color(0xFF3C1919),
            activeColor = Color(0xFFFF4949),
            flashAmount = redLedFlash
        )
        drawCarriageRgbLedAt(
            x = carriageX + spacing,
            y = cy,
            dormantColor = Color(0xFF173623),
            activeColor = Color(0xFF38E57D),
            flashAmount = greenLedFlash
        )
    }
}

private fun DrawScope.drawCarriageRgbLedAt(
    x: Float,
    y: Float,
    dormantColor: Color,
    activeColor: Color,
    flashAmount: Float
) {
    val center = Offset(x, y)
    val f = flashAmount.coerceIn(0f, 1f)
    if (f > 0.03f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    activeColor.copy(alpha = (0.85f * f).coerceIn(0f, 0.9f)),
                    activeColor.copy(alpha = (0.28f * f).coerceIn(0f, 0.4f)),
                    Color.Transparent
                ),
                center = center,
                radius = 4.2.dp.toPx()
            ),
            radius = 4.2.dp.toPx(),
            center = center
        )
    }
    drawCircle(
        color = dormantColor,
        radius = 1.45.dp.toPx(),
        center = center
    )
    if (f > 0.03f) {
        drawCircle(
            color = activeColor.copy(alpha = (0.35f + 0.65f * f).coerceIn(0f, 1f)),
            radius = (1.35f + 0.4f * f).dp.toPx(),
            center = center
        )
        drawCircle(
            color = Color.White.copy(alpha = (0.75f * f).coerceIn(0f, 0.9f)),
            radius = 0.65.dp.toPx(),
            center = center
        )
    }
}

private fun DrawScope.drawBearingRollerAt(
    cx: Float,
    cy: Float,
    rollerRadius: Float,
    spokeX: Float,
    spokeY: Float,
    colors: TypecraftColorPalette
) {
    val rc = Offset(cx, cy)
    drawCircle(color = colors.carriageHousingShadow, radius = rollerRadius + 0.5.dp.toPx(), center = rc)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(colors.railMetalHighlight, colors.carriageHousingTop, colors.carriageHousingBase),
            center = Offset(cx - 0.6.dp.toPx(), cy - 0.6.dp.toPx()),
            radius = rollerRadius
        ),
        radius = rollerRadius,
        center = rc
    )
    drawLine(
        color = colors.carriageHousingShadow.copy(alpha = 0.85f),
        start = Offset(cx - spokeX, cy - spokeY),
        end = Offset(cx + spokeX, cy + spokeY),
        strokeWidth = 0.7.dp.toPx()
    )
    drawCircle(color = colors.railMetalHighlight, radius = 0.8.dp.toPx(), center = rc)
}

private fun DrawScope.drawCarriageSeamAt(
    sx: Float,
    bodyTop: Float,
    bodyH: Float,
    colors: TypecraftColorPalette
) {
    drawLine(
        color = colors.carriageHousingShadow.copy(alpha = 0.75f),
        start = Offset(sx, bodyTop + 1.8.dp.toPx()),
        end = Offset(sx, bodyTop + bodyH - 1.8.dp.toPx()),
        strokeWidth = 0.9.dp.toPx()
    )
    drawLine(
        color = Color.White.copy(alpha = 0.12f),
        start = Offset(sx + 0.9.dp.toPx(), bodyTop + 1.8.dp.toPx()),
        end = Offset(sx + 0.9.dp.toPx(), bodyTop + bodyH - 1.8.dp.toPx()),
        strokeWidth = 0.6.dp.toPx()
    )
}
