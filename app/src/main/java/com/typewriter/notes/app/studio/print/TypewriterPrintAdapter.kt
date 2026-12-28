package com.typewriter.notes.app.studio.print

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.typewriter.notes.app.ui.theme.TypecraftColorPalette
import java.io.FileOutputStream

/**
 * Custom [PrintDocumentAdapter] wiring [VintagePdfRenderer] directly into Android's
 * system [PrintManager] spooler for physical printing or "Save as PDF".
 */
class TypewriterPrintAdapter(
    private val context: Context,
    private val config: PrintStudioConfig,
    private val palette: TypecraftColorPalette,
    private val jobName: String = config.title.ifBlank { "Typewriter_Note" }
) : PrintDocumentAdapter() {

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val pageCount = runCatching {
            VintagePdfRenderer.computePageCount(context, config, palette)
        }.getOrDefault(1)

        val info = PrintDocumentInfo.Builder("${VintagePdfRenderer.suggestedBaseName(jobName)}.pdf")
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(pageCount)
            .build()
        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback
    ) {
        val pdf = try {
            VintagePdfRenderer.renderToPdfDocument(
                context = context,
                config = config,
                palette = palette,
                cancellationSignal = cancellationSignal
            )
        } catch (t: Throwable) {
            callback.onWriteFailed(t.message ?: "Unable to render PDF")
            return
        }

        try {
            if (cancellationSignal?.isCanceled == true) {
                callback.onWriteCancelled()
                return
            }
            FileOutputStream(destination.fileDescriptor).use { out ->
                pdf.writeTo(out)
            }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (t: Throwable) {
            callback.onWriteFailed(t.message ?: "Failed to write PDF stream")
        } finally {
            pdf.close()
        }
    }

    companion object {
        fun print(
            context: Context,
            config: PrintStudioConfig,
            palette: TypecraftColorPalette
        ): Boolean {
            val activity = context.findActivity()
            val printHostContext = activity ?: context
            val printManager = printHostContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                ?: return false

            val safeJobName = "Typewriter Notes — ${config.title.ifBlank { "Untitled" }}"
            val adapter = TypewriterPrintAdapter(
                context = printHostContext,
                config = config,
                palette = palette,
                jobName = safeJobName
            )
            val attrs = PrintAttributes.Builder()
                .setMediaSize(mediaSizeFor(config.pageSize))
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .build()
            return runCatching {
                printManager.print(safeJobName, adapter, attrs)
                true
            }.getOrDefault(false)
        }

        private fun mediaSizeFor(pageSize: PrintPageSize): PrintAttributes.MediaSize = when (pageSize) {
            PrintPageSize.A4 -> PrintAttributes.MediaSize.ISO_A4
            PrintPageSize.A5 -> PrintAttributes.MediaSize.ISO_A5
            PrintPageSize.A6 -> PrintAttributes.MediaSize.ISO_A6
            PrintPageSize.LETTER -> PrintAttributes.MediaSize.NA_LETTER
            PrintPageSize.POSTCARD_4X6 -> PrintAttributes.MediaSize.NA_INDEX_4X6
            PrintPageSize.RECEIPT -> PrintAttributes.MediaSize(
                "TYPECRAFT_RECEIPT",
                "Receipt",
                (pageSize.widthPt * 1000) / 72,
                (pageSize.heightPt * 1000) / 72
            )
            PrintPageSize.BOOKMARK -> PrintAttributes.MediaSize(
                "TYPECRAFT_BOOKMARK",
                "Bookmark",
                (pageSize.widthPt * 1000) / 72,
                (pageSize.heightPt * 1000) / 72
            )
        }

        private tailrec fun Context.findActivity(): Activity? = when (this) {
            is Activity -> this
            is ContextWrapper -> baseContext.findActivity()
            else -> null
        }
    }
}
