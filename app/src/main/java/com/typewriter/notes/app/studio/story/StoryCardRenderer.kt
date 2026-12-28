package com.typewriter.notes.app.studio.story

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.typewriter.notes.app.R
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.productivity.SignatureStorage
import com.typewriter.notes.app.studio.productivity.SignatureStroke
import com.typewriter.notes.app.studio.render.PaperSurfaceRenderer
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import com.typewriter.notes.app.ui.theme.TypecraftColorPalette
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Offscreen Story Card renderer reusing [PaperStyleRegistry], [VintageTypographyCatalog],
 * and [PaperSurfaceRenderer] to produce pixel-consistent PNG previews, shareable cache files,
 * and MediaStore gallery exports.
 */
object StoryCardRenderer {

    private const val SHARED_CARDS_DIR = "shared_cards"
    private const val MAX_CACHED_CARDS = 6

    data class TypefacePair(
        val titleTypeface: Typeface,
        val bodyTypeface: Typeface,
        val metadataTypeface: Typeface
    )

    fun renderToBitmap(
        context: Context,
        config: StoryCardConfig,
        palette: TypecraftColorPalette,
        scaleFactor: Float = 1.0f
    ): Bitmap {
        val safeScale = scaleFactor.coerceIn(0.25f, 1.0f)
        val widthPx = (config.aspectRatio.widthPx * safeScale).toInt().coerceAtLeast(240)
        val heightPx = (config.aspectRatio.heightPx * safeScale).toInt().coerceAtLeast(240)
        val density = Density(3.0f * safeScale)

        val paperStyle = PaperStyleRegistry.resolveById(config.paperStyleId, palette)
        val inkPreset = VintageTypographyCatalog.resolveInkPreset(config.inkColorId, palette)
        val typefaces = resolveTypefaces(context, config.fontPresetId)

        val imageBitmap = ImageBitmap(widthPx, heightPx)
        val composeCanvas = ComposeCanvas(imageBitmap)
        val drawScope = CanvasDrawScope()

        drawScope.draw(
            density = density,
            layoutDirection = LayoutDirection.Ltr,
            canvas = composeCanvas,
            size = Size(widthPx.toFloat(), heightPx.toFloat())
        ) {
            PaperSurfaceRenderer.drawPaperBackdrop(
                drawScope = this,
                style = paperStyle,
                isDarkContext = palette.isDark,
                showRuledLines = paperStyle.ruledLinesEnabled,
                showGrain = true,
                grainSeed = 1957
            )
        }

        val bitmap = imageBitmap.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(bitmap)
        val signatureStrokes = if (config.includeSignature) {
            SignatureStorage.loadStrokes(context)
        } else {
            emptyList()
        }
        drawStoryCardOverlay(
            canvas = canvas,
            widthPx = widthPx,
            heightPx = heightPx,
            config = config,
            primaryInkArgb = inkPreset.primaryInk.toArgb(),
            secondaryInkArgb = inkPreset.secondaryInk.toArgb(),
            mutedInkArgb = inkPreset.mutedInk.toArgb(),
            accentInkArgb = inkPreset.accentInk.toArgb(),
            typefaces = typefaces,
            signatureStrokes = signatureStrokes
        )
        return bitmap
    }

