package com.typewriter.notes.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Many-to-many label entity independent from Categories.
 */
@Entity(tableName = "labels")
data class LabelEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val sortOrder: Int = 0
)
