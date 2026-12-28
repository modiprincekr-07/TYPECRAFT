package com.typewriter.notes.app.data.repository

import com.typewriter.notes.app.data.local.CategoryEntity
import com.typewriter.notes.app.data.local.LabelEntity
import com.typewriter.notes.app.data.local.NoteEntity
import com.typewriter.notes.app.data.local.NoteLabelCrossRef

data class BackupPayload(
    val version: Int,
    val exportedAtEpochMs: Long,
    val categories: List<CategoryEntity>,
    val labels: List<LabelEntity>,
    val notes: List<NoteEntity>,
    val crossRefs: List<NoteLabelCrossRef>
)

data class BackupImportResult(
    val notesImported: Int,
    val categoriesImported: Int,
    val labelsImported: Int,
    val notesSkipped: Int = 0
)

/**
 * Pure-Kotlin JSON serializer and parser for full offline TYPECRAFT library backups
 * (notes, categories, labels, and note-label relations).
 */
object BackupSerializer {

    const val SUPPORTED_BACKUP_VERSION = 1

    fun serialize(
        notes: List<NoteEntity>,
        categories: List<CategoryEntity>,
        labels: List<LabelEntity>,
        crossRefs: List<NoteLabelCrossRef>,
        exportedAtEpochMs: Long = System.currentTimeMillis()
    ): String {
        val sb = StringBuilder(notes.size * 256 + 256)
        sb.append("{\"version\":1,\"exportedAt\":").append(exportedAtEpochMs)

        sb.append(",\"categories\":[")
        categories.forEachIndexed { i, c ->
            if (i > 0) sb.append(',')
            sb.append("{\"id\":").append(c.id)
            sb.append(",\"name\":"); appendJsonString(sb, c.name)
            sb.append(",\"icon\":"); appendJsonString(sb, c.monochromeIcon)
            sb.append(",\"color\":"); appendJsonString(sb, c.subtleColorHex)
            sb.append(",\"sortOrder\":").append(c.sortOrder).append('}')
        }
        sb.append(']')

        sb.append(",\"labels\":[")
        labels.forEachIndexed { i, l ->
            if (i > 0) sb.append(',')
            sb.append("{\"id\":").append(l.id)
            sb.append(",\"name\":"); appendJsonString(sb, l.name)
            sb.append(",\"sortOrder\":").append(l.sortOrder).append('}')
        }
        sb.append(']')

        sb.append(",\"notes\":[")
        notes.forEachIndexed { i, n ->
            if (i > 0) sb.append(',')
            sb.append("{\"id\":").append(n.id)
            sb.append(",\"title\":"); appendJsonString(sb, n.title)
            sb.append(",\"subtitle\":"); appendJsonString(sb, n.subtitle)
            sb.append(",\"contentRich\":"); appendJsonString(sb, n.contentRich)
            sb.append(",\"contentPlain\":"); appendJsonString(sb, n.contentPlain)
            sb.append(",\"notificationPreview\":"); appendJsonString(sb, n.notificationPreview)
            sb.append(",\"categoryId\":").append(n.categoryId?.toString() ?: "null")
            sb.append(",\"isPinnedInApp\":").append(n.isPinnedInApp)
            sb.append(",\"isNotificationPinned\":").append(n.isNotificationPinned)
            sb.append(",\"isFavourite\":").append(n.isFavourite)
            sb.append(",\"isArchived\":").append(n.isArchived)
            sb.append(",\"isTrashed\":").append(n.isTrashed)
            sb.append(",\"trashedAt\":").append(n.trashedAt?.toString() ?: "null")
            sb.append(",\"cursorPosition\":").append(n.cursorPosition)
            sb.append(",\"createdAt\":").append(n.createdAt)
            sb.append(",\"updatedAt\":").append(n.updatedAt)
            sb.append('}')
        }
        sb.append(']')

        sb.append(",\"noteLabels\":[")
        crossRefs.forEachIndexed { i, r ->
            if (i > 0) sb.append(',')
            sb.append("{\"noteId\":").append(r.noteId)
            sb.append(",\"labelId\":").append(r.labelId).append('}')
        }
        sb.append("]}")
        return sb.toString()
    }

