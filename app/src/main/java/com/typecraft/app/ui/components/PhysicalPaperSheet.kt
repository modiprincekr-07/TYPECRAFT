package com.typecraft.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.typecraft.app.ui.theme.TypecraftTheme
import kotlin.math.sin

/**
 * Organic vintage paper sheet silhouette with generously curved upper corners,
 * subtle deckled side irregularity, and slightly firmer lower edges matching the reference sheet.
 */
fun vintagePaperShape(
    topCornerPx: Float,
    bottomCornerPx: Float,
    deckleAmplitudePx: Float
): GenericShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val rTop = topCornerPx.coerceAtMost(minOf(w, h) * 0.22f)
    val rBot = bottomCornerPx.coerceAtMost(minOf(w, h) * 0.14f)
    val amp = deckleAmplitudePx

    moveTo(rTop, 0f)

    // Top edge with subtle paper curl wave
    val topSteps = 8
    val topSpan = (w - rTop * 2f).coerceAtLeast(1f)
    for (i in 1..topSteps) {
        val t = i / topSteps.toFloat()
        val x = rTop + t * topSpan
        val y = sin(t * Math.PI.toFloat()) * (amp * 0.65f)
        lineTo(x, y)
    }

    // Curved upper-right corner
    quadraticTo(w, 0f, w, rTop)

    // Right edge with restrained organic paper irregularity
    val sideSteps = 14
    val sideSpan = (h - rTop - rBot).coerceAtLeast(1f)
    for (i in 1..sideSteps) {
        val t = i / sideSteps.toFloat()
        val x = w - (sin(t * 7.2f) * 0.5f + 0.5f) * amp
        val y = rTop + t * sideSpan
        lineTo(x, y)
    }

    // Lower-right corner
    quadraticTo(w, h, w - rBot, h)

    // Bottom edge
    lineTo(rBot, h)

    // Lower-left corner
    quadraticTo(0f, h, 0f, h - rBot)

    // Left edge with subtle paper irregularity
    for (i in sideSteps - 1 downTo 1) {
        val t = i / sideSteps.toFloat()
        val x = (sin(t * 6.5f + 1.4f) * 0.5f + 0.5f) * amp
        val y = rTop + t * sideSpan
        lineTo(x, y)
    }

    // Curved upper-left corner
    lineTo(0f, rTop)
    quadraticTo(0f, 0f, rTop, 0f)
    close()
}

/**
 * Physical vintage paper sheet container featuring soft ambient desk shadow, subtle paper
 * thickness bevel, aged fiber/grain overlay, gentle upper-corner curl shading, and strict
 * clipping so all spotlight and particle effects remain contained inside the paper bounds.
 */
@Composable
fun PhysicalPaperSheet(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = TypecraftTheme.colors
    val density = LocalDensity.current
    val topCornerPx = with(density) { 26.dp.toPx() }
    val bottomCornerPx = with(density) { 14.dp.toPx() }
    val deckleAmpPx = with(density) { 1.3.dp.toPx() }

    val paperShape = remember(topCornerPx, bottomCornerPx, deckleAmpPx) {
        vintagePaperShape(
            topCornerPx = topCornerPx,
            bottomCornerPx = bottomCornerPx,
            deckleAmplitudePx = deckleAmpPx
        )
    }

    Box(
        modifier = modifier
            // Outer multi-layered ambient shadow + subtle paper thickness beneath the clipped sheet
            .drawBehind {
                val shadowSpread = 12.dp.toPx()
                val dropOffset = 6.dp.toPx()
                val corner = androidx.compose.ui.geometry.CornerRadius(topCornerPx, topCornerPx)

                // Soft outer ambient shadow
                drawRoundRect(
                    color = colors.paperSheetEdgeShadow.copy(
                        alpha = if (colors.isDark) 0.55f else 0.24f
                    ),
                    topLeft = Offset(-shadowSpread * 0.35f, dropOffset),
                    size = androidx.compose.ui.geometry.Size(
                        size.width + shadowSpread * 0.7f,
                        size.height + shadowSpread * 0.3f
                    ),
                    cornerRadius = corner
                )
                // Tight paper contact shadow / thickness rim at bottom
                drawRoundRect(
                    color = colors.paperSheetEdgeShadow.copy(
                        alpha = if (colors.isDark) 0.72f else 0.36f
                    ),
                    topLeft = Offset(1.dp.toPx(), 2.5.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(
                        (size.width - 2.dp.toPx()).coerceAtLeast(1f),
                        size.height
                    ),
                    cornerRadius = corner
                )
            }
            .clip(paperShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.paperSheetPrimary, colors.paperSheetSecondary)
                )
            )
            .drawWithCache {
                val w = size.width
                val h = size.height

                // Subtle aged vignette + upper-corner curl shading
                val curlLeftBrush = Brush.radialGradient(
                    colors = listOf(
                        colors.paperSheetEdgeHighlight,
                        Color.Transparent
                    ),
                    center = Offset(w * 0.08f, h * 0.05f),
                    radius = w * 0.42f
                )
                val curlRightBrush = Brush.radialGradient(
                    colors = listOf(
                        colors.paperSheetEdgeHighlight,
                        Color.Transparent
                    ),
                    center = Offset(w * 0.92f, h * 0.05f),
                    radius = w * 0.42f
                )
                val edgeAgeVignette = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Transparent,
                        colors.paperSheetEdgeShadow.copy(alpha = if (colors.isDark) 0.38f else 0.14f)
                    ),
                    center = Offset(w * 0.5f, h * 0.46f),
                    radius = maxOf(w, h) * 0.78f
                )
                val topThicknessLine = Path().apply {
                    moveTo(topCornerPx, 0.8f)
                    lineTo((w - topCornerPx).coerceAtLeast(topCornerPx), 0.8f)
                }

                onDrawBehind {
                    drawRect(brush = curlLeftBrush)
                    drawRect(brush = curlRightBrush)
                    drawRect(brush = edgeAgeVignette)
                    drawPath(
                        path = topThicknessLine,
                        color = colors.paperSheetEdgeHighlight,
                        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
    ) {
        // Subtle procedural cellulose fibers & tiny vintage paper imperfections
        PaperGrainOverlay()
        content()
    }
}
