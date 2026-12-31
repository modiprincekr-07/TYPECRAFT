package com.typewriter.notes.app.studio.envelope

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typewriter.notes.app.studio.render.PaperSurfaceRenderer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Safely decodes and downsamples a gallery image URI into a lightweight in-memory [ImageBitmap]
 * (max 256px) for the Custom Stamp Maker without retaining heavy raw bitmaps.
 */
fun decodeDownsampledStampBitmap(context: Context, uri: Uri, maxDimPx: Int = 256): ImageBitmap? {
    return runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
        val rawW = opts.outWidth
        val rawH = opts.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sample = 1
        while (rawW / sample > maxDimPx * 2 || rawH / sample > maxDimPx * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val scale = (maxDimPx.toFloat() / maxOf(decoded.width, decoded.height)).coerceAtMost(1f)
        val finalBmp = if (scale < 0.99f) {
            val w = (decoded.width * scale).roundToInt().coerceAtLeast(32)
            val h = (decoded.height * scale).roundToInt().coerceAtLeast(32)
            Bitmap.createScaledBitmap(decoded, w, h, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }
        finalBmp.asImageBitmap()
    }.getOrNull()
}

/**
 * Renders a scalloped perforated postage stamp purely in code (6 built-in motifs or Custom Stamp).
 */
@Composable
fun ProceduralPostageStamp(
    stampStyle: EnvelopeStampStyle,
    customStamp: CustomStampSpec,
    customBitmap: ImageBitmap?,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier,
    compactText: Boolean = false
) {
    if (stampStyle == EnvelopeStampStyle.NONE) return

    val stampShape = remember {
        androidx.compose.foundation.shape.GenericShape { size, _ ->
            val r = (minOf(size.width, size.height) * 0.055f).coerceIn(1.8f, 5.5f)
            addPath(
                PaperSurfaceRenderer.buildStampPerimeterPath(
                    w = size.width,
                    h = size.height,
                    notchRadiusPx = r,
                    notchPitchPx = r * 2.8f,
                    flatBottomEdge = false
                )
            )
        }
    }

    val isCustom = stampStyle == EnvelopeStampStyle.CUSTOM
    val inkColor = if (isCustom) Color(customStamp.inkColorArgb) else stampStyle.inkTint
    val accentColor = if (isCustom) Color(customStamp.inkColorArgb).copy(alpha = 0.72f) else stampStyle.accentTint
    val paperBg = stampStyle.paperTint

    Box(
        modifier = modifier
            .clip(stampShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 4f || h <= 4f) return@Canvas

            // Stamp paper base & aged tooth
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(paperBg, paperBg.copy(alpha = 0.90f))
                )
            )

            // Outer printed stamp border frame
            val frameInset = minOf(w, h) * 0.11f
            val innerRectW = (w - frameInset * 2f).coerceAtLeast(4f)
            val innerRectH = (h - frameInset * 2f).coerceAtLeast(4f)

            drawRect(
                color = accentColor.copy(alpha = 0.78f),
                topLeft = Offset(frameInset, frameInset),
                size = Size(innerRectW, innerRectH),
                style = Stroke(width = (minOf(w, h) * 0.022f).coerceAtLeast(0.8f))
            )

            val artPad = frameInset + minOf(w, h) * 0.05f
            val artW = (w - artPad * 2f).coerceAtLeast(4f)
            val artH = (h - artPad * 2f).coerceAtLeast(4f)

            if (isCustom && customBitmap != null) {
                val imgTop = artPad + artH * 0.16f
                val imgH = (artH * 0.68f).coerceAtLeast(4f)
                val imgPath = Path().apply {
                    addRect(androidx.compose.ui.geometry.Rect(artPad, imgTop, artPad + artW, imgTop + imgH))
                }
                clipPath(imgPath) {
                    val bmpW = customBitmap.width.toFloat()
                    val bmpH = customBitmap.height.toFloat()
                    val scale = maxOf(artW / bmpW, imgH / bmpH)
                    val drawW = (bmpW * scale).roundToInt()
                    val drawH = (bmpH * scale).roundToInt()
                    val dx = (artPad + (artW - drawW) * 0.5f).roundToInt()
                    val dy = (imgTop + (imgH - drawH) * 0.5f).roundToInt()
                    drawImage(
                        image = customBitmap,
                        dstOffset = IntOffset(dx, dy),
                        dstSize = IntSize(drawW, drawH)
                    )
                    if (customStamp.vintageGrain) {
                        drawRect(
                            color = Color(0xFF8B6B42).copy(alpha = 0.20f),
                            topLeft = Offset(artPad, imgTop),
                            size = Size(artW, imgH)
                        )
                    }
                }
            } else {
                drawBuiltInStampMotif(
                    stampStyle = stampStyle,
                    left = artPad,
                    top = artPad,
                    width = artW,
                    height = artH,
                    accent = accentColor,
                    ink = inkColor
                )
            }

            // Optional vintage ink-grain speckle pass
            if (!isCustom || customStamp.vintageGrain) {
                val rng = Random(stampStyle.ordinal * 313 + 77)
                val grainAlpha = if (isCustom) 0.11f else 0.08f
                for (i in 0 until 42) {
                    drawCircle(
                        color = inkColor.copy(alpha = grainAlpha * (0.4f + rng.nextFloat() * 0.6f)),
                        radius = 0.6f + rng.nextFloat() * 0.8f,
                        center = Offset(rng.nextFloat() * w, rng.nextFloat() * h)
                    )
                }
            }
        }

        // Crisp typographic stamp labels
        val topLabel = when {
            isCustom -> customStamp.topText.uppercase()
            stampStyle == EnvelopeStampStyle.BLANK_CREAM -> ""
            stampStyle == EnvelopeStampStyle.MIDNIGHT_AIRMAIL -> "AIR MAIL"
            stampStyle == EnvelopeStampStyle.CITY_VINTAGE -> "BOMBAY"
            else -> "POSTAGE"
        }
        val bottomLabel = when {
            isCustom -> listOf(customStamp.bottomText.trim(), customStamp.yearText.trim())
                .filter { it.isNotEmpty() }
                .joinToString(" · ")
                .uppercase()
            stampStyle == EnvelopeStampStyle.BLANK_CREAM -> ""
            stampStyle == EnvelopeStampStyle.CITY_VINTAGE -> "INDIA · 1957"
            else -> "TYPECRAFT"
        }
        val valueLabel = when {
            isCustom -> customStamp.valueText.trim()
            stampStyle == EnvelopeStampStyle.BLANK_CREAM -> ""
            stampStyle == EnvelopeStampStyle.CITY_VINTAGE -> "25P"
            stampStyle == EnvelopeStampStyle.KRAFT_POSTAGE -> "5¢"
            else -> "10"
        }

        val labelSp = if (compactText) 4.6.sp else 6.4.sp
        val valueSp = if (compactText) 5.5.sp else 7.8.sp

        if (topLabel.isNotEmpty()) {
            BasicText(
                text = topLabel,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = labelSp,
                    letterSpacing = 0.5.sp,
                    color = inkColor,
                    textAlign = TextAlign.Center
                ),
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (compactText) 3.dp else 5.dp, start = 4.dp, end = 4.dp)
            )
        }
        if (valueLabel.isNotEmpty()) {
            BasicText(
                text = valueLabel,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = valueSp,
                    color = inkColor,
                    background = paperBg.copy(alpha = 0.72f)
                ),
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = if (compactText) 4.dp else 7.dp, bottom = if (compactText) 8.dp else 12.dp)
            )
        }
        if (bottomLabel.isNotEmpty()) {
            BasicText(
                text = bottomLabel,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = labelSp,
                    letterSpacing = 0.3.sp,
                    color = inkColor,
                    textAlign = TextAlign.Center
                ),
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (compactText) 3.dp else 5.dp, start = 4.dp, end = 4.dp)
            )
        }
    }
}