    fun deserialize(rawJson: String): BackupPayload {
        if (rawJson.isBlank()) {
            throw IllegalArgumentException("Backup file is empty")
        }
        val root = parseJsonObject(rawJson)
        val versionNum = root["version"] as? Number
            ?: throw IllegalArgumentException("Backup missing 'version' field")
        val version = versionNum.toInt()
        if (version < 1 || version > SUPPORTED_BACKUP_VERSION) {
            throw IllegalArgumentException("Unsupported backup version: $version")
        }
        if (root["notes"] !is List<*>) {
            throw IllegalArgumentException("Backup missing 'notes' array")
        }
        val exportedAt = (root["exportedAt"] as? Number)?.toLong() ?: 0L

        val categories = (root["categories"] as? List<*>).orEmpty().mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val id = (obj["id"] as? Number)?.toLong() ?: return@mapNotNull null
            val name = obj["name"] as? String ?: return@mapNotNull null
            CategoryEntity(
                id = id,
                name = name,
                monochromeIcon = obj["icon"] as? String ?: "folder",
                subtleColorHex = obj["color"] as? String ?: "#FFB74D",
                sortOrder = (obj["sortOrder"] as? Number)?.toInt() ?: 0
            )
        }

        val labels = (root["labels"] as? List<*>).orEmpty().mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val id = (obj["id"] as? Number)?.toLong() ?: return@mapNotNull null
            val name = obj["name"] as? String ?: return@mapNotNull null
            LabelEntity(
                id = id,
                name = name,
                sortOrder = (obj["sortOrder"] as? Number)?.toInt() ?: 0
            )
        }

        val notes = (root["notes"] as? List<*>).orEmpty().mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            NoteEntity(
                id = (obj["id"] as? Number)?.toLong() ?: 0L,
                title = obj["title"] as? String ?: "",
                subtitle = obj["subtitle"] as? String ?: "",
                contentRich = obj["contentRich"] as? String ?: "",
                contentPlain = obj["contentPlain"] as? String ?: "",
                notificationPreview = obj["notificationPreview"] as? String ?: "",
                categoryId = (obj["categoryId"] as? Number)?.toLong(),
                isPinnedInApp = obj["isPinnedInApp"] as? Boolean ?: false,
                isNotificationPinned = obj["isNotificationPinned"] as? Boolean ?: false,
                isFavourite = obj["isFavourite"] as? Boolean ?: false,
                isArchived = obj["isArchived"] as? Boolean ?: false,
                isTrashed = obj["isTrashed"] as? Boolean ?: false,
                trashedAt = (obj["trashedAt"] as? Number)?.toLong(),
                cursorPosition = (obj["cursorPosition"] as? Number)?.toInt() ?: 0,
                createdAt = (obj["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                updatedAt = (obj["updatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        }

        val crossRefs = (root["noteLabels"] as? List<*>).orEmpty().mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val noteId = (obj["noteId"] as? Number)?.toLong() ?: return@mapNotNull null
            val labelId = (obj["labelId"] as? Number)?.toLong() ?: return@mapNotNull null
            NoteLabelCrossRef(noteId = noteId, labelId = labelId)
        }

        return BackupPayload(
            version = version,
            exportedAtEpochMs = exportedAt,
            categories = categories,
            labels = labels,
            notes = notes,
            crossRefs = crossRefs
        )
    }

    internal fun parseJsonObject(rawJson: String): Map<String, Any?> =
        JsonReader(rawJson.trim()).parseObject()

    internal fun parseJsonArray(rawJson: String): List<Any?> =
        JsonReader(rawJson.trim()).parseTopLevelArray()

    internal fun appendJsonString(sb: StringBuilder, value: String) {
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

    private class JsonReader(private val src: String) {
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
                map[key] = parseValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Unexpected token at $pos")
                }
            }
            throw IllegalArgumentException("Unterminated object")
        }

        fun parseTopLevelArray(): List<Any?> {
            skipWhitespace()
            return parseArray()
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
                    else -> throw IllegalArgumentException("Unexpected token in array at $pos")
                }
            }
            throw IllegalArgumentException("Unterminated array")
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
                        if (pos >= src.length) throw IllegalArgumentException("Bad escape")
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
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isDouble = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val token = src.substring(start, pos)
            return if (isDouble) token.toDouble() else token.toLong()
        }

        private fun parseBoolean(): Boolean =
            if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else if (src.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                throw IllegalArgumentException("Invalid boolean at $pos")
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
