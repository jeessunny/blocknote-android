package com.neonotes.app

import com.neonotes.app.data.model.AppSettings
import com.neonotes.app.data.model.HapticStrength
import com.neonotes.app.data.model.LayoutMode
import com.neonotes.app.data.model.Note
import com.neonotes.app.data.model.NoteColor
import com.neonotes.app.data.model.SortOrder
import com.neonotes.app.data.model.ThemeMode
import com.neonotes.app.data.prefs.SettingsDataSource
import com.neonotes.app.data.repository.NotesDataSource
import com.neonotes.app.data.repository.TRASH_RETENTION_MS
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeSettingsDataSource(
    initial: AppSettings = AppSettings(),
) : SettingsDataSource {
    private val state = MutableStateFlow(initial)
    private val seeded = MutableStateFlow(true)
    private val tagsSeeded = MutableStateFlow(true)

    override val settings: Flow<AppSettings> = state
    override val hasSeededDatabase: Flow<Boolean> = seeded
    override val hasSeededTags: Flow<Boolean> = tagsSeeded

    override suspend fun setThemeMode(mode: ThemeMode) {
        state.value = state.value.copy(themeMode = mode)
    }

    override suspend fun setDefaultLayout(mode: LayoutMode) {
        state.value = state.value.copy(defaultLayout = mode)
    }

    override suspend fun setSortOrder(order: SortOrder) {
        state.value = state.value.copy(sortOrder = order)
    }

    override suspend fun setConfirmBeforeDelete(confirm: Boolean) {
        state.value = state.value.copy(confirmBeforeDelete = confirm)
    }

    override suspend fun setAutoPurgeTrash(enabled: Boolean) {
        state.value = state.value.copy(autoPurgeTrash = enabled)
    }

    override suspend fun setHapticsEnabled(enabled: Boolean) {
        state.value = state.value.copy(hapticsEnabled = enabled)
    }

    override suspend fun setHapticStrength(strength: HapticStrength) {
        state.value = state.value.copy(hapticStrength = strength)
    }

    override suspend fun markDatabaseSeeded() {
        seeded.value = true
    }

    override suspend fun markTagsSeeded() {
        tagsSeeded.value = true
    }
}

class FakeNotesDataSource(
    initialNotes: List<Note> = emptyList(),
    initialTags: List<String> = listOf("WORK", "LIST", "IDEAS"),
    private val settingsSource: FakeSettingsDataSource? = null,
) : NotesDataSource {
    private val notes = MutableStateFlow(initialNotes)
    private val tags = MutableStateFlow(initialTags)

    override fun observeActiveNotes(): Flow<List<Note>> =
        notes.map { list -> list.filter { !it.isArchived && !it.isTrashed } }

    override fun observeArchivedNotes(): Flow<List<Note>> =
        notes.map { list -> list.filter { it.isArchived && !it.isTrashed } }

    override fun observeTrashedNotes(): Flow<List<Note>> =
        notes.map { list -> list.filter { it.isTrashed } }

    override fun observeArchivedCount(): Flow<Int> =
        observeArchivedNotes().map { it.size }

    override fun observeTrashedCount(): Flow<Int> =
        observeTrashedNotes().map { it.size }

    override fun observeTags(): Flow<List<String>> = tags

    override suspend fun ensureSeeded() {}

    override suspend fun getNoteById(id: String): Note? =
        notes.value.firstOrNull { it.id == id }

    override suspend fun saveNote(note: Note) {
        val current = notes.value.filterNot { it.id == note.id }
        notes.value = listOf(note) + current
    }

    override suspend fun setPinned(id: String, pinned: Boolean) {
        notes.value = notes.value.map { if (it.id == id) it.copy(isPinned = pinned) else it }
    }

    override suspend fun setColor(id: String, color: NoteColor) {
        notes.value = notes.value.map { if (it.id == id) it.copy(color = color) else it }
    }

    override suspend fun reorderNotes(orderedIds: List<String>) {
        val indexMap = orderedIds.withIndex().associate { (i, id) -> id to i }
        notes.value = notes.value.map { note ->
            val idx = indexMap[note.id]
            if (idx != null) note.copy(sortIndex = idx) else note
        }
    }

    override suspend fun setArchived(id: String, archived: Boolean) {
        notes.value = notes.value.map {
            if (it.id == id) it.copy(isArchived = archived, isPinned = false, isTrashed = false) else it
        }
    }

    override suspend fun moveToTrash(id: String) {
        notes.value = notes.value.map {
            if (it.id == id) it.copy(isTrashed = true, isPinned = false) else it
        }
    }

    override suspend fun restoreFromTrash(id: String) {
        notes.value = notes.value.map {
            if (it.id == id) it.copy(isTrashed = false, trashedAt = null) else it
        }
    }

    override suspend fun deleteNoteForever(id: String) {
        notes.value = notes.value.filterNot { it.id == id }
    }

    override suspend fun emptyTrash() {
        notes.value = notes.value.filterNot { it.isTrashed }
    }

    override suspend fun purgeOldTrashIfEnabled(nowMs: Long): Int {
        val enabled = settingsSource?.let { false } ?: false
        if (!enabled) return 0
        val cutoff = nowMs - TRASH_RETENTION_MS
        val before = notes.value.size
        notes.value = notes.value.filterNot { it.isTrashed && (it.trashedAt ?: it.updatedAt) < cutoff }
        return before - notes.value.size
    }

    override suspend fun addTag(rawTag: String): String? {
        val clean = Note.normalizeTag(rawTag)
        if (clean.isEmpty() || tags.value.any { it.equals(clean, ignoreCase = true) }) return null
        tags.value = tags.value + clean
        return clean
    }

    override suspend fun deleteTag(tag: String) {
        tags.value = tags.value.filterNot { it.equals(Note.normalizeTag(tag), ignoreCase = true) }
    }

    override suspend fun exportBackupJson(): String = "{}"

    override suspend fun importBackupJson(json: String): Result<Int> = Result.success(0)

    override suspend fun resetDemoNotes() {
        notes.value = emptyList()
    }
}
