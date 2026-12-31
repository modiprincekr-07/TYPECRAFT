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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.typewriter.notes.app.data.local.EditorControlSettings
import com.typewriter.notes.app.engine.physics.MechanicalPhysicsEngine
import com.typewriter.notes.app.studio.paper.PaperPatternType
import com.typewriter.notes.app.studio.paper.PaperStyle
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.ui.theme.TypecraftColorPalette
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private const val TYPEBAR_COUNT = TypewriterStudioCoordinates.TYPEBAR_COUNT

internal data class BasketGeometry(
    val centerX: Float,
    val pivotY: Float,
    val anvilStrikeY: Float,
    val basketRadius: Float,
    val combRadius: Float,
    val restTipRadius: Float
)

internal fun computeBasketGeometry(
    deckWidth: Float,
    deckHeight: Float,
    paperWidthPx: Float,
    recoilY: Float,
    densityPxPerDp: Float
): BasketGeometry {
    val dp = densityPxPerDp
    val paperWidth = if (paperWidthPx > 10f) paperWidthPx else deckWidth * TypewriterStudioCoordinates.PAPER_WIDTH_FRACTION
    val basePaperLeft = ((deckWidth - paperWidth) * 0.5f).coerceAtLeast(16f * dp)
    val basePaperRight = (basePaperLeft + paperWidth).coerceAtMost(deckWidth - 16f * dp)
    val baseFrameLeft = (basePaperLeft - 12f * dp).coerceAtLeast(8f * dp)
    val baseFrameRight = (basePaperRight + 12f * dp).coerceAtLeast(baseFrameLeft + 48f).coerceAtMost(deckWidth - 8f * dp)

    val platenCenterY = deckHeight * 0.145f
    val platenRadius = (deckHeight * 0.082f).coerceIn(5.5f * dp, 8.8f * dp)
    val scaleRailY = platenCenterY + platenRadius + 5f * dp
    val basketCenterX = deckWidth * 0.5f
    val basketPivotY = scaleRailY + 10f * dp + recoilY * 0.25f
    val maxRadiusFromHeight = (deckHeight - basketPivotY - 3f * dp).coerceAtLeast(24f * dp)
    val maxRadiusFromWidth = ((baseFrameRight - baseFrameLeft) * 0.43f).coerceAtLeast(24f * dp)
    val basketRadius = minOf(maxRadiusFromHeight, maxRadiusFromWidth)
    val anvilStrikeY = platenCenterY + platenRadius * 0.10f

    return BasketGeometry(
        centerX = basketCenterX,
        pivotY = basketPivotY,
        anvilStrikeY = anvilStrikeY,
        basketRadius = basketRadius,
        combRadius = basketRadius * 0.44f,
        restTipRadius = basketRadius * 0.88f
    )
}

/**
 * Paper Atmosphere Lighting Layer (strictly clipped inside physical paper sheet, zero standing caret):
 * - Respects the per-theme Light ON/OFF toggle (`isTorchEnabledFor(colors.isDark)`).
 * - When ON, renders a wide 95°-105° cinematic spotlight cone with soft radial edge falloff
 *   originating at the center strike anvil while softly shadowing the surrounding paper.
 */
