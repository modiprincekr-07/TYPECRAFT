package com.typewriter.notes.app.engine.editor

/**
 * Pure-Kotlin JSON serializer/deserializer for [RichDocumentData] and clean plain-text
 * notification preview generator. Zero Android framework dependencies for fast JVM testing.
 */
object RichTextSerializer {

    private val CHECKED_LINE_REGEX = Regex("^(\\s*)(?:\\[x]|☑)\\s+", RegexOption.IGNORE_CASE)
    private val UNCHECKED_LINE_REGEX = Regex("^(\\s*)(?:\\[ ]|☐)\\s+")

    fun serialize(doc: RichDocumentData): String {
        val sb = StringBuilder(doc.text.length + doc.inlineSpans.size * 36 + 64)
        sb.append("{\"v\":1,\"text\":")
        appendJsonString(sb, doc.text)
        sb.append(",\"spans\":[")
        doc.inlineSpans.forEachIndexed { index, span ->
            if (index > 0) sb.append(',')
            sb.append("{\"s\":").append(span.start)
            sb.append(",\"e\":").append(span.end)
            sb.append(",\"t\":")
            appendJsonString(sb, span.style.tag)
            if (span.url != null) {
                sb.append(",\"u\":")
                appendJsonString(sb, span.url)
            }
            sb.append('}')
        }
        sb.append("],\"headings\":[")
        doc.headingSpans.forEachIndexed { index, heading ->
            if (index > 0) sb.append(',')
            sb.append("{\"s\":").append(heading.start)
            sb.append(",\"e\":").append(heading.end)
            sb.append(",\"l\":")
            appendJsonString(sb, heading.level.prefixTag)
            sb.append('}')
        }
        sb.append("]}")
        return sb.toString()
    }

    fun deserialize(raw: String?): RichDocumentData {
        if (raw.isNullOrBlank()) return RichDocumentData()
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) {
            return RichDocumentData(text = raw)
        }
        return try {
            val root = SimpleJsonParser(trimmed).parseObject()
            val text = root["text"] as? String ?: ""
            val maxLen = text.length

            val spansRaw = root["spans"] as? List<*> ?: emptyList<Any?>()
            val inlineSpans = spansRaw.mapNotNull { item ->
                val obj = item as? Map<*, *> ?: return@mapNotNull null
                val s = (obj["s"] as? Number)?.toInt()?.coerceIn(0, maxLen) ?: return@mapNotNull null
                val e = (obj["e"] as? Number)?.toInt()?.coerceIn(0, maxLen) ?: return@mapNotNull null
                val style = InlineStyleType.fromTag(obj["t"] as? String) ?: return@mapNotNull null
                if (e <= s) return@mapNotNull null
                val url = obj["u"] as? String
                RichInlineSpan(start = s, end = e, style = style, url = url)
            }

            val headingsRaw = root["headings"] as? List<*> ?: emptyList<Any?>()
            val headingSpans = headingsRaw.mapNotNull { item ->
                val obj = item as? Map<*, *> ?: return@mapNotNull null
                val s = (obj["s"] as? Number)?.toInt()?.coerceIn(0, maxLen) ?: return@mapNotNull null
                val e = (obj["e"] as? Number)?.toInt()?.coerceIn(0, maxLen) ?: return@mapNotNull null
                val level = HeadingLevel.fromTag(obj["l"] as? String)
                if (level == HeadingLevel.BODY || e <= s) return@mapNotNull null
                RichHeadingSpan(start = s, end = e, level = level)
            }

            RichDocumentData(
                text = text,
                inlineSpans = inlineSpans,
                headingSpans = headingSpans
            )
        } catch (_: Throwable) {
            RichDocumentData(text = raw)
        }
    }

    /**
     * Generates a clean, human-readable single-line or multi-line plain-text preview
     * suitable for Android notification bodies and note cards.
     */
    fun toPlainTextPreview(
        subtitle: String,
        body: RichDocumentData,
        maxLength: Int = 240
    ): String {
        val scanLimit = (maxLength * 3).coerceAtLeast(360)
        val snippet = if (body.text.length > scanLimit) {
            body.text.substring(0, scanLimit)
        } else {
            body.text
        }
        val cleanedLines = snippet
            .lineSequence()
            .map { line ->
                line
                    .replace(CHECKED_LINE_REGEX, "$1✓ ")
                    .replace(UNCHECKED_LINE_REGEX, "$1☐ ")
                    .trim()
            }
            .filter { it.isNotEmpty() }
            .take(12)
            .toList()

        val joinedBody = cleanedLines.joinToString("\n")
        val combined = when {
            subtitle.isNotBlank() && joinedBody.isNotBlank() -> "${subtitle.trim()} — $joinedBody"
            joinedBody.isNotBlank() -> joinedBody
            else -> subtitle.trim()
        }
        return if (combined.length <= maxLength) {
            combined
        } else {
            combined.take((maxLength - 1).coerceAtLeast(1)).trimEnd() + "…"
        }
    }

    private fun appendJsonString(sb: StringBuilder, value: String) {
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch < ' ') {
                        sb.append(String.format("\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }

    private class SimpleJsonParser(private val src: String) {
        private var pos = 0

        fun parseObject(): Map<String, Any?> {
            skipWhitespace()
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                skipWhitespace()
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Unexpected char at $pos")
                }
            }
            throw IllegalArgumentException("Unterminated JSON object")
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                skipWhitespace()
                list.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Unexpected char in array at $pos")
                }
            }
            throw IllegalArgumentException("Unterminated JSON array")
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            return when (peek()) {
                '"' -> parseString()
                '{' -> parseObject()
                '[' -> parseArray()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                else -> parseNumber()
            }
        }

        private fun parseString(): String {
            expect('"')
            val out = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return out.toString()
                    '\\' -> {
                        if (pos >= src.length) throw IllegalArgumentException("Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"' -> out.append('"')
                            '\\' -> out.append('\\')
                            '/' -> out.append('/')
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000C')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            'u' -> {
                                val hex = src.substring(pos, pos + 4)
                                out.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> out.append(esc)
                        }
                    }
                    else -> out.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (peek() == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            var isDouble = false
            if (pos < src.length && src[pos] == '.') {
                isDouble = true
                pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val token = src.substring(start, pos)
            return if (isDouble) token.toDouble() else token.toLong()
        }

        private fun parseBoolean(): Boolean {
            return if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else if (src.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                throw IllegalArgumentException("Invalid boolean at $pos")
            }
        }

        private fun parseNull(): Any? {
            if (src.startsWith("null", pos)) {
                pos += 4
                return null
            }
            throw IllegalArgumentException("Invalid null at $pos")
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun peek(): Char = if (pos < src.length) src[pos] else '\u0000'

        private fun expect(expected: Char) {
            if (pos >= src.length || src[pos] != expected) {
                throw IllegalArgumentException("Expected '$expected' at $pos")
            }
            pos++
        }
    }
}
