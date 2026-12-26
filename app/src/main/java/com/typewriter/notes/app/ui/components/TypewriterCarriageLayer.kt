package com.typewriter.notes.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.typewriter.notes.app.data.local.EditorControlSettings
import com.typewriter.notes.app.engine.physics.MechanicalPhysicsEngine
import com.typewriter.notes.app.ui.theme.TypecraftColorPalette
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TYPEBAR_COUNT = 29

/**
 * Paper Atmosphere Lighting Layer (strictly clipped inside physical paper sheet, zero standing caret):
 * - Dims unlit paper subtly so illumination & shadows remain crisp in Dark mode.
 * - Renders platen throat contact shadow.
 * - Projects a focused warm incandescent strike glow from the center strike anvil onto the paper
 *   coupled smoothly with typing carriage illumination.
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

        val darknessAlpha = if (colors.isDark) {
            (0.24f + controls.low * 0.30f).coerceIn(0.16f, 0.54f)
        } else {
            (0.02f + controls.low * 0.08f).coerceIn(0.02f, 0.14f)
        }
        drawRect(color = Color(0xFF0A0806).copy(alpha = darknessAlpha))

        val throatShadowH = 18.dp.toPx().coerceAtMost(size.height * 0.35f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = if (colors.isDark) 0.44f else 0.16f)
                ),
                startY = (size.height - throatShadowH).coerceAtLeast(0f),
                endY = size.height
            ),
            topLeft = Offset(0f, (size.height - throatShadowH).coerceAtLeast(0f)),
            size = Size(size.width, throatShadowH)
        )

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
 * Vintage Radial Metallic Typebar Basket Machine Deck:
 * - Cylindrical platen roller with rotating longitudinal tread & dual rotating knurled side gears.
 * - Stationary graduated column scale & low-profile brass carriage pointer tracking real caret X.
 * - Dark charcoal saddle chassis with left/right chamfered brackets and slotted chrome screws.
 * - Semicircular recessed radial typebar basket (29 converging steel/brass typebars on a curved
 *   brass rest cushion) with active typebar swinging up over the center chrome V-anvil onto the paper.
 * - Recessed RGB typing LEDs (Blue = char/space, Red = backspace, Green = Enter), Verlet white wires,
 *   micro-stars, and localized anvil strike sparks.
 */
