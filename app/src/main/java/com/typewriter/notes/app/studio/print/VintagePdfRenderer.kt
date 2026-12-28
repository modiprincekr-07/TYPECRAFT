package com.typewriter.notes.app.studio.print

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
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
 * Contiguous half-open line range `[startLine, endLineExclusive)` belonging to one printed PDF page.
 */
data class PdfPageSlice(
    val pageIndex: Int,
    val startLine: Int,
    val endLineExclusive: Int,
    val topOffsetPx: Int
)

/**
 * Summary of preview rendering returned for the Print Studio live page viewer.
 */
data class PdfPreviewPageResult(
    val bitmap: Bitmap,
    val pageIndex: Int,
    val totalPages: Int
)

/**
 * Multi-page vintage PDF renderer backed strictly by Android's built-in [PdfDocument],
 * reusing [PaperStyleRegistry], [VintageTypographyCatalog], and [PaperSurfaceRenderer].
 */
object VintagePdfRenderer {

    private const val SHARED_PDFS_DIR = "shared_pdfs"
    private const val MAX_CACHED_PDFS = 6

    private data class TypefaceSet(
        val title: Typeface,
        val body: Typeface,
        val metadata: Typeface
    )

    private data class PreparedLayout(
        val pageWidthPt: Int,
        val pageHeightPt: Int,
        val marginPt: Float,
        val borderInsetPt: Float,
        val contentWidthPt: Int,
        val topStartPt: Float,
        val subsequentTopStartPt: Float,
        val bottomReservePt: Float,
        val dateText: String?,
        val titleLayout: StaticLayout?,
        val subtitleLayout: StaticLayout?,
        val bodyLayout: StaticLayout?,
        val slices: List<PdfPageSlice>
    )

    fun computePageCount(
        context: Context,
        config: PrintStudioConfig,
        palette: TypecraftColorPalette
    ): Int {
        val inkPreset = VintageTypographyCatalog.resolveInkPreset(config.inkColorId, palette)
        val typefaces = resolveTypefaces(context, config.fontPresetId)
        val prepared = prepareLayout(
            config = config,
            primaryInkArgb = inkPreset.primaryInk.toArgb(),
            secondaryInkArgb = inkPreset.secondaryInk.toArgb(),
            typefaces = typefaces
        )
        return prepared.slices.size.coerceAtLeast(1)
    }

