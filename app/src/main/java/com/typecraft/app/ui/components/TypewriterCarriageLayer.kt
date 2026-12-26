package com.typecraft.app.ui.components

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
import com.typecraft.app.data.local.EditorControlSettings
import com.typecraft.app.engine.physics.MechanicalPhysicsEngine
import com.typecraft.app.ui.theme.TypecraftColorPalette
import com.typecraft.app.ui.theme.TypecraftTheme
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Layer 1 / 3 / 8a (Paper Stage, Strictly Clipped Behind Editable Text):
 * Soft warm elliptical spotlight centered smoothly at the active typing line `(spotlightX, spotlightY)`,
 * subtle paper insertion-line wash + margin tick marks (never occluding characters), and restrained
 * dust/star motes within the illuminated cone.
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

        // 1. Gentle warm-dimming ambient veil over ivory paper (restrained Low range so ink always pops)
        val darknessAlpha = if (colors.isDark) {
            (controls.low * 0.16f).coerceIn(0f, 0.20f)
        } else {
            (controls.low * 0.06f).coerceIn(0f, 0.09f)
        }
        if (darknessAlpha > 0.005f) {
            drawRect(color = Color.Black.copy(alpha = darknessAlpha))
        }

        // 2. Localized machine-upward spill lighting along the lower paper entry (NO huge screen flood)
        drawPaperLocalizedSpill(
            sx = sx,
            sy = sy,
            bloom = bloom,
            strikerThrow = strike,
            controls = controls,
            colors = colors
        )

        // 3. Layer 3: ultra-subtle paper margin index ticks aligned at active line height
        val tickY = sy.coerceIn(14.dp.toPx(), (size.height - 14.dp.toPx()).coerceAtLeast(14.dp.toPx()))
        val tickColor = colors.capsuleAccent.copy(alpha = if (colors.isDark) 0.22f else 0.26f)
        drawLine(
            color = tickColor,
            start = Offset(4.dp.toPx(), tickY),
            end = Offset(10.dp.toPx(), tickY),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = tickColor,
            start = Offset(size.width - 10.dp.toPx(), tickY),
            end = Offset(size.width - 4.dp.toPx(), tickY),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Whisper-thin platen alignment guide downward from active caret column
        val beamBottomAlpha = (if (colors.isDark) 0.045f else 0.035f) * controls.light.coerceIn(0f, 1.2f)
        if (beamBottomAlpha > 0.005f && tickY < size.height - 6f) {
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, colors.spotlightCore.copy(alpha = beamBottomAlpha)),
                    startY = tickY,
                    endY = size.height
                ),
                start = Offset(cx.coerceIn(14f, size.width - 14f), tickY),
                end = Offset(cx.coerceIn(14f, size.width - 14f), size.height),
                strokeWidth = 1.0.dp.toPx()
            )
        }
    }
}

/**
 * Dedicated Miniature Mechanical Typewriter Machine Deck (Layers 6, Cylindrical Platen Roller,
 * Fixed Carriage Rail, Layer 7 Braided Electrical Wiring & Filaments, Layer 4 Moving Carriage
 * Assembly with Bearings/Screws/Joints, Layer 5 Articulated Typebar/Striker, and Layer 8b Sparks).
 *
 * Mounted cleanly inside its own dedicated layout row directly above the toolbar/IME keyboard
 * so hardware NEVER overlaps readable Title, Subtitle, or Body text.
 */
