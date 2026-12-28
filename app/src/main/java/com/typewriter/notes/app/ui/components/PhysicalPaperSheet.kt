package com.typewriter.notes.app.ui.components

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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.typewriter.notes.app.studio.paper.PaperStyle
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Narrow receipt-style vintage paper strip silhouette:
 * gently serrated top paper edge, gravity-curled top roll deformation when tall, small clipped
 * upper-right dog-ear fold corner, subtle imperfect side edges, and flat lower feed boundary
 * entering the platen roller.
 */
fun vintagePaperShape(
    topCornerPx: Float,
    bottomCornerPx: Float,
    deckleAmplitudePx: Float,
    foldSizePx: Float = 0f,
    curlAmount: Float = 0f,
    curlSagDipPx: Float = 0f,
    curlSideInsetPx: Float = 0f
): GenericShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val c = curlAmount.coerceIn(0f, 1f)
    val dip = (curlSagDipPx * c).coerceIn(0f, h * 0.14f)
    val sideInset = (curlSideInsetPx * c).coerceIn(0f, w * 0.08f)
    val rTop = topCornerPx.coerceAtMost(minOf(w, h) * 0.16f)
    val rBot = bottomCornerPx.coerceAtMost(minOf(w, h) * 0.08f)
    val fold = foldSizePx.coerceIn(0f, minOf(w, h) * 0.12f)
    val amp = deckleAmplitudePx

    val topLeftX = sideInset
    val topRightX = (w - sideInset).coerceAtLeast(topLeftX + rTop * 2f + fold + 4f)
    val cornerDipY = dip * 0.48f
    val centerArchDipY = dip

    moveTo(topLeftX + rTop, cornerDipY)

    // Subtle receipt-style torn/serrated top paper edge curving downward under gravity curl
    val topSteps = 18
    val topEnd = if (fold > 2f) (topRightX - fold) else (topRightX - rTop)
    val topSpan = (topEnd - (topLeftX + rTop)).coerceAtLeast(1f)
    for (i in 1..topSteps) {
        val t = i / topSteps.toFloat()
        val x = topLeftX + rTop + t * topSpan
        val tear = sin(t * 28f) * (amp * 0.42f) + sin(t * Math.PI.toFloat()) * (amp * 0.35f)
        val archDip = cornerDipY + sin(t * Math.PI.toFloat()) * (centerArchDipY - cornerDipY)
        val y = (tear + archDip).coerceAtLeast(0f)
        lineTo(x, y)
    }

    if (fold > 2f) {
        lineTo(topRightX - fold, cornerDipY)
        lineTo(topRightX, cornerDipY + fold)
    } else {
        quadraticTo(topRightX, cornerDipY, topRightX, cornerDipY + rTop)
    }

    // Right edge: curves outward smoothly from curled top corner down to flat lower typing zone
    val rightStartY = (if (fold > 2f) fold else rTop) + cornerDipY
    val sideSteps = 18
    val rightSpan = (h - rightStartY - rBot).coerceAtLeast(1f)
    for (i in 1..sideSteps) {
        val t = i / sideSteps.toFloat()
        val curlTaper = (1f - t).let { rem ->
            // Upper 45% tapers gently inward as top curls forward; bottom 55% stays completely straight
            val upper = ((rem - 0.55f) / 0.45f).coerceIn(0f, 1f)
            sideInset * upper * upper
        }
        val x = w - curlTaper - (sin(t * 8.4f) * 0.5f + 0.5f) * amp
        val y = rightStartY + t * rightSpan
        lineTo(x, y)
    }

    // Lower-right corner entering platen
    quadraticTo(w, h, w - rBot, h)

    // Bottom platen entry edge (always flat & straight)
    lineTo(rBot, h)

    // Lower-left corner entering platen
    quadraticTo(0f, h, 0f, h - rBot)

    // Left edge: flat on bottom 55%, gently curving inward at top under gravity curl
    val leftStartY = cornerDipY + rTop
    val leftSpan = (h - leftStartY - rBot).coerceAtLeast(1f)
    for (i in sideSteps - 1 downTo 1) {
        val t = i / sideSteps.toFloat()
        val curlTaper = (1f - t).let { rem ->
            val upper = ((rem - 0.55f) / 0.45f).coerceIn(0f, 1f)
            sideInset * upper * upper
        }
        val x = curlTaper + (sin(t * 7.1f + 1.4f) * 0.5f + 0.5f) * amp
        val y = leftStartY + t * leftSpan
        lineTo(x, y)
    }

    // Softly curved upper-left corner
    lineTo(topLeftX, leftStartY)
    quadraticTo(topLeftX, cornerDipY, topLeftX + rTop, cornerDipY)
    close()
}

