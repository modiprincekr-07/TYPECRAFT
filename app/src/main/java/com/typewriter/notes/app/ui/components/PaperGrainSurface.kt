package com.typewriter.notes.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class GrainSpeck(
    val xFraction: Float,
    val yFraction: Float,
    val radiusPx: Float,
    val alphaWeight: Float
)

private data class PaperFiber(
    val xFraction: Float,
    val yFraction: Float,
    val lengthPx: Float,
    val angleRad: Float,
    val bendPx: Float,
    val alphaWeight: Float
)

/**
 * Deterministic procedural texture overlay producing organic cellulose paper fibers and micro-grain
 * without bitmap assets or per-frame allocations.
 */
@Composable
fun PaperGrainOverlay(
    modifier: Modifier = Modifier,
    grainColor: Color = TypecraftTheme.colors.paperGrainColor,
    grainAlpha: Float = TypecraftTheme.colors.paperGrainAlpha,
    seed: Int = 1957
) {
    val (specks, fibers) = remember(seed) {
        val rng = Random(seed)
        val generatedSpecks = List(540) {
            GrainSpeck(
                xFraction = rng.nextFloat(),
                yFraction = rng.nextFloat(),
                radiusPx = 0.6f + rng.nextFloat() * 1.15f,
                alphaWeight = 0.35f + rng.nextFloat() * 0.65f
            )
        }
        val generatedFibers = List(96) {
            PaperFiber(
                xFraction = rng.nextFloat(),
                yFraction = rng.nextFloat(),
                lengthPx = 10f + rng.nextFloat() * 22f,
                angleRad = rng.nextFloat() * (Math.PI.toFloat() * 2f),
                bendPx = (rng.nextFloat() - 0.5f) * 8f,
                alphaWeight = 0.25f + rng.nextFloat() * 0.55f
            )
        }
        generatedSpecks to generatedFibers
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val width = size.width
                val height = size.height
                val fiberPaths = fibers.map { fiber ->
                    val startX = fiber.xFraction * width
                    val startY = fiber.yFraction * height
                    val endX = startX + cos(fiber.angleRad) * fiber.lengthPx
                    val endY = startY + sin(fiber.angleRad) * fiber.lengthPx
                    val ctrlX = (startX + endX) * 0.5f - sin(fiber.angleRad) * fiber.bendPx
                    val ctrlY = (startY + endY) * 0.5f + cos(fiber.angleRad) * fiber.bendPx
                    Path().apply {
                        moveTo(startX, startY)
                        quadraticTo(ctrlX, ctrlY, endX, endY)
                    } to fiber.alphaWeight
                }

                val fiberStroke = Stroke(width = 0.85f, cap = StrokeCap.Round)

                onDrawBehind {
                    for (speck in specks) {
                        drawCircle(
                            color = grainColor.copy(alpha = (grainAlpha * speck.alphaWeight).coerceIn(0f, 1f)),
                            radius = speck.radiusPx,
                            center = Offset(speck.xFraction * width, speck.yFraction * height)
                        )
                    }
                    for ((path, weight) in fiberPaths) {
                        drawPath(
                            path = path,
                            color = grainColor.copy(alpha = (grainAlpha * 0.72f * weight).coerceIn(0f, 1f)),
                            style = fiberStroke
                        )
                    }
                }
            }
    ) {
        // Drawing handled in drawWithCache
    }
}

/**
 * Full-bleed atmospheric surface pairing smooth theme-animated background gradients,
 * directional/tungsten lighting falloff, and procedural paper grain.
 */
@Composable
fun TypecraftAtmosphereSurface(
    modifier: Modifier = Modifier,
    spotlightOrigin: Offset = Offset(0.5f, 0.38f),
    content: @Composable BoxScope.() -> Unit
) {
    val colors = TypecraftTheme.colors

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.backgroundPrimary, colors.backgroundSecondary)
                )
            )
            .drawWithCache {
                val center = Offset(
                    x = size.width * spotlightOrigin.x,
                    y = size.height * spotlightOrigin.y
                )
                val radius = size.maxDimension * 0.72f
                val spotlightBrush = Brush.radialGradient(
                    colors = listOf(
                        colors.spotlightCore.copy(alpha = colors.spotlightAmbientAlpha),
                        colors.spotlightMid.copy(alpha = colors.spotlightAmbientAlpha * 0.45f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                )
                val edgeVignette = if (colors.isDark) {
                    Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f)),
                        center = Offset(size.width * 0.5f, size.height * 0.45f),
                        radius = size.maxDimension * 0.85f
                    )
                } else {
                    Brush.radialGradient(
                        colors = listOf(Color.Transparent, colors.railMetalShadow.copy(alpha = 0.14f)),
                        center = Offset(size.width * 0.5f, size.height * 0.45f),
                        radius = size.maxDimension * 0.85f
                    )
                }

                onDrawBehind {
                    drawRect(brush = spotlightBrush)
                    drawRect(brush = edgeVignette)
                }
            }
    ) {
        PaperGrainOverlay()
        content()
    }
}