    fun savePngToShareCache(
        context: Context,
        bitmap: Bitmap,
        nowMs: Long = System.currentTimeMillis()
    ): File {
        val dir = File(context.cacheDir, SHARED_CARDS_DIR).apply { mkdirs() }
        pruneOldCachedCards(dir)
        val file = File(dir, "story_card_$nowMs.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return file
    }

    fun uriForSharedCard(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun savePngToGallery(
        context: Context,
        bitmap: Bitmap,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Uri> = runCatching {
        val fileName = "TypewriterNotes_$nowMs.png"
        val resolver = context.contentResolver
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/Typewriter Notes"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val itemUri = resolver.insert(collection, values)
            ?: error("Unable to create MediaStore entry")

        try {
            resolver.openOutputStream(itemUri)?.use { stream ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                    "PNG compression failed"
                }
            } ?: error("Unable to open gallery output stream")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(itemUri, doneValues, null, null)
            }
            itemUri
        } catch (t: Throwable) {
            resolver.delete(itemUri, null, null)
            throw t
        }
    }

    internal fun computeBorderInsetPx(widthPx: Int): Float =
        (widthPx * 0.048f).coerceAtLeast(18f)

    internal fun computeContentPaddingPx(widthPx: Int, showBorder: Boolean): Float {
        val base = widthPx * 0.115f
        return if (showBorder) base else (widthPx * 0.095f)
    }

    internal fun computeBaseBodySizePx(widthPx: Int, aspectRatio: StoryAspectRatio): Float {
        val factor = when (aspectRatio) {
            StoryAspectRatio.STORY_9_16 -> 0.044f
            StoryAspectRatio.PORTRAIT_4_5 -> 0.041f
            StoryAspectRatio.SQUARE_1_1 -> 0.039f
        }
        return (widthPx * factor).coerceIn(14f, 54f)
    }

    internal fun computeFittedBodySizePx(
        quoteLength: Int,
        baseSizePx: Float,
        minSizePx: Float
    ): Float {
        val scale = when {
            quoteLength > 900 -> 0.62f
            quoteLength > 600 -> 0.72f
            quoteLength > 360 -> 0.82f
            quoteLength > 180 -> 0.92f
            else -> 1.0f
        }
        return (baseSizePx * scale).coerceAtLeast(minSizePx)
    }

    internal fun formatDateStamp(epochMs: Long): String {
        val fmt = SimpleDateFormat("MMM dd, yyyy", Locale.US)
        return fmt.format(Date(epochMs)).uppercase(Locale.US)
    }

    internal fun buildAttributionLine(subtitle: String): String {
        val clean = subtitle.trim()
        return if (clean.isEmpty()) "" else "— $clean"
    }

    private fun resolveTypefaces(context: Context, fontPresetId: String): TypefacePair {
        val courier = runCatching { ResourcesCompat.getFont(context, R.font.courier_prime_regular) }
            .getOrNull() ?: Typeface.MONOSPACE
        val specialElite = runCatching { ResourcesCompat.getFont(context, R.font.special_elite_regular) }
            .getOrNull() ?: courier
        val ibmPlex = runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_mono_regular) }
            .getOrNull() ?: Typeface.MONOSPACE