@Composable
fun TypewriterMachineDeck(
    physicsEngine: MechanicalPhysicsEngine,
    controlsProvider: () -> EditorControlSettings,
    paperWidthPxProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val basketArcPath = remember { Path() }
    val anvilLeftPath = remember { Path() }
    val anvilRightPath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Vintage radial typebar basket assembly" }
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

        val columnFraction = ((deckCarriageX - railLeftX) / (railRightX - railLeftX).coerceAtLeast(1f))
            .coerceIn(0f, 1f)

        val bloom = physicsEngine.spotlightBloomProvider()
        val recoilY = physicsEngine.recoilOffsetYProvider()
        val recoilTilt = physicsEngine.recoilTiltDegProvider()
        val recoilScale = physicsEngine.recoilScaleProvider()
        val strikerThrow = physicsEngine.strikerThrowProvider()
        val stampFlash = physicsEngine.stampFlashProvider()
        val platenRollerAngleRad = physicsEngine.platenRollerAngleRadProvider()
        val blueLed = physicsEngine.blueLedProvider()
        val redLed = physicsEngine.redLedProvider()
        val greenLed = physicsEngine.greenLedProvider()
        val machineSizeScale = (recoilScale * controls.size).coerceIn(0.68f, 1.45f)
        val lightIntensity = (controls.light * bloom).coerceIn(0f, 1.5f)

        val platenCenterY = h * 0.145f
        val platenRadius = (h * 0.082f).coerceIn(5.5.dp.toPx(), 8.8.dp.toPx())
        val scaleRailY = platenCenterY + platenRadius + 5.dp.toPx()

        val frameLeft = (paperLeft - 12.dp.toPx()).coerceAtLeast(8.dp.toPx())
        val frameRight = (paperRight + 12.dp.toPx()).coerceAtLeast(frameLeft + 48f).coerceAtMost(w - 8.dp.toPx())
        val leftGearX = (frameLeft - 6.dp.toPx()).coerceAtLeast(12.dp.toPx())
        val rightGearX = (frameRight + 6.dp.toPx()).coerceAtMost(w - 12.dp.toPx())

        val basketCenterX = w * 0.5f
        val basketPivotY = scaleRailY + 10.dp.toPx() + recoilY * 0.25f
        val maxRadiusFromHeight = (h - basketPivotY - 3.dp.toPx()).coerceAtLeast(24.dp.toPx())
        val maxRadiusFromWidth = ((frameRight - frameLeft) * 0.43f).coerceAtLeast(24.dp.toPx())
        val basketRadius = minOf(maxRadiusFromHeight, maxRadiusFromWidth)
        val anvilStrikeY = platenCenterY + platenRadius * 0.10f

        // 1. Emerging bottom paper continuation entering the platen slot
        drawEmergingPaperThroat(
            paperLeft = paperLeft,
            paperRight = paperRight,
            platenBottomY = platenCenterY + platenRadius * 0.7f,
            colors = colors
        )

        // 2. Dark charcoal chassis saddle + cylindrical platen + dual rotating side gears + scale rail
        drawChassisPlatenAndScaleRail(
            frameLeft = frameLeft,
            frameRight = frameRight,
            paperLeft = paperLeft,
            paperRight = paperRight,
            leftGearX = leftGearX,
            rightGearX = rightGearX,
            platenCenterY = platenCenterY,
            platenRadius = platenRadius,
            scaleRailY = scaleRailY,
            railLeftX = railLeftX,
            railRightX = railRightX,
            deckCarriageX = deckCarriageX,
            platenRollerAngleRad = platenRollerAngleRad,
            basketCenterX = basketCenterX,
            basketPivotY = basketPivotY,
            basketRadius = basketRadius,
            colors = colors
        )

        // 3. White/Off-White Tangled Verlet Wire Loops anchored under LEFT & RIGHT side gears
        physicsEngine.drawWhiteTangledWires(
            drawScope = this,
            leftGearX = leftGearX,
            rightGearX = rightGearX,
            gearAnchorY = platenCenterY + platenRadius * 1.15f,
            carriageX = basketCenterX + (deckCarriageX - basketCenterX) * 0.35f,
            carriageY = basketPivotY + basketRadius * 0.36f,
            wireColor = Color(0xFFEDE7DC),
            shadowColor = Color(0xFF070709),
            lightIntensity = lightIntensity
        )

        // 4. Semicircular Vintage Radial Metallic Typebar Basket (fan of 29 converging brass/steel typebars)
        val activeBarIdx = (columnFraction * (TYPEBAR_COUNT - 1))
            .roundToInt()
            .coerceIn(0, TYPEBAR_COUNT - 1)

        drawRadialTypebarBasket(
            centerX = basketCenterX,
            pivotY = basketPivotY,
            basketRadius = basketRadius,
            activeBarIdx = activeBarIdx,
            strikerThrow = strikerThrow,
            recoilTiltDeg = recoilTilt,
            colors = colors
        )

        // 5. Recessed RGB Status LED Window (Blue = char/space, Red = backspace, Green = Enter)
        drawBasketRgbStatusWindow(
            centerX = basketCenterX,
            windowY = basketPivotY + 3.5.dp.toPx(),
            blueLedFlash = blueLed,
            redLedFlash = redLed,
            greenLedFlash = greenLed,
            colors = colors
        )

        // 6. Center V-Shaped Chrome Typebar Guide Anvil + Active Swinging Typebar & Incandescent Strike Glow
        drawCenterVAnvilAndActiveTypebar(
            centerX = basketCenterX,
            pivotY = basketPivotY,
            anvilStrikeY = anvilStrikeY,
            basketRadius = basketRadius,
            activeBarIdx = activeBarIdx,
            strikerThrow = strikerThrow,
            stampFlash = stampFlash,
            scaleFactor = machineSizeScale,
            lightIntensity = lightIntensity,
            anvilLeftPath = anvilLeftPath,
            anvilRightPath = anvilRightPath,
            arcHintPath = basketArcPath,
            colors = colors
        )

        // 7. Subtle carriage-coupled stars & anvil strike sparks
        physicsEngine.drawCarriageStars(
            drawScope = this,
            carriageX = deckCarriageX,
            carriageY = scaleRailY,
            lightIntensity = lightIntensity * 0.72f,
            starColor = if (colors.isDark) Color(0xFFFFF3DC) else colors.capsuleAccent,
            isDarkTheme = colors.isDark
        )
        physicsEngine.drawMachineSparks(
            drawScope = this,
            strikeX = basketCenterX,
            strikeY = anvilStrikeY,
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
    val centerAnvilX = size.width * 0.5f
    val beamPivotX = ((centerAnvilX * 0.65f) + (sx * 0.35f))
        .coerceIn(20f, (size.width - 20f).coerceAtLeast(20f))

    // 1. Soft upward warm cone illuminating the paper sheet cleanly from the center strike zone
    val beamOrigin = Offset(beamPivotX, size.height + 6.dp.toPx())
    val beamHeightRadius = (size.height * 0.90f * reachScale).coerceIn(92.dp.toPx(), size.maxDimension * 1.1f)
    val beamPeakAlpha = (if (colors.isDark) 0.40f else 0.16f) * lightFactor * (1f + stampFlash * 0.16f)

    withTransform({
        scale(
            scaleX = 0.75f * spreadScale,
            scaleY = 1.24f,
            pivot = beamOrigin
        )
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to colors.spotlightCore.copy(alpha = beamPeakAlpha.coerceIn(0f, 0.62f)),
                midStop to colors.spotlightMid.copy(alpha = (beamPeakAlpha * 0.54f).coerceIn(0f, 0.34f)),
                0.84f to colors.spotlightMid.copy(alpha = (beamPeakAlpha * 0.14f).coerceIn(0f, 0.12f)),
                1.0f to Color.Transparent,
                center = beamOrigin,
                radius = beamHeightRadius
            ),
            radius = beamHeightRadius,
            center = beamOrigin
        )
    }

    // 2. Gentle writing-line illumination pool tracking caret smoothly
    val activeY = sy.coerceIn(20f, (size.height - 16f).coerceAtLeast(20f))
    val poolCenter = Offset(sx.coerceIn(20f, (size.width - 20f).coerceAtLeast(20f)), activeY)
    val poolRadius = (66.dp.toPx() * spreadScale * controls.size.coerceIn(0.7f, 1.4f)).coerceAtLeast(40.dp.toPx())
    val poolAlpha = (if (colors.isDark) 0.20f else 0.08f) * lightFactor
    withTransform({
        scale(scaleX = 1.22f, scaleY = 0.74f, pivot = poolCenter)
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to colors.spotlightCore.copy(alpha = poolAlpha.coerceIn(0f, 0.34f)),
                0.55f to colors.spotlightMid.copy(alpha = (poolAlpha * 0.36f).coerceIn(0f, 0.15f)),
                1.0f to Color.Transparent,
                center = poolCenter,
                radius = poolRadius
            ),
            radius = poolRadius,
            center = poolCenter
        )
    }

    // 3. Focused warm incandescent strike hotspot right where the typebar hits paper at center anvil
    val stampCenter = Offset(
        ((centerAnvilX * 0.85f) + (cx * 0.15f)).coerceIn(16f, (size.width - 16f).coerceAtLeast(16f)),
        size.height - 2.dp.toPx()
    )
    val stampRadius = (32.dp.toPx() * (1f + strikerThrow * 0.32f + stampFlash * 0.42f)).coerceAtLeast(20.dp.toPx())
    val stampAlpha = ((if (colors.isDark) 0.62f else 0.28f) * lightFactor * (1f + stampFlash * 0.48f)).coerceIn(0f, 0.90f)
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to Color(0xFFFFF8E8).copy(alpha = stampAlpha),
            0.38f to colors.spotlightCore.copy(alpha = stampAlpha * 0.62f),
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
            colors = listOf(colors.paperSheetSecondary, colors.paperSheetEdgeShadow.copy(alpha = 0.80f)),
            startY = 0f,
            endY = platenBottomY
        ),
        topLeft = Offset(paperLeft, 0f),
        size = Size(span, platenBottomY)
    )
}

