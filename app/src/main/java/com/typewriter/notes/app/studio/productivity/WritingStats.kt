package com.typewriter.notes.app.studio.productivity

import androidx.compose.runtime.Immutable
import com.typewriter.notes.app.data.local.NoteWithRelations
import com.typewriter.notes.app.engine.editor.RichTextController
import java.util.Locale

@Immutable
data class WritingStatsSnapshot(
    val wordCount: Int,
    val charCount: Int,
    val charCountNoSpaces: Int,
    val paragraphCount: Int,
    val lineCount: Int,
    val readingTimeMinutes: Int,
    val readingTimeLabel: String,
    val checklistTotal: Int,
    val checklistCompleted: Int
)

@Immutable
data class LibraryWritingSummary(
    val activeNoteCount: Int,
    val favouriteCount: Int,
    val pinnedCount: Int,
    val totalWords: Int,
    val totalChars: Int,
    val totalParagraphs: Int,
    val totalReadingMinutes: Int
)

/**
 * Pure-Kotlin writing telemetry calculator for single dispatches and full library archives.
 */
object WritingStats {

    const val WORDS_PER_MINUTE = 200

    fun countWords(text: String): Int {
        if (text.isBlank()) return 0
        var count = 0
        var inWord = false
        for (ch in text) {
            if (ch.isWhitespace()) {
                inWord = false
            } else if (!inWord) {
                inWord = true
                count++
            }
        }
        return count
    }

    fun countParagraphs(text: String): Int {
        if (text.isBlank()) return 0
        return text.lineSequence().count { it.isNotBlank() }
    }

    fun estimateReadingMinutes(wordCount: Int): Int {
        if (wordCount <= 0) return 0
        return ((wordCount + WORDS_PER_MINUTE - 1) / WORDS_PER_MINUTE).coerceAtLeast(1)
    }

    fun formatReadingTimeLabel(wordCount: Int): String = when {
        wordCount <= 0 -> "0 min"
        wordCount < 100 -> "< 1 min"
        else -> "${estimateReadingMinutes(wordCount)} min"
    }

    fun analyze(
        title: String = "",
        subtitle: String = "",
        body: String
    ): WritingStatsSnapshot {
        val totalWords = countWords(title) + countWords(subtitle) + countWords(body)
        val totalChars = title.length + subtitle.length + body.length
        val noSpaces = countNonWhitespaceChars(title) +
            countNonWhitespaceChars(subtitle) +
            countNonWhitespaceChars(body)
        val paragraphs = countParagraphs(body)
        val lines = if (body.isEmpty()) 0 else body.count { it == '\n' } + 1
        val checklistItems = RichTextController.extractChecklistItems(body)
        val completed = checklistItems.count { it.isChecked }

        return WritingStatsSnapshot(
            wordCount = totalWords,
            charCount = totalChars,
            charCountNoSpaces = noSpaces,
            paragraphCount = paragraphs,
            lineCount = lines,
            readingTimeMinutes = estimateReadingMinutes(totalWords),
            readingTimeLabel = formatReadingTimeLabel(totalWords),
            checklistTotal = checklistItems.size,
            checklistCompleted = completed
        )
    }

    fun summarizeLibrary(notes: List<NoteWithRelations>): LibraryWritingSummary {
        val active = notes.filter { !it.note.isTrashed }
        var totalWords = 0
        var totalChars = 0
        var totalParagraphs = 0
        var favourites = 0
        var pinned = 0

        for (item in active) {
            val n = item.note
            if (n.isFavourite) favourites++
            if (n.isPinnedInApp) pinned++
            totalWords += countWords(n.title) + countWords(n.subtitle) + countWords(n.contentPlain)
            totalChars += n.title.length + n.subtitle.length + n.contentPlain.length
            totalParagraphs += countParagraphs(n.contentPlain)
        }

        return LibraryWritingSummary(
            activeNoteCount = active.size,
            favouriteCount = favourites,
            pinnedCount = pinned,
            totalWords = totalWords,
            totalChars = totalChars,
            totalParagraphs = totalParagraphs,
            totalReadingMinutes = estimateReadingMinutes(totalWords)
        )
    }

    private fun countNonWhitespaceChars(text: String): Int {
        var count = 0
        for (ch in text) {
            if (!ch.isWhitespace()) count++
        }
        return count
    }
}

/**
 * Pure-Kotlin case-insensitive in-note search helper returning exact character ranges for highlighting.
 */
object InNoteSearchEngine {

    fun findMatches(text: String, query: String): List<IntRange> {
        val needle = query.trim()
        if (text.isEmpty() || needle.isEmpty()) return emptyList()

        val hayLower = text.lowercase(Locale.US)
        val needleLower = needle.lowercase(Locale.US)
        val matches = ArrayList<IntRange>()
        var index = hayLower.indexOf(needleLower, startIndex = 0)
        while (index >= 0) {
            val endExclusive = index + needleLower.length
            matches += index until endExclusive
            index = hayLower.indexOf(needleLower, startIndex = endExclusive.coerceAtLeast(index + 1))
        }
        return matches
    }

    fun nextMatchIndex(currentIndex: Int, matchCount: Int): Int {
        if (matchCount <= 0) return -1
        return (currentIndex + 1).mod(matchCount)
    }

    fun previousMatchIndex(currentIndex: Int, matchCount: Int): Int {
        if (matchCount <= 0) return -1
        return if (currentIndex <= 0) matchCount - 1 else currentIndex - 1
    }
}