@Composable
fun PaperAtmosphereLightingLayer(
    physicsEngine: MechanicalPhysicsEngine,
    controlsProvider: () -> EditorControlSettings,
    paperStyle: PaperStyle? = null,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val resolvedPaper = paperStyle ?: PaperStyleRegistry.defaultForPalette(colors)
    val outerConePath = remember { Path() }
    val innerConePath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val controls = controlsProvider()
        val isTorchOn = controls.isTorchEnabledFor(colors.isDark)
        val sx = physicsEngine.spotlightXProvider()
        val sy = physicsEngine.spotlightYProvider()
        val carriageOffsetX = physicsEngine.carriageOffsetXProvider()
        val bloom = physicsEngine.spotlightBloomProvider()
        val strike = physicsEngine.strikerThrowProvider()
        val flash = physicsEngine.stampFlashProvider()

        if (isTorchOn) {
            // Focus dark-mode shadow outside the platen/typing spotlight cone so upper paper stays moody
            // while keeping mid-tone kraft/parchment textures crisp and readable.
            val isMidTonePaper = resolvedPaper.patternType in setOf(
                PaperPatternType.STAMP_STITCHED,
                PaperPatternType.POSTAGE_DARK_EDGE,
                PaperPatternType.LINEN_WEAVE,
                PaperPatternType.DISTRESSED_PARCHMENT
            )
            val darknessAlpha = if (colors.isDark) {
                val base = if (isMidTonePaper) 0.30f else 0.44f
                val span = if (isMidTonePaper) 0.20f else 0.28f
                (base + controls.low * span).coerceIn(0.24f, if (isMidTonePaper) 0.50f else 0.72f)
            } else {
                (0.11f + controls.low * 0.14f).coerceIn(0.08f, 0.26f)
            }
            drawRect(color = Color(0xFF070605).copy(alpha = darknessAlpha))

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
                paperPrimary = resolvedPaper.paperPrimary,
                paperSecondary = resolvedPaper.paperSecondary,
                outerConePath = outerConePath,
                innerConePath = innerConePath
            )
        } else if (colors.isDark) {
            // Calm subtle ambient tone when torch light is switched OFF in Dark theme
            drawRect(color = Color(0xFF0A0806).copy(alpha = 0.08f))
        }

        val throatShadowH = 14.dp.toPx().coerceAtMost(size.height * 0.25f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = if (colors.isDark) 0.50f else 0.18f)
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

        // 6. Center V-Shaped Chrome Typebar Guide Anvil + localized strike glow
        // (Full-reach swinging typebar arms render across the platen gap and behind paper text)
        drawCenterVAnvilAndActiveTypebar(
            centerX = basketCenterX,
            pivotY = basketPivotY,
            anvilStrikeY = anvilStrikeY,
            basketRadius = basketRadius,
            throwProvider = { idx -> physicsEngine.typebarThrowAt(idx) },
            peakStrikerThrow = strikerThrow,
            stampFlash = stampFlash,
            scaleFactor = machineSizeScale,
            lightIntensity = if (controls.isTorchEnabledFor(colors.isDark)) lightIntensity else lightIntensity * 0.35f,
            anvilLeftPath = anvilLeftPath,
            anvilRightPath = anvilRightPath,
            arcHintPath = basketArcPath,
            drawSwingingArmsInDeck = false,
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
    paperPrimary: Color,
    paperSecondary: Color,
    outerConePath: Path,
    innerConePath: Path
) {
    val lightFactor = (controls.light * bloom).coerceIn(0f, 1.45f)
    if (lightFactor <= 0.01f) return

    val spreadScale = controls.spread.coerceIn(0.45f, 1.55f)
    val reachScale = controls.reach.coerceIn(0.40f, 2.0f)
    val sizeScale = controls.size.coerceIn(0.75f, 1.45f)
    val fallPower = controls.fall.coerceIn(0.30f, 1.8f).pow(0.55f)

    val bottomY = size.height + 4.dp.toPx()
    val reachHeight = if (colors.isDark) {
        (size.height * (0.64f + reachScale * 0.24f)).coerceIn(88.dp.toPx(), size.height * 1.06f)
    } else {
        (size.height * (0.76f + reachScale * 0.28f)).coerceIn(96.dp.toPx(), size.height * 1.25f)
    }
    val topY = (bottomY - reachHeight).coerceAtLeast(-24.dp.toPx())

    // Focused spotlight cone originating at center strike anvil, leaning gently toward active typing caret
    val apexHalfW = (5.5.dp.toPx() * sizeScale).coerceIn(4.dp.toPx(), 10.dp.toPx())
    val caretLean = ((sx - anvilX) * 0.34f).coerceIn(-size.width * 0.18f, size.width * 0.18f)
    val topCenterX = anvilX + caretLean
    val wideTanHalfAngle = if (colors.isDark) {
        (0.94f * (spreadScale / 0.85f)).coerceIn(0.74f, 1.32f)
    } else {
        (1.16f * (spreadScale / 0.85f)).coerceIn(0.95f, 1.55f)
    }
    val topHalfW = (reachHeight * wideTanHalfAngle * sizeScale).coerceIn(64.dp.toPx(), size.width * 1.55f)

    outerConePath.reset()
    outerConePath.moveTo(anvilX - apexHalfW, bottomY)
    outerConePath.lineTo(topCenterX - topHalfW, topY)
    outerConePath.lineTo(topCenterX + topHalfW, topY)
    outerConePath.lineTo(anvilX + apexHalfW, bottomY)
    outerConePath.close()

    // Softer inner core for smooth cinematic radial spread falloff around active line & platen
    val innerTopHalfW = topHalfW * 0.46f
    val innerApexHalfW = apexHalfW * 0.65f
    innerConePath.reset()
    innerConePath.moveTo(anvilX - innerApexHalfW, bottomY)
    innerConePath.lineTo(topCenterX - innerTopHalfW, topY)
    innerConePath.lineTo(topCenterX + innerTopHalfW, topY)
    innerConePath.lineTo(anvilX + innerApexHalfW, bottomY)
    innerConePath.close()

    val midStop = (0.44f / fallPower).coerceIn(0.18f, 0.72f)
    val radialOrigin = Offset(anvilX, bottomY - 2.dp.toPx())
    val radialReach = if (colors.isDark) {
        (reachHeight * 0.94f).coerceAtLeast(108.dp.toPx())
    } else {
        (reachHeight * 1.08f).coerceAtLeast(120.dp.toPx())
    }

    clipPath(outerConePath) {
        // 1. Wide radial recovery gradient lifting darkness smoothly around platen & typing area
        val recoveryPeak = ((if (colors.isDark) 0.78f else 0.34f) * lightFactor * (1f + stampFlash * 0.12f))
            .coerceIn(0f, 0.92f)
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to paperPrimary.copy(alpha = recoveryPeak),
                midStop to paperPrimary.copy(alpha = recoveryPeak * 0.56f),
                0.84f to paperSecondary.copy(alpha = recoveryPeak * 0.16f),
                1.0f to Color.Transparent,
                center = radialOrigin,
                radius = radialReach
            ),
            radius = radialReach,
            center = radialOrigin
        )

        // Secondary focused typing-line recovery halo in Dark mode so the active line reads effortlessly
        if (colors.isDark) {
            val activeLineFocusY = sy.coerceIn(size.height * 0.28f, (bottomY - 16.dp.toPx()).coerceAtLeast(size.height * 0.28f))
            val activeLineFocusX = (anvilX + caretLean * 0.72f).coerceIn(18.dp.toPx(), (size.width - 18.dp.toPx()).coerceAtLeast(18.dp.toPx()))
            val typingPoolRadius = (96.dp.toPx() * sizeScale * spreadScale.coerceIn(0.65f, 1.35f))
                .coerceIn(68.dp.toPx(), size.width * 0.92f)
            val poolCenter = Offset(activeLineFocusX, activeLineFocusY)
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to paperPrimary.copy(alpha = (0.44f * lightFactor).coerceIn(0f, 0.55f)),
                    0.55f to paperSecondary.copy(alpha = (0.18f * lightFactor).coerceIn(0f, 0.24f)),
                    1.0f to Color.Transparent,
                    center = poolCenter,
                    radius = typingPoolRadius
                ),
                radius = typingPoolRadius,
                center = poolCenter
            )
        }

        // 2. Warm incandescent wide torch bloom with soft radial edge falloff
        val warmAlpha = ((if (colors.isDark) 0.34f else 0.15f) * lightFactor * (1f + stampFlash * 0.20f))
            .coerceIn(0f, 0.60f)
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color(0xFFFFF7E2).copy(alpha = warmAlpha),
                midStop to colors.spotlightCore.copy(alpha = warmAlpha * 0.58f),
                0.88f to colors.spotlightMid.copy(alpha = warmAlpha * 0.16f),
                1.0f to Color.Transparent,
                center = radialOrigin,
                radius = radialReach
            ),
            radius = radialReach,
            center = radialOrigin
        )

        // 3. Soft inner cone brilliance
        val coreAlpha = ((if (colors.isDark) 0.26f else 0.10f) * lightFactor * (1f + stampFlash * 0.22f))
            .coerceIn(0f, 0.46f)
        drawPath(
            path = innerConePath,
            brush = Brush.radialGradient(
                0.0f to Color(0xFFFFFAED).copy(alpha = coreAlpha),
                midStop to colors.spotlightCore.copy(alpha = coreAlpha * 0.45f),
                1.0f to Color.Transparent,
                center = radialOrigin,
                radius = radialReach * 0.90f
            )
        )
    }

    // Soft feathered outer edge sheen along the wide cone boundaries (no harsh box/line edges)
    val softEdgeBrush = Brush.radialGradient(
        0.0f to colors.spotlightCore.copy(alpha = (0.24f * lightFactor).coerceIn(0f, 0.35f)),
        0.70f to colors.spotlightMid.copy(alpha = (0.08f * lightFactor).coerceIn(0f, 0.14f)),
        1.0f to Color.Transparent,
        center = radialOrigin,
        radius = radialReach
    )
    drawLine(
        brush = softEdgeBrush,
        start = Offset(anvilX - apexHalfW, bottomY),
        end = Offset(topCenterX - topHalfW, topY),
        strokeWidth = 2.4.dp.toPx()
    )
    drawLine(
        brush = softEdgeBrush,
        start = Offset(anvilX + apexHalfW, bottomY),
        end = Offset(topCenterX + topHalfW, topY),
        strokeWidth = 2.4.dp.toPx()
    )

    // Compact hot strike point glow right at the typebar anvil throat
    val stampCenter = Offset(anvilX, size.height - 2.dp.toPx())
    val stampRadius = (16.dp.toPx() * (1f + strikerThrow * 0.26f + stampFlash * 0.34f)).coerceAtLeast(12.dp.toPx())
    val stampAlpha = ((if (colors.isDark) 0.54f else 0.24f) * lightFactor * (1f + stampFlash * 0.38f)).coerceIn(0f, 0.82f)
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to Color(0xFFFFFAEC).copy(alpha = stampAlpha),
            0.44f to colors.spotlightCore.copy(alpha = stampAlpha * 0.52f),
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
    drawSwingingArmsInDeck: Boolean = false,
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

    // 2. Optional deck-local swinging arms fallback (when full-reach overlay is not active)
    var maxActiveThrow = peakStrikerThrow.coerceIn(0f, 1.15f)
    if (drawSwingingArmsInDeck) {
        val startDeg = 16f
        val endDeg = 164f
        val stepDeg = (endDeg - startDeg) / (TYPEBAR_COUNT - 1).toFloat()
        val combRadius = basketRadius * 0.44f
        val restTipR = basketRadius * 0.88f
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
            val fulcrumX = centerX + cosR * combRadius
            val fulcrumY = pivotY + sinR * combRadius
            val arcLift = sin(clampedThrow.coerceIn(0f, 1f) * PI.toFloat()) * 7.dp.toPx()
            val currentTipX = restTipX + (centerX - restTipX) * clampedThrow
            val currentTipY = restTipY + (anvilStrikeY - restTipY) * clampedThrow - arcLift
            drawStrikingTypebarArm(
                fulcrum = Offset(fulcrumX, fulcrumY),
                tip = Offset(currentTipX, currentTipY),
                clampedThrow = clampedThrow,
                scaleFactor = scaleFactor,
                colors = colors
            )
        }
    } else {
        for (barIdx in 0 until TYPEBAR_COUNT) {
            val t = throwProvider(barIdx)
            if (t > maxActiveThrow) maxActiveThrow = t.coerceIn(0f, 1.15f)
        }
    }

    // 3. Focused warm incandescent strike glow at center V-anvil
    val baseGlow = (0.24f * lightIntensity).coerceIn(0f, 0.32f)
    val strikeGlow = maxOf(baseGlow, maxOf(maxActiveThrow * 0.72f, stampFlash) * lightIntensity.coerceIn(0.45f, 1.35f))
    if (strikeGlow > 0.03f) {
        val strikeCenter = Offset(centerX, anvilStrikeY)
        val glowRadius = (15.dp.toPx() + strikeGlow * 12.dp.toPx()) * scaleFactor
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color(0xFFFFF8E6).copy(alpha = (strikeGlow * 0.86f).coerceIn(0f, 0.92f)),
                0.35f to colors.spotlightCore.copy(alpha = (strikeGlow * 0.54f).coerceIn(0f, 0.68f)),
                1.0f to Color.Transparent,
                center = strikeCenter,
                radius = glowRadius
            ),
            radius = glowRadius,
            center = strikeCenter
        )
    }

    arcHintPath.reset()
}

