package com.blocknote.app.data.repository

import com.blocknote.app.data.local.CustomTagEntity
import com.blocknote.app.data.local.NoteDao
import com.blocknote.app.data.local.NoteEntity
import com.blocknote.app.data.local.SeedData
import com.blocknote.app.data.model.BackupPayload
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.prefs.SettingsDataSource
import com.blocknote.app.util.WordCounter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

val BUILT_IN_TAGS = listOf("WORK", "LIST", "IDEAS")

interface NotesDataSource {
    fun observeActiveNotes(): Flow<List<Note>>
    fun observeArchivedNotes(): Flow<List<Note>>
    fun observeTrashedNotes(): Flow<List<Note>>
    fun observeArchivedCount(): Flow<Int>
    fun observeTrashedCount(): Flow<Int>
    fun observeCustomTags(): Flow<List<String>>
    suspend fun ensureSeeded()
    suspend fun getNoteById(id: String): Note?
    suspend fun saveNote(note: Note)
    suspend fun setPinned(id: String, pinned: Boolean)
    suspend fun setArchived(id: String, archived: Boolean)
    suspend fun moveToTrash(id: String)
    suspend fun restoreFromTrash(id: String)
    suspend fun deleteNoteForever(id: String)
    suspend fun emptyTrash()
    suspend fun addCustomTag(rawTag: String): String?
    suspend fun deleteCustomTag(tag: String)
    suspend fun exportBackupJson(): String
    suspend fun importBackupJson(json: String): Result<Int>
    suspend fun resetDemoNotes()
}

class NotesRepository(
    private val dao: NoteDao,
    private val settings: SettingsDataSource,
) : NotesDataSource {

    private val jsonCodec = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override fun observeActiveNotes(): Flow<List<Note>> =
        dao.observeActiveNotes().map { list -> list.map(NoteEntity::toDomain) }

    override fun observeArchivedNotes(): Flow<List<Note>> =
        dao.observeArchivedNotes().map { list -> list.map(NoteEntity::toDomain) }

    override fun observeTrashedNotes(): Flow<List<Note>> =
        dao.observeTrashedNotes().map { list -> list.map(NoteEntity::toDomain) }

    override fun observeArchivedCount(): Flow<Int> = dao.observeArchivedCount()

    override fun observeTrashedCount(): Flow<Int> = dao.observeTrashedCount()

    override fun observeCustomTags(): Flow<List<String>> = dao.observeCustomTags()

    override suspend fun ensureSeeded() {
        val alreadySeeded = settings.hasSeededDatabase.first()
        if (!alreadySeeded && dao.countAllNotes() == 0) {
            dao.upsertNotes(SeedData.buildInitialNotes().map(NoteEntity::fromDomain))
            settings.markDatabaseSeeded()
        } else if (!alreadySeeded) {
            settings.markDatabaseSeeded()
        }
    }

    override suspend fun getNoteById(id: String): Note? = dao.getNoteById(id)?.toDomain()

    override suspend fun saveNote(note: Note) {
        val normalizedTag = Note.normalizeTag(note.tag)
        val isChecklist = note.isChecklistMode || note.checklist.isNotEmpty()
        val computedWords = WordCounter.countWords(
            title = note.title,
            body = note.body,
            checklist = note.checklist,
        )
        val toSave = note.copy(
            tag = normalizedTag,
            isChecklistMode = isChecklist,
            wordCount = computedWords,
        )
        dao.upsertNote(NoteEntity.fromDomain(toSave))
        if (normalizedTag !in BUILT_IN_TAGS) {
            dao.insertTag(CustomTagEntity(name = normalizedTag))
        }
    }

    override suspend fun setPinned(id: String, pinned: Boolean) {
        dao.setPinned(id, pinned, System.currentTimeMillis())
    }

    override suspend fun setArchived(id: String, archived: Boolean) {
        dao.setArchived(id, archived, System.currentTimeMillis())
    }

    override suspend fun moveToTrash(id: String) {
        dao.moveToTrash(id, System.currentTimeMillis())
    }

    override suspend fun restoreFromTrash(id: String) {
        dao.restoreFromTrash(id, System.currentTimeMillis())
    }

    override suspend fun deleteNoteForever(id: String) {
        dao.deleteNoteForever(id)
    }

    override suspend fun emptyTrash() {
        dao.emptyTrash()
    }

    override suspend fun addCustomTag(rawTag: String): String? {
        val cleaned = rawTag.trim().removePrefix("#").trim().uppercase()
        if (cleaned.isEmpty() || cleaned in BUILT_IN_TAGS) return null
        dao.insertTag(CustomTagEntity(name = cleaned))
        return cleaned
    }

    override suspend fun deleteCustomTag(tag: String) {
        dao.deleteTag(tag.trim().uppercase())
    }

    override suspend fun exportBackupJson(): String {
        val payload = BackupPayload(
            notes = dao.getAllNotesOnce().map(NoteEntity::toDomain),
            customTags = dao.getCustomTagsOnce(),
        )
        return jsonCodec.encodeToString(payload)
    }

    override suspend fun importBackupJson(json: String): Result<Int> = runCatching {
        val payload = jsonCodec.decodeFromString<BackupPayload>(json)
        val entities = payload.notes.map { note ->
            val normalized = Note.normalizeTag(note.tag)
            NoteEntity.fromDomain(
                note.copy(
                    tag = normalized,
                    wordCount = if (note.wordCount > 0) note.wordCount
                    else WordCounter.countWords(note.title, note.body, note.checklist)
                )
            )
        }
        dao.upsertNotes(entities)
        val customTags = (payload.customTags + entities.map { it.tag })
            .map { it.trim().removePrefix("#").uppercase() }
            .filter { it.isNotEmpty() && it !in BUILT_IN_TAGS }
            .distinct()
            .map { CustomTagEntity(name = it) }
        if (customTags.isNotEmpty()) {
            dao.insertTags(customTags)
        }
        entities.size
    }

    override suspend fun resetDemoNotes() {
        dao.clearAllNotes()
        dao.clearAllTags()
        dao.upsertNotes(SeedData.buildInitialNotes().map(NoteEntity::fromDomain))
    }
}
