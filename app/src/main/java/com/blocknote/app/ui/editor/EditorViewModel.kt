package com.blocknote.app.ui.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.model.NoteColor
import com.blocknote.app.data.prefs.SettingsDataSource
import com.blocknote.app.data.repository.NotesDataSource
import com.blocknote.app.util.NoteBodyParser
import com.blocknote.app.util.TextFormat
import com.blocknote.app.util.WordCounter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class EditorField {
    TITLE,
    BODY,
}

data class EditorUiState(
    val noteId: String = "",
    val isNewNote: Boolean = true,
    val titleValue: TextFieldValue = TextFieldValue(""),
    val bodyValue: TextFieldValue = TextFieldValue(""),
    val activeField: EditorField = EditorField.BODY,
    val tag: String = "",
    val color: NoteColor = NoteColor.BUTTER,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val availableTags: List<String> = emptyList(),
    val confirmBeforeDelete: Boolean = true,
    val isLoaded: Boolean = false,
    val isDirty: Boolean = false,
    val saveStatusText: String = "New note",
) {
    val title: String get() = titleValue.text
    val body: String get() = bodyValue.text

    val wordCount: Int
        get() = WordCounter.countWords(titleValue.text, bodyValue.text)

    private val taskCounts: Pair<Int, Int>
        get() = NoteBodyParser.countTasks(bodyValue.text)

    val doneCount: Int get() = taskCounts.first
    val totalTaskCount: Int get() = taskCounts.second
    val hasTasks: Boolean get() = totalTaskCount > 0

    val hasContent: Boolean
        get() = titleValue.text.isNotBlank() || bodyValue.text.isNotBlank()
}

