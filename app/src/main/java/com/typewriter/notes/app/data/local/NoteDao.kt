package com.typewriter.notes.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    @Transaction
    @Query("SELECT * FROM notes ORDER BY isPinnedInApp DESC, updatedAt DESC")
    fun observeAllNotesWithRelations(): Flow<List<NoteWithRelations>>

    @Transaction
    @Query("SELECT * FROM notes WHERE isTrashed = 0 AND isNotificationPinned = 1 ORDER BY updatedAt DESC")
    fun observeNotificationPinnedNotes(): Flow<List<NoteWithRelations>>

    @Query("SELECT * FROM notes WHERE isTrashed = 0 AND isNotificationPinned = 1 ORDER BY updatedAt DESC")
    suspend fun getNotificationPinnedNotes(): List<NoteEntity>

    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    suspend fun getAllNotesOnce(): List<NoteEntity>

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :noteId")
    fun observeNoteWithRelations(noteId: Long): Flow<NoteWithRelations?>

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :noteId")
    suspend fun getNoteWithRelationsById(noteId: Long): NoteWithRelations?

    @Query("SELECT * FROM notes WHERE id = :noteId")
    suspend fun getNoteById(noteId: Long): NoteEntity?

    @Query("SELECT COUNT(*) FROM notes")
    suspend fun countNotes(): Int

    @Query("SELECT * FROM notes WHERE isTrashed = 0 AND isArchived = 0 ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getMostRecentActiveNote(): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity): Long

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Query("UPDATE notes SET isPinnedInApp = :pinned, updatedAt = :now WHERE id = :noteId")
    suspend fun setPinnedInApp(noteId: Long, pinned: Boolean, now: Long)

    @Query("UPDATE notes SET isNotificationPinned = :pinned, updatedAt = :now WHERE id = :noteId")
    suspend fun setNotificationPinned(noteId: Long, pinned: Boolean, now: Long)

    @Query("UPDATE notes SET isFavourite = :favourite, updatedAt = :now WHERE id = :noteId")
    suspend fun setFavourite(noteId: Long, favourite: Boolean, now: Long)

    @Query(
        "UPDATE notes SET isArchived = :archived, " +
            "isPinnedInApp = CASE WHEN :archived = 1 THEN 0 ELSE isPinnedInApp END, " +
            "updatedAt = :now WHERE id = :noteId"
    )
    suspend fun setArchived(noteId: Long, archived: Boolean, now: Long)

    @Query(
        "UPDATE notes SET isTrashed = 1, trashedAt = :now, " +
            "isPinnedInApp = 0, isNotificationPinned = 0, updatedAt = :now WHERE id = :noteId"
    )
    suspend fun moveToTrash(noteId: Long, now: Long)

    @Query("UPDATE notes SET isTrashed = 0, trashedAt = NULL, isArchived = 0, updatedAt = :now WHERE id = :noteId")
    suspend fun restoreFromTrash(noteId: Long, now: Long)

    @Query("UPDATE notes SET categoryId = :categoryId, updatedAt = :now WHERE id = :noteId")
    suspend fun assignCategory(noteId: Long, categoryId: Long?, now: Long)

    @Query("DELETE FROM notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: Long)
}
