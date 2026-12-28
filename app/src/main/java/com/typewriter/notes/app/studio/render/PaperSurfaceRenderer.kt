package com.typewriter.notes.app.studio.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.typewriter.notes.app.engine.editor.RichDocumentData
import com.typewriter.notes.app.studio.paper.PaperPatternType
import com.typewriter.notes.app.studio.paper.PaperStyle
import com.typewriter.notes.app.studio.typography.InkColorPreset
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Target surface destinations supported by [PaperSurfaceRenderer] across upcoming phases
 * (Screen preview, PNG Story Card Creator, and Print/PDF Studio).
 */
sealed interface RenderOutputTarget {
    data object ScreenPreview : RenderOutputTarget
    data class PngStoryCard(val widthPx: Int, val heightPx: Int) : RenderOutputTarget
    data class PdfPage(val pageWidthPt: Int = 595, val pageHeightPt: Int = 842, val dpi: Int = 150) : RenderOutputTarget
}

/**
 * Immutable visual specification pairing a procedural [PaperStyle] with an [InkColorPreset].
 */
@Immutable
data class PaperRenderSpec(
    val paperStyle: PaperStyle,
    val inkPreset: InkColorPreset,
    val showRuledLines: Boolean = paperStyle.ruledLinesEnabled,
    val showPaperGrain: Boolean = true,
    val grainSeed: Int = 1957,
    val isDarkContext: Boolean = true
)

/**
 * Renderer-ready immutable snapshot of a note decoupled from Room/Compose UI state.
 */
@Immutable
data class PrintableNoteDocument(
    val title: String,
    val subtitle: String,
    val body: RichDocumentData,
    val timestampText: String = "",
    val categoryName: String? = null,
    val labels: List<String> = emptyList()
)

/**
 * Shared offline procedural paper & note surface renderer capable of targeting:
 * 1. Live Compose `DrawScope` surfaces (including `PhysicalPaperSheet`)
 * 2. Offscreen `Bitmap` exports (Story Card Creator)
 * 3. Native Android `PdfDocument` pages (Print Studio)
 */
object PaperSurfaceRenderer {

