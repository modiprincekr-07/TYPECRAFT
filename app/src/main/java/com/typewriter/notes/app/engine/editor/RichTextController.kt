package com.typewriter.notes.app.engine.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.typewriter.notes.app.ui.theme.TypecraftColorPalette
import kotlin.math.max
import kotlin.math.min

data class RichEditResult(
    val document: RichDocumentData,
    val selection: TextRange,
    val preserveComposition: Boolean
)

data class ChecklistNotificationItem(
    val checklistIndex: Int,
    val lineStartOffset: Int,
    val text: String,
    val isChecked: Boolean
)

/**
 * Pure rich-text document engine managing inline spans, paragraph headings, lists/checklists,
 * URL auto-detection, diff-based edit propagation, and [AnnotatedString] rendering.
 */
object RichTextController {

    const val URL_ANNOTATION_TAG = "TYPECRAFT_URL"

    private const val BULLET_PREFIX = "• "
    private const val CHECK_UNCHECKED_PREFIX = "[ ] "
    private const val CHECK_CHECKED_PREFIX = "[x] "
    private const val CHECKBOX_UNICODE_UNCHECKED = "☐ "
    private const val CHECKBOX_UNICODE_CHECKED = "☑ "
    private val NUMBERED_PREFIX_REGEX = Regex("^(\\s*)(\\d+)\\.\\s")
    private val CHECKLIST_PREFIX_REGEX = Regex("^(\\s*)(?:\\[([ xX])]|([☐☑]))\\s")
    private val BULLET_PREFIX_REGEX = Regex("^(\\s*)[•\\-*]\\s")
    private val AUTO_HYPHEN_BULLET_REGEX = Regex("^(\\s*)- $")
    private val AUTO_BRACKET_CHECKBOX_REGEX = Regex("^(\\s*)\\[] ?$")
    private val INLINE_BOLD_REGEX = Regex("(?<=^|[\\s(\\[\"'_<])\\*([^\\s*\\n](?:[^*\\n]*?[^\\s*\\n])?)\\*(?=[\\s.,!?;:)\\]\"'_<]|$)")
    private val INLINE_UNDERLINE_REGEX = Regex("(?<=^|[\\s(\\[\"'*<])_([^\\s_\\n](?:[^_\\n]*?[^\\s_\\n])?)_(?=[\\s.,!?;:)\\]\"'*<]|$)")
    private val INLINE_ITALIC_REGEX = Regex("(?<=^|[\\s(\\[\"*_<])'([^\\s'\\n](?:[^'\\n]*?[^\\s'\\n])?)'(?=[\\s.,!?;:)\\]\"*_>]|$)")
    private val INLINE_STRIKE_REGEX = Regex("<([^\\s<>\\n](?:[^<>\\n]*?[^\\s<>\\n])?)>")
    private val AUTO_URL_REGEX = Regex("(https?://[^\\s<>()\"']+)|(www\\.[^\\s<>()\"']+)")

    fun applyTextEdit(
        currentDoc: RichDocumentData,
        previousSelection: TextRange,
        incomingValue: TextFieldValue,
        activeTypingStyles: Set<InlineStyleType>
    ): RichEditResult {
        val oldText = currentDoc.text
        val newText = incomingValue.text

        if (oldText == newText) {
            return RichEditResult(
                document = currentDoc,
                selection = clampSelection(incomingValue.selection, newText.length),
                preserveComposition = true
            )
        }

        val (editStart, oldEditEnd, newEditEnd) = computeEditBounds(oldText, newText)
        val delta = newEditEnd - oldEditEnd

        // Check for smart list continuation on single Enter keystroke
        val insertedSegment = newText.substring(editStart, newEditEnd)
        if (delta == 1 && insertedSegment == "\n" && editStart == oldEditEnd) {
            val continuation = tryApplyListContinuation(
                currentDoc = currentDoc,
                newTextWithNewline = newText,
                newlineIndex = editStart
            )
            if (continuation != null) {
                return continuation
            }
        }

        // Shift inline spans around the diff
        val shiftedInline = shiftInlineSpans(
            spans = currentDoc.inlineSpans,
            editStart = editStart,
            oldEditEnd = oldEditEnd,
            newEditEnd = newEditEnd,
            activeTypingStyles = if (newEditEnd > editStart && insertedSegment != "\n") {
                activeTypingStyles
            } else {
                emptySet()
            }
        )

        // Shift heading spans and realign to paragraph boundaries
        val shiftedHeadings = shiftAndAlignHeadings(
            headings = currentDoc.headingSpans,
            oldText = oldText,
            newText = newText,
            editStart = editStart,
            oldEditEnd = oldEditEnd,
            newEditEnd = newEditEnd
        )

        val updatedDoc = RichDocumentData(
            text = newText,
            inlineSpans = coalesceInlineSpans(shiftedInline),
            headingSpans = alignHeadingSpansToParagraphs(newText, shiftedHeadings)
        )
        var currentSelection = clampSelection(incomingValue.selection, newText.length)
        var finalDoc = updatedDoc
        var didAutoTransform = false

        // Smart auto-lists (`- ` -> `• `, `[]`/`[] ` -> `☐ `) & inline delimiters (`*bold*`, `_under_`, `'italic'`, `<strike>`)
        if (delta > 0 && currentSelection.collapsed) {
            val cursor = currentSelection.end.coerceIn(0, finalDoc.text.length)
            val lineStart = findLineStart(finalDoc.text, cursor)
            val beforeCursor = finalDoc.text.substring(lineStart, cursor)

            val bulletMatch = AUTO_HYPHEN_BULLET_REGEX.find(beforeCursor)
            if (bulletMatch != null) {
                val spaces = bulletMatch.groups[1]!!.value
                val replaceEnd = lineStart + beforeCursor.length
                val replaced = replaceTextSpan(
                    doc = finalDoc,
                    replaceStart = lineStart + spaces.length,
                    replaceEnd = replaceEnd,
                    replacement = BULLET_PREFIX,
                    newSelection = TextRange(lineStart + spaces.length + BULLET_PREFIX.length)
                )
                finalDoc = replaced.document
                currentSelection = replaced.selection
                didAutoTransform = true
            } else {
                val boxMatch = AUTO_BRACKET_CHECKBOX_REGEX.find(beforeCursor)
                if (boxMatch != null) {
                    val spaces = boxMatch.groups[1]!!.value
                    val replaceEnd = lineStart + beforeCursor.length
                    val replaced = replaceTextSpan(
                        doc = finalDoc,
                        replaceStart = lineStart + spaces.length,
                        replaceEnd = replaceEnd,
                        replacement = CHECKBOX_UNICODE_UNCHECKED,
                        newSelection = TextRange(lineStart + spaces.length + CHECKBOX_UNICODE_UNCHECKED.length)
                    )
                    finalDoc = replaced.document
                    currentSelection = replaced.selection
                    didAutoTransform = true
                }
            }

            if (insertedSegment.any { it == '*' || it == '_' || it == '\'' || it == '>' } || delta > 2) {
                val formatted = applyDelimitedInlineStyles(
                    doc = finalDoc,
                    selection = currentSelection,
                    scanFromOffset = editStart
                )
                if (formatted.document != finalDoc) {
                    finalDoc = formatted.document
                    currentSelection = formatted.selection
                    didAutoTransform = true
                }
            }
        }

        return RichEditResult(
            document = finalDoc,
            selection = currentSelection,
            preserveComposition = !didAutoTransform
        )
    }