    fun renderPagePreviewBitmap(
        context: Context,
        config: PrintStudioConfig,
        palette: TypecraftColorPalette,
        pageIndex: Int,
        targetWidthPx: Int = 720
    ): PdfPreviewPageResult {
        val paperStyle = PaperStyleRegistry.resolveById(config.paperStyleId, palette)
        val inkPreset = VintageTypographyCatalog.resolveInkPreset(config.inkColorId, palette)
        val typefaces = resolveTypefaces(context, config.fontPresetId)

        val prepared = prepareLayout(
            config = config,
            primaryInkArgb = inkPreset.primaryInk.toArgb(),
            secondaryInkArgb = inkPreset.secondaryInk.toArgb(),
            typefaces = typefaces
        )
        val totalPages = prepared.slices.size.coerceAtLeast(1)
        val safePageIndex = pageIndex.coerceIn(0, totalPages - 1)

        val scale = (targetWidthPx.toFloat() / prepared.pageWidthPt.toFloat()).coerceIn(0.6f, 4.0f)
        val bmpW = (prepared.pageWidthPt * scale).toInt().coerceAtLeast(160)
        val bmpH = (prepared.pageHeightPt * scale).toInt().coerceAtLeast(160)

        val imageBitmap = ImageBitmap(bmpW, bmpH)
        val composeCanvas = ComposeCanvas(imageBitmap)
        val drawScope = CanvasDrawScope()

        drawScope.draw(
            density = Density(scale),
            layoutDirection = LayoutDirection.Ltr,
            canvas = composeCanvas,
            size = Size(bmpW.toFloat(), bmpH.toFloat())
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
        canvas.save()
        canvas.scale(scale, scale)
        drawPageOverlay(
            canvas = canvas,
            prepared = prepared,
            slice = prepared.slices[safePageIndex],
            totalPages = totalPages,
            config = config,
            secondaryInkArgb = inkPreset.secondaryInk.toArgb(),
            mutedInkArgb = inkPreset.mutedInk.toArgb(),
            accentInkArgb = inkPreset.accentInk.toArgb(),
            typefaces = typefaces,
            signatureStrokes = signatureStrokes
        )
        canvas.restore()

        return PdfPreviewPageResult(
            bitmap = bitmap,
            pageIndex = safePageIndex,
            totalPages = totalPages
        )
    }

    fun renderToPdfDocument(
        context: Context,
        config: PrintStudioConfig,
        palette: TypecraftColorPalette,
        cancellationSignal: CancellationSignal? = null
    ): PdfDocument {
        val paperStyle = PaperStyleRegistry.resolveById(config.paperStyleId, palette)
        val inkPreset = VintageTypographyCatalog.resolveInkPreset(config.inkColorId, palette)
        val typefaces = resolveTypefaces(context, config.fontPresetId)

        val prepared = prepareLayout(
            config = config,
            primaryInkArgb = inkPreset.primaryInk.toArgb(),
            secondaryInkArgb = inkPreset.secondaryInk.toArgb(),
            typefaces = typefaces
        )
        val totalPages = prepared.slices.size.coerceAtLeast(1)
        val pdf = PdfDocument()
        val signatureStrokes = if (config.includeSignature) {
            SignatureStorage.loadStrokes(context)
        } else {
            emptyList()
        }

        for (i in 0 until totalPages) {
            if (cancellationSignal?.isCanceled == true) break
            val pageInfo = PdfDocument.PageInfo.Builder(
                prepared.pageWidthPt,
                prepared.pageHeightPt,
                i + 1
            ).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            val drawScope = CanvasDrawScope()
            drawScope.draw(
                density = Density(1f),
                layoutDirection = LayoutDirection.Ltr,
                canvas = ComposeCanvas(canvas),
                size = Size(prepared.pageWidthPt.toFloat(), prepared.pageHeightPt.toFloat())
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

            drawPageOverlay(
                canvas = canvas,
                prepared = prepared,
                slice = prepared.slices[i],
                totalPages = totalPages,
                config = config,
                secondaryInkArgb = inkPreset.secondaryInk.toArgb(),
                mutedInkArgb = inkPreset.mutedInk.toArgb(),
                accentInkArgb = inkPreset.accentInk.toArgb(),
                typefaces = typefaces,
                signatureStrokes = signatureStrokes
            )
            pdf.finishPage(page)
        }
        return pdf
    }

    fun savePdfToShareCache(
        context: Context,
        pdfDocument: PdfDocument,
        titleHint: String,
        nowMs: Long = System.currentTimeMillis()
    ): File {
        val dir = File(context.cacheDir, SHARED_PDFS_DIR).apply { mkdirs() }
        pruneOldCachedPdfs(dir)
        val fileName = "${suggestedBaseName(titleHint)}_$nowMs.pdf"
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            pdfDocument.writeTo(out)
        }
        return file
    }

    fun uriForSharedPdf(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun savePdfToDownloads(
        context: Context,
        pdfDocument: PdfDocument,
        titleHint: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<String> = runCatching {
        val fileName = "${suggestedBaseName(titleHint)}_$nowMs.pdf"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(
                    MediaStore.Downloads.RELATIVE_PATH,
                    "${Environment.DIRECTORY_DOWNLOADS}/Typewriter Notes"
                )
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Unable to create Downloads entry")
            try {
                resolver.openOutputStream(itemUri)?.use { out ->
                    pdfDocument.writeTo(out)
                } ?: error("Unable to open PDF output stream")
                val doneValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(itemUri, doneValues, null, null)
                "Downloads/Typewriter Notes/$fileName"
            } catch (t: Throwable) {
                resolver.delete(itemUri, null, null)
                throw t
            }
        } else {
            val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: context.filesDir
            val outDir = File(baseDir, "Typewriter Notes").apply { mkdirs() }
            val outFile = File(outDir, fileName)
            FileOutputStream(outFile).use { out ->
                pdfDocument.writeTo(out)
            }
            outFile.absolutePath
        }
    }

    internal fun computeMarginPt(pageWidthPt: Int, marginScale: PrintMarginScale): Float =
        (pageWidthPt * marginScale.widthFraction).coerceIn(14f, pageWidthPt * 0.22f)

    internal fun computeBorderInsetPt(pageWidthPt: Int): Float =
        (pageWidthPt * 0.036f).coerceIn(6f, 24f)

    internal fun computeBodyFontSizePt(pageSize: PrintPageSize): Float = when (pageSize) {
        PrintPageSize.A4, PrintPageSize.LETTER -> 11.2f
        PrintPageSize.A5 -> 10.2f
        PrintPageSize.A6, PrintPageSize.POSTCARD_4X6 -> 9.2f
        PrintPageSize.RECEIPT -> 8.6f
        PrintPageSize.BOOKMARK -> 7.6f
    }

    internal fun paginateLineBreaks(
        lineTops: IntArray,
        lineBottoms: IntArray,
        firstPageAvailableHeight: Float,
        subsequentPageAvailableHeight: Float
    ): List<PdfPageSlice> {
        val totalLines = minOf(lineTops.size, lineBottoms.size)
        if (totalLines <= 0) {
            return listOf(PdfPageSlice(pageIndex = 0, startLine = 0, endLineExclusive = 0, topOffsetPx = 0))
        }

        val slices = ArrayList<PdfPageSlice>()
        var lineIdx = 0
        var pageIdx = 0

        while (lineIdx < totalLines) {
            val pageTopPx = lineTops[lineIdx]
            val available = if (pageIdx == 0) {
                firstPageAvailableHeight.coerceAtLeast(16f)
            } else {
                subsequentPageAvailableHeight.coerceAtLeast(16f)
            }
            var endIdx = lineIdx + 1
            while (endIdx < totalLines) {
                val candidateHeight = lineBottoms[endIdx] - pageTopPx
                if (candidateHeight <= available) {
                    endIdx++
                } else {
                    break
                }
            }
            slices += PdfPageSlice(
                pageIndex = pageIdx,
                startLine = lineIdx,
                endLineExclusive = endIdx,
                topOffsetPx = pageTopPx
            )
            lineIdx = endIdx
            pageIdx++
        }
        return slices
    }

    internal fun formatFooterLabel(pageNumber: Int, totalPages: Int): String =
        "Page $pageNumber of $totalPages"

    internal fun formatDateStamp(epochMs: Long): String =
        SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date(epochMs)).uppercase(Locale.US)

    internal fun suggestedBaseName(titleHint: String): String {
        val clean = titleHint.trim()
            .replace(Regex("[^a-zA-Z0-9._-]+"), "_")
            .trim('_')
            .take(32)
        return if (clean.isEmpty()) "Typewriter_Note" else clean
    }

    private fun prepareLayout(
        config: PrintStudioConfig,
        primaryInkArgb: Int,
        secondaryInkArgb: Int,
        typefaces: TypefaceSet
    ): PreparedLayout {
        val w = config.pageSize.widthPt
        val h = config.pageSize.heightPt
        val borderInset = computeBorderInsetPt(w)
        val rawMargin = computeMarginPt(w, config.marginScale)
        val marginPt = if (config.showBorder) maxOf(rawMargin, borderInset + 10f) else rawMargin
        val contentWidth = (w - marginPt * 2f).toInt().coerceAtLeast(48)

        val topStartPt = if (config.showBorder) borderInset + 16f else marginPt * 0.85f
        val footerReservePt = if (config.showPageNumbers || config.showBorder) {
            (if (config.showBorder) borderInset + 22f else 28f)
        } else {
            marginPt * 0.75f
        }

        val dateText = if (config.showDateStamp) formatDateStamp(config.timestampMillis) else null
        val cleanTitle = if (config.showHeaderTitle) config.title.trim() else ""
        val cleanSubtitle = if (config.showHeaderTitle) config.subtitle.trim() else ""

        val titleSizePt = (computeBodyFontSizePt(config.pageSize) * 1.62f).coerceIn(11f, 20f)
        val titleLayout = if (cleanTitle.isNotEmpty()) {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryInkArgb
                textSize = titleSizePt
                typeface = Typeface.create(typefaces.title, Typeface.NORMAL)
            }
            StaticLayout.Builder
                .obtain(cleanTitle, 0, cleanTitle.length, tp, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.15f)
                .build()
        } else {
            null
        }

        val subSizePt = (computeBodyFontSizePt(config.pageSize) * 0.96f).coerceIn(7f, 12f)
        val subtitleLayout = if (cleanSubtitle.isNotEmpty()) {
            val sp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryInkArgb
                textSize = subSizePt
                typeface = Typeface.create(typefaces.body, Typeface.ITALIC)
            }
            StaticLayout.Builder
                .obtain(cleanSubtitle, 0, cleanSubtitle.length, sp, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.18f)
                .build()
        } else {
            null
        }