private fun DrawScope.drawChassisPlatenAndScaleRail(
    frameLeft: Float,
    frameRight: Float,
    paperLeft: Float,
    paperRight: Float,
    leftGearX: Float,
    rightGearX: Float,
    platenCenterY: Float,
    platenRadius: Float,
    scaleRailY: Float,
    railLeftX: Float,
    railRightX: Float,
    deckCarriageX: Float,
    platenRollerAngleRad: Float,
    basketCenterX: Float,
    basketPivotY: Float,
    basketRadius: Float,
    colors: TypecraftColorPalette
) {
    val frameW = (frameRight - frameLeft).coerceAtLeast(40f)
    val chassisTop = platenCenterY + platenRadius * 0.40f
    val chassisH = 22.dp.toPx()
    val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

    // 1. Cast-charcoal upper chassis bridge (horizontal bar & left/right shoulder lugs)
    drawRoundRect(
        color = Color.Black.copy(alpha = if (colors.isDark) 0.72f else 0.30f),
        topLeft = Offset(frameLeft + 1.dp.toPx(), chassisTop + 2.5.dp.toPx()),
        size = Size(frameW, chassisH),
        cornerRadius = corner
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            0.0f to colors.railMetalBase,
            0.45f to colors.surfaceInset,
            1.0f to colors.railMetalShadow,
            startY = chassisTop,
            endY = chassisTop + chassisH
        ),
        topLeft = Offset(frameLeft, chassisTop),
        size = Size(frameW, chassisH),
        cornerRadius = corner
    )

    // Left and right chassis shoulder screws (echoing vintage front plate hardware)
    val shoulderScrewY = chassisTop + chassisH * 0.72f
    drawSlottedScrewAt(
        cx = frameLeft + 16.dp.toPx(),
        cy = shoulderScrewY,
        radius = 2.4.dp.toPx(),
        headColor = colors.railMetalHighlight,
        slotColor = colors.carriageHousingShadow
    )
    drawSlottedScrewAt(
        cx = frameRight - 16.dp.toPx(),
        cy = shoulderScrewY,
        radius = 2.4.dp.toPx(),
        headColor = colors.railMetalHighlight,
        slotColor = colors.carriageHousingShadow
    )

    // 2. Cylindrical Platen Roller + Rotating Tread + Axle + Knurled Side Knobs / Gears
    val platenLeft = paperLeft - 4.dp.toPx()
    val platenRight = paperRight + 4.dp.toPx()
    val platenW = (platenRight - platenLeft).coerceAtLeast(24f)
    val platenTop = platenCenterY - platenRadius
    val platenH = platenRadius * 2f

    drawLine(
        color = colors.railMetalHighlight,
        start = Offset(leftGearX, platenCenterY),
        end = Offset(rightGearX, platenCenterY),
        strokeWidth = 2.8.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            0.0f to colors.railMetalShadow,
            0.25f to colors.railMetalHighlight.copy(alpha = 0.74f),
            0.50f to colors.railMetalBase,
            0.88f to colors.railMetalShadow,
            1.0f to colors.carriageHousingShadow,
            startY = platenTop,
            endY = platenTop + platenH
        ),
        topLeft = Offset(platenLeft, platenTop),
        size = Size(platenW, platenH),
        cornerRadius = CornerRadius(platenRadius, platenRadius)
    )
    drawLine(
        color = Color.White.copy(alpha = if (colors.isDark) 0.16f else 0.24f),
        start = Offset(platenLeft + 6.dp.toPx(), platenTop + platenH * 0.24f),
        end = Offset(platenRight - 6.dp.toPx(), platenTop + platenH * 0.24f),
        strokeWidth = 1.dp.toPx(),
        cap = StrokeCap.Round
    )

    val treadPhase = ((platenRollerAngleRad % (PI.toFloat() * 0.5f)) / (PI.toFloat() * 0.5f))
    val treadY = platenTop + platenH * (0.20f + 0.60f * (1f - treadPhase))
    drawLine(
        color = colors.carriageHousingShadow.copy(alpha = 0.55f),
        start = Offset(platenLeft + 4.dp.toPx(), treadY),
        end = Offset(platenRight - 4.dp.toPx(), treadY),
        strokeWidth = 0.9.dp.toPx()
    )

    // Paper bail + pinch rollers
    val bailY = platenTop + platenH * 0.22f
    drawLine(
        color = colors.railMetalHighlight.copy(alpha = 0.85f),
        start = Offset(paperLeft + 10.dp.toPx(), bailY),
        end = Offset(paperRight - 10.dp.toPx(), bailY),
        strokeWidth = 1.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawPinchRollerAt(paperLeft + (paperRight - paperLeft) * 0.18f, bailY, colors)
    drawPinchRollerAt(paperLeft + (paperRight - paperLeft) * 0.82f, bailY, colors)

    // Dual rotating toothed side gears / knurled knobs
    val gearOuterR = (platenRadius * 1.32f).coerceIn(8.5.dp.toPx(), 13.dp.toPx())
    drawToothedPlatenGearAt(leftGearX, platenCenterY, gearOuterR, platenRollerAngleRad, colors)
    drawToothedPlatenGearAt(rightGearX, platenCenterY, gearOuterR, -platenRollerAngleRad, colors)

    // 3. Graduated Carriage Column Scale Rail + Compact Brass Column Pointer
    val railW = (railRightX - railLeftX).coerceAtLeast(24f)
    val railH = 4.2.dp.toPx()
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(colors.railMetalHighlight.copy(alpha = 0.72f), colors.railMetalBase, colors.railMetalShadow),
            startY = scaleRailY - railH * 0.5f,
            endY = scaleRailY + railH * 0.5f
        ),
        topLeft = Offset(railLeftX, scaleRailY - railH * 0.5f),
        size = Size(railW, railH),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
    )
    val tickStep = 12.dp.toPx()
    var tx = railLeftX + 10.dp.toPx()
    while (tx < railRightX - 10.dp.toPx()) {
        drawLine(
            color = colors.railMetalHighlight.copy(alpha = 0.45f),
            start = Offset(tx, scaleRailY - 1.5.dp.toPx()),
            end = Offset(tx, scaleRailY + 0.5.dp.toPx()),
            strokeWidth = 0.7.dp.toPx()
        )
        tx += tickStep
    }

    // Low-profile sliding brass caret column pointer riding the graduated scale rail
    val ptrW = 10.dp.toPx()
    val ptrH = 6.dp.toPx()
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFD6B785), colors.carriageHousingTop, colors.carriageHousingShadow),
            startY = scaleRailY - ptrH * 0.5f,
            endY = scaleRailY + ptrH * 0.5f
        ),
        topLeft = Offset(deckCarriageX - ptrW * 0.5f, scaleRailY - ptrH * 0.5f),
        size = Size(ptrW, ptrH),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
    )
    drawCircle(
        color = colors.spotlightCore,
        radius = 1.1.dp.toPx(),
        center = Offset(deckCarriageX, scaleRailY)
    )

    // 4. Outer Semicircular Basket Chassis Rim (framing the radial fan cleanly)
    val outerRimRadius = basketRadius + 6.dp.toPx()
    drawCircle(
        color = Color.Black.copy(alpha = if (colors.isDark) 0.65f else 0.25f),
        radius = outerRimRadius,
        center = Offset(basketCenterX, basketPivotY + 2.dp.toPx()),
        style = Stroke(width = 8.dp.toPx())
    )
    drawArc(
        brush = Brush.verticalGradient(
            colors = listOf(colors.railMetalBase, colors.carriageHousingShadow, Color(0xFF0A0B0E)),
            startY = basketPivotY,
            endY = basketPivotY + outerRimRadius
        ),
        startAngle = 6f,
        sweepAngle = 168f,
        useCenter = true,
        topLeft = Offset(basketCenterX - outerRimRadius, basketPivotY - outerRimRadius),
        size = Size(outerRimRadius * 2f, outerRimRadius * 2f)
    )
    // Brushed outer bezel arc rim
    drawArc(
        color = colors.railMetalHighlight.copy(alpha = 0.55f),
        startAngle = 8f,
        sweepAngle = 164f,
        useCenter = false,
        topLeft = Offset(basketCenterX - outerRimRadius, basketPivotY - outerRimRadius),
        size = Size(outerRimRadius * 2f, outerRimRadius * 2f),
        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawRadialTypebarBasket(
    centerX: Float,
    pivotY: Float,
    basketRadius: Float,
    activeBarIdx: Int,
    strikerThrow: Float,
    recoilTiltDeg: Float,
    colors: TypecraftColorPalette
) {
    // Deep recessed typebar well
    val innerWellR = basketRadius * 0.94f
    drawArc(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF07080A), Color(0xFF15161A), Color(0xFF1F2126)),
            center = Offset(centerX, pivotY),
            radius = innerWellR
        ),
        startAngle = 10f,
        sweepAngle = 160f,
        useCenter = true,
        topLeft = Offset(centerX - innerWellR, pivotY - innerWellR),
        size = Size(innerWellR * 2f, innerWellR * 2f)
    )

    // Slotted brass fulcrum comb segment ring
    val combRadius = basketRadius * 0.44f
    drawArc(
        color = Color(0xFF9C7D53).copy(alpha = if (colors.isDark) 0.55f else 0.72f),
        startAngle = 14f,
        sweepAngle = 152f,
        useCenter = false,
        topLeft = Offset(centerX - combRadius, pivotY - combRadius),
        size = Size(combRadius * 2f, combRadius * 2f),
        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
    )

    // Aged brass / bronze outer type-slug rest arc cushion
    val restCushionR = basketRadius * 0.87f
    drawArc(
        color = Color(0xFF453624),
        startAngle = 12f,
        sweepAngle = 156f,
        useCenter = false,
        topLeft = Offset(centerX - restCushionR, pivotY - restCushionR),
        size = Size(restCushionR * 2f, restCushionR * 2f),
        style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
    )

    // Fan of 29 converging metallic typebars with stepped brass slug tips
    val innerStartR = basketRadius * 0.22f
    val barEndR = basketRadius * 0.84f
    val slugInnerR = basketRadius * 0.78f
    val slugOuterR = basketRadius * 0.90f
    val startDeg = 16f
    val endDeg = 164f
    val stepDeg = (endDeg - startDeg) / (TYPEBAR_COUNT - 1).toFloat()

    val barMetal = if (colors.isDark) Color(0xFF9B9FA8) else Color(0xFF6B6F78)
    val barHighlight = Color(0xFFD9DEE6)
    val brassSlug = Color(0xFFB59262)
    val brassSlugTop = Color(0xFFD9BC8C)

    for (i in 0 until TYPEBAR_COUNT) {
        // Skip active bar when swung forward toward anvil so it physically leaves its slot
        if (i == activeBarIdx && strikerThrow > 0.14f) continue

        val deg = startDeg + i * stepDeg + recoilTiltDeg * 0.25f
        val rad = deg * (PI.toFloat() / 180f)
        val dx = cos(rad)
        val dy = sin(rad)

        val sx = centerX + dx * innerStartR
        val sy = pivotY + dy * innerStartR
        val ex = centerX + dx * barEndR
        val ey = pivotY + dy * barEndR

        // Shank shadow + steel typebar arm
        drawLine(
            color = Color.Black.copy(alpha = 0.55f),
            start = Offset(sx + 0.7f, sy + 0.8f),
            end = Offset(ex + 0.7f, ey + 0.8f),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = if (i % 2 == 0) barMetal else barHighlight.copy(alpha = 0.76f),
            start = Offset(sx, sy),
            end = Offset(ex, ey),
            strokeWidth = 1.15.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Brass/bronze rectangular type-slug tip seated along the curved basket rim
        drawLine(
            color = if (i == activeBarIdx) brassSlugTop else brassSlug,
            start = Offset(centerX + dx * slugInnerR, pivotY + dy * slugInnerR),
            end = Offset(centerX + dx * slugOuterR, pivotY + dy * slugOuterR),
            strokeWidth = 2.6.dp.toPx(),
            cap = StrokeCap.Butt
        )
    }
}