    fun toggleHeading(
        doc: RichDocumentData,
        selection: TextRange,
        targetLevel: HeadingLevel
    ): RichDocumentData {
        val text = doc.text
        val lineRanges = lineRangesForSelection(text, selection)
        if (lineRanges.isEmpty()) return doc

        val currentLevels = lineRanges.map { range ->
            headingAtOffset(doc, range.start)
        }
        val allAlreadyTarget = currentLevels.all { it == targetLevel }
        val resolvedLevel = if (allAlreadyTarget) HeadingLevel.BODY else targetLevel

        val updated = doc.headingSpans.toMutableList()
        for (lineRange in lineRanges) {
            val lineStart = lineRange.start
            val lineEndExclusive = lineRange.endExclusive
            updated.removeAll { spansOverlap(it.start, it.end, lineStart, lineEndExclusive) || it.start == lineStart }
            if (resolvedLevel != HeadingLevel.BODY && lineEndExclusive > lineStart) {
                updated.add(
                    RichHeadingSpan(
                        start = lineStart,
                        end = lineEndExclusive,
                        level = resolvedLevel
                    )
                )
            }
        }
        return doc.copy(headingSpans = alignHeadingSpansToParagraphs(text, updated))
    }

    fun toggleInlineStyle(
        doc: RichDocumentData,
        selection: TextRange,
        style: InlineStyleType,
        activeTypingStyles: Set<InlineStyleType>
    ): Pair<RichDocumentData, Set<InlineStyleType>> {
        if (selection.collapsed) {
            val nextActive = if (style in activeTypingStyles) {
                activeTypingStyles - style
            } else {
                activeTypingStyles + style
            }
            return doc to nextActive
        }

        val selStart = min(selection.start, selection.end).coerceIn(0, doc.text.length)
        val selEnd = max(selection.start, selection.end).coerceIn(0, doc.text.length)
        if (selEnd <= selStart) return doc to activeTypingStyles

        val isFullyStyled = isRangeCoveredByStyle(doc.inlineSpans, selStart, selEnd, style)
        val nextSpans = if (isFullyStyled) {
            removeStyleFromRange(doc.inlineSpans, selStart, selEnd, style)
        } else {
            doc.inlineSpans + RichInlineSpan(start = selStart, end = selEnd, style = style)
        }

        return doc.copy(inlineSpans = coalesceInlineSpans(nextSpans)) to activeTypingStyles
    }

    fun toggleList(
        doc: RichDocumentData,
        selection: TextRange,
        targetKind: LineListKind
    ): RichEditResult {
        val text = doc.text
        val ranges = lineRangesForSelection(text, selection)
        if (ranges.isEmpty()) {
            val prefix = when (targetKind) {
                LineListKind.BULLET -> BULLET_PREFIX
                LineListKind.NUMBERED -> "1. "
                LineListKind.CHECKLIST_UNCHECKED, LineListKind.CHECKLIST_CHECKED -> CHECK_UNCHECKED_PREFIX
                LineListKind.NONE -> ""
            }
            if (prefix.isEmpty()) return RichEditResult(doc, selection, preserveComposition = false)
            return replaceTextSpan(
                doc = doc,
                replaceStart = 0,
                replaceEnd = 0,
                replacement = prefix,
                newSelection = TextRange(prefix.length)
            )
        }

        val allAlreadyKind = ranges.all { range ->
            val lineText = text.substring(range.start, range.endExclusive)
            val kind = parseLineListKind(lineText)
            when (targetKind) {
                LineListKind.CHECKLIST_UNCHECKED ->
                    kind == LineListKind.CHECKLIST_UNCHECKED || kind == LineListKind.CHECKLIST_CHECKED
                else -> kind == targetKind
            }
        }

        var workingDoc = doc
        var selStart = min(selection.start, selection.end)
        var selEnd = max(selection.start, selection.end)
        var cumulativeDelta = 0

        ranges.forEachIndexed { lineOrd, originalRange ->
            val adjustedStart = (originalRange.start + cumulativeDelta).coerceIn(0, workingDoc.text.length)
            val adjustedEnd = (originalRange.endExclusive + cumulativeDelta).coerceIn(adjustedStart, workingDoc.text.length)
            val lineText = workingDoc.text.substring(adjustedStart, adjustedEnd)
            val existingPrefixLen = listPrefixLength(lineText)

            val newPrefix = if (allAlreadyKind) {
                ""
            } else {
                when (targetKind) {
                    LineListKind.BULLET -> BULLET_PREFIX
                    LineListKind.NUMBERED -> "${lineOrd + 1}. "
                    LineListKind.CHECKLIST_UNCHECKED, LineListKind.CHECKLIST_CHECKED -> CHECK_UNCHECKED_PREFIX
                    LineListKind.NONE -> ""
                }
            }

            val deltaForLine = newPrefix.length - existingPrefixLen
            workingDoc = replaceTextSpan(
                doc = workingDoc,
                replaceStart = adjustedStart,
                replaceEnd = adjustedStart + existingPrefixLen,
                replacement = newPrefix,
                newSelection = TextRange.Zero
            ).document

            if (selStart >= adjustedStart + existingPrefixLen) {
                selStart += deltaForLine
            } else if (selStart > adjustedStart) {
                selStart = adjustedStart + newPrefix.length
            }

            if (selEnd >= adjustedStart + existingPrefixLen) {
                selEnd += deltaForLine
            } else if (selEnd > adjustedStart) {
                selEnd = adjustedStart + newPrefix.length
            }

            cumulativeDelta += deltaForLine
        }

        val finalSelection = clampSelection(
            if (selection.reversed) TextRange(selEnd, selStart) else TextRange(selStart, selEnd),
            workingDoc.text.length
        )
        return RichEditResult(
            document = workingDoc,
            selection = finalSelection,
            preserveComposition = false
        )
    }

