package com.typecraft.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.unit.dp
import com.typecraft.app.data.local.EditorControlSettings
import com.typecraft.app.engine.physics.MechanicalPhysicsEngine
import com.typecraft.app.ui.theme.TypecraftColorPalette
import com.typecraft.app.ui.theme.TypecraftTheme
import kotlin.math.pow

/**
 * Paper-clipped atmospheric spotlight, layered metallic carriage rail, compact vintage
 * olive-brass mechanical carriage, translucent web filaments, and coupled star/mote particles.
 *
 * All dynamic coordinates are read exclusively inside the [Canvas] draw phase from
 * [MechanicalPhysicsEngine] providers—zero Compose recompositions during motion.
 */
@Composable
fun PaperTypewriterAtmosphereLayer(
    physicsEngine: MechanicalPhysicsEngine,
    controlsProvider: () -> EditorControlSettings,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors

    Canvas(modifier = modifier.fillMaxSize()) {
        val controls = controlsProvider()
        val sx = physicsEngine.spotlightXProvider()
        val sy = physicsEngine.spotlightYProvider()
        val bloom = physicsEngine.spotlightBloomProvider()

        val carriageX = physicsEngine.capsuleXProvider()
        val railY = physicsEngine.capsuleYProvider()
        val recoilY = physicsEngine.recoilOffsetYProvider()
        val recoilTilt = physicsEngine.recoilTiltDegProvider()
        val recoilScale = physicsEngine.recoilScaleProvider()

        // 1. Soft atmospheric ambient darkness veil inside paper bounds (controlled by Low)
        val darknessAlpha = if (colors.isDark) {
            (controls.low * 0.56f).coerceIn(0f, 0.65f)
        } else {
            (controls.low * 0.08f).coerceIn(0f, 0.12f)
        }
        if (darknessAlpha > 0.005f) {
            drawRect(color = Color.Black.copy(alpha = darknessAlpha))
        }

        // 2. Soft layered elliptical warm spotlight (NO triangular polygon edges)
        drawSoftLayeredSpotlight(
            sx = sx,
            sy = sy,
            bloom = bloom,
            controls = controls,
            colors = colors
        )

        val railMargin = 14.dp.toPx()
        val railLeftX = railMargin
        val railRightX = (size.width - railMargin).coerceAtLeast(railLeftX + 32f)

        // 3. Translucent web-like filaments anchored to rail brackets and carriage
        physicsEngine.drawWebFilaments(
            drawScope = this,
            railLeftX = railLeftX,
            railRightX = railRightX,
            railY = railY,
            strandColor = if (colors.isDark) colors.spotlightCore else colors.railMetalHighlight,
            isDarkTheme = colors.isDark
        )

        // 4. Layered brushed-metal horizontal rail
        drawMechanicalRail(
            railLeftX = railLeftX,
            railRightX = railRightX,
            railY = railY,
            colors = colors
        )

        // 5. Mechanically coupled stars, rail sparkles, and atmospheric dust motes
        physicsEngine.drawParticles(
            drawScope = this,
            moteColor = if (colors.isDark) colors.spotlightCore else colors.capsuleAccent,
            sparkColor = colors.capsuleAccent,
            isDarkTheme = colors.isDark
        )

        // 6. Compact vintage olive-brass mechanical carriage riding directly on the rail
        drawVintageCarriage(
            carriageX = carriageX.coerceIn(railLeftX + 20.dp.toPx(), (railRightX - 20.dp.toPx()).coerceAtLeast(railLeftX + 20.dp.toPx())),
            railY = railY,
            recoilOffsetY = recoilY,
            recoilTiltDeg = recoilTilt,
            totalScale = (recoilScale * controls.size).coerceIn(0.5f, 1.75f),
            lightIntensity = (controls.light * bloom).coerceIn(0f, 1.4f),
            colors = colors
        )
    }
}

