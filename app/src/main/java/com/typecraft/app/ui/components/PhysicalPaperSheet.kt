package com.typecraft.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.typecraft.app.ui.theme.TypecraftTheme
import kotlin.math.sin

/**
 * Narrow receipt-style vintage paper strip silhouette:
 * gently serrated top paper edge, small clipped upper-right dog-ear fold corner, subtle
 * imperfect side edges, and crisp lower feed boundary entering the platen roller.
 */
fun vintagePaperShape(
    topCornerPx: Float,
    bottomCornerPx: Float,
    deckleAmplitudePx: Float,
    foldSizePx: Float = 0f
): GenericShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val rTop = topCornerPx.coerceAtMost(minOf(w, h) * 0.16f)
    val rBot = bottomCornerPx.coerceAtMost(minOf(w, h) * 0.08f)
    val fold = foldSizePx.coerceIn(0f, minOf(w, h) * 0.12f)
    val amp = deckleAmplitudePx

    moveTo(rTop, 0f)

    // Subtle receipt-style torn/serrated top paper edge leading up to upper-right dog-ear fold
    val topSteps = 18
    val topEnd = if (fold > 2f) (w - fold) else (w - rTop)
    val topSpan = (topEnd - rTop).coerceAtLeast(1f)
    for (i in 1..topSteps) {
        val t = i / topSteps.toFloat()
        val x = rTop + t * topSpan
        val tear = sin(t * 28f) * (amp * 0.42f) + sin(t * Math.PI.toFloat()) * (amp * 0.35f)
        val y = tear.coerceAtLeast(0f)
        lineTo(x, y)
    }

    if (fold > 2f) {
        lineTo(w - fold, 0f)
        lineTo(w, fold)
    } else {
        quadraticTo(w, 0f, w, rTop)
    }

    // Right edge with restrained organic paper irregularity
    val rightStartY = if (fold > 2f) fold else rTop
    val sideSteps = 16
    val rightSpan = (h - rightStartY - rBot).coerceAtLeast(1f)
    for (i in 1..sideSteps) {
        val t = i / sideSteps.toFloat()
        val x = w - (sin(t * 8.4f) * 0.5f + 0.5f) * amp
        val y = rightStartY + t * rightSpan
        lineTo(x, y)
    }

    // Lower-right corner entering platen
    quadraticTo(w, h, w - rBot, h)

    // Bottom platen entry edge
    lineTo(rBot, h)

    // Lower-left corner entering platen
    quadraticTo(0f, h, 0f, h - rBot)

    // Left edge with subtle organic paper deckle
    val leftSpan = (h - rTop - rBot).coerceAtLeast(1f)
    for (i in sideSteps - 1 downTo 1) {
        val t = i / sideSteps.toFloat()
        val x = (sin(t * 7.1f + 1.4f) * 0.5f + 0.5f) * amp
        val y = rTop + t * leftSpan
        lineTo(x, y)
    }

    // Softly curved upper-left corner
    lineTo(0f, rTop)
    quadraticTo(0f, 0f, rTop, 0f)
    close()
}

/**
 * Physical receipt-style vintage paper strip featuring:
 * - Warm ivory/dark rag material with deterministic cellulose grain & tiny imperfections
 * - Small folded dog-ear corner flap + crease drop shadow at the top-right corner
 * - Multi-layered ambient shadow & subtle paper edge thickness rim
 * - Gentle curling/fold depth shading strictly along the exiting top paper edge
 *   (never distorting active typing lines)
 * - Progressive upward platen-feed animation offset synced with Enter / line breaks
 */
