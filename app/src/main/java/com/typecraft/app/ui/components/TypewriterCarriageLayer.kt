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

        // 1. Soft atmospheric ambient darkness veil inside paper bounds (controlled by Low)
        val darknessAlpha = if (colors.isDark) {
            (controls.low * 0.50f).coerceIn(0f, 0.58f)
        } else {
            (controls.low * 0.07f).coerceIn(0f, 0.11f)
        }
        if (darknessAlpha > 0.005f) {
            drawRect(color = Color.Black.copy(alpha = darknessAlpha))
        }

        // 2. Soft layered elliptical warm spotlight (originating upward from the carriage column)
        drawPaperSoftSpotlight(
            sx = sx,
            sy = sy,
            bloom = bloom,
            controls = controls,
            colors = colors
        )

        // 3. Layer 3 (Custom Insertion Position): ultra-subtle paper margin index ticks aligned cleanly
        // at active line height without placing opaque geometry over Title, Subtitle, or Body glyphs
        val tickY = sy.coerceIn(14.dp.toPx(), (size.height - 14.dp.toPx()).coerceAtLeast(14.dp.toPx()))
        val tickColor = colors.capsuleAccent.copy(alpha = if (colors.isDark) 0.24f else 0.28f)
        drawLine(
            color = tickColor,
            start = Offset(4.dp.toPx(), tickY),
            end = Offset(11.dp.toPx(), tickY),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = tickColor,
            start = Offset(size.width - 11.dp.toPx(), tickY),
            end = Offset(size.width - 4.dp.toPx(), tickY),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Subtle column drop-line from caret downward toward the platen striker
        val beamBottomAlpha = (if (colors.isDark) 0.07f else 0.05f) * controls.light.coerceIn(0f, 1.2f)
        if (beamBottomAlpha > 0.005f && tickY < size.height - 6f) {
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, colors.spotlightCore.copy(alpha = beamBottomAlpha)),
                    startY = tickY,
                    endY = size.height
                ),
                start = Offset(cx.coerceIn(14f, size.width - 14f), tickY),
                end = Offset(cx.coerceIn(14f, size.width - 14f), size.height),
                strokeWidth = 1.2.dp.toPx()
            )
        }

        // 4. Restrained atmospheric stars & dust motes floating strictly inside paper spotlight cone
        physicsEngine.drawParticles(
            drawScope = this,
            moteColor = if (colors.isDark) colors.spotlightCore else colors.capsuleAccent,
            sparkColor = colors.capsuleAccent,
            isDarkTheme = colors.isDark,
            includeSparks = false
        )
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
    // Pre-allocated catenary Bezier paths (zero heap allocations inside draw phase)
    val leftWirePathPrimary = remember { Path() }
    val leftWirePathSecondary = remember { Path() }
    val rightWirePathPrimary = remember { Path() }
    val rightWirePathSecondary = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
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
        val carriageSizeScale = (recoilScale * controls.size).coerceIn(0.65f, 1.55f)
        val lightIntensity = (controls.light * bloom).coerceIn(0f, 1.45f)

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

        // 3. Layer 7: Integrated Fine Electrical Wiring (dynamic Bezier catenary) & Web Filaments
        drawIntegratedElectricalWiring(
            leftPrimary = leftWirePathPrimary,
            leftSecondary = leftWirePathSecondary,
            rightPrimary = rightWirePathPrimary,
            rightSecondary = rightWirePathSecondary,
            chassisLeftX = railLeftX + 5.dp.toPx(),
            chassisRightX = railRightX - 5.dp.toPx(),
            deckHeight = h,
            railY = railY,
            carriageX = deckCarriageX,
            carriageY = railY + recoilY * 0.35f,
            velocityX = velX,
            lightIntensity = lightIntensity,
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

        // 4. Layer 8b (Pre-carriage ambient beam onto platen)
        if (lightIntensity > 0.02f) {
            val emitterOrigin = Offset(deckSpotlightX, platenCenterY + platenRadius * 0.4f)
            val glowRadius = (h * 1.15f).coerceAtLeast(36f)
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to colors.spotlightCore.copy(alpha = (if (colors.isDark) 0.28f else 0.14f) * lightIntensity.coerceIn(0f, 1.2f)),
                    0.55f to colors.spotlightMid.copy(alpha = (if (colors.isDark) 0.12f else 0.06f) * lightIntensity.coerceIn(0f, 1.2f)),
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

        // 7. Layer 8b: Striker Impact Sparks around the platen strike zone
        physicsEngine.drawMachineSparks(
            drawScope = this,
            strikeX = deckCarriageX,
            strikeY = strikeTargetY,
            sparkColor = colors.capsuleAccent,
            isDarkTheme = colors.isDark
        )
    }
}