    /**
     * Checks whether [offset] falls inside a `[ ]`, `[x]`, `☐`, or `☑` checkbox token at the start of a line.
     */
    fun isOffsetOnChecklistCheckbox(text: String, offset: Int): Boolean {
        if (text.isEmpty() || offset < 0 || offset > text.length) return false
        val lineStart = findLineStart(text, offset.coerceAtMost(text.length))
        val lineEnd = findLineEnd(text, lineStart)
        val lineText = text.substring(lineStart, lineEnd)
        val match = CHECKLIST_PREFIX_REGEX.find(lineText) ?: return false
        val boxStart = lineStart + match.groups[1]!!.value.length
        val tokenLen = if (match.groups[3] != null) 2 else 3
        val boxEnd = (boxStart + tokenLen).coerceAtMost(lineEnd)
        return offset in boxStart..boxEnd
    }

    /**
     * Toggles `[ ] `<->`[x] ` or `☐ `<->`☑ ` on the line containing [offset]. Returns null if not a checklist line.
     */
    fun toggleChecklistAtOffset(
        doc: RichDocumentData,
        offset: Int,
        currentSelection: TextRange
    ): RichEditResult? {
        val text = doc.text
        if (text.isEmpty()) return null
        val safeOffset = offset.coerceIn(0, text.length)
        val lineStart = findLineStart(text, safeOffset)
        val lineEnd = findLineEnd(text, lineStart)
        val lineText = text.substring(lineStart, lineEnd)
        val match = CHECKLIST_PREFIX_REGEX.find(lineText) ?: return null

        val leadingSpaces = match.groups[1]!!.value.length
        val unicodeSymbol = match.groups[3]?.value
        val newText = if (unicodeSymbol != null) {
            val markerIdx = lineStart + leadingSpaces
            val replacementChar = if (unicodeSymbol == "☑") '☐' else '☑'
            buildString(text.length) {
                append(text, 0, markerIdx)
                append(replacementChar)
                append(text, markerIdx + 1, text.length)
            }
        } else {
            val markerCharIndex = lineStart + leadingSpaces + 1
            val isChecked = match.groups[2]!!.value.equals("x", ignoreCase = true)
            val replacementChar = if (isChecked) ' ' else 'x'
            buildString(text.length) {
                append(text, 0, markerCharIndex)
                append(replacementChar)
                append(text, markerCharIndex + 1, text.length)
            }
        }
        return RichEditResult(
            document = doc.copy(text = newText),
            selection = clampSelection(currentSelection, newText.length),
            preserveComposition = false
        )
    }

    fun hasChecklistItems(text: String): Boolean {
        if (text.isEmpty()) return false
        return text.lineSequence().any { CHECKLIST_PREFIX_REGEX.containsMatchIn(it) }
    }

    fun areAllChecklistItemsChecked(text: String): Boolean {
        var foundAny = false
        for (line in text.lineSequence()) {
            val kind = parseLineListKind(line)
            if (kind == LineListKind.CHECKLIST_UNCHECKED) return false
            if (kind == LineListKind.CHECKLIST_CHECKED) foundAny = true
        }
        return foundAny
    }

    /**
     * Toggles the first unchecked checklist line (or the first checked line if all are already checked)
     * so checklist items can be checked directly from the pinned Android notification.
     */
    fun toggleFirstChecklistItem(doc: RichDocumentData): RichDocumentData? {
        if (doc.text.isEmpty()) return null
        var firstAnyOffset = -1
        var cursor = 0
        while (cursor <= doc.text.length) {
            val lineEnd = findLineEnd(doc.text, cursor)
            val line = doc.text.substring(cursor, lineEnd)
            val kind = parseLineListKind(line)
            if (kind == LineListKind.CHECKLIST_UNCHECKED) {
                return toggleChecklistAtOffset(doc, cursor, TextRange.Zero)?.document
            }
            if (kind == LineListKind.CHECKLIST_CHECKED && firstAnyOffset == -1) {
                firstAnyOffset = cursor
            }
            if (lineEnd >= doc.text.length) break
            cursor = lineEnd + 1
        }
        if (firstAnyOffset >= 0) {
            return toggleChecklistAtOffset(doc, firstAnyOffset, TextRange.Zero)?.document
        }
        return null
    }