@Composable
fun TypewriterMachineDeck(
    physicsEngine: MechanicalPhysicsEngine,
    controlsProvider: () -> EditorControlSettings,
    paperWidthPxProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    // Pre-allocated catenary Bezier & micro-arc paths (zero heap allocations inside draw phase)
    val leftWirePathPrimary = remember { Path() }
    val leftWirePathSecondary = remember { Path() }
    val rightWirePathPrimary = remember { Path() }
    val rightWirePathSecondary = remember { Path() }
    val fulcrumLeadPath = remember { Path() }
    val microArcPath = remember { Path() }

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
        val paperLeft = ((w - paperWidth) * 0.5f).coerceAtLeast(8.dp.toPx())
        val paperRight = (paperLeft + paperWidth).coerceAtMost(w - 8.dp.toPx())

        val railMarginInPaper = 26.dp.toPx()
        val railLeftX = (paperLeft + 8.dp.toPx()).coerceAtLeast(10.dp.toPx())
        val railRightX = (paperRight - 8.dp.toPx()).coerceAtMost(w - 10.dp.toPx())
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
        val velX = physicsEngine.capsuleVelocityXProvider()
        val recoilY = physicsEngine.recoilOffsetYProvider()
        val recoilTilt = physicsEngine.recoilTiltDegProvider()
        val recoilScale = physicsEngine.recoilScaleProvider()
        val strikerThrow = physicsEngine.strikerThrowProvider()
        val rollerAngleRad = physicsEngine.rollerAngleRadProvider()
        val platenRollerAngleRad = physicsEngine.platenRollerAngleRadProvider()
        val elapsedSec = physicsEngine.elapsedSecondsProvider()
        val carriageSizeScale = (recoilScale * controls.size).coerceIn(0.65f, 1.55f)
        val lightIntensity = (controls.light * bloom).coerceIn(0f, 1.45f)
        val isReduced = physicsEngine.reducedMotion

        // Vertical proportions scaled smoothly from measured deck height h (zero fixed pixel assumptions)
        val platenCenterY = h * 0.25f
        val platenRadius = (h * 0.145f).coerceIn(6.dp.toPx(), 11.dp.toPx())
        val railY = h * 0.65f

        // 1. Emerging physical paper tongue tucked neatly behind the cylindrical platen roller
        drawEmergingPaperThroat(
            paperLeft = paperLeft,
            paperRight = paperRight,
            platenBottomY = platenCenterY + platenRadius * 0.55f,
            colors = colors
        )

        // 2. Layer 6: Machine Chassis Frame, Side Stanchions, Platen Roller & Stationary Guide Rail
        drawMachineChassisAndPlaten(
            deckWidth = w,
            deckHeight = h,
            paperLeft = paperLeft,
            paperRight = paperRight,
            platenCenterY = platenCenterY,
            platenRadius = platenRadius,
            railLeftX = railLeftX,
            railRightX = railRightX,
            railY = railY,
            platenRollerAngleRad = platenRollerAngleRad,
            colors = colors
        )

        // 3. Layer 7: Integrated Fine Electrical Wiring, Pulses & Localized Joint Micro-Arcs
        drawIntegratedElectricalWiring(
            leftPrimary = leftWirePathPrimary,
            leftSecondary = leftWirePathSecondary,
            rightPrimary = rightWirePathPrimary,
            rightSecondary = rightWirePathSecondary,
            fulcrumLead = fulcrumLeadPath,
            microArc = microArcPath,
            chassisLeftX = railLeftX + 5.dp.toPx(),
            chassisRightX = railRightX - 5.dp.toPx(),
            deckHeight = h,
            railY = railY,
            carriageX = deckCarriageX,
            carriageY = railY + recoilY * 0.35f,
            velocityX = velX,
            strikerThrow = strikerThrow,
            elapsedSeconds = elapsedSec,
            lightIntensity = lightIntensity,
            reducedMotion = isReduced,
            colors = colors
        )

        physicsEngine.drawWebFilaments(
            drawScope = this,
            railLeftX = railLeftX,
            railRightX = railRightX,
            railY = railY,
            strandColor = if (colors.isDark) colors.spotlightCore else colors.railMetalHighlight,
            isDarkTheme = colors.isDark,
            carriageXOverride = deckCarriageX,
            spotlightXOverride = deckSpotlightX
        )

        // 4. Part 11: Machine as Primary Light Source — focused warm carriage glow & strike flash
        if (lightIntensity > 0.02f) {
            val emitterOrigin = Offset(deckSpotlightX, platenCenterY + platenRadius * 0.65f)
            val focusScale = (controls.spread.coerceIn(0.4f, 1.4f) * controls.size.coerceIn(0.65f, 1.4f))
            val glowRadius = (36.dp.toPx() * focusScale).coerceAtLeast(24.dp.toPx())
            val strikeBoost = (1f + strikerThrow.coerceIn(0f, 1f) * 0.35f)
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to colors.spotlightCore.copy(
                        alpha = ((if (colors.isDark) 0.34f else 0.16f) * lightIntensity * strikeBoost).coerceIn(0f, 0.52f)
                    ),
                    0.50f to colors.spotlightMid.copy(
                        alpha = ((if (colors.isDark) 0.14f else 0.06f) * lightIntensity).coerceIn(0f, 0.22f)
                    ),
                    1.0f to Color.Transparent,
                    center = emitterOrigin,
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = emitterOrigin
            )
        }

        // 5. Layer 5: Articulated Typebar & Forged Striker pivoted behind/above the carriage
        val strikeTargetY = platenCenterY + platenRadius * 0.45f
        drawTypebarAndStriker(
            carriageX = deckCarriageX,
            carriageBaseY = railY + recoilY * 0.35f,
            strikeTargetY = strikeTargetY,
            strikerThrow = strikerThrow,
            scaleFactor = carriageSizeScale,
            lightIntensity = lightIntensity,
            colors = colors
        )

        // 6. Layer 4: Moving Mechanical Carriage Assembly (Rollers, Screws, Joints, Indicator Leds)
        drawDetailedMechanicalCarriage(
            carriageX = deckCarriageX,
            railY = railY,
            recoilOffsetY = recoilY * 0.35f,
            recoilTiltDeg = recoilTilt,
            totalScale = carriageSizeScale,
            rollerAngleRad = rollerAngleRad,
            lightIntensity = lightIntensity,
            colors = colors
        )

        // 7. Part 10: Lightweight moving glowing star cluster tethered strictly to carriage
        physicsEngine.drawCarriageStars(
            drawScope = this,
            carriageX = deckCarriageX,
            carriageY = railY + recoilY * 0.35f,
            lightIntensity = lightIntensity,
            starColor = if (colors.isDark) colors.spotlightCore else colors.capsuleAccent,
            isDarkTheme = colors.isDark
        )

        // 8. Layer 8b: Striker Impact Sparks around the platen strike zone
        physicsEngine.drawMachineSparks(
            drawScope = this,
            strikeX = deckCarriageX,
            strikeY = strikeTargetY,
            sparkColor = colors.capsuleAccent,
            isDarkTheme = colors.isDark
        )
    }
}

