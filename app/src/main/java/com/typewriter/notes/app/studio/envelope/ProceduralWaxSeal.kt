package com.typewriter.notes.app.studio.envelope

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders a physically shaded 3D melted organic wax seal with:
 * - Seeded smooth Bézier organic melted wax rim
 * - Soft contact shadow & warm subsurface edge glow
 * - Raised beveled inner ring & recessed circular dish with planar specular highlights
 * - Either up to 3 embossed characters OR one of the 10 procedural 3D Royal Emblems
 */
@Composable
fun ProceduralWaxSeal(
    sealStyle: WaxSealStyle,
    emblem: SealEmblem,
    initials: String,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier,
    seed: Int = 1957,
    lightAngleOffset: Float = 0f,
    isMiniSwatch: Boolean = false
) {
    val cleanInitials = remember(initials) { initials.trim().ifEmpty { "T" }.take(3).uppercase() }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawProceduralWaxSeal(
                sealStyle = sealStyle,
                emblem = emblem,
                seed = seed,
                lightAngleOffset = lightAngleOffset,
                isMiniSwatch = isMiniSwatch
            )
        }

        if (emblem == SealEmblem.NONE && !isMiniSwatch) {
            val len = cleanInitials.length
            val fontSizeSp = when (len) {
                1 -> 18.sp
                2 -> 14.sp
                else -> 11.sp
            }
            // Recessed embossed shadow + highlight + crest text inside the wax dish
            BasicText(
                text = cleanInitials,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSizeSp,
                    letterSpacing = if (len >= 3) 0.4.sp else 0.9.sp,
                    color = Color.Black.copy(alpha = 0.48f)
                ),
                modifier = Modifier.padding(start = 1.2.dp, top = 1.3.dp),
                maxLines = 1
            )
            BasicText(
                text = cleanInitials,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSizeSp,
                    letterSpacing = if (len >= 3) 0.4.sp else 0.9.sp,
                    color = Color.White.copy(alpha = 0.30f)
                ),
                modifier = Modifier.padding(end = 0.8.dp, bottom = 0.8.dp),
                maxLines = 1
            )
            BasicText(
                text = cleanInitials,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSizeSp,
                    letterSpacing = if (len >= 3) 0.4.sp else 0.9.sp,
                    color = sealStyle.emblemColor
                ),
                maxLines = 1
            )
        }
    }
}