    /**
     * Extracts every checklist line (`[ ]`, `[x]`, `☐`, `☑`) in top-to-bottom order so
     * notifications render each item vertically on its own clickable row.
     */
    fun extractChecklistItems(text: String): List<ChecklistNotificationItem> {
        if (text.isEmpty()) return emptyList()
        val items = ArrayList<ChecklistNotificationItem>()
        var cursor = 0
        var checklistIdx = 0
        while (cursor <= text.length) {
            val lineEnd = findLineEnd(text, cursor)
            val line = text.substring(cursor, lineEnd)
            val match = CHECKLIST_PREFIX_REGEX.find(line)
            if (match != null) {
                val isChecked = match.groups[2]?.value.equals("x", ignoreCase = true) ||
                    match.groups[3]?.value == "☑"
                val label = line.substring(match.range.last + 1).trim()
                items += ChecklistNotificationItem(
                    checklistIndex = checklistIdx,
                    lineStartOffset = cursor,
                    text = label,
                    isChecked = isChecked
                )
                checklistIdx++
            }
            if (lineEnd >= text.length) break
            cursor = lineEnd + 1
        }
        return items
    }

    /**
     * Extracts non-checklist plain lines (trimmed) for compact notification headers when a note mixes prose & checklists.
     */
    fun extractNonChecklistLines(text: String): List<String> {
        if (text.isEmpty()) return emptyList()
        return text.lineSequence()
            .filter { line -> line.isNotBlank() && !CHECKLIST_PREFIX_REGEX.containsMatchIn(line) }
            .map { it.trim() }
            .toList()
    }

    /**
     * Toggles the exact [checklistIndex]-th checklist item inside [doc], preserving cursor invariants.
     */
    fun toggleChecklistItemByIndex(doc: RichDocumentData, checklistIndex: Int): RichDocumentData? {
        if (checklistIndex < 0) return toggleFirstChecklistItem(doc)
        val item = extractChecklistItems(doc.text).getOrNull(checklistIndex) ?: return null
        return toggleChecklistAtOffset(doc, item.lineStartOffset, TextRange.Zero)?.document
    }

    fun applyLink(
        doc: RichDocumentData,
        selection: TextRange,
        rawUrl: String,
        optionalLabel: String = ""
    ): RichEditResult {
        val trimmedUrl = rawUrl.trim()
        if (trimmedUrl.isEmpty()) {
            return RichEditResult(doc, selection, preserveComposition = true)
        }
        val normalizedUrl = if (
            trimmedUrl.startsWith("http://", ignoreCase = true) ||
            trimmedUrl.startsWith("https://", ignoreCase = true) ||
            trimmedUrl.startsWith("mailto:", ignoreCase = true)
        ) {
            trimmedUrl
        } else {
            "https://$trimmedUrl"
        }

        if (!selection.collapsed) {
            val selStart = min(selection.start, selection.end).coerceIn(0, doc.text.length)
            val selEnd = max(selection.start, selection.end).coerceIn(0, doc.text.length)
            val updatedSpans = removeStyleFromRange(doc.inlineSpans, selStart, selEnd, InlineStyleType.LINK) +
                RichInlineSpan(
                    start = selStart,
                    end = selEnd,
                    style = InlineStyleType.LINK,
                    url = normalizedUrl
                )
            return RichEditResult(
                document = doc.copy(inlineSpans = coalesceInlineSpans(updatedSpans)),
                selection = clampSelection(selection, doc.text.length),
                preserveComposition = false
            )
        }

        val cursor = selection.start.coerceIn(0, doc.text.length)
        val label = optionalLabel.trim().ifEmpty { normalizedUrl }
        val inserted = replaceTextSpan(
            doc = doc,
            replaceStart = cursor,
            replaceEnd = cursor,
            replacement = label,
            newSelection = TextRange(cursor + label.length)
        )
        val linkSpan = RichInlineSpan(
            start = cursor,
            end = cursor + label.length,
            style = InlineStyleType.LINK,
            url = normalizedUrl
        )
        return inserted.copy(
            document = inserted.document.copy(
                inlineSpans = coalesceInlineSpans(inserted.document.inlineSpans + linkSpan)
            )
        )
    }

    fun headingAtOffset(doc: RichDocumentData, offset: Int): HeadingLevel {
        if (doc.text.isEmpty()) return HeadingLevel.BODY
        val lineStart = findLineStart(doc.text, offset.coerceIn(0, doc.text.length))
        return doc.headingSpans.firstOrNull { lineStart in it.start until it.end || it.start == lineStart }?.level
            ?: HeadingLevel.BODY
    }

    fun activeInlineStylesAt(
        doc: RichDocumentData,
        selection: TextRange,
        typingStyles: Set<InlineStyleType>
    ): Set<InlineStyleType> {
        if (selection.collapsed) {
            val offset = selection.start
            val atCursor = doc.inlineSpans
                .filter { offset > it.start && offset <= it.end }
                .map { it.style }
                .toSet()
            return atCursor + typingStyles
        }
        val selStart = min(selection.start, selection.end)
        val selEnd = max(selection.start, selection.end)
        return InlineStyleType.entries.filterTo(mutableSetOf()) { style ->
            isRangeCoveredByStyle(doc.inlineSpans, selStart, selEnd, style)
        }
    }

    fun listKindAtOffset(text: String, offset: Int): LineListKind {
        if (text.isEmpty()) return LineListKind.NONE
        val lineStart = findLineStart(text, offset.coerceIn(0, text.length))
        val lineEnd = findLineEnd(text, lineStart)
        return parseLineListKind(text.substring(lineStart, lineEnd))
    }