private fun DrawScope.drawPaperLocalizedSpill(
    sx: Float,
    sy: Float,
    bloom: Float,
    strikerThrow: Float,
    controls: EditorControlSettings,
    colors: TypecraftColorPalette
) {
    val lightFactor = (controls.light * bloom).coerceIn(0f, 1.35f)
    if (lightFactor <= 0.01f) return

    val spreadScale = controls.spread.coerceIn(0.35f, 1.4f)
    val reachScale = controls.reach.coerceIn(0.35f, 1.35f)
    val fallPower = controls.fall.coerceIn(0.35f, 1.8f).pow(0.45f)
    val midStop = (0.38f / fallPower).coerceIn(0.16f, 0.65f)

    // Subtle localized upward bounce illumination strictly from the bottom carriage/striker column
    val clampedSx = sx.coerceIn(20f, (size.width - 20f).coerceAtLeast(20f))
    val platenEntryOrigin = Offset(clampedSx, size.height)
    val platenSpillRadius = (86.dp.toPx() * reachScale * (1f + strikerThrow * 0.08f)).coerceIn(48.dp.toPx(), 132.dp.toPx())
    val platenSpillAlpha = (if (colors.isDark) 0.14f else 0.07f) * lightFactor

    withTransform({
        scale(
            scaleX = 1.28f * spreadScale,
            scaleY = 0.86f,
            pivot = platenEntryOrigin
        )
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to colors.spotlightCore.copy(alpha = platenSpillAlpha.coerceIn(0f, 0.22f)),
                midStop to colors.spotlightMid.copy(alpha = (platenSpillAlpha * 0.36f).coerceIn(0f, 0.10f)),
                1.0f to Color.Transparent,
                center = platenEntryOrigin,
                radius = platenSpillRadius
            ),
            radius = platenSpillRadius,
            center = platenEntryOrigin
        )
    }

    // Whisper-soft focused highlight strictly right behind the active caret word (zero flood)
    val caretSpotCenter = Offset(
        clampedSx,
        sy.coerceIn(20f, (size.height - 16f).coerceAtLeast(20f))
    )
    val caretGlowRadius = (40.dp.toPx() * controls.size.coerceIn(0.6f, 1.5f)).coerceAtLeast(26.dp.toPx())
    val caretAlpha = (if (colors.isDark) 0.065f else 0.032f) * lightFactor
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to colors.spotlightCore.copy(alpha = caretAlpha.coerceIn(0f, 0.12f)),
            0.55f to colors.spotlightMid.copy(alpha = (caretAlpha * 0.30f).coerceIn(0f, 0.05f)),
            1.0f to Color.Transparent,
            center = caretSpotCenter,
            radius = caretGlowRadius
        ),
        radius = caretGlowRadius,
        center = caretSpotCenter
    )
}