private fun DrawScope.drawSoftLayeredSpotlight(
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

    // Light originates at the carriage's upper striker aperture
    val sourceY = sy - 7.dp.toPx()
    val sourceOrigin = Offset(sx, sourceY)

    val outerAlpha = (if (colors.isDark) 0.34f else 0.14f) * lightFactor
    val midAlpha = (if (colors.isDark) 0.24f else 0.10f) * lightFactor
    val coreAlpha = (if (colors.isDark) 0.42f else 0.16f) * lightFactor

    // Layer A: Broad soft atmospheric spill illuminating paper & surrounding environment
    val wideRadius = (size.maxDimension * 0.42f).coerceAtLeast(150f)
    withTransform({
        scale(
            scaleX = 1.35f * spreadScale,
            scaleY = 1.05f * reachScale,
            pivot = sourceOrigin
        )
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to colors.spotlightCore.copy(alpha = (outerAlpha * 0.85f).coerceIn(0f, 0.65f)),
                midStop to colors.spotlightMid.copy(alpha = (outerAlpha * 0.48f).coerceIn(0f, 0.42f)),
                outerStop to colors.spotlightMid.copy(alpha = (outerAlpha * 0.14f).coerceIn(0f, 0.18f)),
                1.0f to Color.Transparent,
                center = sourceOrigin,
                radius = wideRadius
            ),
            radius = wideRadius,
            center = sourceOrigin
        )
    }

    // Layer B: Upper dome washing active typing lines above the carriage with zero hard edges
    val domeCenter = Offset(sx, sourceY - 34.dp.toPx() * reachScale)
    val domeRadius = (size.width * 0.44f).coerceAtLeast(120f)
    withTransform({
        scale(
            scaleX = 1.25f * spreadScale,
            scaleY = 0.88f * reachScale,
            pivot = domeCenter
        )
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to colors.spotlightCore.copy(alpha = midAlpha.coerceIn(0f, 0.52f)),
                0.45f to colors.spotlightMid.copy(alpha = (midAlpha * 0.45f).coerceIn(0f, 0.28f)),
                1.0f to Color.Transparent,
                center = domeCenter,
                radius = domeRadius
            ),
            radius = domeRadius,
            center = domeCenter
        )
    }

    // Layer C: Incandescent emitter core right above the carriage striker
    val coreRadius = 56.dp.toPx() * controls.size.coerceIn(0.6f, 1.6f)
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to colors.spotlightCore.copy(alpha = coreAlpha.coerceIn(0f, 0.72f)),
            0.48f to colors.spotlightMid.copy(alpha = (coreAlpha * 0.35f).coerceIn(0f, 0.32f)),
            1.0f to Color.Transparent,
            center = sourceOrigin,
            radius = coreRadius
        ),
        radius = coreRadius,
        center = sourceOrigin
    )
}