private fun DrawScope.drawPaperSoftSpotlight(
    sx: Float,
    sy: Float,
    bloom: Float,
    controls: EditorControlSettings,
    colors: TypecraftColorPalette
) {
    val lightFactor = (controls.light * bloom).coerceIn(0f, 1.35f)
    if (lightFactor <= 0.01f) return

    val spreadScale = controls.spread.coerceIn(0.25f, 1.6f)
    val reachScale = controls.reach.coerceIn(0.3f, 2.0f)
    val fallPower = controls.fall.coerceIn(0.2f, 2.0f).pow(0.55f)
    val midStop = (0.42f / fallPower).coerceIn(0.18f, 0.72f)
    val outerStop = (0.76f / fallPower.pow(0.4f)).coerceIn(midStop + 0.1f, 0.94f)

    val center = Offset(
        sx.coerceIn(20f, (size.width - 20f).coerceAtLeast(20f)),
        sy.coerceIn(24f, (size.height - 16f).coerceAtLeast(24f))
    )

    val outerAlpha = (if (colors.isDark) 0.30f else 0.12f) * lightFactor
    val midAlpha = (if (colors.isDark) 0.22f else 0.09f) * lightFactor
    val coreAlpha = (if (colors.isDark) 0.34f else 0.13f) * lightFactor

    // Layer A: Broad elliptical wash across paper around active line
    val wideRadius = (size.maxDimension * 0.42f).coerceAtLeast(150f)
    withTransform({
        scale(
            scaleX = 1.40f * spreadScale,
            scaleY = 0.92f * reachScale,
            pivot = center
        )
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to colors.spotlightCore.copy(alpha = (outerAlpha * 0.85f).coerceIn(0f, 0.62f)),
                midStop to colors.spotlightMid.copy(alpha = (outerAlpha * 0.45f).coerceIn(0f, 0.40f)),
                outerStop to colors.spotlightMid.copy(alpha = (outerAlpha * 0.12f).coerceIn(0f, 0.16f)),
                1.0f to Color.Transparent,
                center = center,
                radius = wideRadius
            ),
            radius = wideRadius,
            center = center
        )
    }

    // Layer B: Soft upward rising beam connecting platen striker column to active line
    val columnCenter = Offset(center.x, (size.height * 0.92f).coerceAtLeast(center.y))
    val columnRadius = (size.height * 0.56f * reachScale).coerceAtLeast(110f)
    withTransform({
        scale(
            scaleX = 1.15f * spreadScale,
            scaleY = 1.0f,
            pivot = columnCenter
        )
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to colors.spotlightCore.copy(alpha = midAlpha.coerceIn(0f, 0.44f)),
                0.55f to colors.spotlightMid.copy(alpha = (midAlpha * 0.35f).coerceIn(0f, 0.24f)),
                1.0f to Color.Transparent,
                center = columnCenter,
                radius = columnRadius
            ),
            radius = columnRadius,
            center = columnCenter
        )
    }

    // Layer C: Gentle focused highlight at current caret word
    val coreRadius = 64.dp.toPx() * controls.size.coerceIn(0.6f, 1.6f)
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to colors.spotlightCore.copy(alpha = coreAlpha.coerceIn(0f, 0.56f)),
            0.55f to colors.spotlightMid.copy(alpha = (coreAlpha * 0.28f).coerceIn(0f, 0.24f)),
            1.0f to Color.Transparent,
            center = center,
            radius = coreRadius
        ),
        radius = coreRadius,
        center = center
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
    listOf(pinchLeftX, pinchRightX).forEach { px ->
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

    // Left & Right Knurled Cylindrical Platen Knobs
    val knobW = ((platenLeft - frameLeft) + 7.dp.toPx()).coerceIn(6.dp.toPx(), 11.dp.toPx())
    val knobH = platenH * 1.15f
    val knobTop = platenCenterY - knobH * 0.5f
    listOf(frameLeft - 1.5.dp.toPx(), frameRight - knobW + 1.5.dp.toPx()).forEach { kx ->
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
        // Animated horizontal knurl flutes rotating forward when platen feeds paper upward
        val phaseShift = ((platenRollerAngleRad * 3.2f) % 3.2f + 3.2f) % 3.2f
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
    listOf(railLeftX - 2.dp.toPx(), railRightX - bracketW + 2.dp.toPx()).forEach { bx ->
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
        // Top & bottom slotted hex screws
        listOf(bracketTop + 2.8.dp.toPx(), bracketTop + bracketH - 2.8.dp.toPx()).forEach { sy ->
            val sc = Offset(bx + bracketW * 0.5f, sy)
            drawCircle(color = colors.carriageHousingTop, radius = 1.4.dp.toPx(), center = sc)
            drawLine(
                color = colors.carriageHousingShadow,
                start = Offset(sc.x - 0.9.dp.toPx(), sc.y),
                end = Offset(sc.x + 0.9.dp.toPx(), sc.y),
                strokeWidth = 0.7.dp.toPx()
            )
        }
    }
}

private fun DrawScope.drawIntegratedElectricalWiring(
    leftPrimary: Path,
    leftSecondary: Path,
    rightPrimary: Path,
    rightSecondary: Path,
    chassisLeftX: Float,
    chassisRightX: Float,
    deckHeight: Float,
    railY: Float,
    carriageX: Float,
    carriageY: Float,
    velocityX: Float,
    lightIntensity: Float,
    colors: TypecraftColorPalette
) {
    val copperWire = colors.capsuleAccent.copy(alpha = if (colors.isDark) 0.58f else 0.72f)
    val insulatedWire = colors.carriageHousingTop.copy(alpha = if (colors.isDark) 0.72f else 0.85f)
    val terminalY = (deckHeight - 5.dp.toPx()).coerceAtLeast(railY + 8.dp.toPx())
    val carriageJunctionY = carriageY + 6.dp.toPx()
    val swayX = (velocityX * 0.012f).coerceIn(-12.dp.toPx(), 12.dp.toPx())

    // Left braided wire harness from left chassis lug -> carriage underside terminal
    val lStartX = chassisLeftX + 3.dp.toPx()
    val lEndX = (carriageX - 11.dp.toPx()).coerceAtLeast(lStartX + 4f)
    leftPrimary.reset()
    leftPrimary.moveTo(lStartX, terminalY - 1.dp.toPx())
    leftPrimary.cubicTo(
        lStartX + (lEndX - lStartX) * 0.30f,
        terminalY + 2.dp.toPx(),
        lStartX + (lEndX - lStartX) * 0.72f - swayX,
        terminalY + 1.dp.toPx(),
        lEndX,
        carriageJunctionY
    )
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
    val rStartX = chassisRightX - 3.dp.toPx()
    val rEndX = (carriageX + 11.dp.toPx()).coerceAtMost(rStartX - 4f)
    rightPrimary.reset()
    rightPrimary.moveTo(rStartX, terminalY - 1.dp.toPx())
    rightPrimary.cubicTo(
        rStartX + (rEndX - rStartX) * 0.30f,
        terminalY + 2.dp.toPx(),
        rStartX + (rEndX - rStartX) * 0.72f - swayX,
        terminalY + 1.dp.toPx(),
        rEndX,
        carriageJunctionY
    )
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

    // Miniature brass terminal posts & live tungsten junction pulse dots
    val nodeGlow = (0.35f + 0.55f * lightIntensity).coerceIn(0.25f, 0.95f)
    listOf(Offset(lStartX, terminalY - 1.5.dp.toPx()), Offset(rStartX, terminalY - 1.5.dp.toPx())).forEach { lug ->
        drawCircle(color = colors.railMetalHighlight, radius = 2.0.dp.toPx(), center = lug)
        drawCircle(color = colors.capsuleAccent.copy(alpha = nodeGlow), radius = 0.9.dp.toPx(), center = lug)
    }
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

        // 4 Machined Brass Rail Bearing Rollers hugging top & bottom of stationary rail
        val rollerRadius = 3.0.dp.toPx()
        val rollerDx = 19.dp.toPx()
        val rollerDy = 5.6.dp.toPx()
        listOf(
            Offset(carriageX - rollerDx, cy - rollerDy),
            Offset(carriageX + rollerDx, cy - rollerDy),
            Offset(carriageX - rollerDx, cy + rollerDy),
            Offset(carriageX + rollerDx, cy + rollerDy)
        ).forEach { rc ->
            drawCircle(color = colors.carriageHousingShadow, radius = rollerRadius + 0.5.dp.toPx(), center = rc)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.railMetalHighlight, colors.carriageHousingTop, colors.carriageHousingBase),
                    center = Offset(rc.x - 0.6.dp.toPx(), rc.y - 0.6.dp.toPx()),
                    radius = rollerRadius
                ),
                radius = rollerRadius,
                center = rc
            )
            // Rotating spoke crosshair visualizing rolling friction as carriage glides LEFT <-> RIGHT
            val spokeLen = rollerRadius * 0.65f
            val sx = cos(rollerAngleRad) * spokeLen
            val sy = sin(rollerAngleRad) * spokeLen
            drawLine(
                color = colors.carriageHousingShadow.copy(alpha = 0.85f),
                start = Offset(rc.x - sx, rc.y - sy),
                end = Offset(rc.x + sx, rc.y + sy),
                strokeWidth = 0.7.dp.toPx()
            )
            drawCircle(color = colors.railMetalHighlight, radius = 0.8.dp.toPx(), center = rc)
        }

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

        // Vertical mechanical joint seams
        val seamOffset = 12.5.dp.toPx()
        listOf(carriageX - seamOffset, carriageX + seamOffset).forEach { sx ->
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

        // Slotted brass housing screws at carriage plate corners
        val screwX = bodyW * 0.5f - 4.0.dp.toPx()
        val screwY = bodyH * 0.5f - 3.2.dp.toPx()
        listOf(
            Offset(carriageX - screwX, cy - screwY),
            Offset(carriageX + screwX, cy - screwY),
            Offset(carriageX - screwX, cy + screwY),
            Offset(carriageX + screwX, cy + screwY)
        ).forEach { sc ->
            drawCircle(color = colors.railMetalHighlight.copy(alpha = 0.85f), radius = 1.05.dp.toPx(), center = sc)
            drawLine(
                color = colors.carriageHousingShadow.copy(alpha = 0.85f),
                start = Offset(sc.x - 0.65.dp.toPx(), sc.y - 0.35.dp.toPx()),
                end = Offset(sc.x + 0.65.dp.toPx(), sc.y + 0.35.dp.toPx()),
                strokeWidth = 0.55.dp.toPx()
            )
        }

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