fun DrawScope.drawProceduralWaxSeal(
    sealStyle: WaxSealStyle,
    emblem: SealEmblem,
    seed: Int = 1957,
    lightAngleOffset: Float = 0f,
    isMiniSwatch: Boolean = false
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val outerR = minOf(w, h) * 0.44f
    if (outerR <= 2f) return

    val meltedPath = buildOrganicMeltedWaxPath(cx, cy, outerR, seed)
    val lx = cx - outerR * (0.38f + sin(lightAngleOffset) * 0.14f)
    val ly = cy - outerR * (0.38f - cos(lightAngleOffset) * 0.10f)

    // 1. Soft ambient + crisp directional contact shadow beneath seal
    if (!isMiniSwatch) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent),
                center = Offset(cx + outerR * 0.08f, cy + outerR * 0.14f),
                radius = outerR * 1.32f
            ),
            radius = outerR * 1.32f,
            center = Offset(cx + outerR * 0.08f, cy + outerR * 0.14f)
        )
        translate(left = outerR * 0.06f, top = outerR * 0.10f) {
            drawPath(meltedPath, Color.Black.copy(alpha = 0.46f))
        }
    }

    // 2. Warm subsurface scattering edge halo
    drawPath(
        path = meltedPath,
        color = sealStyle.subsurfaceGlow.copy(alpha = if (isMiniSwatch) 0.20f else 0.34f),
        style = Stroke(width = (outerR * 0.12f).coerceAtLeast(1.5f))
    )

    // 3. Melted outer wax body with directional key-light shading
    drawPath(
        path = meltedPath,
        brush = Brush.radialGradient(
            0.00f to sealStyle.subsurfaceGlow.copy(alpha = 0.92f),
            0.35f to sealStyle.waxColor,
            0.84f to sealStyle.waxColor,
            1.00f to sealStyle.rimColor,
            center = Offset(lx, ly),
            radius = outerR * 1.45f
        )
    )

    // Soft outer rim bevel stroke
    drawPath(
        path = meltedPath,
        brush = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.34f), Color.Transparent, Color.Black.copy(alpha = 0.42f)),
            start = Offset(cx - outerR, cy - outerR),
            end = Offset(cx + outerR, cy + outerR)
        ),
        style = Stroke(width = (outerR * 0.065f).coerceAtLeast(1.2f))
    )

    // 4. Raised beveled inner ring + recessed circular dish
    val lipR = outerR * 0.72f
    val dishR = outerR * 0.63f

    // Raised lip shadow + body + top-left planar specular arc
    drawCircle(
        color = sealStyle.rimColor.copy(alpha = 0.78f),
        radius = lipR,
        center = Offset(cx + outerR * 0.02f, cy + outerR * 0.025f),
        style = Stroke(width = (outerR * 0.11f).coerceAtLeast(1.5f))
    )
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(sealStyle.subsurfaceGlow, sealStyle.waxColor, sealStyle.rimColor),
            start = Offset(cx - lipR, cy - lipR),
            end = Offset(cx + lipR, cy + lipR)
        ),
        radius = lipR,
        center = Offset(cx, cy),
        style = Stroke(width = (outerR * 0.10f).coerceAtLeast(1.4f))
    )
    drawArc(
        color = Color.White.copy(alpha = 0.38f),
        startAngle = 195f,
        sweepAngle = 105f,
        useCenter = false,
        topLeft = Offset(cx - lipR, cy - lipR),
        size = Size(lipR * 2f, lipR * 2f),
        style = Stroke(width = (outerR * 0.045f).coerceAtLeast(1f), cap = StrokeCap.Round)
    )

    // Concave recessed dish
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to sealStyle.rimColor.copy(alpha = 0.92f),
            0.65f to sealStyle.waxColor.copy(alpha = 0.94f),
            1.00f to sealStyle.rimColor,
            center = Offset(cx + outerR * 0.15f, cy + outerR * 0.15f),
            radius = dishR * 1.15f
        ),
        radius = dishR,
        center = Offset(cx, cy)
    )
    // Inner dish shadow crescent at top-left (recessed depth cue)
    drawArc(
        color = Color.Black.copy(alpha = 0.36f),
        startAngle = 185f,
        sweepAngle = 120f,
        useCenter = false,
        topLeft = Offset(cx - dishR * 0.95f, cy - dishR * 0.95f),
        size = Size(dishR * 1.90f, dishR * 1.90f),
        style = Stroke(width = (outerR * 0.055f).coerceAtLeast(1f), cap = StrokeCap.Round)
    )

    // 5. Planar specular gleam on outer wax puddle
    drawArc(
        color = Color.White.copy(alpha = 0.28f),
        startAngle = 205f,
        sweepAngle = 72f,
        useCenter = false,
        topLeft = Offset(cx - outerR * 0.88f, cy - outerR * 0.88f),
        size = Size(outerR * 1.76f, outerR * 1.76f),
        style = Stroke(width = (outerR * 0.04f).coerceAtLeast(1f), cap = StrokeCap.Round)
    )

    // 6. Embossed 3D Royal Emblem (if selected)
    if (emblem != SealEmblem.NONE) {
        val emblemR = dishR * 0.68f
        // Recessed shadow pass
        translate(left = emblemR * 0.05f, top = emblemR * 0.06f) {
            drawRoyalEmblem(emblem, cx, cy, emblemR, Color.Black.copy(alpha = 0.45f))
        }
        // Highlight bevel pass
        translate(left = -emblemR * 0.03f, top = -emblemR * 0.03f) {
            drawRoyalEmblem(emblem, cx, cy, emblemR, Color.White.copy(alpha = 0.28f))
        }
        // Main emblem pass
        drawRoyalEmblem(emblem, cx, cy, emblemR, sealStyle.emblemColor)
    }
}