private fun DrawScope.drawBuiltInStampMotif(
    stampStyle: EnvelopeStampStyle,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    accent: Color,
    ink: Color
) {
    val cx = left + width * 0.5f
    val cy = top + height * 0.52f
    val r = minOf(width, height) * 0.32f

    when (stampStyle) {
        EnvelopeStampStyle.NONE -> Unit

        EnvelopeStampStyle.BLANK_CREAM -> {
            drawRect(
                color = accent.copy(alpha = 0.32f),
                topLeft = Offset(left + width * 0.08f, top + height * 0.08f),
                size = Size(width * 0.84f, height * 0.84f),
                style = Stroke(width = 0.8.dp.toPx())
            )
        }

        EnvelopeStampStyle.BOTANICAL_CRIMSON -> {
            drawRoyalEmblem(SealEmblem.ROSE, cx, cy, r, accent.copy(alpha = 0.88f))
        }

        EnvelopeStampStyle.BUTTERFLY_SAGE -> {
            drawRoyalEmblem(SealEmblem.BUTTERFLY, cx, cy, r, accent.copy(alpha = 0.88f))
        }

        EnvelopeStampStyle.KRAFT_POSTAGE -> {
            drawCircle(accent.copy(alpha = 0.20f), radius = r * 1.1f, center = Offset(cx, cy))
            drawRoyalEmblem(SealEmblem.ROYAL_CROWN, cx, cy, r * 0.92f, ink.copy(alpha = 0.86f))
        }

        EnvelopeStampStyle.MIDNIGHT_AIRMAIL -> {
            // Diagonal airmail bars + compass star
            drawLine(accent, Offset(left, top + height * 0.22f), Offset(left + width, top + height * 0.22f), strokeWidth = 1.4.dp.toPx())
            drawLine(accent, Offset(left, top + height * 0.78f), Offset(left + width, top + height * 0.78f), strokeWidth = 1.4.dp.toPx())
            drawRoyalEmblem(SealEmblem.COMPASS_STAR, cx, cy, r * 0.92f, ink.copy(alpha = 0.92f))
        }

        EnvelopeStampStyle.CITY_VINTAGE -> {
            // Classic heritage gateway arch motif
            val archW = r * 1.65f
            val archH = r * 1.45f
            val baseY = cy + archH * 0.45f
            val arch = Path().apply {
                moveTo(cx - archW * 0.5f, baseY)
                lineTo(cx - archW * 0.5f, baseY - archH * 0.55f)
                quadraticTo(cx, baseY - archH * 1.15f, cx + archW * 0.5f, baseY - archH * 0.55f)
                lineTo(cx + archW * 0.5f, baseY)
                close()
            }
            drawPath(arch, accent.copy(alpha = 0.84f), style = Stroke(width = 1.4.dp.toPx()))
            drawCircle(accent.copy(alpha = 0.72f), radius = r * 0.28f, center = Offset(cx, baseY - archH * 0.45f))
            drawLine(ink.copy(alpha = 0.65f), Offset(cx - archW * 0.65f, baseY), Offset(cx + archW * 0.65f, baseY), strokeWidth = 1.2.dp.toPx())
        }

        EnvelopeStampStyle.CUSTOM -> {
            drawRoyalEmblem(SealEmblem.SUN_MOON, cx, cy, r * 0.88f, accent.copy(alpha = 0.75f))
        }
    }
}