    fun linkAtOffset(doc: RichDocumentData, offset: Int): String? {
        val explicit = doc.inlineSpans.firstOrNull {
            it.style == InlineStyleType.LINK && offset in it.start..it.end && !it.url.isNullOrBlank()
        }?.url
        if (explicit != null) return explicit

        val detected = AUTO_URL_REGEX.findAll(doc.text).firstOrNull { match ->
            offset in match.range.first..(match.range.last + 1)
        }?.value ?: return null

        return if (detected.startsWith("www.", ignoreCase = true)) "https://$detected" else detected
    }

    /**
     * Builds the Compose [AnnotatedString] applied directly to `BasicTextField` so headings,
     * inline styles, links, and checked/unchecked lists render accurately and `TextLayoutResult`
     * remains the single source of truth for caret coordinates.
     */
    fun buildAnnotatedString(
        doc: RichDocumentData,
        colors: TypecraftColorPalette,
        searchMatches: List<IntRange> = emptyList(),
        activeSearchMatchIndex: Int = -1
    ): AnnotatedString {
        val text = doc.text
        return buildAnnotatedString {
            append(text)

            // Paragraph Heading styles (via SpanStyle to never disturb paragraph offsets)
            for (heading in doc.headingSpans) {
                val s = heading.start.coerceIn(0, text.length)
                val e = heading.end.coerceIn(s, text.length)
                if (e <= s) continue
                val style = when (heading.level) {
                    HeadingLevel.H1 -> SpanStyle(
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        color = colors.paperInkPrimary
                    )
                    HeadingLevel.H2 -> SpanStyle(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.paperInkPrimary
                    )
                    HeadingLevel.H3 -> SpanStyle(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.25.sp,
                        color = colors.paperAccentInk
                    )
                    HeadingLevel.BODY -> null
                }
                if (style != null) addStyle(style, s, e)
            }

            // List markers and checked-item strike styling
            var cursor = 0
            while (cursor <= text.length) {
                val lineEnd = findLineEnd(text, cursor)
                if (lineEnd > cursor) {
                    val line = text.substring(cursor, lineEnd)
                    val kind = parseLineListKind(line)
                    val prefixLen = listPrefixLength(line)
                    if (prefixLen > 0) {
                        val prefixEnd = (cursor + prefixLen).coerceAtMost(lineEnd)
                        addStyle(
                            SpanStyle(
                                color = if (kind == LineListKind.CHECKLIST_CHECKED) {
                                    colors.paperInkMuted
                                } else {
                                    colors.paperAccentInk
                                },
                                fontWeight = FontWeight.SemiBold
                            ),
                            cursor,
                            prefixEnd
                        )
                        if (kind == LineListKind.CHECKLIST_CHECKED && lineEnd > prefixEnd) {
                            addStyle(
                                SpanStyle(
                                    color = colors.paperInkMuted,
                                    textDecoration = TextDecoration.LineThrough
                                ),
                                prefixEnd,
                                lineEnd
                            )
                        }
                    }
                }
                if (lineEnd >= text.length) break
                cursor = lineEnd + 1
            }

            // Explicit inline spans
            for (span in doc.inlineSpans) {
                val s = span.start.coerceIn(0, text.length)
                val e = span.end.coerceIn(s, text.length)
                if (e <= s) continue
                when (span.style) {
                    InlineStyleType.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), s, e)
                    InlineStyleType.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), s, e)
                    InlineStyleType.UNDERLINE -> addStyle(
                        SpanStyle(textDecoration = TextDecoration.Underline),
                        s,
                        e
                    )
                    InlineStyleType.STRIKETHROUGH -> addStyle(
                        SpanStyle(textDecoration = TextDecoration.LineThrough),
                        s,
                        e
                    )
                    InlineStyleType.LINK -> {
                        addStyle(
                            SpanStyle(
                                color = colors.paperAccentInk,
                                textDecoration = TextDecoration.Underline
                            ),
                            s,
                            e
                        )
                        span.url?.let { url ->
                            addStringAnnotation(tag = URL_ANNOTATION_TAG, annotation = url, start = s, end = e)
                        }
                    }
                }
            }

            // Auto-detected URLs not already covered by explicit LINK spans
            val explicitLinks = doc.inlineSpans.filter { it.style == InlineStyleType.LINK }
            for (match in AUTO_URL_REGEX.findAll(text)) {
                val s = match.range.first
                val e = match.range.last + 1
                val alreadyAnnotated = explicitLinks.any { spansOverlap(it.start, it.end, s, e) }
                if (!alreadyAnnotated) {
                    val raw = match.value
                    val url = if (raw.startsWith("www.", ignoreCase = true)) "https://$raw" else raw
                    addStyle(
                        SpanStyle(
                            color = colors.paperAccentInk,
                            textDecoration = TextDecoration.Underline
                        ),
                        s,
                        e
                    )
                    addStringAnnotation(tag = URL_ANNOTATION_TAG, annotation = url, start = s, end = e)
                }
            }

            // Optional in-note search highlight spans
            if (searchMatches.isNotEmpty()) {
                val passiveBg = colors.capsuleAccent.copy(alpha = 0.24f)
                val activeBg = colors.capsuleAccent.copy(alpha = 0.48f)
                searchMatches.forEachIndexed { idx, range ->
                    val s = range.first.coerceIn(0, text.length)
                    val e = (range.last + 1).coerceIn(s, text.length)
                    if (e > s) {
                        addStyle(
                            SpanStyle(
                                background = if (idx == activeSearchMatchIndex) activeBg else passiveBg,
                                fontWeight = if (idx == activeSearchMatchIndex) FontWeight.SemiBold else null
                            ),
                            s,
                            e
                        )
                    }
                }
            }
        }
    }

    private fun tryApplyListContinuation(
        currentDoc: RichDocumentData,
        newTextWithNewline: String,
        newlineIndex: Int
    ): RichEditResult? {
        val prevLineStart = findLineStart(newTextWithNewline, newlineIndex)
        val prevLineText = newTextWithNewline.substring(prevLineStart, newlineIndex)
        val kind = parseLineListKind(prevLineText)
        if (kind == LineListKind.NONE) return null

        val prefixLen = listPrefixLength(prevLineText)
        val contentAfterPrefix = prevLineText.substring(prefixLen)

        // Empty list line + Enter -> clear the empty prefix and exit list cleanly
        if (contentAfterPrefix.isBlank()) {
            val withoutEmptyItem = buildString(newTextWithNewline.length) {
                append(newTextWithNewline, 0, prevLineStart)
                append(newTextWithNewline, newlineIndex + 1, newTextWithNewline.length)
            }
            val shiftedSpans = shiftInlineSpans(
                spans = currentDoc.inlineSpans,
                editStart = prevLineStart,
                oldEditEnd = newlineIndex,
                newEditEnd = prevLineStart,
                activeTypingStyles = emptySet()
            )
            val shiftedHeadings = alignHeadingSpansToParagraphs(
                withoutEmptyItem,
                shiftHeadingSpansRaw(currentDoc.headingSpans, prevLineStart, newlineIndex, prevLineStart)
            )
            return RichEditResult(
                document = RichDocumentData(
                    text = withoutEmptyItem,
                    inlineSpans = coalesceInlineSpans(shiftedSpans),
                    headingSpans = shiftedHeadings
                ),
                selection = TextRange(prevLineStart),
                preserveComposition = false
            )
        }

        val leadingSpaces = prevLineText.takeWhile { it == ' ' || it == '\t' }
        val nextPrefix = when (kind) {
            LineListKind.BULLET -> "$leadingSpaces$BULLET_PREFIX"
            LineListKind.CHECKLIST_UNCHECKED, LineListKind.CHECKLIST_CHECKED -> {
                val useUnicode = prevLineText.trimStart().startsWith("☐") || prevLineText.trimStart().startsWith("☑")
                "$leadingSpaces${if (useUnicode) CHECKBOX_UNICODE_UNCHECKED else CHECK_UNCHECKED_PREFIX}"
            }
            LineListKind.NUMBERED -> {
                val num = NUMBERED_PREFIX_REGEX.find(prevLineText)?.groups?.get(2)?.value?.toIntOrNull() ?: 1
                "$leadingSpaces${num + 1}. "
            }
            LineListKind.NONE -> ""
        }

        val insertPos = newlineIndex + 1
        val finalText = buildString(newTextWithNewline.length + nextPrefix.length) {
            append(newTextWithNewline, 0, insertPos)
            append(nextPrefix)
            append(newTextWithNewline, insertPos, newTextWithNewline.length)
        }
        val oldText = currentDoc.text
        val shiftedSpans = shiftInlineSpans(
            spans = currentDoc.inlineSpans,
            editStart = newlineIndex,
            oldEditEnd = newlineIndex,
            newEditEnd = newlineIndex + 1 + nextPrefix.length,
            activeTypingStyles = emptySet()
        )
        val shiftedHeadings = shiftAndAlignHeadings(
            headings = currentDoc.headingSpans,
            oldText = oldText,
            newText = finalText,
            editStart = newlineIndex,
            oldEditEnd = newlineIndex,
            newEditEnd = newlineIndex + 1 + nextPrefix.length
        )
        return RichEditResult(
            document = RichDocumentData(
                text = finalText,
                inlineSpans = coalesceInlineSpans(shiftedSpans),
                headingSpans = shiftedHeadings
            ),
            selection = TextRange(insertPos + nextPrefix.length),
            preserveComposition = false
        )
    }

    private fun replaceTextSpan(
        doc: RichDocumentData,
        replaceStart: Int,
        replaceEnd: Int,
        replacement: String,
        newSelection: TextRange
    ): RichEditResult {
        val safeStart = replaceStart.coerceIn(0, doc.text.length)
        val safeEnd = replaceEnd.coerceIn(safeStart, doc.text.length)
        val newText = buildString(doc.text.length - (safeEnd - safeStart) + replacement.length) {
            append(doc.text, 0, safeStart)
            append(replacement)
            append(doc.text, safeEnd, doc.text.length)
        }
        val newEditEnd = safeStart + replacement.length
        val shiftedSpans = shiftInlineSpans(
            spans = doc.inlineSpans,
            editStart = safeStart,
            oldEditEnd = safeEnd,
            newEditEnd = newEditEnd,
            activeTypingStyles = emptySet()
        )
        val shiftedHeadings = shiftAndAlignHeadings(
            headings = doc.headingSpans,
            oldText = doc.text,
            newText = newText,
            editStart = safeStart,
            oldEditEnd = safeEnd,
            newEditEnd = newEditEnd
        )
        return RichEditResult(
            document = RichDocumentData(
                text = newText,
                inlineSpans = coalesceInlineSpans(shiftedSpans),
                headingSpans = shiftedHeadings
            ),
            selection = clampSelection(newSelection, newText.length),
            preserveComposition = false
        )
    }

    private fun computeEditBounds(oldText: String, newText: String): Triple<Int, Int, Int> {
        val minLen = min(oldText.length, newText.length)
        var prefix = 0
        while (prefix < minLen && oldText[prefix] == newText[prefix]) {
            prefix++
        }
        var suffix = 0
        while (
            suffix < (minLen - prefix) &&
            oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]
        ) {
            suffix++
        }
        return Triple(prefix, oldText.length - suffix, newText.length - suffix)
    }

    private fun shiftInlineSpans(
        spans: List<RichInlineSpan>,
        editStart: Int,
        oldEditEnd: Int,
        newEditEnd: Int,
        activeTypingStyles: Set<InlineStyleType>
    ): List<RichInlineSpan> {
        val delta = newEditEnd - oldEditEnd
        val out = ArrayList<RichInlineSpan>(spans.size + activeTypingStyles.size)

        for (span in spans) {
            if (span.end <= editStart) {
                if (span.end > span.start) out.add(span)
            } else if (span.start >= oldEditEnd) {
                val ns = span.start + delta
                val ne = span.end + delta
                if (ne > ns) out.add(span.copy(start = ns, end = ne))
            } else {
                val ns = min(span.start, editStart)
                val ne = if (span.end >= oldEditEnd) {
                    span.end + delta
                } else {
                    editStart
                }
                if (ne > ns) out.add(span.copy(start = ns, end = ne))
            }
        }

        if (newEditEnd > editStart && activeTypingStyles.isNotEmpty()) {
            for (style in activeTypingStyles) {
                if (style != InlineStyleType.LINK) {
                    out.add(RichInlineSpan(start = editStart, end = newEditEnd, style = style))
                }
            }
        }
        return out
    }

    private fun shiftAndAlignHeadings(
        headings: List<RichHeadingSpan>,
        oldText: String,
        newText: String,
        editStart: Int,
        oldEditEnd: Int,
        newEditEnd: Int
    ): List<RichHeadingSpan> {
        if (headings.isEmpty() || newText.isEmpty()) return emptyList()
        val insertedText = newText.substring(editStart, newEditEnd)
        val pressedEnterAtLineEnd = insertedText.startsWith("\n") &&
            oldEditEnd == findLineEnd(oldText, editStart)

        val shifted = shiftHeadingSpansRaw(
            headings = headings,
            editStart = editStart,
            oldEditEnd = oldEditEnd,
            newEditEnd = newEditEnd,
            stopAtEditStartIfLineEnd = pressedEnterAtLineEnd
        )
        return alignHeadingSpansToParagraphs(newText, shifted)
    }

    private fun shiftHeadingSpansRaw(
        headings: List<RichHeadingSpan>,
        editStart: Int,
        oldEditEnd: Int,
        newEditEnd: Int,
        stopAtEditStartIfLineEnd: Boolean = false
    ): List<RichHeadingSpan> {
        val delta = newEditEnd - oldEditEnd
        val out = ArrayList<RichHeadingSpan>(headings.size)
        for (h in headings) {
            if (h.end <= editStart) {
                if (h.end > h.start) out.add(h)
            } else if (h.start >= oldEditEnd) {
                val ns = h.start + delta
                val ne = h.end + delta
                if (ne > ns) out.add(h.copy(start = ns, end = ne))
            } else {
                val ne = if (stopAtEditStartIfLineEnd) editStart else (h.end + delta)
                if (ne > h.start) out.add(h.copy(end = ne))
            }
        }
        return out
    }

    private fun alignHeadingSpansToParagraphs(
        text: String,
        headings: List<RichHeadingSpan>
    ): List<RichHeadingSpan> {
        if (text.isEmpty() || headings.isEmpty()) return emptyList()
        val aligned = LinkedHashMap<Int, RichHeadingSpan>()
        for (h in headings) {
            if (h.level == HeadingLevel.BODY) continue
            val anchor = h.start.coerceIn(0, text.length)
            val lineStart = findLineStart(text, anchor)
            val lineEnd = findLineEnd(text, lineStart)
            if (lineEnd > lineStart) {
                aligned[lineStart] = RichHeadingSpan(start = lineStart, end = lineEnd, level = h.level)
            }
        }
        return aligned.values.sortedBy { it.start }
    }

    private fun coalesceInlineSpans(spans: List<RichInlineSpan>): List<RichInlineSpan> {
        if (spans.isEmpty()) return emptyList()
        val grouped = spans
            .filter { it.end > it.start }
            .groupBy { it.style to it.url }

        val merged = ArrayList<RichInlineSpan>(spans.size)
        for ((key, group) in grouped) {
            val sorted = group.sortedWith(compareBy<RichInlineSpan> { it.start }.thenBy { it.end })
            var curStart = sorted[0].start
            var curEnd = sorted[0].end
            for (i in 1 until sorted.size) {
                val next = sorted[i]
                if (next.start <= curEnd) {
                    curEnd = max(curEnd, next.end)
                } else {
                    merged.add(RichInlineSpan(curStart, curEnd, key.first, key.second))
                    curStart = next.start
                    curEnd = next.end
                }
            }
            merged.add(RichInlineSpan(curStart, curEnd, key.first, key.second))
        }
        return merged.sortedWith(compareBy<RichInlineSpan> { it.start }.thenBy { it.end })
    }

    private fun isRangeCoveredByStyle(
        spans: List<RichInlineSpan>,
        start: Int,
        end: Int,
        style: InlineStyleType
    ): Boolean {
        val matching = spans
            .filter { it.style == style && it.end > start && it.start < end }
            .sortedBy { it.start }
        var coveredUntil = start
        for (span in matching) {
            if (span.start > coveredUntil) return false
            coveredUntil = max(coveredUntil, span.end)
            if (coveredUntil >= end) return true
        }
        return coveredUntil >= end
    }

    private fun removeStyleFromRange(
        spans: List<RichInlineSpan>,
        removeStart: Int,
        removeEnd: Int,
        style: InlineStyleType
    ): List<RichInlineSpan> {
        val out = ArrayList<RichInlineSpan>(spans.size + 1)
        for (span in spans) {
            if (span.style != style || !spansOverlap(span.start, span.end, removeStart, removeEnd)) {
                out.add(span)
                continue
            }
            if (span.start < removeStart) {
                out.add(span.copy(end = removeStart))
            }
            if (span.end > removeEnd) {
                out.add(span.copy(start = removeEnd))
            }
        }
        return out
    }

    fun parseLineListKind(lineText: String): LineListKind {
        val checklistMatch = CHECKLIST_PREFIX_REGEX.find(lineText)
        if (checklistMatch != null) {
            val bracketFlag = checklistMatch.groups[2]?.value
            val unicodeFlag = checklistMatch.groups[3]?.value
            val isChecked = bracketFlag?.equals("x", ignoreCase = true) == true || unicodeFlag == "☑"
            return if (isChecked) {
                LineListKind.CHECKLIST_CHECKED
            } else {
                LineListKind.CHECKLIST_UNCHECKED
            }
        }
        if (BULLET_PREFIX_REGEX.containsMatchIn(lineText)) return LineListKind.BULLET
        if (NUMBERED_PREFIX_REGEX.containsMatchIn(lineText)) return LineListKind.NUMBERED
        return LineListKind.NONE
    }

    private fun applyDelimitedInlineStyles(
        doc: RichDocumentData,
        selection: TextRange,
        scanFromOffset: Int
    ): RichEditResult {
        var workingDoc = doc
        var workingSel = selection
        val lineStart = findLineStart(workingDoc.text, scanFromOffset.coerceIn(0, workingDoc.text.length))
        val rules = arrayOf(
            INLINE_BOLD_REGEX to InlineStyleType.BOLD,
            INLINE_UNDERLINE_REGEX to InlineStyleType.UNDERLINE,
            INLINE_ITALIC_REGEX to InlineStyleType.ITALIC,
            INLINE_STRIKE_REGEX to InlineStyleType.STRIKETHROUGH
        )

        var safety = 0
        while (safety < 16) {
            safety++
            val safeLineStart = lineStart.coerceIn(0, workingDoc.text.length)
            val lineEnd = findLineEnd(workingDoc.text, safeLineStart)
            if (lineEnd <= safeLineStart) break
            val lineSlice = workingDoc.text.substring(safeLineStart, lineEnd)

            var earliestMatch: MatchResult? = null
            var earliestStyle: InlineStyleType? = null
            for ((regex, style) in rules) {
                val match = regex.find(lineSlice)
                if (match != null && (earliestMatch == null || match.range.first < earliestMatch.range.first)) {
                    earliestMatch = match
                    earliestStyle = style
                }
            }
            val match = earliestMatch ?: break
            val style = earliestStyle ?: break
            val innerText = match.groups[1]?.value ?: break

            val replaceStart = safeLineStart + match.range.first
            val replaceEnd = safeLineStart + match.range.last + 1
            val prevCursor = workingSel.end
            val newCursor = when {
                prevCursor >= replaceEnd -> (prevCursor - 2).coerceAtLeast(replaceStart + innerText.length)
                prevCursor > replaceStart -> (prevCursor - 1).coerceIn(replaceStart, replaceStart + innerText.length)
                else -> prevCursor
            }

            val stripped = replaceTextSpan(
                doc = workingDoc,
                replaceStart = replaceStart,
                replaceEnd = replaceEnd,
                replacement = innerText,
                newSelection = TextRange(newCursor)
            )
            val styledSpans = coalesceInlineSpans(
                stripped.document.inlineSpans + RichInlineSpan(
                    start = replaceStart,
                    end = replaceStart + innerText.length,
                    style = style
                )
            )
            workingDoc = stripped.document.copy(inlineSpans = styledSpans)
            workingSel = stripped.selection
        }

        return RichEditResult(
            document = workingDoc,
            selection = clampSelection(workingSel, workingDoc.text.length),
            preserveComposition = false
        )
    }

    fun listPrefixLength(lineText: String): Int {
        CHECKLIST_PREFIX_REGEX.find(lineText)?.let { return it.range.last + 1 }
        BULLET_PREFIX_REGEX.find(lineText)?.let { return it.range.last + 1 }
        NUMBERED_PREFIX_REGEX.find(lineText)?.let { return it.range.last + 1 }
        return 0
    }

    private data class LineBounds(
        val start: Int,
        val endExclusive: Int
    )

    private fun lineRangesForSelection(text: String, selection: TextRange): List<LineBounds> {
        if (text.isEmpty()) return emptyList()
        val selStart = min(selection.start, selection.end).coerceIn(0, text.length)
        val selEnd = max(selection.start, selection.end).coerceIn(0, text.length)
        val effectiveEnd = if (selEnd > selStart && selEnd > 0 && text[selEnd - 1] == '\n') {
            selEnd - 1
        } else {
            selEnd
        }

        val firstLineStart = findLineStart(text, selStart)
        val lastLineStart = findLineStart(text, effectiveEnd)
        val ranges = ArrayList<LineBounds>()
        var cursor = firstLineStart
        while (cursor <= lastLineStart && cursor <= text.length) {
            val lineEnd = findLineEnd(text, cursor)
            ranges.add(LineBounds(start = cursor, endExclusive = lineEnd))
            if (lineEnd >= text.length) break
            cursor = lineEnd + 1
        }
        return ranges
    }

    private fun findLineStart(text: String, offset: Int): Int {
        if (text.isEmpty() || offset <= 0) return 0
        val idx = text.lastIndexOf('\n', startIndex = (offset - 1).coerceAtMost(text.lastIndex))
        return if (idx == -1) 0 else idx + 1
    }

    private fun findLineEnd(text: String, lineStart: Int): Int {
        if (lineStart >= text.length) return text.length
        val idx = text.indexOf('\n', startIndex = lineStart)
        return if (idx == -1) text.length else idx
    }

    private fun spansOverlap(aStart: Int, aEnd: Int, bStart: Int, bEnd: Int): Boolean =
        aStart < bEnd && bStart < aEnd

    private fun clampSelection(selection: TextRange, maxLen: Int): TextRange =
        TextRange(
            start = selection.start.coerceIn(0, maxLen),
            end = selection.end.coerceIn(0, maxLen)
        )
}