/**
 * Bottom-up emerging receipt-style physical paper strip featuring:
 * - Compact emergence out of the cylindrical platen roller slot, growing taller line by line
 * - Real horizontal carriage shift synchronized with platen roller & metal axle rod
 * - Gravity-driven weighted roll/curl deformation and gentle forward/downward fall once past ~60% height
 * - Dim unlit surface contrast illuminated by the crisp triangular carriage torch cone
 * - Deterministic paper fibers/specks & small folded top-right dog-ear corner
 */
@Composable
fun PhysicalPaperSheet(
    modifier: Modifier = Modifier,
    carriageOffsetXProvider: () -> Float = { 0f },
    paperFeedOffsetProvider: () -> Float = { 0f },
    paperGravityDroopProvider: () -> Float = { 0f },
    topOverhangFractionProvider: () -> Float = { 0f },
    hasTopScrollSegmentProvider: () -> Boolean = { false },
    scrollOffsetPxProvider: () -> Float = { 0f },
    paperStyle: PaperStyle? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = TypecraftTheme.colors
    val resolvedStyle = paperStyle ?: PaperStyleRegistry.defaultForPalette(colors)
    val density = LocalDensity.current
    val topCornerPx = with(density) { 14.dp.toPx() }
    val bottomCornerPx = with(density) { 3.dp.toPx() }
    val deckleAmpPx = with(density) { resolvedStyle.deckleAmplitudeDp.dp.toPx() }
    val foldSizePx = with(density) { 16.dp.toPx() }
    val curlSagDipPx = with(density) { 28.dp.toPx() }
    val curlSideInsetPx = with(density) { 12.dp.toPx() }

    val foldShadowPath = remember { Path() }
    val foldFlapPath = remember { Path() }
    val curlRollPath = remember { Path() }
    val hasTopFoldSegment by remember(hasTopScrollSegmentProvider) {
        derivedStateOf { hasTopScrollSegmentProvider() }
    }
    val showTopRightCornerFold by remember(scrollOffsetPxProvider, topOverhangFractionProvider) {
        derivedStateOf {
            scrollOffsetPxProvider() <= 1f && topOverhangFractionProvider() <= 0.08f
        }
    }
    val foldVisibility by animateFloatAsState(
        targetValue = if (showTopRightCornerFold) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "topRightFoldVisibility"
    )
    val effectiveFoldPx = ((foldSizePx * foldVisibility * 4f).roundToInt() / 4f)
        .let { if (it < 2.2f) 0f else it }

    val targetCurlAmount by remember(topOverhangFractionProvider, hasTopScrollSegmentProvider) {
        derivedStateOf {
            val overhang = topOverhangFractionProvider().coerceIn(0f, 1f)
            maxOf(overhang, if (hasTopFoldSegment) 0.42f else 0f)
        }
    }
    val curlProgress by animateFloatAsState(
        targetValue = targetCurlAmount,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "paperCurlDepth"
    )
    // Quantize shape curl in 0.025 increments so outline updates smoothly without per-frame allocations
    val quantizedCurl = (curlProgress * 40f).roundToInt() / 40f

    val paperShape = remember(
        topCornerPx,
        bottomCornerPx,
        deckleAmpPx,
        effectiveFoldPx,
        quantizedCurl,
        curlSagDipPx,
        curlSideInsetPx
    ) {
        vintagePaperShape(
            topCornerPx = topCornerPx,
            bottomCornerPx = bottomCornerPx,
            deckleAmplitudePx = deckleAmpPx,
            foldSizePx = effectiveFoldPx,
            curlAmount = quantizedCurl,
            curlSagDipPx = curlSagDipPx,
            curlSideInsetPx = curlSideInsetPx
        )
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                val overhang = topOverhangFractionProvider().coerceIn(0f, 1f)
                val droop = paperGravityDroopProvider()
                transformOrigin = TransformOrigin(0.5f, 1.0f)
                translationX = carriageOffsetXProvider()
                translationY = paperFeedOffsetProvider() +
                    droop * (0.34f + overhang * 0.66f) +
                    overhang * 9.dp.toPx()
                // Gravity-weighted forward curl & lean anchored at platen so bottom line stays flat
                rotationZ = (droop * 0.045f * overhang).coerceIn(-1.2f, 1.2f)
                rotationX = -overhang * 11.5f
                cameraDistance = 13.5f * density.density
            }
            // Soft outer studio drop shadow & paper sheet thickness
            .drawBehind {
                val shadowSpread = 14.dp.toPx()
                val dropOffset = 6.dp.toPx()
                val corner = CornerRadius(topCornerPx, topCornerPx)

                drawRoundRect(
                    color = colors.paperSheetEdgeShadow.copy(
                        alpha = if (colors.isDark) 0.62f else 0.24f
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
                        alpha = if (colors.isDark) 0.78f else 0.36f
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
                    colors = listOf(resolvedStyle.paperPrimary, resolvedStyle.paperSecondary)
                )
            )
            .drawWithCache {
                val w = size.width
                val h = size.height

                val leftEdgeSheen = Brush.horizontalGradient(
                    colors = listOf(resolvedStyle.edgeHighlight, Color.Transparent),
                    startX = 0f,
                    endX = 5.dp.toPx().coerceAtMost(w * 0.08f)
                )
                val rightEdgeShadow = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, resolvedStyle.edgeShadow.copy(alpha = if (colors.isDark) 0.30f else 0.14f)),
                    startX = (w - 7.dp.toPx()).coerceAtLeast(0f),
                    endX = w
                )
                val edgeAgeVignette = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Transparent,
                        resolvedStyle.edgeShadow.copy(alpha = if (colors.isDark) 0.40f else 0.15f)
                    ),
                    center = Offset(w * 0.5f, h * 0.55f),
                    radius = maxOf(w, h) * 0.78f
                )
                val topThicknessLine = Path().apply {
                    moveTo(topCornerPx, 0.8f)
                    lineTo((w - foldSizePx).coerceAtLeast(topCornerPx), 0.8f)
                }
                val ruledStepPx = resolvedStyle.ruledLineSpacingDp.dp.toPx().coerceAtLeast(16f)
                val ruledInsetPx = 18.dp.toPx().coerceAtMost(w * 0.14f)
                val ruledLinesPath = Path().apply {
                    if (resolvedStyle.ruledLinesEnabled) {
                        var ly = 28.dp.toPx()
                        val endLimit = (h - 14.dp.toPx()).coerceAtLeast(ly)
                        while (ly < endLimit) {
                            moveTo(ruledInsetPx, ly)
                            lineTo((w - ruledInsetPx).coerceAtLeast(ruledInsetPx), ly)
                            ly += ruledStepPx
                        }
                    }
                }
                val ruledColor = resolvedStyle.ruledLineColor

                onDrawBehind {
                    drawRect(brush = leftEdgeSheen)
                    drawRect(brush = rightEdgeShadow)
                    drawRect(brush = edgeAgeVignette)
                    if (resolvedStyle.ruledLinesEnabled) {
                        drawPath(
                            path = ruledLinesPath,
                            color = ruledColor,
                            style = Stroke(width = 0.65.dp.toPx())
                        )
                    }
                    drawPath(
                        path = topThicknessLine,
                        color = resolvedStyle.edgeHighlight,
                        style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            // Top gravity-curl shadow roll, bezier roll-over crest & folded corner flap
            .drawWithContent {
                drawContent()

                val w = size.width
                val h = size.height
                val overhang = topOverhangFractionProvider().coerceIn(0f, 1f)
                val curlDepthFactor = maxOf(curlProgress, overhang)
                val c = curlDepthFactor.coerceIn(0f, 1f)
                val dip = (curlSagDipPx * c).coerceIn(0f, h * 0.16f)
                val sideInset = (curlSideInsetPx * c).coerceIn(0f, w * 0.08f)
                val cornerDipY = dip * 0.48f
                val curlHeight = (22.dp.toPx() + 52.dp.toPx() * curlDepthFactor).coerceAtMost(h * 0.42f)
                val curlAlpha = (0.12f + 0.44f * curlDepthFactor).coerceIn(0f, 0.58f)

                // Curved bezier roll-over shadow band following the sagging top edge
                val rollTopRightX = (w - sideInset).coerceAtLeast(sideInset + 24f)
                curlRollPath.reset()
                curlRollPath.moveTo(sideInset, cornerDipY)
                curlRollPath.quadraticTo(w * 0.5f, dip * 1.18f, rollTopRightX, cornerDipY)
                curlRollPath.lineTo(w, curlHeight)
                curlRollPath.quadraticTo(w * 0.5f, curlHeight + dip * 0.60f, 0f, curlHeight)
                curlRollPath.close()

                drawPath(
                    path = curlRollPath,
                    brush = Brush.verticalGradient(
                        0.0f to colors.paperInkSecondary.copy(alpha = curlAlpha),
                        0.28f to colors.paperSheetEdgeHighlight.copy(alpha = 0.18f + 0.22f * curlDepthFactor),
                        0.60f to colors.paperInkSecondary.copy(alpha = curlAlpha * 0.46f),
                        1.0f to Color.Transparent,
                        startY = cornerDipY,
                        endY = curlHeight + dip * 0.60f
                    )
                )

                // Hide folded top-right dog-ear corner naturally once scrolled or overhanging
                if (effectiveFoldPx > 2f) {
                    val f = effectiveFoldPx.coerceIn(4f, minOf(w, h) * 0.12f)
                    val cornerRight = rollTopRightX
                    foldShadowPath.reset()
                    foldShadowPath.moveTo(cornerRight - f, cornerDipY)
                    foldShadowPath.lineTo(cornerRight - f - 2.dp.toPx(), cornerDipY + f + 2.5.dp.toPx())
                    foldShadowPath.lineTo(cornerRight, cornerDipY + f + 1.5.dp.toPx())
                    foldShadowPath.close()
                    drawPath(
                        path = foldShadowPath,
                        color = colors.paperInkSecondary.copy(alpha = 0.28f * foldVisibility)
                    )

                    foldFlapPath.reset()
                    foldFlapPath.moveTo(cornerRight - f, cornerDipY)
                    foldFlapPath.lineTo(cornerRight - f, cornerDipY + f)
                    foldFlapPath.lineTo(cornerRight, cornerDipY + f)
                    foldFlapPath.close()
                    drawPath(
                        path = foldFlapPath,
                        brush = Brush.linearGradient(
                            colors = listOf(colors.paperSheetEdgeHighlight, colors.paperSheetSecondary),
                            start = Offset(cornerRight - f, cornerDipY),
                            end = Offset(cornerRight - f, cornerDipY + f)
                        )
                    )
                    drawLine(
                        color = colors.paperInkSecondary.copy(alpha = 0.24f * foldVisibility),
                        start = Offset(cornerRight - f, cornerDipY + f),
                        end = Offset(cornerRight, cornerDipY + f),
                        strokeWidth = 0.8.dp.toPx()
                    )
                }
            }
    ) {
        PaperGrainOverlay(
            grainColor = resolvedStyle.grainColor,
            grainAlpha = resolvedStyle.grainAlpha
        )
        content()
    }
}