@Composable
fun PhysicalPaperSheet(
    modifier: Modifier = Modifier,
    paperFeedOffsetProvider: () -> Float = { 0f },
    hasTopScrollSegmentProvider: () -> Boolean = { false },
    content: @Composable BoxScope.() -> Unit
) {
    val colors = TypecraftTheme.colors
    val density = LocalDensity.current
    val topCornerPx = with(density) { 14.dp.toPx() }
    val bottomCornerPx = with(density) { 3.dp.toPx() }
    val deckleAmpPx = with(density) { 1.15.dp.toPx() }
    val foldSizePx = with(density) { 17.dp.toPx() }

    val paperShape = remember(topCornerPx, bottomCornerPx, deckleAmpPx, foldSizePx) {
        vintagePaperShape(
            topCornerPx = topCornerPx,
            bottomCornerPx = bottomCornerPx,
            deckleAmplitudePx = deckleAmpPx,
            foldSizePx = foldSizePx
        )
    }

    val foldShadowPath = remember { Path() }
    val foldFlapPath = remember { Path() }
    val hasTopFoldSegment by remember(hasTopScrollSegmentProvider) {
        derivedStateOf { hasTopScrollSegmentProvider() }
    }
    val curlProgress by animateFloatAsState(
        targetValue = if (hasTopFoldSegment) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "paperCurlDepth"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                translationY = paperFeedOffsetProvider()
            }
            // Outer multi-layered ambient desk shadow & paper edge thickness beneath the strip
            .drawBehind {
                val shadowSpread = 14.dp.toPx()
                val dropOffset = 6.dp.toPx()
                val corner = CornerRadius(topCornerPx, topCornerPx)

                drawRoundRect(
                    color = colors.paperSheetEdgeShadow.copy(
                        alpha = if (colors.isDark) 0.56f else 0.22f
                    ),
                    topLeft = Offset(-shadowSpread * 0.35f, dropOffset),
                    size = Size(
                        size.width + shadowSpread * 0.7f,
                        size.height + shadowSpread * 0.25f
                    ),
                    cornerRadius = corner
                )
                drawRoundRect(
                    color = colors.paperSheetEdgeShadow.copy(
                        alpha = if (colors.isDark) 0.74f else 0.34f
                    ),
                    topLeft = Offset(1.dp.toPx(), 2.2.dp.toPx()),
                    size = Size(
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

                // Left & right edge paper thickness bevel highlights
                val leftEdgeSheen = Brush.horizontalGradient(
                    colors = listOf(colors.paperSheetEdgeHighlight, Color.Transparent),
                    startX = 0f,
                    endX = 5.dp.toPx().coerceAtMost(w * 0.08f)
                )
                val rightEdgeShadow = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, colors.paperSheetEdgeShadow.copy(alpha = if (colors.isDark) 0.26f else 0.12f)),
                    startX = (w - 6.dp.toPx()).coerceAtLeast(0f),
                    endX = w
                )
                val edgeAgeVignette = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Transparent,
                        colors.paperSheetEdgeShadow.copy(alpha = if (colors.isDark) 0.34f else 0.12f)
                    ),
                    center = Offset(w * 0.5f, h * 0.52f),
                    radius = maxOf(w, h) * 0.78f
                )
                val topThicknessLine = Path().apply {
                    moveTo(topCornerPx, 0.8f)
                    lineTo((w - foldSizePx).coerceAtLeast(topCornerPx), 0.8f)
                }

                onDrawBehind {
                    drawRect(brush = leftEdgeSheen)
                    drawRect(brush = rightEdgeShadow)
                    drawRect(brush = edgeAgeVignette)
                    drawPath(
                        path = topThicknessLine,
                        color = colors.paperSheetEdgeHighlight,
                        style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            // Top-edge completed paper curl shadow + folded dog-ear flap drawn cleanly above paper grain
            .drawWithContent {
                drawContent()

                val w = size.width
                val curlHeight = (20.dp.toPx() + 14.dp.toPx() * curlProgress)
                val curlAlpha = (0.09f + 0.13f * curlProgress)

                // Gentle exiting segment roll/curl shadow strictly along upper paper strip edge
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to colors.paperInkSecondary.copy(alpha = curlAlpha),
                        0.38f to colors.paperSheetEdgeHighlight.copy(alpha = 0.14f),
                        1.0f to Color.Transparent,
                        startY = 0f,
                        endY = curlHeight
                    ),
                    topLeft = Offset(0f, 0f),
                    size = Size(w, curlHeight)
                )

                // Folded top-right dog-ear corner flap + underside crease shadow
                val f = foldSizePx.coerceIn(6f, minOf(w, size.height) * 0.12f)
                foldShadowPath.reset()
                foldShadowPath.moveTo(w - f, 0f)
                foldShadowPath.lineTo(w - f - 2.dp.toPx(), f + 2.5.dp.toPx())
                foldShadowPath.lineTo(w, f + 1.5.dp.toPx())
                foldShadowPath.close()
                drawPath(
                    path = foldShadowPath,
                    color = colors.paperInkSecondary.copy(alpha = 0.22f)
                )

                foldFlapPath.reset()
                foldFlapPath.moveTo(w - f, 0f)
                foldFlapPath.lineTo(w - f, f)
                foldFlapPath.lineTo(w, f)
                foldFlapPath.close()
                drawPath(
                    path = foldFlapPath,
                    brush = Brush.linearGradient(
                        colors = listOf(colors.paperSheetEdgeHighlight, colors.paperSheetSecondary),
                        start = Offset(w - f, 0f),
                        end = Offset(w - f, f)
                    )
                )
                drawLine(
                    color = colors.paperSheetEdgeShadow.copy(alpha = if (colors.isDark) 0.35f else 0.16f),
                    start = Offset(w - f, f),
                    end = Offset(w, f),
                    strokeWidth = 0.8.dp.toPx()
                )
            }
    ) {
        PaperGrainOverlay()
        content()
    }
}