private fun buildOrganicMeltedWaxPath(cx: Float, cy: Float, baseR: Float, seed: Int): Path {
    val pts = 32
    val phase1 = (seed % 97) * 0.1f
    val phase2 = ((seed / 7) % 89) * 0.13f
    val phase3 = ((seed / 13) % 73) * 0.17f

    fun radiusAt(angle: Float): Float {
        val w1 = sin(angle * 3f + phase1) * 0.065f
        val w2 = cos(angle * 5f + phase2) * 0.045f
        val w3 = sin(angle * 8f + phase3) * 0.026f
        return baseR * (1f + w1 + w2 + w3)
    }

    val xs = FloatArray(pts)
    val ys = FloatArray(pts)
    for (i in 0 until pts) {
        val a = (i.toFloat() / pts) * (PI.toFloat() * 2f)
        val r = radiusAt(a)
        xs[i] = cx + cos(a) * r
        ys[i] = cy + sin(a) * r
    }

    return Path().apply {
        val firstMidX = (xs[pts - 1] + xs[0]) * 0.5f
        val firstMidY = (ys[pts - 1] + ys[0]) * 0.5f
        moveTo(firstMidX, firstMidY)
        for (i in 0 until pts) {
            val next = (i + 1) % pts
            val midX = (xs[i] + xs[next]) * 0.5f
            val midY = (ys[i] + ys[next]) * 0.5f
            quadraticTo(xs[i], ys[i], midX, midY)
        }
        close()
    }
}

