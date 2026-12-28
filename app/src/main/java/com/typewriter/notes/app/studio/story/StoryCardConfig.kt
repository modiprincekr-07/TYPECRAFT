package com.typewriter.notes.app.studio.story

import androidx.compose.runtime.Immutable
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog

/**
 * Supported export dimensions for Shareable Story Cards.
 */
enum class StoryAspectRatio(
    val id: String,
    val label: String,
    val widthPx: Int,
    val heightPx: Int
) {
    STORY_9_16(
        id = "story_9_16",
        label = "9:16 Story",
        widthPx = 1080,
        heightPx = 1920
    ),
    SQUARE_1_1(
        id = "square_1_1",
        label = "1:1 Square",
        widthPx = 1080,
        heightPx = 1080
    ),
    PORTRAIT_4_5(
        id = "portrait_4_5",
        label = "4:5 Portrait",
        widthPx = 1080,
        heightPx = 1350
    );

    val aspectFloat: Float
        get() = widthPx.toFloat() / heightPx.toFloat()
}

/**
 * Text alignment options for Story Card quote composition.
 */
enum class StoryTextAlignment(
    val id: String,
    val label: String
) {
    LEFT(id = "left", label = "Left"),
    CENTER(id = "center", label = "Center"),
    JUSTIFIED(id = "justified", label = "Justified")
}

/**
 * Immutable Story Card configuration driving both live scaled preview and high-res PNG export.
 */
@Immutable
data class StoryCardConfig(
    val aspectRatio: StoryAspectRatio = StoryAspectRatio.STORY_9_16,
    val paperStyleId: String? = null,
    val fontPresetId: String = VintageTypographyCatalog.ID_CLASSIC_MONO,
    val inkColorId: String = VintageTypographyCatalog.DEFAULT_INK_ID,
    val textAlignment: StoryTextAlignment = StoryTextAlignment.LEFT,
    val showDateStamp: Boolean = true,
    val showWatermark: Boolean = true,
    val showBorder: Boolean = true,
    val includeSignature: Boolean = false,
    val title: String = "",
    val quoteText: String = "",
    val subtitle: String = "",
    val dateStampEpochMs: Long = System.currentTimeMillis()
) {
    companion object {
        const val WATERMARK_TEXT = "Typed on Typewriter Notes"

        /**
         * Uses the active editor text selection if non-blank; otherwise falls back to [fullBodyText].
         */
        fun resolveQuoteSelection(
            fullBodyText: String,
            selectionStart: Int,
            selectionEnd: Int
        ): String {
            if (fullBodyText.isEmpty()) return ""
            val safeStart = minOf(selectionStart, selectionEnd).coerceIn(0, fullBodyText.length)
            val safeEnd = maxOf(selectionStart, selectionEnd).coerceIn(0, fullBodyText.length)
            if (safeEnd > safeStart) {
                val selected = fullBodyText.substring(safeStart, safeEnd).trim()
                if (selected.isNotEmpty()) return selected
            }
            return fullBodyText.trim()
        }
    }
}
