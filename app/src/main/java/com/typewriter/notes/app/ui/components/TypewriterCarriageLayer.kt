package com.typewriter.notes.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.typewriter.notes.app.data.local.EditorControlSettings
import com.typewriter.notes.app.engine.physics.MechanicalPhysicsEngine
import com.typewriter.notes.app.ui.theme.TypecraftColorPalette
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private const val TYPEBAR_COUNT = TypewriterStudioCoordinates.TYPEBAR_COUNT

/**
 * Paper Atmosphere Lighting Layer (strictly clipped inside physical paper sheet, zero standing caret):
 * - Genuinely dims/shadows unlit paper so light-vs-shadow contrast reads immediately.
 * - Renders platen throat contact shadow.
 * - Projects a crisp, narrow-apex triangular torch spotlight cone originating strictly at the
 *   center typebar strike anvil and fanning upward at an angle across the active typing area.
 */
@Composable
fun PaperAtmosphereLightingLayer(
    physicsEngine: MechanicalPhysicsEngine,
    controlsProvider: () -> EditorControlSettings,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val outerConePath = remember { Path() }
    val innerConePath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val controls = controlsProvider()
        val sx = physicsEngine.spotlightXProvider()
        val sy = physicsEngine.spotlightYProvider()
        val carriageOffsetX = physicsEngine.carriageOffsetXProvider()
        val bloom = physicsEngine.spotlightBloomProvider()
        val strike = physicsEngine.strikerThrowProvider()
        val flash = physicsEngine.stampFlashProvider()

        // Genuinely shadow unlit areas so the triangular torch beam pops with crisp contrast
        val darknessAlpha = if (colors.isDark) {
            (0.46f + controls.low * 0.34f).coerceIn(0.32f, 0.80f)
        } else {
            (0.14f + controls.low * 0.16f).coerceIn(0.10f, 0.32f)
        }
        drawRect(color = Color(0xFF070605).copy(alpha = darknessAlpha))

        // Fixed center strike anvil mapped into the horizontally shifting paper sheet space
        val anvilXInPaper = (size.width * 0.5f - carriageOffsetX)
            .coerceIn(10.dp.toPx(), (size.width - 10.dp.toPx()).coerceAtLeast(10.dp.toPx()))

        drawSharpTriangularTorchBeam(
            anvilX = anvilXInPaper,
            sx = sx,
            sy = sy,
            bloom = bloom,
            strikerThrow = strike,
            stampFlash = flash,
            controls = controls,
            colors = colors,
            outerConePath = outerConePath,
            innerConePath = innerConePath
        )

        val throatShadowH = 14.dp.toPx().coerceAtMost(size.height * 0.25f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = if (colors.isDark) 0.54f else 0.20f)
                ),
                startY = (size.height - throatShadowH).coerceAtLeast(0f),
                endY = size.height
            ),
            topLeft = Offset(0f, (size.height - throatShadowH).coerceAtLeast(0f)),
            size = Size(size.width, throatShadowH)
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
            .clipToBounds()
            .semantics { contentDescription = "Vintage radial typebar basket assembly" }
    ) {
        val controls = controlsProvider()
        val w = size.width
        val h = size.height
        if (w <= 8f || h <= 8f) return@Canvas

        val measuredPaperW = paperWidthPxProvider()
        val paperWidth = if (measuredPaperW > 10f) measuredPaperW else w * TypewriterStudioCoordinates.PAPER_WIDTH_FRACTION
        val basePaperLeft = ((w - paperWidth) * 0.5f).coerceAtLeast(16.dp.toPx())
        val basePaperRight = (basePaperLeft + paperWidth).coerceAtMost(w - 16.dp.toPx())

        // Moving carriage assembly offset (RIGHT -> LEFT as user types across line)
        val carriageOffsetX = physicsEngine.carriageOffsetXProvider()
        val shiftedPaperLeft = basePaperLeft + carriageOffsetX
        val shiftedPaperRight = shiftedPaperLeft + paperWidth

        val baseFrameLeft = (basePaperLeft - 12.dp.toPx()).coerceAtLeast(8.dp.toPx())
        val baseFrameRight = (basePaperRight + 12.dp.toPx()).coerceAtLeast(baseFrameLeft + 48f).coerceAtMost(w - 8.dp.toPx())

        val shiftedFrameLeft = shiftedPaperLeft - 12.dp.toPx()
        val shiftedFrameRight = shiftedPaperRight + 12.dp.toPx()
        val shiftedLeftGearX = shiftedFrameLeft - 6.dp.toPx()
        val shiftedRightGearX = shiftedFrameRight + 6.dp.toPx()
        val shiftedRailLeftX = shiftedPaperLeft + 8.dp.toPx()
        val shiftedRailRightX = shiftedPaperRight - 8.dp.toPx()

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
        val activeBarIdx = physicsEngine.activeTypebarIndexProvider()
        val machineSizeScale = (recoilScale * controls.size).coerceIn(0.68f, 1.45f)
        val lightIntensity = (controls.light * bloom).coerceIn(0f, 1.5f)

        val platenCenterY = h * 0.145f
        val platenRadius = (h * 0.082f).coerceIn(5.5.dp.toPx(), 8.8.dp.toPx())
        val scaleRailY = platenCenterY + platenRadius + 5.dp.toPx()

        val basketCenterX = w * 0.5f
        val basketPivotY = scaleRailY + 10.dp.toPx() + recoilY * 0.25f
        val maxRadiusFromHeight = (h - basketPivotY - 3.dp.toPx()).coerceAtLeast(24.dp.toPx())
        val maxRadiusFromWidth = ((baseFrameRight - baseFrameLeft) * 0.43f).coerceAtLeast(24.dp.toPx())
        val basketRadius = minOf(maxRadiusFromHeight, maxRadiusFromWidth)
        val anvilStrikeY = platenCenterY + platenRadius * 0.10f

        // 1. Emerging bottom paper continuation entering the platen slot (shifts horizontally with paper)
        drawEmergingPaperThroat(
            paperLeft = shiftedPaperLeft,
            paperRight = shiftedPaperRight,
            platenBottomY = platenCenterY + platenRadius * 0.7f,
            colors = colors
        )

        // 2. Stationary cast-charcoal chassis saddle + horizontally shifting platen, metal axle rod, gears & rail
        drawChassisPlatenAndScaleRail(
            baseFrameLeft = baseFrameLeft,
            baseFrameRight = baseFrameRight,
            paperLeft = shiftedPaperLeft,
            paperRight = shiftedPaperRight,
            leftGearX = shiftedLeftGearX,
            rightGearX = shiftedRightGearX,
            platenCenterY = platenCenterY,
            platenRadius = platenRadius,
            scaleRailY = scaleRailY,
            railLeftX = shiftedRailLeftX,
            railRightX = shiftedRailRightX,
            strikeCenterX = basketCenterX,
            platenRollerAngleRad = platenRollerAngleRad,
            basketCenterX = basketCenterX,
            basketPivotY = basketPivotY,
            basketRadius = basketRadius,
            colors = colors
        )

        // 3. White/Off-White Tangled Verlet Wire Loops anchored under moving LEFT & RIGHT side gears
        physicsEngine.drawWhiteTangledWires(
            drawScope = this,
            leftGearX = shiftedLeftGearX,
            rightGearX = shiftedRightGearX,
            gearAnchorY = platenCenterY + platenRadius * 1.15f,
            carriageX = basketCenterX + carriageOffsetX * 0.28f,
            carriageY = basketPivotY + basketRadius * 0.36f,
            wireColor = Color(0xFFEDE7DC),
            shadowColor = Color(0xFF070709),
            lightIntensity = lightIntensity
        )

        // 4. Semicircular Vintage Radial Metallic Typebar Basket (individual arms leave slots as they strike)
        drawRadialTypebarBasket(
            centerX = basketCenterX,
            pivotY = basketPivotY,
            basketRadius = basketRadius,
            activeBarIdx = activeBarIdx,
            throwProvider = { idx -> physicsEngine.typebarThrowAt(idx) },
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

        // 6. Center V-Shaped Chrome Typebar Guide Anvil + Individual Swinging Typebars & Strike Flash
        drawCenterVAnvilAndActiveTypebar(
            centerX = basketCenterX,
            pivotY = basketPivotY,
            anvilStrikeY = anvilStrikeY,
            basketRadius = basketRadius,
            throwProvider = { idx -> physicsEngine.typebarThrowAt(idx) },
            peakStrikerThrow = strikerThrow,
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
            carriageX = basketCenterX + carriageOffsetX * 0.18f,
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

private fun DrawScope.drawSharpTriangularTorchBeam(
    anvilX: Float,
    sx: Float,
    sy: Float,
    bloom: Float,
    strikerThrow: Float,
    stampFlash: Float,
    controls: EditorControlSettings,
    colors: TypecraftColorPalette,
    outerConePath: Path,
    innerConePath: Path
) {
    val lightFactor = (controls.light * bloom).coerceIn(0f, 1.45f)
    if (lightFactor <= 0.01f) return

    val spreadScale = controls.spread.coerceIn(0.35f, 1.55f)
    val reachScale = controls.reach.coerceIn(0.35f, 2.0f)
    val sizeScale = controls.size.coerceIn(0.70f, 1.45f)
    val fallPower = controls.fall.coerceIn(0.30f, 1.8f).pow(0.55f)

    val bottomY = size.height + 1.dp.toPx()
    val reachHeight = (size.height * (0.66f + reachScale * 0.30f)).coerceIn(72.dp.toPx(), size.height + 14.dp.toPx())
    val topY = (bottomY - reachHeight).coerceAtLeast(-6.dp.toPx())

    // Narrow apex strictly at center typebar strike anvil, fanning upward at an angle across active typing area
    val apexHalfW = (3.5.dp.toPx() * sizeScale).coerceIn(2.5.dp.toPx(), 7.dp.toPx())
    val rawLean = (sx - anvilX) * 0.45f
    val minAngledLean = 14.dp.toPx()
    val angledLean = if (abs(rawLean) < minAngledLean) {
        (if (rawLean >= 0f) minAngledLean else -minAngledLean) + rawLean * 0.35f
    } else {
        rawLean
    }
    val topCenterX = (anvilX + angledLean).coerceIn(24.dp.toPx(), (size.width - 24.dp.toPx()).coerceAtLeast(24.dp.toPx()))
    val topHalfW = (reachHeight * 0.24f * spreadScale * sizeScale).coerceIn(26.dp.toPx(), size.width * 0.42f)

    // Sharp outer triangular torch cone path
    outerConePath.reset()
    outerConePath.moveTo(anvilX - apexHalfW, bottomY)
    outerConePath.lineTo(topCenterX - topHalfW, topY)
    outerConePath.lineTo(topCenterX + topHalfW, topY)
    outerConePath.lineTo(anvilX + apexHalfW, bottomY)
    outerConePath.close()

    // Narrower inner core triangle for crisp beam intensity falloff
    val innerTopHalfW = topHalfW * 0.44f
    val innerApexHalfW = apexHalfW * 0.55f
    innerConePath.reset()
    innerConePath.moveTo(anvilX - innerApexHalfW, bottomY)
    innerConePath.lineTo(topCenterX - innerTopHalfW, topY)
    innerConePath.lineTo(topCenterX + innerTopHalfW, topY)
    innerConePath.lineTo(anvilX + innerApexHalfW, bottomY)
    innerConePath.close()

    val midStop = (0.44f / fallPower).coerceIn(0.18f, 0.72f)
    val beamStart = Offset(anvilX, bottomY)
    val beamEnd = Offset(topCenterX, topY)

    clipPath(outerConePath) {
        // 1. Lift shadow inside the sharp triangle so unlit vs lit paper contrast is immediate
        val recoveryPeak = ((if (colors.isDark) 0.78f else 0.38f) * lightFactor * (1f + stampFlash * 0.14f))
            .coerceIn(0f, 0.92f)
        drawRect(
            brush = Brush.linearGradient(
                0.0f to colors.paperSheetPrimary.copy(alpha = recoveryPeak),
                midStop to colors.paperSheetPrimary.copy(alpha = recoveryPeak * 0.56f),
                0.86f to colors.paperSheetSecondary.copy(alpha = recoveryPeak * 0.18f),
                1.0f to Color.Transparent,
                start = beamStart,
                end = beamEnd
            )
        )

        // 2. Warm incandescent amber/ivory torch beam tint
        val warmAlpha = ((if (colors.isDark) 0.42f else 0.16f) * lightFactor * (1f + stampFlash * 0.22f))
            .coerceIn(0f, 0.68f)
        drawRect(
            brush = Brush.linearGradient(
                0.0f to Color(0xFFFFF6DE).copy(alpha = warmAlpha),
                midStop to colors.spotlightCore.copy(alpha = warmAlpha * 0.64f),
                0.84f to colors.spotlightMid.copy(alpha = warmAlpha * 0.20f),
                1.0f to Color.Transparent,
                start = beamStart,
                end = beamEnd
            )
        )

        // 3. Brighter inner core torch cone
        val coreAlpha = ((if (colors.isDark) 0.34f else 0.12f) * lightFactor * (1f + stampFlash * 0.25f))
            .coerceIn(0f, 0.55f)
        drawPath(
            path = innerConePath,
            brush = Brush.linearGradient(
                0.0f to Color(0xFFFFF9EA).copy(alpha = coreAlpha),
                midStop to colors.spotlightCore.copy(alpha = coreAlpha * 0.50f),
                1.0f to Color.Transparent,
                start = beamStart,
                end = beamEnd
            )
        )
    }

    // Crisp geometric cone edge highlights so the triangular beam boundary stays razor-clean
    val edgeHighlightBrush = Brush.linearGradient(
        0.0f to colors.spotlightCore.copy(alpha = (0.38f * lightFactor).coerceIn(0f, 0.50f)),
        0.65f to colors.spotlightMid.copy(alpha = (0.14f * lightFactor).coerceIn(0f, 0.22f)),
        1.0f to Color.Transparent,
        start = beamStart,
        end = beamEnd
    )
    drawLine(
        brush = edgeHighlightBrush,
        start = Offset(anvilX - apexHalfW, bottomY),
        end = Offset(topCenterX - topHalfW, topY),
        strokeWidth = 1.1.dp.toPx()
    )
    drawLine(
        brush = edgeHighlightBrush,
        start = Offset(anvilX + apexHalfW, bottomY),
        end = Offset(topCenterX + topHalfW, topY),
        strokeWidth = 1.1.dp.toPx()
    )

    // Compact hot strike point glow right at the typebar anvil throat (no wide blurry blob)
    val stampCenter = Offset(anvilX, size.height - 2.dp.toPx())
    val stampRadius = (13.dp.toPx() * (1f + strikerThrow * 0.28f + stampFlash * 0.36f)).coerceAtLeast(10.dp.toPx())
    val stampAlpha = ((if (colors.isDark) 0.58f else 0.26f) * lightFactor * (1f + stampFlash * 0.42f)).coerceIn(0f, 0.85f)
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to Color(0xFFFFFAEC).copy(alpha = stampAlpha),
            0.42f to colors.spotlightCore.copy(alpha = stampAlpha * 0.55f),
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
    baseFrameLeft: Float,
    baseFrameRight: Float,
    paperLeft: Float,
    paperRight: Float,
    leftGearX: Float,
    rightGearX: Float,
    platenCenterY: Float,
    platenRadius: Float,
    scaleRailY: Float,
    railLeftX: Float,
    railRightX: Float,
    strikeCenterX: Float,
    platenRollerAngleRad: Float,
    basketCenterX: Float,
    basketPivotY: Float,
    basketRadius: Float,
    colors: TypecraftColorPalette
) {
    val frameW = (baseFrameRight - baseFrameLeft).coerceAtLeast(40f)
    val chassisTop = platenCenterY + platenRadius * 0.40f
    val chassisH = 22.dp.toPx()
    val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

    // 1. Stationary cast-charcoal upper chassis bridge (horizontal carriage guide bed)
    drawRoundRect(
        color = Color.Black.copy(alpha = if (colors.isDark) 0.72f else 0.30f),
        topLeft = Offset(baseFrameLeft + 1.dp.toPx(), chassisTop + 2.5.dp.toPx()),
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
        topLeft = Offset(baseFrameLeft, chassisTop),
        size = Size(frameW, chassisH),
        cornerRadius = corner
    )

    // Left and right stationary chassis shoulder screws
    val shoulderScrewY = chassisTop + chassisH * 0.72f
    drawSlottedScrewAt(
        cx = baseFrameLeft + 16.dp.toPx(),
        cy = shoulderScrewY,
        radius = 2.4.dp.toPx(),
        headColor = colors.railMetalHighlight,
        slotColor = colors.carriageHousingShadow
    )
    drawSlottedScrewAt(
        cx = baseFrameRight - 16.dp.toPx(),
        cy = shoulderScrewY,
        radius = 2.4.dp.toPx(),
        headColor = colors.railMetalHighlight,
        slotColor = colors.carriageHousingShadow
    )

    // 2. Moving Cylindrical Platen Roller + Rotating Tread + Full Metal Axle Rod + Knurled Side Gears
    val platenLeft = paperLeft - 4.dp.toPx()
    val platenRight = paperRight + 4.dp.toPx()
    val platenW = (platenRight - platenLeft).coerceAtLeast(24f)
    val platenTop = platenCenterY - platenRadius
    val platenH = platenRadius * 2f

    // Metal carriage axle rod spanning from left gear to right gear (moves with platen & paper)
    drawLine(
        color = colors.railMetalHighlight,
        start = Offset(leftGearX, platenCenterY),
        end = Offset(rightGearX, platenCenterY),
        strokeWidth = 3.0.dp.toPx(),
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

    // Paper bail + pinch rollers (ride horizontally with moving platen & paper)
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

    // Dual rotating toothed side gears / knurled knobs mounted on moving platen rod
    val gearOuterR = (platenRadius * 1.32f).coerceIn(8.5.dp.toPx(), 13.dp.toPx())
    drawToothedPlatenGearAt(leftGearX, platenCenterY, gearOuterR, platenRollerAngleRad, colors)
    drawToothedPlatenGearAt(rightGearX, platenCenterY, gearOuterR, -platenRollerAngleRad, colors)

    // 3. Moving Graduated Carriage Column Scale Rail + Stationary Center Brass Strike Pointer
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

    // Stationary brass strike index pointer anchored at the center V-anvil alignment
    val ptrW = 10.dp.toPx()
    val ptrH = 6.dp.toPx()
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFD6B785), colors.carriageHousingTop, colors.carriageHousingShadow),
            startY = scaleRailY - ptrH * 0.5f,
            endY = scaleRailY + ptrH * 0.5f
        ),
        topLeft = Offset(strikeCenterX - ptrW * 0.5f, scaleRailY - ptrH * 0.5f),
        size = Size(ptrW, ptrH),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
    )
    drawCircle(
        color = colors.spotlightCore,
        radius = 1.1.dp.toPx(),
        center = Offset(strikeCenterX, scaleRailY)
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
    throwProvider: (Int) -> Float,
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
        // Any bar currently swinging upward leaves its resting slot cleanly
        if (throwProvider(i) > 0.08f) continue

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
    throwProvider: (Int) -> Float,
    peakStrikerThrow: Float,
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

    // 2. Individual swinging brass/steel typebars lifting from their radial fulcrum slots to stamp the center V-anvil
    val startDeg = 16f
    val endDeg = 164f
    val stepDeg = (endDeg - startDeg) / (TYPEBAR_COUNT - 1).toFloat()
    val combRadius = basketRadius * 0.44f
    val restTipR = basketRadius * 0.88f
    var maxActiveThrow = peakStrikerThrow.coerceIn(0f, 1.15f)

    for (barIdx in 0 until TYPEBAR_COUNT) {
        val rawThrow = throwProvider(barIdx)
        if (rawThrow <= 0.03f) continue
        val clampedThrow = rawThrow.coerceIn(0f, 1.15f)
        if (clampedThrow > maxActiveThrow) maxActiveThrow = clampedThrow

        val restDeg = startDeg + barIdx * stepDeg
        val restRad = restDeg * (PI.toFloat() / 180f)
        val cosR = cos(restRad)
        val sinR = sin(restRad)
        val restTipX = centerX + cosR * restTipR
        val restTipY = pivotY + sinR * restTipR

        // True fulcrum pivot on the brass comb ring for this specific radial arm
        val fulcrumX = centerX + cosR * combRadius
        val fulcrumY = pivotY + sinR * combRadius

        // Parabolic upward whip arc toward the center strike anvil
        val arcLift = sin(clampedThrow.coerceIn(0f, 1f) * PI.toFloat()) * 7.dp.toPx()
        val currentTipX = restTipX + (centerX - restTipX) * clampedThrow
        val currentTipY = restTipY + (anvilStrikeY - restTipY) * clampedThrow - arcLift

        // Shadow cast across basket behind lifted typebar
        drawLine(
            color = Color.Black.copy(alpha = 0.56f * clampedThrow.coerceAtMost(1f)),
            start = Offset(fulcrumX + 2.dp.toPx(), fulcrumY + 2.dp.toPx()),
            end = Offset(currentTipX + 2.2.dp.toPx(), currentTipY + 2.8.dp.toPx()),
            strokeWidth = 3.0.dp.toPx() * scaleFactor,
            cap = StrokeCap.Round
        )

        // Brushed forged steel/brass arm swinging up from its fulcrum slot
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF9C7D53), colors.railMetalHighlight, Color(0xFFF0E6D4)),
                start = Offset(fulcrumX, fulcrumY),
                end = Offset(currentTipX, currentTipY)
            ),
            start = Offset(fulcrumX, fulcrumY),
            end = Offset(currentTipX, currentTipY),
            strokeWidth = (2.2.dp.toPx() + clampedThrow * 1.1.dp.toPx()) * scaleFactor,
            cap = StrokeCap.Round
        )

        // Type-slug brass hammer head stamping onto paper at center V-anvil
        val headW = (4.6.dp.toPx() + clampedThrow * 1.6.dp.toPx()) * scaleFactor
        val headH = 3.2.dp.toPx() * scaleFactor
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFF2D49E), Color(0xFFB88F5A), Color(0xFF4F3E28)),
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
    val strikeGlow = maxOf(baseGlow, maxOf(maxActiveThrow * 0.78f, stampFlash) * lightIntensity.coerceIn(0.45f, 1.35f))
    if (strikeGlow > 0.03f) {
        val strikeCenter = Offset(centerX, anvilStrikeY)
        val glowRadius = (15.dp.toPx() + strikeGlow * 13.dp.toPx()) * scaleFactor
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
                color = colors.paperInkPrimary.copy(alpha = (stampFlash * 0.52f).coerceIn(0f, 0.55f)),
                radius = 1.9.dp.toPx() * scaleFactor,
                center = strikeCenter
            )
        }
    }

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