private fun DrawScope.drawBasketRgbStatusWindow(
    centerX: Float,
    windowY: Float,
    blueLedFlash: Float,
    redLedFlash: Float,
    greenLedFlash: Float,
    colors: TypecraftColorPalette
) {
    val bezelW = 24.dp.toPx()
    val bezelH = 7.dp.toPx()
    drawRoundRect(
        color = Color(0xFF060709),
        topLeft = Offset(centerX - bezelW * 0.5f, windowY - bezelH * 0.5f),
        size = Size(bezelW, bezelH),
        cornerRadius = CornerRadius(2.4.dp.toPx(), 2.4.dp.toPx())
    )
    drawRoundRect(
        color = colors.railMetalHighlight.copy(alpha = 0.35f),
        topLeft = Offset(centerX - bezelW * 0.5f, windowY - bezelH * 0.5f),
        size = Size(bezelW, bezelH),
        cornerRadius = CornerRadius(2.4.dp.toPx(), 2.4.dp.toPx()),
        style = Stroke(width = 0.7.dp.toPx())
    )

    val spacing = 6.2.dp.toPx()
    drawCarriageRgbLedAt(centerX - spacing, windowY, Color(0xFF1A2B45), Color(0xFF3FA4FF), blueLedFlash)
    drawCarriageRgbLedAt(centerX, windowY, Color(0xFF3C1919), Color(0xFFFF4949), redLedFlash)
    drawCarriageRgbLedAt(centerX + spacing, windowY, Color(0xFF173623), Color(0xFF38E57D), greenLedFlash)
}