private fun DrawScope.drawStrikingTypebarArm(
    fulcrum: Offset,
    tip: Offset,
    clampedThrow: Float,
    scaleFactor: Float,
    colors: TypecraftColorPalette
) {
    // Shadow cast behind lifted typebar
    drawLine(
        color = Color.Black.copy(alpha = 0.44f * clampedThrow.coerceAtMost(1f)),
        start = Offset(fulcrum.x + 2.dp.toPx(), fulcrum.y + 2.dp.toPx()),
        end = Offset(tip.x + 2.dp.toPx(), tip.y + 2.5.dp.toPx()),
        strokeWidth = 2.8.dp.toPx() * scaleFactor,
        cap = StrokeCap.Round
    )

    // Brushed forged steel/brass arm swinging up from its fulcrum slot
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF9C7D53), colors.railMetalHighlight, Color(0xFFF0E6D4)),
            start = fulcrum,
            end = tip
        ),
        start = fulcrum,
        end = tip,
        strokeWidth = (2.0.dp.toPx() + clampedThrow * 0.8.dp.toPx()) * scaleFactor,
        cap = StrokeCap.Round
    )

    // Brass/steel type-slug hammer head contacting the exact strike point
    val headW = (4.4.dp.toPx() + clampedThrow * 1.4.dp.toPx()) * scaleFactor
    val headH = 3.0.dp.toPx() * scaleFactor
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFF2D49E), Color(0xFFB88F5A), Color(0xFF4F3E28)),
            startY = tip.y - headH * 0.5f,
            endY = tip.y + headH * 0.5f
        ),
        topLeft = Offset(tip.x - headW * 0.5f, tip.y - headH * 0.5f),
        size = Size(headW, headH),
        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
    )
}