private fun DrawScope.drawMechanicalRail(
    railLeftX: Float,
    railRightX: Float,
    railY: Float,
    colors: TypecraftColorPalette
) {
    val railWidth = (railRightX - railLeftX).coerceAtLeast(24f)
    val railHeight = 7.5.dp.toPx()
    val railTop = railY - railHeight * 0.5f
    val railCorner = CornerRadius(railHeight * 0.5f, railHeight * 0.5f)

    // Soft ambient shadow cast onto the paper beneath the rail
    drawRoundRect(
        color = colors.railMetalShadow.copy(alpha = if (colors.isDark) 0.75f else 0.32f),
        topLeft = Offset(railLeftX, railTop + 2.5.dp.toPx()),
        size = Size(railWidth, railHeight + 1.dp.toPx()),
        cornerRadius = railCorner
    )

    // Layered metallic cylindrical rod
    drawRoundRect(
        brush = Brush.verticalGradient(
            0.0f to colors.railMetalHighlight,
            0.35f to colors.railMetalBase,
            0.78f to colors.railMetalShadow,
            1.0f to colors.railMetalHighlight.copy(alpha = 0.55f),
            startY = railTop,
            endY = railTop + railHeight
        ),
        topLeft = Offset(railLeftX, railTop),
        size = Size(railWidth, railHeight),
        cornerRadius = railCorner
    )

    // Top specular steel edge
    drawLine(
        color = Color.White.copy(alpha = if (colors.isDark) 0.16f else 0.24f),
        start = Offset(railLeftX + 6.dp.toPx(), railTop + 1.1.dp.toPx()),
        end = Offset(railRightX - 6.dp.toPx(), railTop + 1.1.dp.toPx()),
        strokeWidth = 0.9.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Recessed center carriage track seam
    drawLine(
        color = colors.railMetalShadow.copy(alpha = 0.85f),
        start = Offset(railLeftX + 8.dp.toPx(), railY),
        end = Offset(railRightX - 8.dp.toPx(), railY),
        strokeWidth = 1.2.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Subtle millimeter carriage notches
    val tickStep = 14.dp.toPx()
    var tx = railLeftX + 14.dp.toPx()
    while (tx < railRightX - 14.dp.toPx()) {
        drawLine(
            color = colors.railMetalHighlight.copy(alpha = 0.42f),
            start = Offset(tx, railTop + 1.5.dp.toPx()),
            end = Offset(tx, railTop + 2.7.dp.toPx()),
            strokeWidth = 0.75.dp.toPx()
        )
        tx += tickStep
    }

    // Left & right machined mounting brackets
    val bracketW = 8.dp.toPx()
    val bracketH = 12.5.dp.toPx()
    val bracketTop = railY - bracketH * 0.5f
    val bracketCorner = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())

    listOf(railLeftX - 2.dp.toPx(), railRightX - bracketW + 2.dp.toPx()).forEach { bx ->
        drawRoundRect(
            color = colors.railMetalShadow.copy(alpha = 0.65f),
            topLeft = Offset(bx, bracketTop + 1.8.dp.toPx()),
            size = Size(bracketW, bracketH),
            cornerRadius = bracketCorner
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(colors.railMetalHighlight, colors.railMetalBase, colors.railMetalShadow),
                startY = bracketTop,
                endY = bracketTop + bracketH
            ),
            topLeft = Offset(bx, bracketTop),
            size = Size(bracketW, bracketH),
            cornerRadius = bracketCorner
        )
        // Machined mounting rivet
        drawCircle(
            color = colors.railMetalHighlight.copy(alpha = 0.75f),
            radius = 1.1.dp.toPx(),
            center = Offset(bx + bracketW * 0.5f, railY)
        )
    }
}

