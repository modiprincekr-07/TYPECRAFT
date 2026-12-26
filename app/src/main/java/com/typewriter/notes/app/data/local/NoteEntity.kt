package com.typewriter.notes.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.typewriter.notes.app.engine.editor.RichDocumentData
import com.typewriter.notes.app.engine.editor.RichTextSerializer

/**
 * Offline-first Room note entity storing structured Title, Subtitle, serialized rich body spans,
 * plain-text search content, notification preview, category FK, and persisted caret cursor position.
 */
@Entity(
    tableName = "notes",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["updatedAt"]),
        Index(value = ["isTrashed"]),
        Index(value = ["isArchived"])
    ]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String = "",
    val subtitle: String = "",
    val contentRich: String = "",
    val contentPlain: String = "",
    val notificationPreview: String = "",
    val categoryId: Long? = null,
    val isPinnedInApp: Boolean = false,
    val isNotificationPinned: Boolean = false,
    val isFavourite: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val cursorPosition: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toRichDocument(): RichDocumentData = RichTextSerializer.deserialize(contentRich)

    companion object {
        fun fromRichContent(
            id: Long = 0L,
            title: String,
            subtitle: String,
            body: RichDocumentData,
            categoryId: Long? = null,
            isPinnedInApp: Boolean = false,
            isNotificationPinned: Boolean = false,
            isFavourite: Boolean = false,
            isArchived: Boolean = false,
            isTrashed: Boolean = false,
            trashedAt: Long? = null,
            cursorPosition: Int = body.text.length,
            createdAt: Long = System.currentTimeMillis(),
            updatedAt: Long = System.currentTimeMillis()
        ): NoteEntity = NoteEntity(
            id = id,
            title = title,
            subtitle = subtitle,
            contentRich = RichTextSerializer.serialize(body),
            contentPlain = body.text,
            notificationPreview = RichTextSerializer.toPlainTextPreview(subtitle, body),
            categoryId = categoryId,
            isPinnedInApp = isPinnedInApp,
            isNotificationPinned = isNotificationPinned,
            isFavourite = isFavourite,
            isArchived = isArchived,
            isTrashed = isTrashed,
            trashedAt = trashedAt,
            cursorPosition = cursorPosition.coerceIn(0, body.text.length),
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }
}
