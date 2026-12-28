package com.blocknote.app.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.blocknote.app.data.model.ChecklistItem
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.model.NoteColor
import com.blocknote.app.data.prefs.SettingsDataSource
import com.blocknote.app.data.repository.BUILT_IN_TAGS
import com.blocknote.app.data.repository.NotesDataSource
import com.blocknote.app.util.WordCounter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class EditorUiState(
    val noteId: String = "",
    val isNewNote: Boolean = true,
    val title: String = "",
    val body: String = "",
    val checklist: List<ChecklistItem> = emptyList(),
    val isChecklistMode: Boolean = false,
    val tag: String = "IDEAS",
    val color: NoteColor = NoteColor.BUTTER,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val isFullWidth: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val availableTags: List<String> = BUILT_IN_TAGS,
    val confirmBeforeDelete: Boolean = true,
    val isLoaded: Boolean = false,
    val isDirty: Boolean = false,
    val saveStatusText: String = "Draft",
) {
    val wordCount: Int
        get() = WordCounter.countWords(title, body, checklist)

    val hasContent: Boolean
        get() = title.isNotBlank() || body.isNotBlank() || checklist.any { it.text.isNotBlank() }

    val doneCount: Int get() = checklist.count { it.checked }
}

class EditorViewModel(
    private val noteIdArg: String?,
    private val notesRepo: NotesDataSource,
    private val settingsRepo: SettingsDataSource,
) : ViewModel() {

    private val localState = MutableStateFlow(EditorUiState())

    val uiState: StateFlow<EditorUiState> = combine(
        localState,
        notesRepo.observeCustomTags(),
        settingsRepo.settings,
    ) { state, customTags, settings ->
        state.copy(
            availableTags = (BUILT_IN_TAGS + customTags + listOf(state.tag))
                .map { Note.normalizeTag(it) }
                .distinct(),
            confirmBeforeDelete = settings.confirmBeforeDelete,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = EditorUiState(),
    )

    private var hasInitialized = false
    private var deletedOrArchivedOut = false

    init {
        loadInitial()
    }

    private fun loadInitial() {
        if (hasInitialized) return
        hasInitialized = true
        viewModelScope.launch {
            if (noteIdArg.isNullOrBlank()) {
                val defaults = settingsRepo.settings.first()
                val now = System.currentTimeMillis()
                localState.value = EditorUiState(
                    noteId = UUID.randomUUID().toString(),
                    isNewNote = true,
                    color = defaults.defaultNoteColor,
                    tag = "IDEAS",
                    createdAt = now,
                    updatedAt = now,
                    isLoaded = true,
                    saveStatusText = "New note",
                )
            } else {
                val existing = notesRepo.getNoteById(noteIdArg)
                if (existing != null) {
                    localState.value = EditorUiState(
                        noteId = existing.id,
                        isNewNote = false,
                        title = existing.title,
                        body = existing.body,
                        checklist = existing.checklist,
                        isChecklistMode = existing.hasChecklist,
                        tag = existing.normalizedTag,
                        color = existing.color,
                        isPinned = existing.isPinned,
                        isArchived = existing.isArchived,
                        isTrashed = existing.isTrashed,
                        isFullWidth = existing.isFullWidth,
                        createdAt = existing.createdAt,
                        updatedAt = existing.updatedAt,
                        isLoaded = true,
                        saveStatusText = "Saved",
                    )
                } else {
                    val defaults = settingsRepo.settings.first()
                    val now = System.currentTimeMillis()
                    localState.value = EditorUiState(
                        noteId = UUID.randomUUID().toString(),
                        isNewNote = true,
                        color = defaults.defaultNoteColor,
                        createdAt = now,
                        updatedAt = now,
                        isLoaded = true,
                        saveStatusText = "New note",
                    )
                }
            }
        }
    }

    fun onTitleChange(value: String) {
        localState.update { it.copy(title = value, isDirty = true, saveStatusText = "Unsaved") }
    }

    fun onBodyChange(value: String) {
        localState.update { it.copy(body = value, isDirty = true, saveStatusText = "Unsaved") }
    }

    fun onColorChange(color: NoteColor) {
        localState.update { it.copy(color = color, isDirty = true, saveStatusText = "Unsaved") }
    }

    fun onTagChange(rawTag: String) {
        val normalized = Note.normalizeTag(rawTag)
        localState.update { it.copy(tag = normalized, isDirty = true, saveStatusText = "Unsaved") }
    }

    fun onAddCustomTag(rawTag: String) {
        val cleaned = rawTag.trim().removePrefix("#").trim().uppercase()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            if (cleaned !in BUILT_IN_TAGS) {
                notesRepo.addCustomTag(cleaned)
            }
            localState.update { it.copy(tag = cleaned, isDirty = true, saveStatusText = "Unsaved") }
        }
    }

    fun onTogglePin() {
        localState.update { it.copy(isPinned = !it.isPinned, isDirty = true, saveStatusText = "Unsaved") }
    }

    fun onToggleFullWidth() {
        localState.update { it.copy(isFullWidth = !it.isFullWidth, isDirty = true, saveStatusText = "Unsaved") }
    }

    fun onToggleChecklistMode() {
        localState.update { current ->
            if (!current.isChecklistMode) {
                // Convert body lines to checklist items seamlessly
                val itemsFromBody = current.body
                    .lines()
                    .map { it.trim().removePrefix("- ").removePrefix("* ").trim() }
                    .filter { it.isNotEmpty() }
                    .map { ChecklistItem(text = it, checked = false) }
                val finalItems = if (current.checklist.isNotEmpty()) current.checklist
                else if (itemsFromBody.isNotEmpty()) itemsFromBody
                else listOf(ChecklistItem(text = "", checked = false))
                current.copy(
                    isChecklistMode = true,
                    checklist = finalItems,
                    body = "",
                    tag = if (current.tag == "IDEAS" && current.isNewNote) "LIST" else current.tag,
                    isDirty = true,
                    saveStatusText = "Unsaved",
                )
            } else {
                // Convert checklist items back to plain lines seamlessly
                val convertedBody = current.checklist
                    .filter { it.text.isNotBlank() }
                    .joinToString("\n") { it.text }
                current.copy(
                    isChecklistMode = false,
                    body = if (current.body.isNotBlank()) current.body else convertedBody,
                    checklist = emptyList(),
                    isDirty = true,
                    saveStatusText = "Unsaved",
                )
            }
        }
    }

    fun onAddChecklistItem(text: String = "") {
        localState.update { current ->
            current.copy(
                isChecklistMode = true,
                checklist = current.checklist + ChecklistItem(text = text, checked = false),
                isDirty = true,
                saveStatusText = "Unsaved",
            )
        }
    }

    fun onUpdateChecklistItemText(itemId: String, text: String) {
        localState.update { current ->
            current.copy(
                checklist = current.checklist.map {
                    if (it.id == itemId) it.copy(text = text) else it
                },
                isDirty = true,
                saveStatusText = "Unsaved",
            )
        }
    }

    fun onToggleChecklistItem(itemId: String) {
        localState.update { current ->
            current.copy(
                checklist = current.checklist.map {
                    if (it.id == itemId) it.copy(checked = !it.checked) else it
                },
                isDirty = true,
                saveStatusText = "Unsaved",
            )
        }
    }

    fun onRemoveChecklistItem(itemId: String) {
        localState.update { current ->
            current.copy(
                checklist = current.checklist.filterNot { it.id == itemId },
                isDirty = true,
                saveStatusText = "Unsaved",
            )
        }
    }

    fun saveNow(onComplete: (() -> Unit)? = null) {
        viewModelScope.launch {
            persistIfNeeded()
            onComplete?.invoke()
        }
    }

    fun archiveAndClose(onDone: () -> Unit) {
        viewModelScope.launch {
            deletedOrArchivedOut = true
            val current = localState.value
            if (current.hasContent || !current.isNewNote) {
                persistNote(current.copy(isArchived = true, isPinned = false, isTrashed = false))
            }
            onDone()
        }
    }

    fun trashAndClose(onDone: () -> Unit) {
        viewModelScope.launch {
            deletedOrArchivedOut = true
            val current = localState.value
            if (!current.isNewNote) {
                notesRepo.moveToTrash(current.noteId)
            } else if (current.hasContent) {
                persistNote(
                    current.copy(
                        isTrashed = true,
                        isPinned = false,
                    )
                )
            }
            onDone()
        }
    }

    fun restoreFromTrash(onDone: () -> Unit) {
        viewModelScope.launch {
            deletedOrArchivedOut = true
            notesRepo.restoreFromTrash(localState.value.noteId)
            localState.update { it.copy(isTrashed = false, saveStatusText = "Restored") }
            onDone()
        }
    }

    fun unarchive(onDone: () -> Unit) {
        viewModelScope.launch {
            deletedOrArchivedOut = true
            notesRepo.setArchived(localState.value.noteId, false)
            localState.update { it.copy(isArchived = false, saveStatusText = "Unarchived") }
            onDone()
        }
    }

    suspend fun persistIfNeeded() {
        if (deletedOrArchivedOut) return
        val current = localState.value
        if (!current.isLoaded || !current.isDirty) return
        if (current.isNewNote && !current.hasContent) return
        persistNote(current)
    }

    private suspend fun persistNote(state: EditorUiState) {
        val now = System.currentTimeMillis()
        val cleanedChecklist = if (state.isChecklistMode) {
            state.checklist.filter { it.text.isNotBlank() }
        } else emptyList()
        val resolvedTitle = state.title.trim().ifEmpty {
            if (state.isChecklistMode) "Untitled List" else "Untitled Note"
        }
        val note = Note(
            id = state.noteId,
            title = resolvedTitle,
            body = state.body,
            checklist = cleanedChecklist,
            isChecklistMode = state.isChecklistMode,
            tag = Note.normalizeTag(state.tag),
            color = state.color,
            isPinned = state.isPinned,
            isArchived = state.isArchived,
            isTrashed = state.isTrashed,
            isFullWidth = state.isFullWidth,
            createdAt = state.createdAt,
            updatedAt = now,
            trashedAt = if (state.isTrashed) now else null,
        )
        notesRepo.saveNote(note)
        localState.update {
            it.copy(
                isNewNote = false,
                isDirty = false,
                updatedAt = now,
                saveStatusText = "Saved",
            )
        }
    }

    class Factory(
        private val noteId: String?,
        private val notesRepo: NotesDataSource,
        private val settingsRepo: SettingsDataSource,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            EditorViewModel(noteId, notesRepo, settingsRepo) as T
    }
}
