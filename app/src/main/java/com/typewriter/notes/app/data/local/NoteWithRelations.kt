package com.typewriter.notes.app.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation

/**
 * Hydrated Room projection joining a [NoteEntity] with its optional [CategoryEntity]
 * and associated many-to-many [LabelEntity] tags.
 */
@Immutable
data class NoteWithRelations(
    @Embedded
    val note: NoteEntity,
    @Relation(
        parentColumn = "categoryId",
        entityColumn = "id"
    )
    val category: CategoryEntity? = null,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = NoteLabelCrossRef::class,
            parentColumn = "noteId",
            entityColumn = "labelId"
        )
    )
    val labels: List<LabelEntity> = emptyList()
)