fun DrawScope.drawRoyalEmblem(
    emblem: SealEmblem,
    cx: Float,
    cy: Float,
    r: Float,
    color: Color
) {
    val stroke = Stroke(width = (r * 0.13f).coerceAtLeast(1.1f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val thinStroke = Stroke(width = (r * 0.09f).coerceAtLeast(0.9f), cap = StrokeCap.Round, join = StrokeJoin.Round)

    when (emblem) {
        SealEmblem.NONE -> Unit

        SealEmblem.HEART -> {
            val p = Path().apply {
                moveTo(cx, cy + r * 0.72f)
                cubicTo(cx - r * 1.05f, cy + r * 0.10f, cx - r * 0.92f, cy - r * 0.76f, cx, cy - r * 0.25f)
                cubicTo(cx + r * 0.92f, cy - r * 0.76f, cx + r * 1.05f, cy + r * 0.10f, cx, cy + r * 0.72f)
                close()
            }
            drawPath(p, color)
        }

        SealEmblem.ROSE -> {
            // Layered petals + stem & twin leaves
            drawCircle(color = color, radius = r * 0.20f, center = Offset(cx, cy - r * 0.22f))
            for (i in 0 until 5) {
                val a = i * 72f - 90f
                withTransform({ rotate(a, Offset(cx, cy - r * 0.22f)) }) {
                    drawArc(
                        color = color,
                        startAngle = -55f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(cx - r * 0.48f, cy - r * 0.70f),
                        size = Size(r * 0.96f, r * 0.96f),
                        style = stroke
                    )
                }
            }
            drawLine(color, Offset(cx, cy + r * 0.22f), Offset(cx, cy + r * 0.86f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            withTransform({ rotate(-36f, Offset(cx, cy + r * 0.56f)) }) {
                drawOval(color, Offset(cx - r * 0.44f, cy + r * 0.46f), Size(r * 0.42f, r * 0.20f))
            }
            withTransform({ rotate(36f, Offset(cx, cy + r * 0.56f)) }) {
                drawOval(color, Offset(cx + r * 0.02f, cy + r * 0.46f), Size(r * 0.42f, r * 0.20f))
            }
        }

        SealEmblem.ROYAL_BEE -> {
            // Wings
            withTransform({ rotate(-28f, Offset(cx - r * 0.12f, cy - r * 0.08f)) }) {
                drawOval(color, Offset(cx - r * 0.88f, cy - r * 0.42f), Size(r * 0.76f, r * 0.36f), style = thinStroke)
            }
            withTransform({ rotate(28f, Offset(cx + r * 0.12f, cy - r * 0.08f)) }) {
                drawOval(color, Offset(cx + r * 0.12f, cy - r * 0.42f), Size(r * 0.76f, r * 0.36f), style = thinStroke)
            }
            // Body: head, thorax, abdomen
            drawCircle(color, radius = r * 0.16f, center = Offset(cx, cy - r * 0.46f))
            drawCircle(color, radius = r * 0.22f, center = Offset(cx, cy - r * 0.12f))
            drawOval(color, Offset(cx - r * 0.24f, cy + r * 0.08f), Size(r * 0.48f, r * 0.68f))
            // Antennae
            drawLine(color, Offset(cx - r * 0.07f, cy - r * 0.58f), Offset(cx - r * 0.26f, cy - r * 0.82f), strokeWidth = thinStroke.width, cap = StrokeCap.Round)
            drawLine(color, Offset(cx + r * 0.07f, cy - r * 0.58f), Offset(cx + r * 0.26f, cy - r * 0.82f), strokeWidth = thinStroke.width, cap = StrokeCap.Round)
        }

        SealEmblem.SUN_MOON -> {
            // Crescent moon on left + radiant sun burst on right
            val moon = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(cx - r * 0.72f, cy - r * 0.62f, cx + r * 0.18f, cy + r * 0.62f))
            }
            val moonCut = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(cx - r * 0.42f, cy - r * 0.54f, cx + r * 0.34f, cy + r * 0.54f))
            }
            val crescent = Path().apply {
                op(moon, moonCut, androidx.compose.ui.graphics.PathOperation.Difference)
            }
            drawPath(crescent, color)

            val sunX = cx + r * 0.34f
            val sunY = cy - r * 0.04f
            drawCircle(color, radius = r * 0.24f, center = Offset(sunX, sunY))
            for (i in 0 until 8) {
                val a = i * (PI.toFloat() / 4f)
                drawLine(
                    color = color,
                    start = Offset(sunX + cos(a) * r * 0.34f, sunY + sin(a) * r * 0.34f),
                    end = Offset(sunX + cos(a) * r * 0.48f, sunY + sin(a) * r * 0.48f),
                    strokeWidth = thinStroke.width,
                    cap = StrokeCap.Round
                )
            }
        }

        SealEmblem.OLIVE_WREATH -> {
            // Symmetrical left & right curved laurel arcs with paired leaves
            drawArc(
                color = color,
                startAngle = 110f,
                sweepAngle = 145f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.78f, cy - r * 0.78f),
                size = Size(r * 1.56f, r * 1.56f),
                style = thinStroke
            )
            drawArc(
                color = color,
                startAngle = -75f,
                sweepAngle = 145f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.78f, cy - r * 0.78f),
                size = Size(r * 1.56f, r * 1.56f),
                style = thinStroke
            )
            for (i in 0 until 5) {
                val deg = 135f + i * 26f
                val rad = deg * (PI.toFloat() / 180f)
                val lx = cx + cos(rad) * r * 0.72f
                val ly = cy + sin(rad) * r * 0.72f
                withTransform({ rotate(deg + 45f, Offset(lx, ly)) }) {
                    drawOval(color, Offset(lx - r * 0.18f, ly - r * 0.08f), Size(r * 0.36f, r * 0.16f))
                }
                val rx = cx - cos(rad) * r * 0.72f
                withTransform({ rotate(-(deg + 45f), Offset(rx, ly)) }) {
                    drawOval(color, Offset(rx - r * 0.18f, ly - r * 0.08f), Size(r * 0.36f, r * 0.16f))
                }
            }
        }

        SealEmblem.SATURN -> {
            drawCircle(color, radius = r * 0.38f, center = Offset(cx, cy))
            withTransform({ rotate(-24f, Offset(cx, cy)) }) {
                drawOval(
                    color = color,
                    topLeft = Offset(cx - r * 0.92f, cy - r * 0.24f),
                    size = Size(r * 1.84f, r * 0.48f),
                    style = stroke
                )
            }
            drawCircle(color, radius = r * 0.06f, center = Offset(cx - r * 0.65f, cy - r * 0.56f))
            drawCircle(color, radius = r * 0.05f, center = Offset(cx + r * 0.66f, cy + r * 0.52f))
        }

        SealEmblem.BUTTERFLY -> {
            // Body
            drawLine(color, Offset(cx, cy - r * 0.48f), Offset(cx, cy + r * 0.54f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(color, Offset(cx, cy - r * 0.44f), Offset(cx - r * 0.24f, cy - r * 0.78f), strokeWidth = thinStroke.width, cap = StrokeCap.Round)
            drawLine(color, Offset(cx, cy - r * 0.44f), Offset(cx + r * 0.24f, cy - r * 0.78f), strokeWidth = thinStroke.width, cap = StrokeCap.Round)
            // Upper & lower wings
            for (side in listOf(-1f, 1f)) {
                val upper = Path().apply {
                    moveTo(cx, cy - r * 0.14f)
                    cubicTo(cx + side * r * 0.78f, cy - r * 0.85f, cx + side * r * 1.02f, cy - r * 0.02f, cx + side * r * 0.10f, cy + r * 0.10f)
                    close()
                }
                val lower = Path().apply {
                    moveTo(cx, cy + r * 0.06f)
                    cubicTo(cx + side * r * 0.78f, cy + r * 0.14f, cx + side * r * 0.62f, cy + r * 0.86f, cx, cy + r * 0.40f)
                    close()
                }
                drawPath(upper, color)
                drawPath(lower, color)
            }
        }

        SealEmblem.LILY -> {
            // Fleur-de-lis / stylized triple-petal lily
            val centerPetal = Path().apply {
                moveTo(cx, cy - r * 0.86f)
                cubicTo(cx + r * 0.34f, cy - r * 0.34f, cx + r * 0.24f, cy + r * 0.22f, cx, cy + r * 0.44f)
                cubicTo(cx - r * 0.24f, cy + r * 0.22f, cx - r * 0.34f, cy - r * 0.34f, cx, cy - r * 0.86f)
                close()
            }
            drawPath(centerPetal, color)
            for (side in listOf(-1f, 1f)) {
                val sidePetal = Path().apply {
                    moveTo(cx, cy + r * 0.34f)
                    cubicTo(cx + side * r * 0.30f, cy - r * 0.42f, cx + side * r * 0.94f, cy - r * 0.28f, cx + side * r * 0.68f, cy + r * 0.26f)
                    cubicTo(cx + side * r * 0.50f, cy + r * 0.44f, cx + side * r * 0.18f, cy + r * 0.36f, cx, cy + r * 0.34f)
                    close()
                }
                drawPath(sidePetal, color)
            }
            drawLine(color, Offset(cx - r * 0.42f, cy + r * 0.36f), Offset(cx + r * 0.42f, cy + r * 0.36f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(color, Offset(cx, cy + r * 0.36f), Offset(cx, cy + r * 0.78f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        }

        SealEmblem.ROYAL_CROWN -> {
            val crown = Path().apply {
                moveTo(cx - r * 0.72f, cy + r * 0.46f)
                lineTo(cx - r * 0.82f, cy - r * 0.30f)
                lineTo(cx - r * 0.36f, cy + r * 0.04f)
                lineTo(cx, cy - r * 0.58f)
                lineTo(cx + r * 0.36f, cy + r * 0.04f)
                lineTo(cx + r * 0.82f, cy - r * 0.30f)
                lineTo(cx + r * 0.72f, cy + r * 0.46f)
                close()
            }
            drawPath(crown, color)
            drawCircle(color, radius = r * 0.10f, center = Offset(cx, cy - r * 0.68f))
            drawCircle(color, radius = r * 0.08f, center = Offset(cx - r * 0.82f, cy - r * 0.38f))
            drawCircle(color, radius = r * 0.08f, center = Offset(cx + r * 0.82f, cy - r * 0.38f))
            drawLine(color, Offset(cx - r * 0.72f, cy + r * 0.62f), Offset(cx + r * 0.72f, cy + r * 0.62f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        }

        SealEmblem.COMPASS_STAR -> {
            val star = Path().apply {
                for (i in 0 until 16) {
                    val a = i * (PI.toFloat() / 8f) - PI.toFloat() * 0.5f
                    val dist = when {
                        i % 4 == 0 -> r * 0.88f
                        i % 2 == 0 -> r * 0.54f
                        else -> r * 0.22f
                    }
                    val px = cx + cos(a) * dist
                    val py = cy + sin(a) * dist
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(star, color)
        }
    }
}
