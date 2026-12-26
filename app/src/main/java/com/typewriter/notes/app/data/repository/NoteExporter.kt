package com.typewriter.notes.app.data.repository

import com.typewriter.notes.app.data.local.NoteWithRelations
import com.typewriter.notes.app.engine.editor.HeadingLevel
import com.typewriter.notes.app.engine.editor.InlineStyleType
import com.typewriter.notes.app.engine.editor.RichDocumentData
import com.typewriter.notes.app.engine.editor.RichInlineSpan

/**
 * Formats single notes into clean `.txt` or standard `.md` (Markdown) representations.
 */
object NoteExporter {

    fun toPlainText(item: NoteWithRelations): String = buildString {
        val note = item.note
        val title = note.title.trim()
        val subtitle = note.subtitle.trim()

        if (title.isNotEmpty()) {
            appendLine(title)
            appendLine("=".repeat(title.length.coerceIn(4, 48)))
        }
        if (subtitle.isNotEmpty()) {
            appendLine(subtitle)
        }
        if (title.isNotEmpty() || subtitle.isNotEmpty()) {
            appendLine()
        }
        append(note.contentPlain.trimEnd())
        if (item.category != null || item.labels.isNotEmpty()) {
            appendLine()
            appendLine()
            item.category?.let { appendLine("Category: ${it.name}") }
            if (item.labels.isNotEmpty()) {
                appendLine("Labels: ${item.labels.joinToString(", ") { "#${it.name}" }}")
            }
        }
    }.trimEnd()

    fun toMarkdown(item: NoteWithRelations): String = buildString {
        val note = item.note
        val doc = note.toRichDocument()
        val title = note.title.trim()
        val subtitle = note.subtitle.trim()

        if (title.isNotEmpty()) {
            appendLine("# $title")
        }
        if (subtitle.isNotEmpty()) {
            appendLine("_${subtitle}_")
        }
        if (title.isNotEmpty() || subtitle.isNotEmpty()) {
            appendLine()
        }

        append(renderMarkdownBody(doc))

        if (item.category != null || item.labels.isNotEmpty()) {
            appendLine()
            appendLine()
            appendLine("---")
            item.category?.let { appendLine("**Category:** ${it.name}") }
            if (item.labels.isNotEmpty()) {
                appendLine("**Labels:** ${item.labels.joinToString(" ") { "`#${it.name}`" }}")
            }
        }
    }.trimEnd()

    internal fun renderMarkdownBody(doc: RichDocumentData): String {
        val text = doc.text
        if (text.isEmpty()) return ""

        val out = StringBuilder(text.length + 64)
        var lineStart = 0
        while (lineStart <= text.length) {
            val nextNewline = text.indexOf('\n', lineStart)
            val lineEnd = if (nextNewline == -1) text.length else nextNewline
            val rawLine = text.substring(lineStart, lineEnd)

            val heading = doc.headingSpans.firstOrNull { lineStart in it.start until it.end || it.start == lineStart }?.level
                ?: HeadingLevel.BODY

            val lineContentStart: Int
            val prefix = when {
                rawLine.startsWith("• ") -> {
                    lineContentStart = lineStart + 2
                    "- "
                }
                rawLine.startsWith("[ ] ") -> {
                    lineContentStart = lineStart + 4
                    "- [ ] "
                }
                rawLine.startsWith("[x] ", ignoreCase = true) -> {
                    lineContentStart = lineStart + 4
                    "- [x] "
                }
                else -> {
                    lineContentStart = lineStart
                    when (heading) {
                        HeadingLevel.H1 -> "# "
                        HeadingLevel.H2 -> "## "
                        HeadingLevel.H3 -> "### "
                        HeadingLevel.BODY -> ""
                    }
                }
            }

            out.append(prefix)
            out.append(renderInlineMarkdownSegment(text, lineContentStart, lineEnd, doc.inlineSpans))

            if (nextNewline == -1) break
            out.append('\n')
            lineStart = nextNewline + 1
        }
        return out.toString()
    }

    private fun renderInlineMarkdownSegment(
        text: String,
        segStart: Int,
        segEnd: Int,
        spans: List<RichInlineSpan>
    ): String {
        if (segEnd <= segStart) return ""
        val relevant = spans.filter { it.end > segStart && it.start < segEnd }
        if (relevant.isEmpty()) return text.substring(segStart, segEnd)

        val boundaries = sortedSetOf(segStart, segEnd)
        for (span in relevant) {
            boundaries.add(span.start.coerceIn(segStart, segEnd))
            boundaries.add(span.end.coerceIn(segStart, segEnd))
        }
        val pts = boundaries.toList()
        val sb = StringBuilder()

        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            if (b <= a) continue
            val chunk = text.substring(a, b)
            val active = relevant.filter { it.start <= a && it.end >= b }
            val link = active.firstOrNull { it.style == InlineStyleType.LINK && !it.url.isNullOrBlank() }

            var formatted = chunk
            if (active.any { it.style == InlineStyleType.BOLD }) formatted = "**$formatted**"
            if (active.any { it.style == InlineStyleType.ITALIC }) formatted = "*$formatted*"
            if (active.any { it.style == InlineStyleType.STRIKETHROUGH }) formatted = "~~$formatted~~"
            if (active.any { it.style == InlineStyleType.UNDERLINE }) formatted = "<u>$formatted</u>"
            if (link != null) formatted = "[$formatted](${link.url})"
            sb.append(formatted)
        }
        return sb.toString()
    }

    fun suggestedFileName(noteTitle: String, extension: String): String {
        val base = noteTitle.trim()
            .ifEmpty { "typecraft-note" }
            .replace(Regex("[^a-zA-Z0-9._-]+"), "-")
            .trim('-')
            .take(40)
            .ifEmpty { "typecraft-note" }
        return "$base.$extension"
    }
}