/**
 * Distressed dry-ink postal cancellation postmark rendered over the envelope corner.
 */
@Composable
fun ProceduralPostmarkOverlay(
    style: PostmarkStyle,
    label: String,
    inkColor: Color,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier
) {
    if (style == PostmarkStyle.NONE) return
    val cleanLabel = remember(label) { label.trim().ifEmpty { "POST · 1957" }.take(18).uppercase() }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val r = minOf(w, h) * 0.40f
            val ink = inkColor.copy(alpha = 0.52f)
            val stroke = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round)
            val thin = Stroke(width = 0.85.dp.toPx(), cap = StrokeCap.Round)

            when (style) {
                PostmarkStyle.NONE -> Unit

                PostmarkStyle.CIRCULAR_RING -> {
                    drawCircle(ink, radius = r, center = Offset(cx, cy), style = stroke)
                    drawCircle(ink, radius = r * 0.74f, center = Offset(cx, cy), style = thin)
                    drawLine(ink, Offset(cx - r * 0.92f, cy - r * 0.20f), Offset(cx + r * 0.92f, cy - r * 0.20f), strokeWidth = 0.8.dp.toPx())
                    drawLine(ink, Offset(cx - r * 0.92f, cy + r * 0.20f), Offset(cx + r * 0.92f, cy + r * 0.20f), strokeWidth = 0.8.dp.toPx())
                }

                PostmarkStyle.OVAL_CANCEL -> {
                    drawOval(ink, Offset(cx - r * 1.15f, cy - r * 0.72f), Size(r * 2.30f, r * 1.44f), style = stroke)
                    drawOval(ink, Offset(cx - r * 0.95f, cy - r * 0.54f), Size(r * 1.90f, r * 1.08f), style = thin)
                }

                PostmarkStyle.TILTED_SQUARE -> {
                    withTransform({ rotate(-14f, Offset(cx, cy)) }) {
                        drawRoundRect(
                            color = ink,
                            topLeft = Offset(cx - r * 0.9f, cy - r * 0.9f),
                            size = Size(r * 1.8f, r * 1.8f),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                            style = stroke
                        )
                        drawRect(
                            color = ink,
                            topLeft = Offset(cx - r * 0.72f, cy - r * 0.72f),
                            size = Size(r * 1.44f, r * 1.44f),
                            style = thin
                        )
                    }
                }

                PostmarkStyle.RECTANGULAR_STAMP -> {
                    withTransform({ rotate(-6f, Offset(cx, cy)) }) {
                        drawRect(
                            color = ink,
                            topLeft = Offset(cx - r * 1.18f, cy - r * 0.62f),
                            size = Size(r * 2.36f, r * 1.24f),
                            style = stroke
                        )
                        drawLine(ink, Offset(cx - r * 1.10f, cy - r * 0.22f), Offset(cx + r * 1.10f, cy - r * 0.22f), strokeWidth = 0.75.dp.toPx())
                        drawLine(ink, Offset(cx - r * 1.10f, cy + r * 0.22f), Offset(cx + r * 1.10f, cy + r * 0.22f), strokeWidth = 0.75.dp.toPx())
                    }
                }

                PostmarkStyle.POSTAL_WAVE -> {
                    // Left ring + 4 horizontal wavy cancellation lines
                    val ringX = cx - r * 0.45f
                    drawCircle(ink, radius = r * 0.56f, center = Offset(ringX, cy), style = stroke)
                    val waveStartX = ringX + r * 0.52f
                    val waveSpan = r * 1.35f
                    for (line in -1..2) {
                        val baseY = cy + line * (r * 0.26f) - r * 0.13f
                        val wp = Path().apply {
                            moveTo(waveStartX, baseY)
                            for (s in 1..12) {
                                val t = s / 12f
                                val x = waveStartX + t * waveSpan
                                val y = baseY + sin(t * PI.toFloat() * 4f) * (r * 0.08f)
                                lineTo(x, y)
                            }
                        }
                        drawPath(wp, ink, style = thin)
                    }
                }
            }

            // Dry-ink distressed mask speckles (subtract/dapple visual contrast)
            val rng = Random(style.ordinal * 199 + 31)
            for (i in 0 until 26) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.18f),
                    radius = 0.7f + rng.nextFloat() * 1.4f,
                    center = Offset(cx + (rng.nextFloat() - 0.5f) * r * 2f, cy + (rng.nextFloat() - 0.5f) * r * 1.6f)
                )
            }
        }

        BasicText(
            text = cleanLabel,
            style = TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 6.2.sp,
                letterSpacing = 0.6.sp,
                color = inkColor.copy(alpha = 0.62f),
                textAlign = TextAlign.Center
            ),
            maxLines = 1,
            overflow = TextOverflow.Clip,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
}