private fun DrawScope.drawEmergingPaperThroat(
    paperLeft: Float,
    paperRight: Float,
    platenBottomY: Float,
    colors: TypecraftColorPalette
) {
    val span = (paperRight - paperLeft).coerceAtLeast(24f)
    // Seamless paper tail tucked straight behind the platen cylinder crest
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(colors.paperSheetSecondary, colors.paperSheetEdgeShadow.copy(alpha = 0.72f)),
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
    paperLeft: Float,
    paperRight: Float,
    platenCenterY: Float,
    platenRadius: Float,
    railLeftX: Float,
    railRightX: Float,
    railY: Float,
    platenRollerAngleRad: Float,
    colors: TypecraftColorPalette
) {
    // Frame housing enveloping the lower typewriter mechanism
    val frameLeft = (paperLeft - 10.dp.toPx()).coerceAtLeast(4.dp.toPx())
    val frameRight = (paperRight + 10.dp.toPx()).coerceAtMost(deckWidth - 4.dp.toPx())
    val frameW = (frameRight - frameLeft).coerceAtLeast(40f)
    val bedTop = platenCenterY + platenRadius * 0.5f
    val bedHeight = (deckHeight - bedTop - 2.dp.toPx()).coerceAtLeast(18f)
    val frameCorner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

    // Cast-iron / studio aluminum main bedplate shadow + body
    drawRoundRect(
        color = colors.railMetalShadow.copy(alpha = if (colors.isDark) 0.85f else 0.34f),
        topLeft = Offset(frameLeft + 1.dp.toPx(), bedTop + 2.dp.toPx()),
        size = Size(frameW, bedHeight),
        cornerRadius = frameCorner
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            0.0f to colors.railMetalBase.copy(alpha = 0.96f),
            0.45f to colors.surfaceInset,
            1.0f to colors.railMetalShadow.copy(alpha = 0.95f),
            startY = bedTop,
            endY = bedTop + bedHeight
        ),
        topLeft = Offset(frameLeft, bedTop),
        size = Size(frameW, bedHeight),
        cornerRadius = frameCorner
    )
    // Specular beveled top edge on chassis bedplate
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

    // Platen axle shaft extending to left & right knurled twist knobs
    val knobInset = 3.dp.toPx()
    val axleY = platenCenterY
    drawLine(
        color = colors.railMetalHighlight,
        start = Offset(knobInset, axleY),
        end = Offset(deckWidth - knobInset, axleY),
        strokeWidth = 2.6.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Cylindrical rubber/slate platen body + glossy roller curvature gradient
    drawRoundRect(
        brush = Brush.verticalGradient(
            0.0f to colors.railMetalShadow,
            0.26f to colors.railMetalHighlight.copy(alpha = 0.72f),
            0.46f to colors.railMetalBase,
            0.85f to colors.railMetalShadow,
            1.0f to colors.carriageHousingShadow,
            startY = platenTop,
            endY = platenTop + platenH
        ),
        topLeft = Offset(platenLeft, platenTop),
        size = Size(platenW, platenH),
        cornerRadius = CornerRadius(platenRadius, platenRadius)
    )
    // Platen roller longitudinal specular ridge
    drawLine(
        color = Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.22f),
        start = Offset(platenLeft + 6.dp.toPx(), platenTop + platenH * 0.25f),
        end = Offset(platenRight - 6.dp.toPx(), platenTop + platenH * 0.25f),
        strokeWidth = 1.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Paper bail bar + twin pinch rollers resting on the emerging paper just above the platen crest
    val bailY = platenTop + platenH * 0.22f
    drawLine(
        color = colors.railMetalHighlight.copy(alpha = 0.85f),
        start = Offset(paperLeft + 12.dp.toPx(), bailY),
        end = Offset(paperRight - 12.dp.toPx(), bailY),
        strokeWidth = 1.1.dp.toPx(),
        cap = StrokeCap.Round
    )
    val pinchLeftX = paperLeft + (paperRight - paperLeft) * 0.18f
    val pinchRightX = paperLeft + (paperRight - paperLeft) * 0.82f
    drawPinchRollerAt(pinchLeftX, bailY, colors)
    drawPinchRollerAt(pinchRightX, bailY, colors)

    // Left & Right Knurled Cylindrical Platen Knobs
    val knobW = ((platenLeft - frameLeft) + 7.dp.toPx()).coerceIn(6.dp.toPx(), 11.dp.toPx())
    val knobH = platenH * 1.15f
    val knobTop = platenCenterY - knobH * 0.5f
    val phaseShift = ((platenRollerAngleRad * 3.2f) % 3.2f + 3.2f) % 3.2f
    drawPlatenKnobAt(frameLeft - 1.5.dp.toPx(), knobTop, knobW, knobH, phaseShift, colors)
    drawPlatenKnobAt(frameRight - knobW + 1.5.dp.toPx(), knobTop, knobW, knobH, phaseShift, colors)

    // Stationary Metallic Horizontal Carriage Rail (stays rock-steady while carriage glides)
    val railWidth = (railRightX - railLeftX).coerceAtLeast(24f)
    val railHeight = 7.dp.toPx()
    val railTop = railY - railHeight * 0.5f
    val railCorner = CornerRadius(railHeight * 0.5f, railHeight * 0.5f)

    drawRoundRect(
        color = colors.railMetalShadow.copy(alpha = if (colors.isDark) 0.82f else 0.35f),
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
    // Recessed precision track groove + millimeter index ticks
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

    // Left & Right Chassis Stanchion Brackets & Slotted Mounting Screws
    val bracketW = 8.5.dp.toPx()
    val bracketH = 14.dp.toPx()
    val bracketTop = railY - bracketH * 0.5f
    drawStanchionBracketAt(railLeftX - 2.dp.toPx(), bracketTop, bracketW, bracketH, colors)
    drawStanchionBracketAt(railRightX - bracketW + 2.dp.toPx(), bracketTop, bracketW, bracketH, colors)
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

private fun DrawScope.drawPlatenKnobAt(
    kx: Float,
    knobTop: Float,
    knobW: Float,
    knobH: Float,
    phaseShift: Float,
    colors: TypecraftColorPalette
) {
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(colors.railMetalHighlight, colors.railMetalBase, colors.railMetalShadow),
            startY = knobTop,
            endY = knobTop + knobH
        ),
        topLeft = Offset(kx, knobTop),
        size = Size(knobW, knobH),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
    )
    var ky = knobTop + 1.5.dp.toPx() + phaseShift
    while (ky < knobTop + knobH - 1.dp.toPx()) {
        drawLine(
            color = colors.carriageHousingShadow.copy(alpha = 0.65f),
            start = Offset(kx + 1.dp.toPx(), ky),
            end = Offset(kx + knobW - 1.dp.toPx(), ky),
            strokeWidth = 0.8.dp.toPx()
        )
        ky += 3.2.dp.toPx()
    }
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

private fun DrawScope.drawIntegratedElectricalWiring(
    leftPrimary: Path,
    leftSecondary: Path,
    rightPrimary: Path,
    rightSecondary: Path,
    fulcrumLead: Path,
    microArc: Path,
    chassisLeftX: Float,
    chassisRightX: Float,
    deckHeight: Float,
    railY: Float,
    carriageX: Float,
    carriageY: Float,
    velocityX: Float,
    strikerThrow: Float,
    elapsedSeconds: Float,
    lightIntensity: Float,
    reducedMotion: Boolean,
    colors: TypecraftColorPalette
) {
    val copperWire = colors.capsuleAccent.copy(alpha = if (colors.isDark) 0.58f else 0.72f)
    val insulatedWire = colors.carriageHousingTop.copy(alpha = if (colors.isDark) 0.72f else 0.85f)
    val cyanSpark = colors.electricAccent
    val terminalY = (deckHeight - 5.dp.toPx()).coerceAtLeast(railY + 8.dp.toPx())
    val carriageJunctionY = carriageY + 6.dp.toPx()
    val swayX = if (reducedMotion) 0f else (velocityX * 0.012f).coerceIn(-12.dp.toPx(), 12.dp.toPx())

    // Anchored chassis busbar runs along bottom frame between left & right terminal blocks
    val lStartX = chassisLeftX + 3.dp.toPx()
    val rStartX = chassisRightX - 3.dp.toPx()
    drawLine(
        color = insulatedWire.copy(alpha = 0.45f),
        start = Offset(lStartX, terminalY),
        end = Offset(rStartX, terminalY),
        strokeWidth = 1.0.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Left braided wire harness from left chassis lug -> carriage underside terminal
    val lEndX = (carriageX - 11.dp.toPx()).coerceAtLeast(lStartX + 4f)
    val lc1x = lStartX + (lEndX - lStartX) * 0.30f
    val lc1y = terminalY + 2.dp.toPx()
    val lc2x = lStartX + (lEndX - lStartX) * 0.72f - swayX
    val lc2y = terminalY + 1.dp.toPx()
    leftPrimary.reset()
    leftPrimary.moveTo(lStartX, terminalY - 1.dp.toPx())
    leftPrimary.cubicTo(lc1x, lc1y, lc2x, lc2y, lEndX, carriageJunctionY)
    drawPath(path = leftPrimary, color = insulatedWire, style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))

    leftSecondary.reset()
    leftSecondary.moveTo(lStartX, terminalY - 2.5.dp.toPx())
    leftSecondary.cubicTo(
        lStartX + (lEndX - lStartX) * 0.34f,
        terminalY - 0.5.dp.toPx(),
        lStartX + (lEndX - lStartX) * 0.74f - swayX * 0.7f,
        terminalY - 1.dp.toPx(),
        lEndX + 2.dp.toPx(),
        carriageJunctionY
    )
    drawPath(path = leftSecondary, color = copperWire, style = Stroke(width = 0.85.dp.toPx(), cap = StrokeCap.Round))

    // Right return wire harness from right chassis lug -> carriage underside terminal
    val rEndX = (carriageX + 11.dp.toPx()).coerceAtMost(rStartX - 4f)
    val rc1x = rStartX + (rEndX - rStartX) * 0.30f
    val rc1y = terminalY + 2.dp.toPx()
    val rc2x = rStartX + (rEndX - rStartX) * 0.72f - swayX
    val rc2y = terminalY + 1.dp.toPx()
    rightPrimary.reset()
    rightPrimary.moveTo(rStartX, terminalY - 1.dp.toPx())
    rightPrimary.cubicTo(rc1x, rc1y, rc2x, rc2y, rEndX, carriageJunctionY)
    drawPath(path = rightPrimary, color = insulatedWire, style = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round))

    rightSecondary.reset()
    rightSecondary.moveTo(rStartX, terminalY - 2.5.dp.toPx())
    rightSecondary.cubicTo(
        rStartX + (rEndX - rStartX) * 0.34f,
        terminalY - 0.5.dp.toPx(),
        rStartX + (rEndX - rStartX) * 0.74f - swayX * 0.7f,
        terminalY - 1.dp.toPx(),
        rEndX - 2.dp.toPx(),
        carriageJunctionY
    )
    drawPath(path = rightSecondary, color = copperWire, style = Stroke(width = 0.75.dp.toPx(), cap = StrokeCap.Round))

    // Micro-jumper lead routed from carriage housing junction up to typebar fulcrum screw
    fulcrumLead.reset()
    fulcrumLead.moveTo(carriageX + 8.dp.toPx(), carriageY + 4.dp.toPx())
    fulcrumLead.quadraticTo(
        carriageX + 13.dp.toPx(),
        carriageY - 1.dp.toPx(),
        carriageX + 4.dp.toPx(),
        carriageY - 5.dp.toPx()
    )
    drawPath(path = fulcrumLead, color = copperWire, style = Stroke(width = 0.85.dp.toPx(), cap = StrokeCap.Round))

    // Illuminated brass terminal posts & underside junction solder beads (zero heap allocation)
    val nodeAlpha = (0.35f + 0.55f * lightIntensity).coerceIn(0.25f, 0.95f) * 0.75f
    val clampedNodeAlpha = nodeAlpha.coerceIn(0.2f, 0.85f)
    val lugRadius = 1.9.dp.toPx()
    val beadRadius = 0.95.dp.toPx()
    drawTerminalLugAt(lStartX, terminalY - 1.5.dp.toPx(), lugRadius, beadRadius, colors.railMetalHighlight, colors.capsuleAccent.copy(alpha = clampedNodeAlpha))
    drawTerminalLugAt(rStartX, terminalY - 1.5.dp.toPx(), lugRadius, beadRadius, colors.railMetalHighlight, cyanSpark.copy(alpha = clampedNodeAlpha))
    drawTerminalLugAt(lEndX, carriageJunctionY, lugRadius, beadRadius, colors.railMetalHighlight, colors.capsuleAccent.copy(alpha = clampedNodeAlpha))
    drawTerminalLugAt(rEndX, carriageJunctionY, lugRadius, beadRadius, colors.railMetalHighlight, cyanSpark.copy(alpha = clampedNodeAlpha))

    // Travelling tiny electrical pulses along left & right wires + localized mechanical-joint micro-arcs
    if (!reducedMotion && lightIntensity > 0.04f) {
        val pulseT = (elapsedSeconds * 0.65f + strikerThrow * 0.25f) % 1.0f
        val leftPulse = cubicBezierPoint(
            p0x = lStartX, p0y = terminalY - 1.dp.toPx(),
            c1x = lc1x, c1y = lc1y,
            c2x = lc2x, c2y = lc2y,
            p1x = lEndX, p1y = carriageJunctionY,
            t = pulseT
        )
        drawCircle(
            color = cyanSpark.copy(alpha = (0.55f * lightIntensity).coerceIn(0f, 0.75f)),
            radius = 1.4.dp.toPx(),
            center = leftPulse
        )

        val rightT = (pulseT + 0.45f) % 1.0f
        val rightPulse = cubicBezierPoint(
            p0x = rStartX, p0y = terminalY - 1.dp.toPx(),
            c1x = rc1x, c1y = rc1y,
            c2x = rc2x, c2y = rc2y,
            p1x = rEndX, p1y = carriageJunctionY,
            t = rightT
        )
        drawCircle(
            color = colors.spotlightCore.copy(alpha = (0.55f * lightIntensity).coerceIn(0f, 0.75f)),
            radius = 1.3.dp.toPx(),
            center = rightPulse
        )

        // Brief intermittent localized cyan/amber micro-arc at fulcrum / bearing joint on active strike or fast travel
        val strikeOrSlide = strikerThrow > 0.14f || abs(velocityX) > 420f
        if (strikeOrSlide) {
            val flicker = sin(elapsedSeconds * 57f)
            if (flicker > -0.2f) {
                val arcDir = if (flicker > 0.35f) 1f else -1f
                val arcOrigin = Offset(carriageX + arcDir * 7.dp.toPx(), carriageY - 4.5.dp.toPx())
                val arcTarget = Offset(carriageX + arcDir * 14.5.dp.toPx(), carriageY - 1.2.dp.toPx())
                val mid1 = Offset(
                    arcOrigin.x + (arcTarget.x - arcOrigin.x) * 0.38f,
                    arcOrigin.y - 2.6.dp.toPx() * (0.4f + flicker)
                )
                val mid2 = Offset(
                    arcOrigin.x + (arcTarget.x - arcOrigin.x) * 0.72f,
                    arcTarget.y + 1.8.dp.toPx() * flicker
                )
                microArc.reset()
                microArc.moveTo(arcOrigin.x, arcOrigin.y)
                microArc.lineTo(mid1.x, mid1.y)
                microArc.lineTo(mid2.x, mid2.y)
                microArc.lineTo(arcTarget.x, arcTarget.y)

                val arcColor = if (flicker > 0.25f) cyanSpark else colors.capsuleAccent
                val arcAlpha = ((0.35f + strikerThrow * 0.55f) * lightIntensity).coerceIn(0f, 0.85f)
                drawPath(
                    path = microArc,
                    color = arcColor.copy(alpha = arcAlpha),
                    style = Stroke(width = 1.0.dp.toPx(), cap = StrokeCap.Round)
                )
                drawCircle(
                    color = colors.spotlightCore.copy(alpha = arcAlpha * 0.85f),
                    radius = 1.5.dp.toPx(),
                    center = arcTarget
                )
            }
        }
    }
}

