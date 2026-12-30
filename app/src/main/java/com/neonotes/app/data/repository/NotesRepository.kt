package com.neonotes.app.data.repository

import com.neonotes.app.data.local.CustomTagEntity
import com.neonotes.app.data.local.NoteDao
import com.neonotes.app.data.local.NoteEntity
import com.neonotes.app.data.local.SeedData
import com.neonotes.app.data.model.BackupPayload
import com.neonotes.app.data.model.Note
import com.neonotes.app.data.model.NoteColor
import com.neonotes.app.data.prefs.SettingsDataSource
import com.neonotes.app.util.NoteBodyParser
import com.neonotes.app.util.WordCounter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

const val TRASH_RETENTION_DAYS = 30L
const val TRASH_RETENTION_MS = TRASH_RETENTION_DAYS * 24L * 60L * 60L * 1000L

interface NotesDataSource {
    fun observeActiveNotes(): Flow<List<Note>>
    fun observeArchivedNotes(): Flow<List<Note>>
    fun observeTrashedNotes(): Flow<List<Note>>
    fun observeArchivedCount(): Flow<Int>
    fun observeTrashedCount(): Flow<Int>
    fun observeTags(): Flow<List<String>>
    suspend fun ensureSeeded()
    suspend fun getNoteById(id: String): Note?
    suspend fun saveNote(note: Note)
    suspend fun setPinned(id: String, pinned: Boolean)
    suspend fun setColor(id: String, color: NoteColor)
    suspend fun reorderNotes(orderedIds: List<String>)
    suspend fun setArchived(id: String, archived: Boolean)
    suspend fun moveToTrash(id: String)
    suspend fun restoreFromTrash(id: String)
    suspend fun deleteNoteForever(id: String)
    suspend fun emptyTrash()
    suspend fun purgeOldTrashIfEnabled(nowMs: Long = System.currentTimeMillis()): Int
    suspend fun addTag(rawTag: String): String?
    suspend fun deleteTag(tag: String)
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

    override fun observeTags(): Flow<List<String>> = dao.observeCustomTags()

    override suspend fun ensureSeeded() {
        val notesSeeded = settings.hasSeededDatabase.first()
        if (!notesSeeded && dao.countAllNotes() == 0) {
            dao.upsertNotes(SeedData.buildInitialNotes().map(NoteEntity::fromDomain))
        }
        if (!notesSeeded) {
            settings.markDatabaseSeeded()
        }

        // Seed WORK, LIST, IDEAS once into DB so users can freely delete them in Settings
        val tagsSeeded = settings.hasSeededTags.first()
        if (!tagsSeeded) {
            val baseTime = System.currentTimeMillis()
            dao.insertTags(
                SeedData.DEFAULT_TAGS.mapIndexed { idx, name ->
                    CustomTagEntity(name = name, createdAt = baseTime + idx)
                }
            )
            settings.markTagsSeeded()
        }
    }

    override suspend fun getNoteById(id: String): Note? = dao.getNoteById(id)?.toDomain()

    override suspend fun saveNote(note: Note) {
        val normalizedTag = Note.normalizeTag(note.tag)
        val mergedBody = NoteBodyParser.mergeLegacyChecklist(note.body, note.checklist)
        val (cleanBody, normalizedSpans) = if (note.styleSpans.isEmpty()) {
            val rich = NoteBodyParser.extractPlainTextAndSpans(mergedBody)
            rich.text to rich.spans
        } else {
            mergedBody to NoteBodyParser.normalizeStyleSpans(note.styleSpans, mergedBody.length)
        }
        val hasInlineTasks = NoteBodyParser.countTasks(cleanBody).second > 0
        val computedWords = WordCounter.countWords(
            title = note.title,
            body = cleanBody,
        )
        val toSave = note.copy(
            body = cleanBody,
            styleSpans = normalizedSpans,
            checklist = emptyList(),
            tag = normalizedTag,
            isChecklistMode = hasInlineTasks,
            wordCount = computedWords,
        )
        dao.upsertNote(NoteEntity.fromDomain(toSave))
        if (normalizedTag.isNotEmpty()) {
            dao.insertTag(CustomTagEntity(name = normalizedTag))
        }
    }

    override suspend fun setPinned(id: String, pinned: Boolean) {
        dao.setPinned(id, pinned, System.currentTimeMillis())
    }

    override suspend fun setColor(id: String, color: NoteColor) {
        dao.setColor(id, color.key, System.currentTimeMillis())
    }

    override suspend fun reorderNotes(orderedIds: List<String>) {
        orderedIds.forEachIndexed { index, id ->
            dao.updateSortIndex(id, index)
        }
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

    override suspend fun purgeOldTrashIfEnabled(nowMs: Long): Int {
        val enabled = settings.settings.first().autoPurgeTrash
        if (!enabled) return 0
        return dao.purgeOldTrash(nowMs - TRASH_RETENTION_MS)
    }

    override suspend fun addTag(rawTag: String): String? {
        val cleaned = Note.normalizeTag(rawTag)
        if (cleaned.isEmpty()) return null
        val existing = dao.getCustomTagsOnce()
        if (existing.any { it.equals(cleaned, ignoreCase = true) }) return null
        dao.insertTag(CustomTagEntity(name = cleaned))
        return cleaned
    }

    override suspend fun deleteTag(tag: String) {
        dao.deleteTag(Note.normalizeTag(tag))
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
            val mergedBody = NoteBodyParser.mergeLegacyChecklist(note.body, note.checklist)
            val (cleanBody, normalizedSpans) = if (note.styleSpans.isEmpty()) {
                val rich = NoteBodyParser.extractPlainTextAndSpans(mergedBody)
                rich.text to rich.spans
            } else {
                mergedBody to NoteBodyParser.normalizeStyleSpans(note.styleSpans, mergedBody.length)
            }
            val cleanTitle = NoteBodyParser.stripFormatMarkers(note.title)
            val hasInlineTasks = NoteBodyParser.countTasks(cleanBody).second > 0
            NoteEntity.fromDomain(
                note.copy(
                    title = cleanTitle,
                    body = cleanBody,
                    styleSpans = normalizedSpans,
                    checklist = emptyList(),
                    isChecklistMode = hasInlineTasks,
                    tag = normalized,
                    wordCount = WordCounter.countWords(cleanTitle, cleanBody),
                )
            )
        }
        dao.upsertNotes(entities)
        val importedTags = (payload.customTags + entities.map { it.tag })
            .map { Note.normalizeTag(it) }
            .filter { it.isNotEmpty() }
            .distinct()
            .map { CustomTagEntity(name = it) }
        if (importedTags.isNotEmpty()) {
            dao.insertTags(importedTags)
        }
        entities.size
    }

    override suspend fun resetDemoNotes() {
        dao.clearAllNotes()
        dao.clearAllTags()
        val baseTime = System.currentTimeMillis()
        dao.insertTags(
            SeedData.DEFAULT_TAGS.mapIndexed { idx, name ->
                CustomTagEntity(name = name, createdAt = baseTime + idx)
            }
        )
        dao.upsertNotes(SeedData.buildInitialNotes().map(NoteEntity::fromDomain))
    }
}
