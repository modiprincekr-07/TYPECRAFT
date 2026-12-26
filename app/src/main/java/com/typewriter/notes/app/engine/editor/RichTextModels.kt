package com.typewriter.notes.app.engine.editor

import androidx.compose.runtime.Immutable

/**
 * Paragraph-level heading levels supported on Body lines.
 */
enum class HeadingLevel(val prefixTag: String) {
    BODY("body"),
    H1("h1"),
    H2("h2"),
    H3("h3");

    companion object {
        fun fromTag(tag: String?): HeadingLevel =
            entries.firstOrNull { it.prefixTag == tag } ?: BODY
    }
}

/**
 * Inline formatting styles applicable to character ranges inside the Body text.
 */
enum class InlineStyleType(val tag: String) {
    BOLD("b"),
    ITALIC("i"),
    UNDERLINE("u"),
    STRIKETHROUGH("s"),
    LINK("link");

    companion object {
        fun fromTag(tag: String?): InlineStyleType? =
            entries.firstOrNull { it.tag == tag }
    }
}

/**
 * Line list/checklist classification parsed from line prefixes.
 */
enum class LineListKind {
    NONE,
    BULLET,
    NUMBERED,
    CHECKLIST_UNCHECKED,
    CHECKLIST_CHECKED
}

/**
 * Character-indexed inline style span (`[start, end)` half-open).
 */
@Immutable
data class RichInlineSpan(
    val start: Int,
    val end: Int,
    val style: InlineStyleType,
    val url: String? = null
)

/**
 * Paragraph-indexed heading span (`[start, end)` half-open aligned to line bounds).
 */
@Immutable
data class RichHeadingSpan(
    val start: Int,
    val end: Int,
    val level: HeadingLevel
)

/**
 * Structured rich note payload ready for serialization and Room persistence.
 */
@Immutable
data class RichDocumentData(
    val text: String = "",
    val inlineSpans: List<RichInlineSpan> = emptyList(),
    val headingSpans: List<RichHeadingSpan> = emptyList()
)

/**
 * Complete editor draft snapshot covering structured fields and formatting metadata.
 */
@Immutable
data class RichNoteDraft(
    val title: String = "",
    val subtitle: String = "",
    val body: RichDocumentData = RichDocumentData()
)