private fun cubicBezierPoint(
    p0x: Float, p0y: Float,
    c1x: Float, c1y: Float,
    c2x: Float, c2y: Float,
    p1x: Float, p1y: Float,
    t: Float
): Offset {
    val u = 1f - t
    val uu = u * u
    val tt = t * t
    val uuu = uu * u
    val ttt = tt * t
    val x = uuu * p0x + 3f * uu * t * c1x + 3f * u * tt * c2x + ttt * p1x
    val y = uuu * p0y + 3f * uu * t * c1y + 3f * u * tt * c2y + ttt * p1y
    return Offset(x, y)
}

private fun DrawScope.drawTypebarAndStriker(
    carriageX: Float,
    carriageBaseY: Float,
    strikeTargetY: Float,
    strikerThrow: Float,
    scaleFactor: Float,
    lightIntensity: Float,
    colors: TypecraftColorPalette
) {
    // Interpolate striker tip upward toward platen throat cleanly with keystroke throw impulse
    val restY = carriageBaseY - 8.5.dp.toPx() * scaleFactor
    val clampedThrow = strikerThrow.coerceIn(0f, 1.15f)
    val tipY = restY + (strikeTargetY - restY) * clampedThrow

    val pivotY = carriageBaseY - 3.dp.toPx() * scaleFactor
    val fulcrumW = 10.dp.toPx() * scaleFactor
    val fulcrumH = 5.5.dp.toPx() * scaleFactor

    // Brass typebar fulcrum fork mounted atop carriage frame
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

    // Forged steel typebar lever arm + raised typehead slug
    val armW = 2.8.dp.toPx() * scaleFactor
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

    // Angled steel typehead anvil slug + tiny alignment strike dot
    val headW = 9.dp.toPx() * scaleFactor
    val headH = 3.0.dp.toPx() * scaleFactor
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(colors.railMetalHighlight, colors.carriageHousingTop, colors.carriageHousingShadow),
            startY = armTop,
            endY = armTop + headH
        ),
        topLeft = Offset(carriageX - headW * 0.5f, armTop),
        size = Size(headW, headH),
        cornerRadius = CornerRadius(1.1.dp.toPx(), 1.1.dp.toPx())
    )

    // Crisp impact spark flare right at the slug tip on strike + continuous faint aperture glow
    val strikeGlow = ((0.35f + 0.65f * clampedThrow) * lightIntensity).coerceIn(0f, 1.0f)
    if (strikeGlow > 0.04f) {
        drawCircle(
            color = colors.spotlightCore.copy(alpha = (strikeGlow * 0.75f).coerceIn(0f, 0.92f)),
            radius = (1.6.dp.toPx() + clampedThrow * 1.4.dp.toPx()) * scaleFactor,
            center = Offset(carriageX, armTop + 0.6.dp.toPx())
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
    colors: TypecraftColorPalette
) {
    val cy = railY + recoilOffsetY
    val pivot = Offset(carriageX, cy)

    withTransform({
        rotate(degrees = recoilTiltDeg, pivot = pivot)
        scale(scaleX = totalScale, scaleY = totalScale, pivot = pivot)
    }) {
        val bodyW = 42.dp.toPx()
        val bodyH = 15.dp.toPx()
        val bodyLeft = carriageX - bodyW * 0.5f
        val bodyTop = cy - bodyH * 0.5f

        val yokeW = 50.dp.toPx()
        val yokeH = 8.5.dp.toPx()
        val yokeLeft = carriageX - yokeW * 0.5f
        val yokeTop = cy - yokeH * 0.5f

        // Contact shadow cast onto the chassis bed beneath carriage
        drawRoundRect(
            color = colors.carriageHousingShadow.copy(alpha = if (colors.isDark) 0.88f else 0.44f),
            topLeft = Offset(yokeLeft + 1.dp.toPx(), bodyTop + 2.8.dp.toPx()),
            size = Size(yokeW - 2.dp.toPx(), bodyH + 1.8.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )

        // Left & right pivoting linkage shoulders clamping around the rail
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

        // 4 Machined Brass Rail Bearing Rollers hugging top & bottom of stationary rail (zero allocation)
        val rollerRadius = 3.0.dp.toPx()
        val rollerDx = 19.dp.toPx()
        val rollerDy = 5.6.dp.toPx()
        val spokeLen = rollerRadius * 0.65f
        val spokeX = cos(rollerAngleRad) * spokeLen
        val spokeY = sin(rollerAngleRad) * spokeLen
        drawBearingRollerAt(carriageX - rollerDx, cy - rollerDy, rollerRadius, spokeX, spokeY, colors)
        drawBearingRollerAt(carriageX + rollerDx, cy - rollerDy, rollerRadius, spokeX, spokeY, colors)
        drawBearingRollerAt(carriageX - rollerDx, cy + rollerDy, rollerRadius, spokeX, spokeY, colors)
        drawBearingRollerAt(carriageX + rollerDx, cy + rollerDy, rollerRadius, spokeX, spokeY, colors)

        // Main low-profile stepped olive-brass / gunmetal carriage body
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

        // Chamfered top metallic specular highlight
        drawLine(
            color = Color.White.copy(alpha = 0.24f),
            start = Offset(bodyLeft + 3.dp.toPx(), bodyTop + 1.1.dp.toPx()),
            end = Offset(bodyLeft + bodyW - 3.dp.toPx(), bodyTop + 1.1.dp.toPx()),
            strokeWidth = 0.9.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Vertical mechanical joint seams (zero allocation)
        val seamOffset = 12.5.dp.toPx()
        drawCarriageSeamAt(carriageX - seamOffset, bodyTop, bodyH, colors)
        drawCarriageSeamAt(carriageX + seamOffset, bodyTop, bodyH, colors)

        // Slotted brass housing screws at carriage plate corners
        val screwX = bodyW * 0.5f - 4.0.dp.toPx()
        val screwY = bodyH * 0.5f - 3.2.dp.toPx()
        val screwHeadColor = colors.railMetalHighlight.copy(alpha = 0.85f)
        val screwSlotColor = colors.carriageHousingShadow.copy(alpha = 0.85f)
        val screwRadius = 1.05.dp.toPx()
        drawSlottedScrewAt(carriageX - screwX, cy - screwY, screwRadius, screwHeadColor, screwSlotColor)
        drawSlottedScrewAt(carriageX + screwX, cy - screwY, screwRadius, screwHeadColor, screwSlotColor)
        drawSlottedScrewAt(carriageX - screwX, cy + screwY, screwRadius, screwHeadColor, screwSlotColor)
        drawSlottedScrewAt(carriageX + screwX, cy + screwY, screwRadius, screwHeadColor, screwSlotColor)

        // Center recessed bezel & 3 tiny warm tungsten indicator micro-lamps
        val bezelW = 19.dp.toPx()
        val bezelH = 6.2.dp.toPx()
        drawRoundRect(
            color = colors.carriageHousingShadow.copy(alpha = 0.82f),
            topLeft = Offset(carriageX - bezelW * 0.5f, cy - bezelH * 0.5f),
            size = Size(bezelW, bezelH),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
        val dotSpacing = 4.6.dp.toPx()
        val dotGlowAlpha = (0.45f + 0.50f * lightIntensity).coerceIn(0.32f, 0.98f)
        // Layer 3: Warm glowing custom visual caret rendered strictly in Canvas draw phase
        for (idx in -1..1) {
            val dx = carriageX + idx * dotSpacing
            val center = Offset(dx, cy)
            drawCircle(
                color = colors.capsuleAccent.copy(alpha = (dotGlowAlpha * 0.36f).coerceIn(0f, 0.52f)),
                radius = 2.4.dp.toPx(),
                center = center
            )
            drawCircle(
                color = if (idx == 0) colors.spotlightCore else colors.capsuleAccent.copy(alpha = dotGlowAlpha),
                radius = if (idx == 0) 1.25.dp.toPx() else 0.95.dp.toPx(),
                center = center
            )
        }
    }
}

/**
 * Layer 3 (Paper Stage): Warm-glowing custom visual caret synced with [TextLayoutResult.getCursorRect]
 * and striker recoil impulses. Replaces the native yellow system cursor while keeping BasicTextField
 * IME, selection handles, accessibility, and multi-font metrics completely intact.
 */
@Composable
fun CustomPaperCaretOverlay(
    physicsEngine: MechanicalPhysicsEngine,
    isFocusedProvider: () -> Boolean,
    isSelectionCollapsedProvider: () -> Boolean,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors

    Canvas(modifier = modifier.fillMaxSize()) {
        if (!isFocusedProvider()) return@Canvas

        val cx = physicsEngine.caretVisualXProvider()
        val cy = physicsEngine.caretVisualYProvider()
        val height = physicsEngine.caretVisualHeightProvider().coerceIn(10.dp.toPx(), 56.dp.toPx())
        val blinkAlpha = physicsEngine.caretBlinkAlphaProvider()
        val strike = physicsEngine.strikerThrowProvider()
        val isCollapsed = isSelectionCollapsedProvider()

        val clampedX = cx.coerceIn(1.dp.toPx(), (size.width - 1.dp.toPx()).coerceAtLeast(1.dp.toPx()))
        val topY = cy.coerceAtLeast(0f)
        val bottomY = (topY + height).coerceAtMost(size.height.coerceAtLeast(topY + 4f))
        val effectiveHeight = (bottomY - topY).coerceAtLeast(6.dp.toPx())

        val focusVisibility = if (isCollapsed) 1.0f else 0.45f
        val strikeBoost = 1.0f + strike.coerceIn(0f, 1.0f) * 0.45f
        val coreAlpha = (blinkAlpha * focusVisibility).coerceIn(0.18f, 1.0f)

        // Subtle warm studio aura behind custom caret nib
        val haloCenter = Offset(clampedX, topY + effectiveHeight * 0.5f)
        val haloRadius = (effectiveHeight * 0.82f * strikeBoost).coerceAtLeast(12.dp.toPx())
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    colors.spotlightCore.copy(alpha = (if (colors.isDark) 0.28f else 0.16f) * coreAlpha),
                    colors.capsuleAccent.copy(alpha = (if (colors.isDark) 0.14f else 0.08f) * coreAlpha),
                    Color.Transparent
                ),
                center = haloCenter,
                radius = haloRadius
            ),
            radius = haloRadius,
            center = haloCenter
        )

        // Subtle horizontal strike-impact tick when typebar strikes platen
        if (strike > 0.04f) {
            val wingHalf = (4.5.dp.toPx() * strike).coerceIn(1f, 6.dp.toPx())
            drawLine(
                color = colors.capsuleAccent.copy(alpha = (strike * 0.65f).coerceIn(0f, 0.78f)),
                start = Offset(clampedX - wingHalf, bottomY - 1.5.dp.toPx()),
                end = Offset(clampedX + wingHalf, bottomY - 1.5.dp.toPx()),
                strokeWidth = 1.1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Crisp 2dp custom mechanical nib bar + delicate serif cap ticks
        val nibStroke = 2.0.dp.toPx() * (1f + strike * 0.18f)
        val nibColor = colors.caretColor.copy(alpha = coreAlpha)
        drawLine(
            color = nibColor,
            start = Offset(clampedX, topY + 1.dp.toPx()),
            end = Offset(clampedX, bottomY - 1.dp.toPx()),
            strokeWidth = nibStroke,
            cap = StrokeCap.Round
        )

        val capHalf = 2.1.dp.toPx()
        drawLine(
            color = nibColor.copy(alpha = coreAlpha * 0.78f),
            start = Offset(clampedX - capHalf, topY + 1.dp.toPx()),
            end = Offset(clampedX + capHalf, topY + 1.dp.toPx()),
            strokeWidth = 1.0.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = nibColor.copy(alpha = coreAlpha * 0.78f),
            start = Offset(clampedX - capHalf, bottomY - 1.dp.toPx()),
            end = Offset(clampedX + capHalf, bottomY - 1.dp.toPx()),
            strokeWidth = 1.0.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawTerminalLugAt(
    cx: Float,
    cy: Float,
    lugRadius: Float,
    beadRadius: Float,
    metalColor: Color,
    glowColor: Color
) {
    val center = Offset(cx, cy)
    drawCircle(color = metalColor, radius = lugRadius, center = center)
    drawCircle(color = glowColor, radius = beadRadius, center = center)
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
