package com.blocknote.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE isArchived = 0 AND isTrashed = 0 ORDER BY isPinned DESC, updatedAt DESC")
    fun observeActiveNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isArchived = 1 AND isTrashed = 0 ORDER BY updatedAt DESC")
    fun observeArchivedNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isTrashed = 1 ORDER BY COALESCE(trashedAt, updatedAt) DESC")
    fun observeTrashedNotes(): Flow<List<NoteEntity>>

    @Query("SELECT COUNT(*) FROM notes WHERE isArchived = 1 AND isTrashed = 0")
    fun observeArchivedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM notes WHERE isTrashed = 1")
    fun observeTrashedCount(): Flow<Int>

    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    suspend fun getAllNotesOnce(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: String): NoteEntity?

    @Query("SELECT COUNT(*) FROM notes")
    suspend fun countAllNotes(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotes(notes: List<NoteEntity>)

    @Query("UPDATE notes SET isPinned = :pinned, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean, updatedAt: Long)

    @Query("UPDATE notes SET colorKey = :colorKey, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setColor(id: String, colorKey: String, updatedAt: Long)

    @Query("UPDATE notes SET sortIndex = :sortIndex WHERE id = :id")
    suspend fun updateSortIndex(id: String, sortIndex: Int)

    @Query("UPDATE notes SET isArchived = :archived, isPinned = CASE WHEN :archived = 1 THEN 0 ELSE isPinned END, isTrashed = 0, trashedAt = NULL, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean, updatedAt: Long)

    @Query("UPDATE notes SET isTrashed = 1, isPinned = 0, trashedAt = :trashedAt, updatedAt = :trashedAt WHERE id = :id")
    suspend fun moveToTrash(id: String, trashedAt: Long)

    @Query("UPDATE notes SET isTrashed = 0, trashedAt = NULL, updatedAt = :updatedAt WHERE id = :id")
    suspend fun restoreFromTrash(id: String, updatedAt: Long)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNoteForever(id: String)

    @Query("DELETE FROM notes WHERE isTrashed = 1")
    suspend fun emptyTrash()

    @Query("DELETE FROM notes WHERE isTrashed = 1 AND COALESCE(trashedAt, updatedAt) < :cutoffMs")
    suspend fun purgeOldTrash(cutoffMs: Long): Int

    @Query("DELETE FROM notes")
    suspend fun clearAllNotes()

    @Query("SELECT name FROM custom_tags ORDER BY createdAt ASC")
    fun observeCustomTags(): Flow<List<String>>

    @Query("SELECT name FROM custom_tags ORDER BY createdAt ASC")
    suspend fun getCustomTagsOnce(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: CustomTagEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTags(tags: List<CustomTagEntity>)

    @Query("DELETE FROM custom_tags WHERE name = :name")
    suspend fun deleteTag(name: String)

    @Query("DELETE FROM custom_tags")
    suspend fun clearAllTags()
}
