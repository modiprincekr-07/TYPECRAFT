package com.typewriter.notes.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LabelDao {

    @Query("SELECT * FROM labels ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeLabels(): Flow<List<LabelEntity>>

    @Query("SELECT * FROM labels ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    suspend fun getAllLabelsOnce(): List<LabelEntity>

    @Query("SELECT * FROM note_label_cross_ref")
    suspend fun getAllCrossRefsOnce(): List<NoteLabelCrossRef>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM labels")
    suspend fun nextSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLabel(label: LabelEntity): Long

    @Query("UPDATE labels SET name = :name WHERE id = :id")
    suspend fun renameLabel(id: Long, name: String)

    @Query("DELETE FROM labels WHERE id = :id")
    suspend fun deleteLabel(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addNoteLabelCrossRef(crossRef: NoteLabelCrossRef)

    @Query("DELETE FROM note_label_cross_ref WHERE noteId = :noteId AND labelId = :labelId")
    suspend fun removeNoteLabelCrossRef(noteId: Long, labelId: Long)

    @Query("DELETE FROM note_label_cross_ref WHERE noteId = :noteId")
    suspend fun clearLabelsForNote(noteId: Long)

    @Query("SELECT labelId FROM note_label_cross_ref WHERE noteId = :noteId")
    suspend fun getLabelIdsForNote(noteId: Long): List<Long>
}
