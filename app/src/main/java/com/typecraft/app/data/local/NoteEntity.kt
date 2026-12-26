package com.typecraft.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.typecraft.app.engine.editor.RichDocumentData
import com.typecraft.app.engine.editor.RichTextSerializer

/**
 * Room-ready structured note entity storing Title, Subtitle, serialized rich body spans,
 * and plain-text preview for fast search and notification rendering.
 */
@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String = "",
    val subtitle: String = "",
    val bodyPlainText: String = "",
    val richBodyJson: String = "",
    val notificationPreview: String = "",
    val category: String = "General",
    val labelsCsv: String = "",
    val isPinnedToNotification: Boolean = false,
    val isArchived: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    fun toRichDocument(): RichDocumentData = RichTextSerializer.deserialize(richBodyJson)

    companion object {
        fun fromRichContent(
            id: Long = 0L,
            title: String,
            subtitle: String,
            body: RichDocumentData,
            category: String = "General",
            labelsCsv: String = "",
            isPinnedToNotification: Boolean = false,
            isArchived: Boolean = false,
            createdAtEpochMs: Long = System.currentTimeMillis(),
            updatedAtEpochMs: Long = System.currentTimeMillis()
        ): NoteEntity = NoteEntity(
            id = id,
            title = title,
            subtitle = subtitle,
            bodyPlainText = body.text,
            richBodyJson = RichTextSerializer.serialize(body),
            notificationPreview = RichTextSerializer.toPlainTextPreview(subtitle, body),
            category = category,
            labelsCsv = labelsCsv,
            isPinnedToNotification = isPinnedToNotification,
            isArchived = isArchived,
            createdAtEpochMs = createdAtEpochMs,
            updatedAtEpochMs = updatedAtEpochMs
        )
    }
}