        var firstPageHeaderConsumed = 0f
        if (dateText != null) firstPageHeaderConsumed += 14f
        if (titleLayout != null) firstPageHeaderConsumed += titleLayout.height + 6f
        if (subtitleLayout != null) firstPageHeaderConsumed += subtitleLayout.height + 6f
        if (firstPageHeaderConsumed > 0f) firstPageHeaderConsumed += 10f

        val subsequentTopStartPt = if (cleanTitle.isNotEmpty()) {
            topStartPt + 16f
        } else {
            topStartPt
        }

        val firstPageAvail = (h - footerReservePt - (topStartPt + firstPageHeaderConsumed)).coerceAtLeast(36f)
        val nextPageAvail = (h - footerReservePt - subsequentTopStartPt).coerceAtLeast(36f)

        val cleanBody = config.bodyText
        val bodyLayout = if (cleanBody.isNotEmpty()) {
            val bp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryInkArgb
                textSize = computeBodyFontSizePt(config.pageSize)
                typeface = typefaces.body
            }
            StaticLayout.Builder
                .obtain(cleanBody, 0, cleanBody.length, bp, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.35f)
                .build()
        } else {
            null
        }

        val slices = if (bodyLayout != null && bodyLayout.lineCount > 0) {
            val tops = IntArray(bodyLayout.lineCount) { idx -> bodyLayout.getLineTop(idx) }
            val bottoms = IntArray(bodyLayout.lineCount) { idx -> bodyLayout.getLineBottom(idx) }
            paginateLineBreaks(
                lineTops = tops,
                lineBottoms = bottoms,
                firstPageAvailableHeight = firstPageAvail,
                subsequentPageAvailableHeight = nextPageAvail
            )
        } else {
            listOf(PdfPageSlice(pageIndex = 0, startLine = 0, endLineExclusive = 0, topOffsetPx = 0))
        }

        return PreparedLayout(
            pageWidthPt = w,
            pageHeightPt = h,
            marginPt = marginPt,
            borderInsetPt = borderInset,
            contentWidthPt = contentWidth,
            topStartPt = topStartPt,
            subsequentTopStartPt = subsequentTopStartPt,
            bottomReservePt = footerReservePt,
            dateText = dateText,
            titleLayout = titleLayout,
            subtitleLayout = subtitleLayout,
            bodyLayout = bodyLayout,
            slices = slices
        )
    }

    private fun drawPageOverlay(
        canvas: Canvas,
        prepared: PreparedLayout,
        slice: PdfPageSlice,
        totalPages: Int,
        config: PrintStudioConfig,
        secondaryInkArgb: Int,
        mutedInkArgb: Int,
        accentInkArgb: Int,
        typefaces: TypefaceSet,
        signatureStrokes: List<SignatureStroke> = emptyList()
    ) {
        val w = prepared.pageWidthPt.toFloat()
        val h = prepared.pageHeightPt.toFloat()

        if (config.showBorder) {
            val inset = prepared.borderInsetPt
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedInkArgb
                alpha = 95
                style = Paint.Style.STROKE
                strokeWidth = 0.85f
            }
            canvas.drawRect(inset, inset, w - inset, h - inset, borderPaint)

            val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentInkArgb
                alpha = 60
                style = Paint.Style.STROKE
                strokeWidth = 0.45f
            }
            canvas.drawRect(inset + 2.5f, inset + 2.5f, w - inset - 2.5f, h - inset - 2.5f, innerPaint)
        }

        var cursorY = prepared.topStartPt
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInkArgb
            textSize = (computeBodyFontSizePt(config.pageSize) * 0.72f).coerceIn(6f, 8.5f)
            letterSpacing = 0.10f
            typeface = typefaces.metadata
        }

        if (slice.pageIndex == 0) {
            prepared.dateText?.let { date ->
                canvas.drawText(date, prepared.marginPt, cursorY + metaPaint.textSize, metaPaint)
                cursorY += 14f
            }
            prepared.titleLayout?.let { titleLayout ->
                canvas.save()
                canvas.translate(prepared.marginPt, cursorY)
                titleLayout.draw(canvas)
                canvas.restore()
                cursorY += titleLayout.height + 6f
            }
            prepared.subtitleLayout?.let { subLayout ->
                canvas.save()
                canvas.translate(prepared.marginPt, cursorY)
                subLayout.draw(canvas)
                canvas.restore()
                cursorY += subLayout.height + 6f
            }
            if (cursorY > prepared.topStartPt) {
                val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentInkArgb
                    alpha = 85
                    strokeWidth = 0.65f
                }
                canvas.drawLine(
                    prepared.marginPt,
                    cursorY + 2f,
                    prepared.marginPt + prepared.contentWidthPt * 0.28f,
                    cursorY + 2f,
                    rulePaint
                )
                cursorY += 10f
            }
        } else if (config.showHeaderTitle && config.title.isNotBlank()) {
            val runningTitle = config.title.trim()
            val headerPaint = TextPaint(metaPaint).apply {
                color = secondaryInkArgb
                alpha = 190
            }
            canvas.drawText(runningTitle.take(42), prepared.marginPt, cursorY + headerPaint.textSize, headerPaint)
            cursorY = prepared.subsequentTopStartPt
        }

        val bodyLayout = prepared.bodyLayout
        if (bodyLayout != null && slice.endLineExclusive > slice.startLine) {
            val sliceTopPx = bodyLayout.getLineTop(slice.startLine)
            val sliceBottomPx = bodyLayout.getLineBottom(slice.endLineExclusive - 1)
            val sliceHeight = (sliceBottomPx - sliceTopPx).toFloat()
            val maxClipBottom = (h - prepared.bottomReservePt).coerceAtLeast(cursorY + 1f)
            val clipBottom = minOf(cursorY + sliceHeight, maxClipBottom)

            canvas.save()
            canvas.clipRect(prepared.marginPt, cursorY, prepared.marginPt + prepared.contentWidthPt, clipBottom)
            canvas.translate(prepared.marginPt, cursorY - sliceTopPx)
            bodyLayout.draw(canvas)
            canvas.restore()
            cursorY = clipBottom
        }

        if (config.includeSignature &&
            signatureStrokes.isNotEmpty() &&
            slice.pageIndex == totalPages - 1
        ) {
            val sigW = (prepared.contentWidthPt * 0.34f).coerceIn(56f, 136f)
            val sigH = sigW * 0.34f
            val sigLeft = prepared.marginPt + prepared.contentWidthPt - sigW
            val maxTop = (h - prepared.bottomReservePt - sigH - 6f).coerceAtLeast(prepared.topStartPt)
            val sigTop = minOf(cursorY + 10f, maxTop)
            SignatureStorage.drawSignatureOnCanvas(
                canvas = canvas,
                strokes = signatureStrokes,
                left = sigLeft,
                top = sigTop,
                width = sigW,
                height = sigH,
                colorArgb = secondaryInkArgb,
                strokeWidthPx = 1.25f
            )
        }

        if (config.showPageNumbers) {
            val footerPaint = TextPaint(metaPaint).apply {
                textAlign = Paint.Align.CENTER
            }
            val footerY = if (config.showBorder) {
                h - prepared.borderInsetPt - 9f
            } else {
                h - 14f
            }
            canvas.drawText(
                formatFooterLabel(slice.pageIndex + 1, totalPages),
                w * 0.5f,
                footerY,
                footerPaint
            )
        }
    }

    private fun resolveTypefaces(context: Context, fontPresetId: String): TypefaceSet {
        val courier = runCatching { ResourcesCompat.getFont(context, R.font.courier_prime_regular) }
            .getOrNull() ?: Typeface.MONOSPACE
        val specialElite = runCatching { ResourcesCompat.getFont(context, R.font.special_elite_regular) }
            .getOrNull() ?: courier
        val ibmPlex = runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_mono_regular) }
            .getOrNull() ?: Typeface.MONOSPACE

        return when (fontPresetId) {
            VintageTypographyCatalog.ID_DISTRESSED_ELITE -> TypefaceSet(specialElite, specialElite, ibmPlex)
            VintageTypographyCatalog.ID_ARCHIVAL_COURIER -> TypefaceSet(courier, courier, ibmPlex)
            VintageTypographyCatalog.ID_TECHNICAL_MONO -> TypefaceSet(ibmPlex, ibmPlex, ibmPlex)
            VintageTypographyCatalog.ID_EDITORIAL_SERIF -> TypefaceSet(Typeface.SERIF, Typeface.SERIF, ibmPlex)
            VintageTypographyCatalog.ID_CLEAN_SANS -> TypefaceSet(Typeface.SANS_SERIF, Typeface.SANS_SERIF, ibmPlex)
            else -> TypefaceSet(specialElite, courier, ibmPlex)
        }
    }

    private fun pruneOldCachedPdfs(dir: File) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        if (files.size > MAX_CACHED_PDFS) {
            files.drop(MAX_CACHED_PDFS).forEach { it.delete() }
        }
    }
}
