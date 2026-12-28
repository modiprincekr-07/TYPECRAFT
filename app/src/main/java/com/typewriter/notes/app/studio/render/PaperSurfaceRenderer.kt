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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.typewriter.notes.app.engine.editor.RichDocumentData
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
 * 1. Live Compose `DrawScope` surfaces
 * 2. Offscreen `Bitmap` exports (Story Card Creator)
 * 3. Native Android `PdfDocument` pages (Print Studio)
 */
object PaperSurfaceRenderer {

    /**
     * Draws a procedural paper surface (gradient, edge highlight/shadow, vignette, optional margin/border,
     * ruled lines, and deterministic grain) onto any Compose [DrawScope].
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

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Transparent,
                    style.edgeShadow.copy(alpha = if (isDarkContext) 0.36f else 0.14f)
                ),
                center = Offset(w * 0.5f, h * 0.55f),
                radius = maxOf(w, h) * 0.78f
            )
        )

        if (showRuledLines) {
            val stepPx = style.ruledLineSpacingDp.dp.toPx().coerceAtLeast(16f)
            val insetPx = 18.dp.toPx().coerceAtMost(w * 0.14f)
            val startY = 28.dp.toPx()
            val endLimit = (h - 14.dp.toPx()).coerceAtLeast(startY)
            val linePositions = computeRuledLinePositions(startY, endLimit, stepPx)
            val ruledPath = Path().apply {
                for (ly in linePositions) {
                    moveTo(insetPx, ly)
                    lineTo((w - insetPx).coerceAtLeast(insetPx), ly)
                }
            }
            drawPath(
                path = ruledPath,
                color = style.ruledLineColor,
                style = Stroke(width = 0.65.dp.toPx())
            )
        }

        style.marginGuideColor?.let { guideColor ->
            val marginX = 28.dp.toPx().coerceAtMost(w * 0.18f)
            drawLine(
                color = guideColor,
                start = Offset(marginX, 0f),
                end = Offset(marginX, h),
                strokeWidth = 0.9.dp.toPx()
            )
        }

        style.borderAccentColor?.let { accent ->
            val inset = 8.dp.toPx()
            if (w > inset * 4f && h > inset * 4f) {
                drawRect(
                    color = accent,
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(w - inset * 2f, h - inset * 2f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }

        if (showGrain) {
            val rng = Random(grainSeed)
            for (i in 0 until 320) {
                val gx = rng.nextFloat() * w
                val gy = rng.nextFloat() * h
                val r = 0.6f + rng.nextFloat() * 1.1f
                val alphaWeight = 0.35f + rng.nextFloat() * 0.65f
                drawCircle(
                    color = style.grainColor.copy(alpha = (style.grainAlpha * alphaWeight).coerceIn(0f, 1f)),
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
                    color = style.grainColor.copy(alpha = (style.grainAlpha * 0.72f * alphaWeight).coerceIn(0f, 1f)),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = fiberStroke.width,
                    cap = fiberStroke.cap
                )
            }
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
            size = androidx.compose.ui.geometry.Size(safeW.toFloat(), safeH.toFloat())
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