private fun DrawScope.drawVintageCarriage(
    carriageX: Float,
    railY: Float,
    recoilOffsetY: Float,
    recoilTiltDeg: Float,
    totalScale: Float,
    lightIntensity: Float,
    colors: TypecraftColorPalette
) {
    val cy = railY + recoilOffsetY
    val pivot = Offset(carriageX, cy)

    withTransform({
        rotate(degrees = recoilTiltDeg, pivot = pivot)
        scale(scaleX = totalScale, scaleY = totalScale, pivot = pivot)
    }) {
        // Proportions: low-profile horizontal housing dominant, short top striker secondary
        val bodyW = 38.dp.toPx()
        val bodyH = 14.5.dp.toPx()
        val bodyLeft = carriageX - bodyW * 0.5f
        val bodyTop = cy - bodyH * 0.5f

        val collarW = 46.dp.toPx()
        val collarH = 9.5.dp.toPx()
        val collarLeft = carriageX - collarW * 0.5f
        val collarTop = cy - collarH * 0.5f

        // Natural contact shadow directly onto the rail & paper
        drawRoundRect(
            color = colors.carriageHousingShadow.copy(alpha = if (colors.isDark) 0.85f else 0.45f),
            topLeft = Offset(collarLeft + 1.dp.toPx(), bodyTop + 2.5.dp.toPx()),
            size = Size(collarW - 2.dp.toPx(), bodyH + 1.5.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )

        // Short top-mounted mechanical typebar / striker (secondary detail)
        val strikerStemW = 3.2.dp.toPx()
        val strikerHeight = 8.5.dp.toPx()
        val strikerTop = bodyTop - strikerHeight
        val strikerHeadW = 9.5.dp.toPx()
        val strikerHeadH = 2.4.dp.toPx()

        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(colors.railMetalHighlight, colors.carriageHousingBase, colors.railMetalShadow),
                startX = carriageX - strikerStemW * 0.5f,
                endX = carriageX + strikerStemW * 0.5f
            ),
            topLeft = Offset(carriageX - strikerStemW * 0.5f, strikerTop),
            size = Size(strikerStemW, strikerHeight + 2.dp.toPx()),
            cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx())
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(colors.railMetalHighlight, colors.carriageHousingBase),
                startY = strikerTop,
                endY = strikerTop + strikerHeadH
            ),
            topLeft = Offset(carriageX - strikerHeadW * 0.5f, strikerTop),
            size = Size(strikerHeadW, strikerHeadH),
            cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx())
        )

        // Small upper light aperture glow at striker base
        if (lightIntensity > 0.03f) {
            val apertureCenter = Offset(carriageX, bodyTop - 0.5.dp.toPx())
            drawCircle(
                color = colors.spotlightCore.copy(alpha = (0.75f * lightIntensity).coerceIn(0f, 0.95f)),
                radius = 1.6.dp.toPx(),
                center = apertureCenter
            )
        }

        // Small stepped side attachments hugging the rail
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(colors.railMetalHighlight, colors.railMetalBase, colors.railMetalShadow),
                startY = collarTop,
                endY = collarTop + collarH
            ),
            topLeft = Offset(collarLeft, collarTop),
            size = Size(collarW, collarH),
            cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
        )

        // Dominant low-profile horizontal aged olive-brass / dark industrial metal body
        val bodyCorner = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx())
        drawRoundRect(
            brush = Brush.verticalGradient(
                0.0f to colors.carriageHousingTop,
                0.45f to colors.carriageHousingBase,
                1.0f to colors.carriageHousingShadow,
                startY = bodyTop,
                endY = bodyTop + bodyH
            ),
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = bodyCorner
        )

        // Top metallic specular edge highlight
        drawLine(
            color = Color.White.copy(alpha = 0.22f),
            start = Offset(bodyLeft + 3.dp.toPx(), bodyTop + 1.1.dp.toPx()),
            end = Offset(bodyLeft + bodyW - 3.dp.toPx(), bodyTop + 1.1.dp.toPx()),
            strokeWidth = 0.9.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Subtle vertical mechanical panel seams / grooves
        val seamOffset = 11.5.dp.toPx()
        listOf(carriageX - seamOffset, carriageX + seamOffset).forEach { sx ->
            drawLine(
                color = colors.carriageHousingShadow.copy(alpha = 0.7f),
                start = Offset(sx, bodyTop + 2.dp.toPx()),
                end = Offset(sx, bodyTop + bodyH - 2.dp.toPx()),
                strokeWidth = 0.85.dp.toPx()
            )
            drawLine(
                color = Color.White.copy(alpha = 0.10f),
                start = Offset(sx + 0.9.dp.toPx(), bodyTop + 2.dp.toPx()),
                end = Offset(sx + 0.9.dp.toPx(), bodyTop + bodyH - 2.dp.toPx()),
                strokeWidth = 0.6.dp.toPx()
            )
        }

        // Tiny recessed corner rivets
        val rivetInsetX = bodyW * 0.5f - 3.2.dp.toPx()
        val rivetInsetY = bodyH * 0.5f - 2.8.dp.toPx()
        listOf(
            Offset(carriageX - rivetInsetX, cy - rivetInsetY),
            Offset(carriageX + rivetInsetX, cy - rivetInsetY),
            Offset(carriageX - rivetInsetX, cy + rivetInsetY),
            Offset(carriageX + rivetInsetX, cy + rivetInsetY)
        ).forEach { rivet ->
            drawCircle(
                color = colors.railMetalHighlight.copy(alpha = 0.65f),
                radius = 0.75.dp.toPx(),
                center = rivet
            )
        }

        // Three tiny illuminated indicator dots across the center housing face
        val dotSpacing = 4.6.dp.toPx()
        val dotGlowAlpha = (0.45f + 0.50f * lightIntensity).coerceIn(0.30f, 0.98f)
        for (idx in -1..1) {
            val dx = carriageX + idx * dotSpacing
            val center = Offset(dx, cy + 0.4.dp.toPx())
            drawCircle(
                color = colors.capsuleAccent.copy(alpha = (dotGlowAlpha * 0.35f).coerceIn(0f, 0.5f)),
                radius = 2.6.dp.toPx(),
                center = center
            )
            drawCircle(
                color = if (idx == 0) colors.spotlightCore else colors.capsuleAccent.copy(alpha = dotGlowAlpha),
                radius = if (idx == 0) 1.35.dp.toPx() else 1.05.dp.toPx(),
                center = center
            )
        }
    }
}