    /**
     * Draws a full procedural paper surface (base gradient, edge sheen/vignette, pattern layers,
     * and optional deterministic cellulose grain) onto any Compose [DrawScope].
     */
    fun drawPaperBackdrop(
        drawScope: DrawScope,
        style: PaperStyle,
        isDarkContext: Boolean,
        showRuledLines: Boolean = style.ruledLinesEnabled,
        showGrain: Boolean = true,
        grainSeed: Int = 1957
    ): Unit = with(drawScope) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(style.paperPrimary, style.paperSecondary)
            )
        )

        drawPaperEdgeShading(this, style, isDarkContext)
        drawPaperPattern(
            drawScope = this,
            style = style,
            showRuledLines = showRuledLines,
            grainSeed = grainSeed
        )

        if (showGrain) {
            drawProceduralGrain(
                drawScope = this,
                grainColor = style.grainColor,
                grainAlpha = style.grainAlpha,
                grainSeed = grainSeed
            )
        }
    }

    /**
     * Draws edge highlights, right-edge thickness shadow, and subtle paper aging vignette.
     */
    fun drawPaperEdgeShading(
        drawScope: DrawScope,
        style: PaperStyle,
        isDarkContext: Boolean
    ): Unit = with(drawScope) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return

        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(style.edgeHighlight, Color.Transparent),
                startX = 0f,
                endX = 5.dp.toPx().coerceAtMost(w * 0.08f)
            )
        )

        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    style.edgeShadow.copy(alpha = if (isDarkContext) 0.30f else 0.14f)
                ),
                startX = (w - 7.dp.toPx()).coerceAtLeast(0f),
                endX = w
            )
        )

        val vignetteAlpha = when (style.patternType) {
            PaperPatternType.AGED_PARCHMENT -> if (isDarkContext) 0.48f else 0.28f
            PaperPatternType.OLD_NEWSPAPER -> if (isDarkContext) 0.42f else 0.22f
            else -> if (isDarkContext) 0.40f else 0.15f
        }
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Transparent,
                    style.edgeShadow.copy(alpha = vignetteAlpha)
                ),
                center = Offset(w * 0.5f, h * 0.55f),
                radius = maxOf(w, h) * 0.78f
            )
        )
    }

    /**
     * Draws pattern-specific procedural Canvas geometry (ruled lines, crimson margin, drafting grid,
     * dot matrix, halftone newspaper, air-mail diagonal perimeter, telegram header, receipt ticks,
     * or letterhead double-rule) onto any [DrawScope].
     */
    fun drawPaperPattern(
        drawScope: DrawScope,
        style: PaperStyle,
        showRuledLines: Boolean = style.ruledLinesEnabled,
        grainSeed: Int = 1957
    ): Unit = with(drawScope) {
        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) return

        when (style.patternType) {
            PaperPatternType.CLASSIC_RULED -> {
                if (showRuledLines) {
                    drawHorizontalRuledLines(
                        drawScope = this,
                        color = style.ruledLineColor,
                        startY = 28.dp.toPx(),
                        endLimitY = (h - 14.dp.toPx()).coerceAtLeast(28.dp.toPx()),
                        stepPx = style.ruledLineSpacingDp.dp.toPx(),
                        insetPx = 18.dp.toPx().coerceAtMost(w * 0.14f)
                    )
                }
            }

            PaperPatternType.AGED_PARCHMENT -> {
                val patchColor = (style.secondaryAccentColor ?: style.grainColor).copy(alpha = 0.085f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(patchColor, Color.Transparent),
                        center = Offset(w * 0.16f, h * 0.18f),
                        radius = w * 0.42f
                    ),
                    radius = w * 0.42f,
                    center = Offset(w * 0.16f, h * 0.18f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(patchColor, Color.Transparent),
                        center = Offset(w * 0.84f, h * 0.82f),
                        radius = w * 0.48f
                    ),
                    radius = w * 0.48f,
                    center = Offset(w * 0.84f, h * 0.82f)
                )
            }

            PaperPatternType.VINTAGE_CREAM -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(style.edgeHighlight.copy(alpha = 0.28f), Color.Transparent),
                        startY = 0f,
                        endY = 26.dp.toPx().coerceAtMost(h)
                    )
                )
            }

            PaperPatternType.OLD_NEWSPAPER -> {
                val colRuleColor = (style.secondaryAccentColor ?: style.grainColor).copy(alpha = 0.15f)
                val headerY = 24.dp.toPx().coerceAtMost(h * 0.25f)
                drawLine(
                    color = colRuleColor,
                    start = Offset(14.dp.toPx(), headerY),
                    end = Offset((w - 14.dp.toPx()).coerceAtLeast(14.dp.toPx()), headerY),
                    strokeWidth = 1.0.dp.toPx()
                )
                drawLine(
                    color = colRuleColor.copy(alpha = 0.10f),
                    start = Offset(14.dp.toPx(), headerY + 3.dp.toPx()),
                    end = Offset((w - 14.dp.toPx()).coerceAtLeast(14.dp.toPx()), headerY + 3.dp.toPx()),
                    strokeWidth = 0.6.dp.toPx()
                )
                val midX = w * 0.5f
                drawLine(
                    color = colRuleColor.copy(alpha = 0.085f),
                    start = Offset(midX, headerY + 8.dp.toPx()),
                    end = Offset(midX, (h - 14.dp.toPx()).coerceAtLeast(headerY + 8.dp.toPx())),
                    strokeWidth = 0.6.dp.toPx()
                )
                val rng = Random(grainSeed + 71)
                val dotColor = style.grainColor.copy(alpha = 0.055f)
                for (i in 0 until 210) {
                    drawCircle(
                        color = dotColor,
                        radius = 0.75.dp.toPx(),
                        center = Offset(rng.nextFloat() * w, rng.nextFloat() * h)
                    )
                }
            }

            PaperPatternType.RULED_LETTER -> {
                val inset = 10.dp.toPx().coerceAtMost(w * 0.08f)
                if (showRuledLines) {
                    drawHorizontalRuledLines(
                        drawScope = this,
                        color = style.ruledLineColor,
                        startY = 30.dp.toPx(),
                        endLimitY = (h - 12.dp.toPx()).coerceAtLeast(30.dp.toPx()),
                        stepPx = style.ruledLineSpacingDp.dp.toPx(),
                        insetPx = inset
                    )
                }
                style.marginGuideColor?.let { marginColor ->
                    val marginX = 15.dp.toPx().coerceAtMost(w * 0.14f)
                    drawLine(
                        color = marginColor,
                        start = Offset(marginX, 0f),
                        end = Offset(marginX, h),
                        strokeWidth = 1.0.dp.toPx()
                    )
                    drawLine(
                        color = marginColor.copy(alpha = marginColor.alpha * 0.55f),
                        start = Offset(marginX + 2.5.dp.toPx(), 0f),
                        end = Offset(marginX + 2.5.dp.toPx(), h),
                        strokeWidth = 0.65.dp.toPx()
                    )
                }
            }

            PaperPatternType.ENGINEERING_GRID -> {
                val minorStep = 6.dp.toPx().coerceAtLeast(6f)
                val minorColor = style.secondaryAccentColor ?: style.ruledLineColor.copy(alpha = 0.08f)
                val majorColor = style.ruledLineColor
                val margin = 10.dp.toPx().coerceAtMost(w * 0.08f)
                val rightBound = (w - margin).coerceAtLeast(margin)
                val bottomBound = (h - margin).coerceAtLeast(margin)

                var x = margin
                var colIdx = 0
                while (x <= rightBound) {
                    val isMajor = colIdx % 4 == 0
                    drawLine(
                        color = if (isMajor) majorColor else minorColor,
                        start = Offset(x, margin),
                        end = Offset(x, bottomBound),
                        strokeWidth = if (isMajor) 0.85.dp.toPx() else 0.45.dp.toPx()
                    )
                    x += minorStep
                    colIdx++
                }

                var y = margin
                var rowIdx = 0
                while (y <= bottomBound) {
                    val isMajor = rowIdx % 4 == 0
                    drawLine(
                        color = if (isMajor) majorColor else minorColor,
                        start = Offset(margin, y),
                        end = Offset(rightBound, y),
                        strokeWidth = if (isMajor) 0.85.dp.toPx() else 0.45.dp.toPx()
                    )
                    y += minorStep
                    rowIdx++
                }

                drawRect(
                    color = majorColor.copy(alpha = (majorColor.alpha * 1.4f).coerceAtMost(0.45f)),
                    topLeft = Offset(margin, margin),
                    size = Size((rightBound - margin).coerceAtLeast(1f), (bottomBound - margin).coerceAtLeast(1f)),
                    style = Stroke(width = 1.0.dp.toPx())
                )
            }

            PaperPatternType.DOT_GRID -> {
                val step = style.ruledLineSpacingDp.dp.toPx().coerceAtLeast(14f)
                val marginX = 18.dp.toPx().coerceAtMost(w * 0.14f)
                val marginY = 20.dp.toPx().coerceAtMost(h * 0.14f)
                val dotRadius = 0.85.dp.toPx()
                val dotColor = style.ruledLineColor
                var y = marginY
                while (y < h - marginY * 0.6f) {
                    var x = marginX
                    while (x < w - marginX * 0.6f) {
                        drawCircle(
                            color = dotColor,
                            radius = dotRadius,
                            center = Offset(x, y)
                        )
                        x += step
                    }
                    y += step
                }
            }

            PaperPatternType.AIR_MAIL -> {
                val red = (style.borderAccentColor ?: Color(0xFFB3382F)).copy(alpha = 0.68f)
                val blue = (style.secondaryAccentColor ?: Color(0xFF28558A)).copy(alpha = 0.68f)
                val bandWidth = 5.5.dp.toPx()
                val stripePitch = 14.dp.toPx()
                val stripeStroke = 4.2.dp.toPx()

                clipRect(left = 0f, top = 0f, right = bandWidth, bottom = h) {
                    var y = -stripePitch
                    var idx = 0
                    while (y < h + stripePitch) {
                        drawLine(
                            color = if (idx % 2 == 0) red else blue,
                            start = Offset(-4f, y),
                            end = Offset(bandWidth + 4f, y + bandWidth + 4f),
                            strokeWidth = stripeStroke
                        )
                        y += stripePitch
                        idx++
                    }
                }
                clipRect(left = (w - bandWidth).coerceAtLeast(0f), top = 0f, right = w, bottom = h) {
                    var y = -stripePitch
                    var idx = 0
                    while (y < h + stripePitch) {
                        drawLine(
                            color = if (idx % 2 == 0) blue else red,
                            start = Offset(w - bandWidth - 4f, y),
                            end = Offset(w + 4f, y + bandWidth + 4f),
                            strokeWidth = stripeStroke
                        )
                        y += stripePitch
                        idx++
                    }
                }
                clipRect(left = bandWidth, top = 0f, right = (w - bandWidth).coerceAtLeast(bandWidth), bottom = bandWidth) {
                    var x = -stripePitch
                    var idx = 0
                    while (x < w + stripePitch) {
                        drawLine(
                            color = if (idx % 2 == 0) red else blue,
                            start = Offset(x, -4f),
                            end = Offset(x + bandWidth + 4f, bandWidth + 4f),
                            strokeWidth = stripeStroke
                        )
                        x += stripePitch
                        idx++
                    }
                }
                clipRect(
                    left = bandWidth,
                    top = (h - bandWidth).coerceAtLeast(0f),
                    right = (w - bandWidth).coerceAtLeast(bandWidth),
                    bottom = h
                ) {
                    var x = -stripePitch
                    var idx = 0
                    while (x < w + stripePitch) {
                        drawLine(
                            color = if (idx % 2 == 0) blue else red,
                            start = Offset(x, h - bandWidth - 4f),
                            end = Offset(x + bandWidth + 4f, h + 4f),
                            strokeWidth = stripeStroke
                        )
                        x += stripePitch
                        idx++
                    }
                }

                if (showRuledLines) {
                    drawHorizontalRuledLines(
                        drawScope = this,
                        color = style.ruledLineColor,
                        startY = 28.dp.toPx(),
                        endLimitY = (h - 14.dp.toPx()).coerceAtLeast(28.dp.toPx()),
                        stepPx = style.ruledLineSpacingDp.dp.toPx(),
                        insetPx = 18.dp.toPx().coerceAtMost(w * 0.14f)
                    )
                }
            }

            PaperPatternType.TELEGRAM -> {
                val inset = 14.dp.toPx().coerceAtMost(w * 0.10f)
                val rightX = (w - inset).coerceAtLeast(inset)
                val headerRuleY = 18.dp.toPx().coerceAtMost(h * 0.2f)
                val headerColor = style.borderAccentColor ?: Color(0xFF3E3119).copy(alpha = 0.55f)
                val secondaryColor = style.secondaryAccentColor ?: Color(0xFF7D2E20).copy(alpha = 0.45f)

                drawLine(
                    color = headerColor,
                    start = Offset(inset, headerRuleY),
                    end = Offset(rightX, headerRuleY),
                    strokeWidth = 1.4.dp.toPx()
                )
                drawLine(
                    color = secondaryColor,
                    start = Offset(inset, headerRuleY + 3.dp.toPx()),
                    end = Offset(rightX, headerRuleY + 3.dp.toPx()),
                    strokeWidth = 0.75.dp.toPx()
                )

                if (showRuledLines) {
                    drawHorizontalRuledLines(
                        drawScope = this,
                        color = style.ruledLineColor,
                        startY = 34.dp.toPx(),
                        endLimitY = (h - 14.dp.toPx()).coerceAtLeast(34.dp.toPx()),
                        stepPx = style.ruledLineSpacingDp.dp.toPx(),
                        insetPx = inset
                    )
                }

                val footerY = (h - 10.dp.toPx()).coerceAtLeast(headerRuleY + 12f)
                drawLine(
                    color = headerColor.copy(alpha = 0.35f),
                    start = Offset(inset, footerY),
                    end = Offset(rightX, footerY),
                    strokeWidth = 0.85.dp.toPx()
                )
            }

            PaperPatternType.RECEIPT -> {
                val tickColor = style.borderAccentColor ?: style.ruledLineColor
                val marginX = 9.dp.toPx()
                val dashStep = 10.dp.toPx()
                val dashLen = 4.5.dp.toPx()

                var y = 16.dp.toPx()
                while (y < h - 12.dp.toPx()) {
                    drawLine(
                        color = tickColor.copy(alpha = 0.22f),
                        start = Offset(marginX, y),
                        end = Offset(marginX, (y + dashLen).coerceAtMost(h)),
                        strokeWidth = 0.8.dp.toPx()
                    )
                    drawLine(
                        color = tickColor.copy(alpha = 0.22f),
                        start = Offset(w - marginX, y),
                        end = Offset(w - marginX, (y + dashLen).coerceAtMost(h)),
                        strokeWidth = 0.8.dp.toPx()
                    )
                    y += dashStep
                }

                val tearY = 12.dp.toPx().coerceAtMost(h * 0.16f)
                var x = 16.dp.toPx()
                while (x < w - 16.dp.toPx()) {
                    drawLine(
                        color = tickColor.copy(alpha = 0.35f),
                        start = Offset(x, tearY),
                        end = Offset((x + 4.dp.toPx()).coerceAtMost(w - 16.dp.toPx()), tearY),
                        strokeWidth = 0.85.dp.toPx()
                    )
                    x += 8.dp.toPx()
                }
            }

            PaperPatternType.LETTERHEAD -> {
                val inset = 16.dp.toPx().coerceAtMost(w * 0.12f)
                val rightX = (w - inset).coerceAtLeast(inset)
                val crestColor = style.borderAccentColor ?: Color(0xFF8C5327).copy(alpha = 0.50f)
                val topY = 14.dp.toPx().coerceAtMost(h * 0.18f)

                drawLine(
                    color = crestColor,
                    start = Offset(inset, topY),
                    end = Offset(rightX, topY),
                    strokeWidth = 1.6.dp.toPx()
                )
                drawLine(
                    color = crestColor.copy(alpha = crestColor.alpha * 0.65f),
                    start = Offset(inset, topY + 3.5.dp.toPx()),
                    end = Offset(rightX, topY + 3.5.dp.toPx()),
                    strokeWidth = 0.75.dp.toPx()
                )

                style.marginGuideColor?.let { marginColor ->
                    drawLine(
                        color = marginColor,
                        start = Offset(inset, topY + 10.dp.toPx()),
                        end = Offset(inset, (h - 14.dp.toPx()).coerceAtLeast(topY + 10.dp.toPx())),
                        strokeWidth = 0.65.dp.toPx()
                    )
                    drawLine(
                        color = marginColor,
                        start = Offset(rightX, topY + 10.dp.toPx()),
                        end = Offset(rightX, (h - 14.dp.toPx()).coerceAtLeast(topY + 10.dp.toPx())),
                        strokeWidth = 0.65.dp.toPx()
                    )
                }
            }
        }
    }

    private fun drawHorizontalRuledLines(
        drawScope: DrawScope,
        color: Color,
        startY: Float,
        endLimitY: Float,
        stepPx: Float,
        insetPx: Float
    ) = with(drawScope) {
        val safeStep = stepPx.coerceAtLeast(16f)
        val linePositions = computeRuledLinePositions(startY, endLimitY, safeStep)
        val ruledPath = Path().apply {
            val endX = (size.width - insetPx).coerceAtLeast(insetPx)
            for (ly in linePositions) {
                moveTo(insetPx, ly)
                lineTo(endX, ly)
            }
        }
        drawPath(
            path = ruledPath,
            color = color,
            style = Stroke(width = 0.65.dp.toPx())
        )
    }

    private fun drawProceduralGrain(
        drawScope: DrawScope,
        grainColor: Color,
        grainAlpha: Float,
        grainSeed: Int
    ) = with(drawScope) {
        val w = size.width
        val h = size.height
        val rng = Random(grainSeed)
        for (i in 0 until 320) {
            val gx = rng.nextFloat() * w
            val gy = rng.nextFloat() * h
            val r = 0.6f + rng.nextFloat() * 1.1f
            val alphaWeight = 0.35f + rng.nextFloat() * 0.65f
            drawCircle(
                color = grainColor.copy(alpha = (grainAlpha * alphaWeight).coerceIn(0f, 1f)),
                radius = r,
                center = Offset(gx, gy)
            )
        }
        val fiberStroke = Stroke(width = 0.85f, cap = StrokeCap.Round)
        for (i in 0 until 48) {
            val sx = rng.nextFloat() * w
            val sy = rng.nextFloat() * h
            val len = 10f + rng.nextFloat() * 20f
            val angle = rng.nextFloat() * (Math.PI.toFloat() * 2f)
            val ex = sx + cos(angle) * len
            val ey = sy + sin(angle) * len
            val alphaWeight = 0.25f + rng.nextFloat() * 0.55f
            drawLine(
                color = grainColor.copy(alpha = (grainAlpha * 0.72f * alphaWeight).coerceIn(0f, 1f)),
                start = Offset(sx, sy),
                end = Offset(ex, ey),
                strokeWidth = fiberStroke.width,
                cap = fiberStroke.cap
            )
        }
    }

    /**
     * Renders a note onto an offscreen [Bitmap] suitable for PNG Story Card export.
     */
    fun renderToBitmap(
        document: PrintableNoteDocument,
        widthPx: Int,
        heightPx: Int,
        spec: PaperRenderSpec,
        density: Density = Density(2f),
        typeface: Typeface = Typeface.MONOSPACE
    ): Bitmap {
        val safeW = widthPx.coerceAtLeast(64)
        val safeH = heightPx.coerceAtLeast(64)
        val imageBitmap = ImageBitmap(safeW, safeH)
        val composeCanvas = ComposeCanvas(imageBitmap)
        val drawScope = CanvasDrawScope()

        drawScope.draw(
            density = density,
            layoutDirection = LayoutDirection.Ltr,
            canvas = composeCanvas,
            size = Size(safeW.toFloat(), safeH.toFloat())
        ) {
            drawPaperBackdrop(
                drawScope = this,
                style = spec.paperStyle,
                isDarkContext = spec.isDarkContext,
                showRuledLines = spec.showRuledLines,
                showGrain = spec.showPaperGrain,
                grainSeed = spec.grainSeed
            )
        }

        val bitmap = imageBitmap.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, true)
        val androidCanvas = Canvas(bitmap)
        drawNoteTextOnAndroidCanvas(
            canvas = androidCanvas,
            width = safeW,
            height = safeH,
            document = document,
            inkPreset = spec.inkPreset,
            typeface = typeface
        )
        return bitmap
    }

    /**
     * Renders a note into a native Android [PdfDocument] ready for Print / PDF Studio export.
     */
    fun renderToPdfDocument(
        document: PrintableNoteDocument,
        spec: PaperRenderSpec,
        pageWidthPt: Int = 595,
        pageHeightPt: Int = 842,
        typeface: Typeface = Typeface.MONOSPACE
    ): PdfDocument {
        val safeW = pageWidthPt.coerceAtLeast(200)
        val safeH = pageHeightPt.coerceAtLeast(200)
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(safeW, safeH, 1).create()
        val page = pdf.startPage(pageInfo)

        val canvas = page.canvas
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.paperStyle.paperPrimary.toArgb()
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, safeW.toFloat(), safeH.toFloat(), bgPaint)

        if (spec.showRuledLines) {
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = spec.paperStyle.ruledLineColor.toArgb()
                strokeWidth = 0.65f
            }
            val lines = computeRuledLinePositions(
                startY = 48f,
                endLimitY = (safeH - 40).toFloat(),
                stepPx = spec.paperStyle.ruledLineSpacingDp.coerceAtLeast(16f)
            )
            val inset = 36f
            for (ly in lines) {
                canvas.drawLine(inset, ly, safeW - inset, ly, linePaint)
            }
        }

        drawNoteTextOnAndroidCanvas(
            canvas = canvas,
            width = safeW,
            height = safeH,
            document = document,
            inkPreset = spec.inkPreset,
            typeface = typeface
        )

        pdf.finishPage(page)
        return pdf
    }

    internal fun computeContentWidthPx(surfaceWidthPx: Int, horizontalMarginPx: Int): Int =
        (surfaceWidthPx - horizontalMarginPx * 2).coerceAtLeast(16)

    internal fun computeRuledLinePositions(
        startY: Float,
        endLimitY: Float,
        stepPx: Float
    ): List<Float> {
        val safeStep = stepPx.coerceAtLeast(8f)
        if (endLimitY <= startY) return emptyList()
        val positions = ArrayList<Float>()
        var y = startY
        while (y < endLimitY) {
            positions.add(y)
            y += safeStep
        }
        return positions
    }

    private fun drawNoteTextOnAndroidCanvas(
        canvas: Canvas,
        width: Int,
        height: Int,
        document: PrintableNoteDocument,
        inkPreset: InkColorPreset,
        typeface: Typeface
    ) {
        val marginX = (width * 0.08f).toInt().coerceIn(24, 96)
        val contentWidth = computeContentWidthPx(width, marginX)
        var cursorY = (height * 0.07f).coerceIn(24f, 96f)
        val bottomLimit = height - (height * 0.07f).coerceIn(24f, 96f)

        if (document.title.isNotBlank()) {
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkPreset.primaryInk.toArgb()
                textSize = (width * 0.042f).coerceIn(18f, 44f)
                this.typeface = Typeface.create(typeface, Typeface.BOLD)
            }
            val titleLayout = StaticLayout.Builder
                .obtain(document.title.trim(), 0, document.title.trim().length, titlePaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.15f)
                .build()
            canvas.save()
            canvas.translate(marginX.toFloat(), cursorY)
            titleLayout.draw(canvas)
            canvas.restore()
            cursorY += titleLayout.height + 10f
        }

        if (document.subtitle.isNotBlank() && cursorY < bottomLimit) {
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkPreset.secondaryInk.toArgb()
                textSize = (width * 0.026f).coerceIn(12f, 28f)
                this.typeface = Typeface.create(typeface, Typeface.ITALIC)
            }
            val subLayout = StaticLayout.Builder
                .obtain(document.subtitle.trim(), 0, document.subtitle.trim().length, subPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.2f)
                .build()
            canvas.save()
            canvas.translate(marginX.toFloat(), cursorY)
            subLayout.draw(canvas)
            canvas.restore()
            cursorY += subLayout.height + 14f
        }

        if (document.body.text.isNotBlank() && cursorY < bottomLimit) {
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkPreset.primaryInk.toArgb()
                textSize = (width * 0.025f).coerceIn(11.5f, 26f)
                this.typeface = typeface
            }
            val bodyText = document.body.text
            val bodyLayout = StaticLayout.Builder
                .obtain(bodyText, 0, bodyText.length, bodyPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.32f)
                .build()
            canvas.save()
            canvas.clipRect(marginX.toFloat(), cursorY, (width - marginX).toFloat(), bottomLimit)
            canvas.translate(marginX.toFloat(), cursorY)
            bodyLayout.draw(canvas)
            canvas.restore()
        }
    }
}