/**
 * Paper-interior striker layer drawn strictly AFTER lighting and BEFORE editable text (`EditorialTextField`)
 * so the striking typebar shaft and brass head reach the exact real caret coordinate behind the ink,
 * never obscuring any typed characters.
 */
@Composable
fun PaperCaretStrikerLayer(
    physicsEngine: MechanicalPhysicsEngine,
    controlsProvider: () -> EditorControlSettings,
    paperCoordsProvider: () -> LayoutCoordinates?,
    deckCoordsProvider: () -> LayoutCoordinates?,
    deckSizeProvider: () -> IntSize,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    Canvas(modifier = modifier.fillMaxSize()) {
        val paperCoords = paperCoordsProvider() ?: return@Canvas
        val deckCoords = deckCoordsProvider() ?: return@Canvas
        val deckSize = deckSizeProvider()
        if (!paperCoords.isAttached || !deckCoords.isAttached || deckSize.width <= 8 || deckSize.height <= 8) {
            return@Canvas
        }

        val controls = controlsProvider()
        val scaleFactor = (physicsEngine.recoilScaleProvider() * controls.size).coerceIn(0.68f, 1.45f)
        val geom = computeBasketGeometry(
            deckWidth = deckSize.width.toFloat(),
            deckHeight = deckSize.height.toFloat(),
            paperWidthPx = size.width,
            recoilY = physicsEngine.recoilOffsetYProvider(),
            densityPxPerDp = density
        )

        val caretTargetX = physicsEngine.caretVisualXProvider()
        val caretTargetY = (physicsEngine.caretVisualYProvider() - physicsEngine.caretVisualHeightProvider() * 0.30f)
            .coerceIn(6f, (size.height - 6f).coerceAtLeast(6f))

        val startDeg = 16f
        val endDeg = 164f
        val stepDeg = (endDeg - startDeg) / (TYPEBAR_COUNT - 1).toFloat()

        for (barIdx in 0 until TYPEBAR_COUNT) {
            val rawThrow = physicsEngine.typebarThrowAt(barIdx)
            if (rawThrow <= 0.04f) continue
            val clampedThrow = rawThrow.coerceIn(0f, 1.15f)

            val restDeg = startDeg + barIdx * stepDeg
            val restRad = restDeg * (PI.toFloat() / 180f)
            val cosR = cos(restRad)
            val sinR = sin(restRad)

            val fulcrumInDeck = Offset(geom.centerX + cosR * geom.combRadius, geom.pivotY + sinR * geom.combRadius)
            val restTipInDeck = Offset(geom.centerX + cosR * geom.restTipRadius, geom.pivotY + sinR * geom.restTipRadius)

            val fulcrumInPaper = paperCoords.localPositionOf(deckCoords, fulcrumInDeck)
            val restTipInPaper = paperCoords.localPositionOf(deckCoords, restTipInDeck)

            val arcLift = sin(clampedThrow.coerceIn(0f, 1f) * PI.toFloat()) * 8.dp.toPx()
            val curTipX = restTipInPaper.x + (caretTargetX - restTipInPaper.x) * clampedThrow
            val curTipY = restTipInPaper.y + (caretTargetY - restTipInPaper.y) * clampedThrow - arcLift

            // Only draw paper-interior segment once the swinging tip crosses near or onto the paper sheet
            if (curTipY <= size.height + 6.dp.toPx()) {
                drawStrikingTypebarArm(
                    fulcrum = fulcrumInPaper,
                    tip = Offset(curTipX, curTipY),
                    clampedThrow = clampedThrow,
                    scaleFactor = scaleFactor,
                    colors = colors
                )
            }
        }
    }
}