private fun DrawScope.drawCenterVAnvilAndActiveTypebar(
    centerX: Float,
    pivotY: Float,
    anvilStrikeY: Float,
    basketRadius: Float,
    activeBarIdx: Int,
    strikerThrow: Float,
    stampFlash: Float,
    scaleFactor: Float,
    lightIntensity: Float,
    anvilLeftPath: Path,
    anvilRightPath: Path,
    arcHintPath: Path,
    colors: TypecraftColorPalette
) {
    // 1. Center V-shaped chrome typebar guide anvil at platen edge
    val vHalfTop = 6.5.dp.toPx()
    val vHalfBot = 2.6.dp.toPx()
    val vTopY = anvilStrikeY - 1.dp.toPx()
    val vBotY = pivotY - 2.dp.toPx()

    anvilLeftPath.reset()
    anvilLeftPath.moveTo(centerX - vHalfTop, vTopY)
    anvilLeftPath.lineTo(centerX - vHalfBot, vBotY)
    anvilLeftPath.lineTo(centerX - vHalfBot + 2.2.dp.toPx(), vBotY)
    anvilLeftPath.lineTo(centerX - vHalfTop + 2.5.dp.toPx(), vTopY)
    anvilLeftPath.close()

    anvilRightPath.reset()
    anvilRightPath.moveTo(centerX + vHalfTop, vTopY)
    anvilRightPath.lineTo(centerX + vHalfBot, vBotY)
    anvilRightPath.lineTo(centerX + vHalfBot - 2.2.dp.toPx(), vBotY)
    anvilRightPath.lineTo(centerX + vHalfTop - 2.5.dp.toPx(), vTopY)
    anvilRightPath.close()

    drawPath(path = anvilLeftPath, color = colors.railMetalHighlight)
    drawPath(path = anvilRightPath, color = colors.railMetalHighlight)

    // 2. Active swinging forged steel typebar lifting from its radial slot up to the paper strike point!
    val startDeg = 16f
    val endDeg = 164f
    val stepDeg = (endDeg - startDeg) / (TYPEBAR_COUNT - 1).toFloat()
    val restDeg = startDeg + activeBarIdx * stepDeg
    val restRad = restDeg * (PI.toFloat() / 180f)
    val restTipR = basketRadius * 0.88f
    val restTipX = centerX + cos(restRad) * restTipR
    val restTipY = pivotY + sin(restRad) * restTipR

    val clampedThrow = strikerThrow.coerceIn(0f, 1.15f)
    val activePivotX = centerX + (restTipX - centerX) * 0.16f
    val activePivotY = pivotY + (restTipY - pivotY) * 0.22f

    // Interpolate smoothly from resting basket angle up to center paper strike point
    val currentTipX = restTipX + (centerX - restTipX) * clampedThrow
    val currentTipY = restTipY + (anvilStrikeY - restTipY) * clampedThrow

    if (clampedThrow > 0.03f) {
        // Subtle shadow cast across basket behind lifted typebar
        drawLine(
            color = Color.Black.copy(alpha = 0.52f * clampedThrow),
            start = Offset(activePivotX + 2.dp.toPx(), activePivotY + 2.dp.toPx()),
            end = Offset(currentTipX + 2.dp.toPx(), currentTipY + 2.5.dp.toPx()),
            strokeWidth = 3.2.dp.toPx() * scaleFactor,
            cap = StrokeCap.Round
        )

        // Brushed forged steel bar + specular centerline
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(colors.railMetalBase, colors.railMetalHighlight, Color(0xFFE7DFD0)),
                start = Offset(activePivotX, activePivotY),
                end = Offset(currentTipX, currentTipY)
            ),
            start = Offset(activePivotX, activePivotY),
            end = Offset(currentTipX, currentTipY),
            strokeWidth = (2.6.dp.toPx() + clampedThrow * 0.9.dp.toPx()) * scaleFactor,
            cap = StrokeCap.Round
        )

        // Type-slug hammer head stamping onto paper
        val headW = (4.8.dp.toPx() + clampedThrow * 1.4.dp.toPx()) * scaleFactor
        val headH = 3.2.dp.toPx() * scaleFactor
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFE7C896), Color(0xFFA68152), Color(0xFF4F3E28)),
                startY = currentTipY - headH * 0.5f,
                endY = currentTipY + headH * 0.5f
            ),
            topLeft = Offset(currentTipX - headW * 0.5f, currentTipY - headH * 0.5f),
            size = Size(headW, headH),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
        )
    }

    // 3. Focused warm incandescent strike glow right where active typebar meets paper platen
    val baseGlow = (0.28f * lightIntensity).coerceIn(0f, 0.35f)
    val strikeGlow = maxOf(baseGlow, maxOf(clampedThrow * 0.72f, stampFlash) * lightIntensity.coerceIn(0.45f, 1.35f))
    if (strikeGlow > 0.03f) {
        val strikeCenter = Offset(centerX, anvilStrikeY)
        val glowRadius = (16.dp.toPx() + strikeGlow * 14.dp.toPx()) * scaleFactor
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color(0xFFFFF8E6).copy(alpha = (strikeGlow * 0.90f).coerceIn(0f, 0.95f)),
                0.35f to colors.spotlightCore.copy(alpha = (strikeGlow * 0.58f).coerceIn(0f, 0.72f)),
                1.0f to Color.Transparent,
                center = strikeCenter,
                radius = glowRadius
            ),
            radius = glowRadius,
            center = strikeCenter
        )
        if (stampFlash > 0.04f) {
            drawCircle(
                color = colors.paperInkPrimary.copy(alpha = (stampFlash * 0.42f).coerceIn(0f, 0.45f)),
                radius = 1.6.dp.toPx() * scaleFactor,
                center = strikeCenter
            )
        }
    }

    // Decorative curved arc hint beneath V-anvil
    arcHintPath.reset()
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
    drawCircle(
        color = colors.carriageHousingShadow.copy(alpha = 0.70f),
        radius = outerRadius + 0.8.dp.toPx(),
        center = Offset(cx, cy + 1.4.dp.toPx())
    )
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
            strokeWidth = 2.0.dp.toPx(),
            cap = StrokeCap.Butt
        )
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(colors.railMetalHighlight, colors.carriageHousingTop, colors.carriageHousingShadow),
            center = Offset(cx - 1.dp.toPx(), cy - 1.dp.toPx()),
            radius = innerRadius
        ),
        radius = innerRadius,
        center = center
    )
    val spokeEnd = innerRadius * 0.82f
    drawLine(
        color = colors.capsuleAccent.copy(alpha = 0.88f),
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
            startY = bailY - 2.dp.toPx(),
            endY = bailY + 2.dp.toPx()
        ),
        topLeft = Offset(px - 4.5.dp.toPx(), bailY - 2.dp.toPx()),
        size = Size(9.dp.toPx(), 4.dp.toPx()),
        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
    )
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
        radius = 1.4.dp.toPx(),
        center = center
    )
    if (f > 0.03f) {
        drawCircle(
            color = activeColor.copy(alpha = (0.35f + 0.65f * f).coerceIn(0f, 1f)),
            radius = (1.3f + 0.4f * f).dp.toPx(),
            center = center
        )
        drawCircle(
            color = Color.White.copy(alpha = (0.75f * f).coerceIn(0f, 0.9f)),
            radius = 0.65.dp.toPx(),
            center = center
        )
    }
}
