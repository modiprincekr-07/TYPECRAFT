package com.typewriter.notes.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 1-to-many category entity for organizing notes into vintage studio shelves.
 */
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val monochromeIcon: String = "folder",
    val subtleColorHex: String = "#FFB74D",
    val sortOrder: Int = 0
)