        return when (fontPresetId) {
            VintageTypographyCatalog.ID_DISTRESSED_ELITE -> TypefacePair(specialElite, specialElite, ibmPlex)
            VintageTypographyCatalog.ID_ARCHIVAL_COURIER -> TypefacePair(courier, courier, ibmPlex)
            VintageTypographyCatalog.ID_TECHNICAL_MONO -> TypefacePair(ibmPlex, ibmPlex, ibmPlex)
            VintageTypographyCatalog.ID_EDITORIAL_SERIF -> TypefacePair(Typeface.SERIF, Typeface.SERIF, ibmPlex)
            VintageTypographyCatalog.ID_CLEAN_SANS -> TypefacePair(Typeface.SANS_SERIF, Typeface.SANS_SERIF, ibmPlex)
            else -> TypefacePair(specialElite, courier, ibmPlex)
        }
    }

    private fun drawStoryCardOverlay(
        canvas: Canvas,
        widthPx: Int,
        heightPx: Int,
        config: StoryCardConfig,
        primaryInkArgb: Int,
        secondaryInkArgb: Int,
        mutedInkArgb: Int,
        accentInkArgb: Int,
        typefaces: TypefacePair,
        signatureStrokes: List<SignatureStroke>
    ) {
        val borderInset = computeBorderInsetPx(widthPx)
        val contentMargin = computeContentPaddingPx(widthPx, config.showBorder)
        val contentWidth = (widthPx - contentMargin * 2f).toInt().coerceAtLeast(64)

        if (config.showBorder) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedInkArgb
                alpha = 95
                style = Paint.Style.STROKE
                strokeWidth = (widthPx * 0.0022f).coerceAtLeast(1.2f)
            }
            canvas.drawRect(
                borderInset,
                borderInset,
                widthPx - borderInset,
                heightPx - borderInset,
                borderPaint
            )

            val innerInset = borderInset + (widthPx * 0.007f).coerceAtLeast(3.5f)
            val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentInkArgb
                alpha = 65
                style = Paint.Style.STROKE
                strokeWidth = (widthPx * 0.0012f).coerceAtLeast(0.8f)
            }
            canvas.drawRect(
                innerInset,
                innerInset,
                widthPx - innerInset,
                heightPx - innerInset,
                innerPaint
            )
        }

        val topLimit = if (config.showBorder) borderInset + widthPx * 0.055f else heightPx * 0.07f
        val bottomReserve = if (config.showBorder) borderInset + widthPx * 0.085f else heightPx * 0.09f
        val metaTextSize = (widthPx * 0.021f).coerceIn(9f, 24f)

        var topCursorY = topLimit
        if (config.showDateStamp) {
            val dateText = formatDateStamp(config.dateStampEpochMs)
            val datePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedInkArgb
                textSize = metaTextSize
                letterSpacing = 0.14f
                typeface = typefaces.metadataTypeface
                textAlign = when (config.textAlignment) {
                    StoryTextAlignment.CENTER -> Paint.Align.CENTER
                    else -> Paint.Align.LEFT
                }
            }
            val dateX = when (config.textAlignment) {
                StoryTextAlignment.CENTER -> widthPx * 0.5f
                else -> contentMargin
            }
            canvas.drawText(dateText, dateX, topCursorY + metaTextSize, datePaint)

            val ruleY = topCursorY + metaTextSize + widthPx * 0.024f
            val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentInkArgb
                alpha = 78
                strokeWidth = (widthPx * 0.0015f).coerceAtLeast(1f)
            }
            if (config.textAlignment == StoryTextAlignment.CENTER) {
                val halfRule = widthPx * 0.12f
                canvas.drawLine(widthPx * 0.5f - halfRule, ruleY, widthPx * 0.5f + halfRule, ruleY, rulePaint)
            } else {
                canvas.drawLine(contentMargin, ruleY, contentMargin + widthPx * 0.22f, ruleY, rulePaint)
            }
            topCursorY = ruleY + widthPx * 0.045f
        }

        val availableCenterHeight = (heightPx - bottomReserve - topCursorY).coerceAtLeast(80f)
        val layoutAlignment = when (config.textAlignment) {
            StoryTextAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
            StoryTextAlignment.LEFT,
            StoryTextAlignment.JUSTIFIED -> Layout.Alignment.ALIGN_NORMAL
        }

        val cleanTitle = config.title.trim()
        val cleanQuote = config.quoteText.trim().ifEmpty { "Begin typing your story..." }
        val attribution = buildAttributionLine(config.subtitle)

        val titleSizePx = (widthPx * 0.056f).coerceIn(16f, 64f)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryInkArgb
            textSize = titleSizePx
            typeface = Typeface.create(typefaces.titleTypeface, Typeface.NORMAL)
        }
        val titleLayout = if (cleanTitle.isNotEmpty()) {
            StaticLayout.Builder
                .obtain(cleanTitle, 0, cleanTitle.length, titlePaint, contentWidth)
                .setAlignment(layoutAlignment)
                .setLineSpacing(0f, 1.18f)
                .build()
        } else {
            null
        }

        val attrSizePx = (widthPx * 0.029f).coerceIn(11f, 34f)
        val attrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryInkArgb
            textSize = attrSizePx
            typeface = Typeface.create(typefaces.bodyTypeface, Typeface.ITALIC)
        }
        val attrLayout = if (attribution.isNotEmpty()) {
            StaticLayout.Builder
                .obtain(attribution, 0, attribution.length, attrPaint, contentWidth)
                .setAlignment(layoutAlignment)
                .setLineSpacing(0f, 1.2f)
                .build()
        } else {
            null
        }

        val titleGap = if (titleLayout != null) widthPx * 0.032f else 0f
        val attrGap = if (attrLayout != null) widthPx * 0.036f else 0f
        val maxBodyHeight = (
            availableCenterHeight -
                (titleLayout?.height ?: 0) -
                titleGap -
                (attrLayout?.height ?: 0) -
                attrGap
            ).coerceAtLeast(48f)

        val baseBodySize = computeBaseBodySizePx(widthPx, config.aspectRatio)
        val minBodySize = (widthPx * 0.024f).coerceAtLeast(10f)
        var bodySize = computeFittedBodySizePx(cleanQuote.length, baseBodySize, minBodySize)
        var bodyLayout = buildBodyLayout(cleanQuote, bodySize, contentWidth, primaryInkArgb, typefaces.bodyTypeface, layoutAlignment, config.textAlignment)
        while (bodyLayout.height > maxBodyHeight && bodySize > minBodySize) {
            bodySize = (bodySize * 0.90f).coerceAtLeast(minBodySize)
            bodyLayout = buildBodyLayout(cleanQuote, bodySize, contentWidth, primaryInkArgb, typefaces.bodyTypeface, layoutAlignment, config.textAlignment)
        }

        val totalBlockHeight = (titleLayout?.height ?: 0) + titleGap + bodyLayout.height + attrGap + (attrLayout?.height ?: 0)
        var drawY = topCursorY + ((availableCenterHeight - totalBlockHeight) * 0.44f).coerceAtLeast(0f)

        if (titleLayout != null) {
            canvas.save()
            canvas.translate(contentMargin, drawY)
            titleLayout.draw(canvas)
            canvas.restore()
            drawY += titleLayout.height + titleGap
        }

        canvas.save()
        canvas.clipRect(contentMargin, drawY, widthPx - contentMargin, (heightPx - bottomReserve).coerceAtLeast(drawY + 1f))
        canvas.translate(contentMargin, drawY)
        bodyLayout.draw(canvas)
        canvas.restore()
        drawY += bodyLayout.height + attrGap

        if (attrLayout != null && drawY + attrLayout.height <= heightPx - bottomReserve + 8f) {
            canvas.save()
            canvas.translate(contentMargin, drawY)
            attrLayout.draw(canvas)
            canvas.restore()
            drawY += attrLayout.height
        }

        if (config.includeSignature && signatureStrokes.isNotEmpty()) {
            val sigWidth = (widthPx * 0.28f).coerceAtLeast(64f)
            val sigHeight = sigWidth * 0.34f
            val sigLeft = widthPx - contentMargin - sigWidth
            val maxSigTop = (heightPx - bottomReserve - sigHeight - widthPx * 0.015f).coerceAtLeast(topCursorY)
            val sigTop = minOf(drawY + widthPx * 0.025f, maxSigTop)
            SignatureStorage.drawSignatureOnCanvas(
                canvas = canvas,
                strokes = signatureStrokes,
                left = sigLeft,
                top = sigTop,
                width = sigWidth,
                height = sigHeight,
                colorArgb = secondaryInkArgb,
                strokeWidthPx = (widthPx * 0.0038f).coerceIn(1.5f, 4.2f)
            )
        }

        if (config.showWatermark) {
            val watermarkSize = (widthPx * 0.019f).coerceIn(8.5f, 22f)
            val watermarkY = if (config.showBorder) {
                heightPx - borderInset - widthPx * 0.032f
            } else {
                heightPx - heightPx * 0.045f
            }
            val watermarkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedInkArgb
                alpha = 185
                textSize = watermarkSize
                letterSpacing = 0.08f
                typeface = typefaces.metadataTypeface
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(StoryCardConfig.WATERMARK_TEXT, widthPx * 0.5f, watermarkY, watermarkPaint)
        }
    }

    private fun buildBodyLayout(
        text: String,
        textSizePx: Float,
        contentWidth: Int,
        inkArgb: Int,
        typeface: Typeface,
        alignment: Layout.Alignment,
        storyAlignment: StoryTextAlignment
    ): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkArgb
            textSize = textSizePx
            this.typeface = typeface
        }
        val builder = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, contentWidth)
            .setAlignment(alignment)
            .setLineSpacing(0f, 1.38f)
        if (storyAlignment == StoryTextAlignment.JUSTIFIED && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
        }
        return builder.build()
    }

    private fun pruneOldCachedCards(dir: File) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        if (files.size > MAX_CACHED_CARDS) {
            files.drop(MAX_CACHED_CARDS).forEach { it.delete() }
        }
    }
}