class EditorViewModel(
    private val noteIdArg: String?,
    private val notesRepo: NotesDataSource,
    private val settingsRepo: SettingsDataSource,
    private val randomColorProvider: () -> NoteColor = { NoteColor.entries.random() },
) : ViewModel() {

    private val localState = MutableStateFlow(EditorUiState())

    val uiState: StateFlow<EditorUiState> = combine(
        localState,
        notesRepo.observeTags(),
        settingsRepo.settings,
    ) { state, dbTags, settings ->
        val tags = if (state.tag.isNotBlank() && dbTags.none { it.equals(state.tag, ignoreCase = true) }) {
            dbTags + state.tag
        } else {
            dbTags
        }
        state.copy(
            availableTags = tags,
            confirmBeforeDelete = settings.confirmBeforeDelete,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = EditorUiState(),
    )

    private var hasInitialized = false
    private var deletedOrArchivedOut = false
    private var autosaveJob: Job? = null

    init {
        loadInitial()
    }

    private fun loadInitial() {
        if (hasInitialized) return
        hasInitialized = true
        viewModelScope.launch {
            if (noteIdArg.isNullOrBlank()) {
                val now = System.currentTimeMillis()
                localState.value = EditorUiState(
                    noteId = UUID.randomUUID().toString(),
                    isNewNote = true,
                    color = randomColorProvider(),
                    tag = "",
                    createdAt = now,
                    updatedAt = now,
                    isLoaded = true,
                    saveStatusText = "New note",
                )
            } else {
                val existing = notesRepo.getNoteById(noteIdArg)
                if (existing != null) {
                    val mergedBody = NoteBodyParser.mergeLegacyChecklist(existing.body, existing.checklist)
                    localState.value = EditorUiState(
                        noteId = existing.id,
                        isNewNote = false,
                        titleValue = TextFieldValue(
                            text = existing.title,
                            selection = TextRange(existing.title.length),
                        ),
                        bodyValue = TextFieldValue(
                            text = mergedBody,
                            selection = TextRange(mergedBody.length),
                        ),
                        tag = existing.normalizedTag,
                        color = existing.color,
                        isPinned = existing.isPinned,
                        isArchived = existing.isArchived,
                        isTrashed = existing.isTrashed,
                        createdAt = existing.createdAt,
                        updatedAt = existing.updatedAt,
                        isLoaded = true,
                        saveStatusText = "Saved",
                    )
                } else {
                    val now = System.currentTimeMillis()
                    localState.value = EditorUiState(
                        noteId = UUID.randomUUID().toString(),
                        isNewNote = true,
                        color = randomColorProvider(),
                        tag = "",
                        createdAt = now,
                        updatedAt = now,
                        isLoaded = true,
                        saveStatusText = "New note",
                    )
                }
            }
        }
    }

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(600)
            persistIfNeeded()
        }
    }

    fun onActiveFieldChange(field: EditorField) {
        localState.update { it.copy(activeField = field) }
    }

    fun onTitleValueChange(value: TextFieldValue) {
        if (localState.value.isTrashed) return
        val textChanged = value.text != localState.value.titleValue.text
        localState.update {
            if (textChanged) {
                it.copy(titleValue = value, isDirty = true, saveStatusText = "Unsaved")
            } else {
                it.copy(titleValue = value)
            }
        }
        if (textChanged) scheduleAutosave()
    }

    fun onBodyValueChange(value: TextFieldValue) {
        if (localState.value.isTrashed) return
        val textChanged = value.text != localState.value.bodyValue.text
        localState.update {
            if (textChanged) {
                it.copy(bodyValue = value, isDirty = true, saveStatusText = "Unsaved")
            } else {
                it.copy(bodyValue = value)
            }
        }
        if (textChanged) scheduleAutosave()
    }

    fun onColorChange(color: NoteColor) {
        if (localState.value.isTrashed) return
        localState.update { it.copy(color = color, isDirty = true, saveStatusText = "Unsaved") }
        scheduleAutosave()
    }

    fun onTagToggle(rawTag: String) {
        if (localState.value.isTrashed) return
        val normalized = Note.normalizeTag(rawTag)
        localState.update { current ->
            val nextTag = if (current.tag.equals(normalized, ignoreCase = true)) "" else normalized
            current.copy(tag = nextTag, isDirty = true, saveStatusText = "Unsaved")
        }
        scheduleAutosave()
    }

    fun onAddCustomTag(rawTag: String) {
        if (localState.value.isTrashed) return
        val cleaned = Note.normalizeTag(rawTag)
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            notesRepo.addTag(cleaned)
            localState.update { it.copy(tag = cleaned, isDirty = true, saveStatusText = "Unsaved") }
            scheduleAutosave()
        }
    }

    fun onTogglePin() {
        if (localState.value.isTrashed) return
        localState.update { it.copy(isPinned = !it.isPinned, isDirty = true, saveStatusText = "Unsaved") }
        scheduleAutosave()
    }

    /**
     * Toggles inline **bold**, *italic*, or __underline__ on whichever field is currently focused
     * (Heading/Title or Body) — never leaks formatting markers into the wrong field!
     */
    fun onToggleFormat(format: TextFormat) {
        if (localState.value.isTrashed) return
        localState.update { current ->
            if (current.activeField == EditorField.TITLE) {
                val result = NoteBodyParser.toggleFormatForSelection(
                    text = current.titleValue.text,
                    selectionStart = current.titleValue.selection.start,
                    selectionEnd = current.titleValue.selection.end,
                    format = format,
                )
                current.copy(
                    titleValue = current.titleValue.copy(
                        text = result.text,
                        selection = TextRange(result.selectionStart, result.selectionEnd),
                    ),
                    isDirty = true,
                    saveStatusText = "Unsaved",
                )
            } else {
                val result = NoteBodyParser.toggleFormatForSelection(
                    text = current.bodyValue.text,
                    selectionStart = current.bodyValue.selection.start,
                    selectionEnd = current.bodyValue.selection.end,
                    format = format,
                )
                current.copy(
                    bodyValue = current.bodyValue.copy(
                        text = result.text,
                        selection = TextRange(result.selectionStart, result.selectionEnd),
                    ),
                    isDirty = true,
                    saveStatusText = "Unsaved",
                )
            }
        }
        scheduleAutosave()
    }

    fun onToggleTodoForSelection() {
        if (localState.value.isTrashed) return
        localState.update { current ->
            val result = NoteBodyParser.toggleTaskLinesForSelection(
                text = current.bodyValue.text,
                selectionStart = current.bodyValue.selection.start,
                selectionEnd = current.bodyValue.selection.end,
            )
            current.copy(
                bodyValue = current.bodyValue.copy(
                    text = result.text,
                    selection = TextRange(result.selectionStart, result.selectionEnd),
                ),
                isDirty = true,
                saveStatusText = "Unsaved",
            )
        }
        scheduleAutosave()
    }

    fun onToggleCheckboxAtLine(lineIndex: Int) {
        if (localState.value.isTrashed) return
        localState.update { current ->
            val updatedText = NoteBodyParser.toggleCheckboxAtLine(current.bodyValue.text, lineIndex)
            if (updatedText == current.bodyValue.text) return@update current
            val safeStart = current.bodyValue.selection.start.coerceIn(0, updatedText.length)
            val safeEnd = current.bodyValue.selection.end.coerceIn(0, updatedText.length)
            current.copy(
                bodyValue = current.bodyValue.copy(
                    text = updatedText,
                    selection = TextRange(safeStart, safeEnd),
                ),
                isDirty = true,
                saveStatusText = "Unsaved",
            )
        }
        scheduleAutosave()
    }

    fun saveNow(onComplete: (() -> Unit)? = null) {
        autosaveJob?.cancel()
        viewModelScope.launch {
            persistIfNeeded()
            onComplete?.invoke()
        }
    }

    fun archiveAndClose(onDone: () -> Unit) {
        autosaveJob?.cancel()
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
        autosaveJob?.cancel()
        viewModelScope.launch {
            deletedOrArchivedOut = true
            val current = localState.value
            if (!current.isNewNote) {
                notesRepo.moveToTrash(current.noteId)
            } else if (current.hasContent) {
                persistNote(current.copy(isTrashed = true, isPinned = false))
            }
            onDone()
        }
    }

    fun restoreFromTrash(onDone: () -> Unit) {
        autosaveJob?.cancel()
        viewModelScope.launch {
            deletedOrArchivedOut = true
            notesRepo.restoreFromTrash(localState.value.noteId)
            localState.update { it.copy(isTrashed = false, saveStatusText = "Restored") }
            onDone()
        }
    }

    fun unarchive(onDone: () -> Unit) {
        autosaveJob?.cancel()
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
        if (!current.isLoaded || !current.isDirty || current.isTrashed) return
        if (current.isNewNote && !current.hasContent) return
        persistNote(current)
    }

    private suspend fun persistNote(state: EditorUiState) {
        val now = System.currentTimeMillis()
        val hasInlineTasks = NoteBodyParser.countTasks(state.bodyValue.text).second > 0
        val resolvedTitle = state.titleValue.text.trim().ifEmpty {
            if (hasInlineTasks && state.bodyValue.text.lines().all { it.isBlank() || NoteBodyParser.isTaskLine(it) }) {
                "Untitled List"
            } else "Untitled Note"
        }
        val note = Note(
            id = state.noteId,
            title = resolvedTitle,
            body = state.bodyValue.text,
            checklist = emptyList(),
            isChecklistMode = hasInlineTasks,
            tag = Note.normalizeTag(state.tag),
            color = state.color,
            isPinned = state.isPinned,
            isArchived = state.isArchived,
            isTrashed = state.isTrashed,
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
