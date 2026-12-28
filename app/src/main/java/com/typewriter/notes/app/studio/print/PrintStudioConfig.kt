package com.typewriter.notes.app.studio.print

import androidx.compose.runtime.Immutable
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog

/**
 * Standard and vintage print page sizes in PostScript points (72 pt = 1 inch).
 */
enum class PrintPageSize(
    val id: String,
    val label: String,
    val widthPt: Int,
    val heightPt: Int
) {
    A4(id = "a4", label = "A4", widthPt = 595, heightPt = 842),
    A5(id = "a5", label = "A5", widthPt = 420, heightPt = 595),
    A6(id = "a6", label = "A6", widthPt = 298, heightPt = 420),
    LETTER(id = "letter", label = "Letter", widthPt = 612, heightPt = 792),
    POSTCARD_4X6(id = "postcard_4x6", label = "4×6 Postcard", widthPt = 288, heightPt = 432),
    RECEIPT(id = "receipt", label = "Receipt", widthPt = 226, heightPt = 640),
    BOOKMARK(id = "bookmark", label = "Bookmark", widthPt = 144, heightPt = 504);

    val aspectFloat: Float
        get() = widthPt.toFloat() / heightPt.toFloat()
}

/**
 * Margin density presets scaled proportionally to page width.
 */
enum class PrintMarginScale(
    val id: String,
    val label: String,
    val widthFraction: Float
) {
    COMPACT(id = "compact", label = "Compact", widthFraction = 0.068f),
    NORMAL(id = "normal", label = "Normal", widthFraction = 0.098f),
    WIDE(id = "wide", label = "Wide", widthFraction = 0.138f)
}

/**
 * Immutable configuration driving multi-page PDF generation, print spooling, and live preview.
 */
@Immutable
data class PrintStudioConfig(
    val pageSize: PrintPageSize = PrintPageSize.A4,
    val paperStyleId: String? = null,
    val fontPresetId: String = VintageTypographyCatalog.ID_CLASSIC_MONO,
    val inkColorId: String = VintageTypographyCatalog.DEFAULT_INK_ID,
    val showBorder: Boolean = true,
    val showDateStamp: Boolean = true,
    val showPageNumbers: Boolean = true,
    val showHeaderTitle: Boolean = true,
    val includeSignature: Boolean = false,
    val marginScale: PrintMarginScale = PrintMarginScale.NORMAL,
    val title: String = "",
    val subtitle: String = "",
    val bodyText: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
)