/**
 * Non-clipped overlay spanning across the platen gap and machine deck up to the paper's lower edge
 * (strictly below `paperBottomInStage`) so the striking arm bridges the platen seamlessly without
 * ever covering typed text on the paper, plus a subtle insertion-edge strike impression flash at the caret.
 */
@Composable
fun PlatenGapTypebarOverlay(
    physicsEngine: MechanicalPhysicsEngine,
    controlsProvider: () -> EditorControlSettings,
    stageCoordsProvider: () -> LayoutCoordinates?,
    paperCoordsProvider: () -> LayoutCoordinates?,
    deckCoordsProvider: () -> LayoutCoordinates?,
    deckSizeProvider: () -> IntSize,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    Canvas(modifier = modifier.fillMaxSize()) {
        val stageCoords = stageCoordsProvider() ?: return@Canvas
        val paperCoords = paperCoordsProvider() ?: return@Canvas
        val deckCoords = deckCoordsProvider() ?: return@Canvas
        val deckSize = deckSizeProvider()
        if (!stageCoords.isAttached || !paperCoords.isAttached || !deckCoords.isAttached ||
            deckSize.width <= 8 || deckSize.height <= 8
        ) {
            return@Canvas
        }

        val controls = controlsProvider()
        val scaleFactor = (physicsEngine.recoilScaleProvider() * controls.size).coerceIn(0.68f, 1.45f)
        val paperSize = paperCoords.size
        val geom = computeBasketGeometry(
            deckWidth = deckSize.width.toFloat(),
            deckHeight = deckSize.height.toFloat(),
            paperWidthPx = paperSize.width.toFloat(),
            recoilY = physicsEngine.recoilOffsetYProvider(),
            densityPxPerDp = density
        )

        val caretInPaper = Offset(
            physicsEngine.caretVisualXProvider(),
            (physicsEngine.caretVisualYProvider() - physicsEngine.caretVisualHeightProvider() * 0.30f)
                .coerceIn(6f, (paperSize.height - 6f).coerceAtLeast(6f))
        )
        val caretInStage = stageCoords.localPositionOf(paperCoords, caretInPaper)
        val paperBottomInStage = stageCoords.localPositionOf(
            paperCoords,
            Offset(paperSize.width * 0.5f, paperSize.height.toFloat())
        ).y

        val startDeg = 16f
        val endDeg = 164f
        val stepDeg = (endDeg - startDeg) / (TYPEBAR_COUNT - 1).toFloat()

        // Clip strictly below the paper bottom edge so the shaft bridges the platen gap cleanly
        // without drawing over the paper's text layer.
        clipRect(top = paperBottomInStage.coerceIn(0f, size.height)) {
            for (barIdx in 0 until TYPEBAR_COUNT) {
                val rawThrow = physicsEngine.typebarThrowAt(barIdx)
                if (rawThrow <= 0.03f) continue
                val clampedThrow = rawThrow.coerceIn(0f, 1.15f)

                val restDeg = startDeg + barIdx * stepDeg
                val restRad = restDeg * (PI.toFloat() / 180f)
                val cosR = cos(restRad)
                val sinR = sin(restRad)

                val fulcrumInDeck = Offset(geom.centerX + cosR * geom.combRadius, geom.pivotY + sinR * geom.combRadius)
                val restTipInDeck = Offset(geom.centerX + cosR * geom.restTipRadius, geom.pivotY + sinR * geom.restTipRadius)

                val fulcrumInStage = stageCoords.localPositionOf(deckCoords, fulcrumInDeck)
                val restTipInStage = stageCoords.localPositionOf(deckCoords, restTipInDeck)

                val arcLift = sin(clampedThrow.coerceIn(0f, 1f) * PI.toFloat()) * 8.dp.toPx()
                val curTipX = restTipInStage.x + (caretInStage.x - restTipInStage.x) * clampedThrow
                val curTipY = restTipInStage.y + (caretInStage.y - restTipInStage.y) * clampedThrow - arcLift

                drawStrikingTypebarArm(
                    fulcrum = fulcrumInStage,
                    tip = Offset(curTipX, curTipY),
                    clampedThrow = clampedThrow,
                    scaleFactor = scaleFactor,
                    colors = colors
                )
            }
        }

        // Crisp insertion-edge strike flash strictly at the caret point on impact
        val flash = physicsEngine.stampFlashProvider()
        if (flash > 0.06f) {
            val flashRadius = (8.dp.toPx() + flash * 6.dp.toPx()) * scaleFactor
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to Color(0xFFFFFAEB).copy(alpha = (flash * 0.65f).coerceIn(0f, 0.72f)),
                    0.45f to colors.spotlightCore.copy(alpha = (flash * 0.34f).coerceIn(0f, 0.42f)),
                    1.0f to Color.Transparent,
                    center = caretInStage,
                    radius = flashRadius
                ),
                radius = flashRadius,
                center = caretInStage
            )
        }
    }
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
