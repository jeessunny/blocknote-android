package com.blocknote.app.ui.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.repository.NotesDataSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ArchiveUiState(
    val notes: List<Note> = emptyList(),
    val totalCount: Int = 0,
    val searchQuery: String = "",
    val isListMode: Boolean = false,
    val isLoaded: Boolean = false,
)

class ArchiveViewModel(
    private val notesRepo: NotesDataSource,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val isListMode = MutableStateFlow(false)

    val uiState: StateFlow<ArchiveUiState> = combine(
        notesRepo.observeArchivedNotes(),
        query,
        isListMode,
    ) { allArchived, q, listMode ->
        val trimmed = q.trim().lowercase()
        val filtered = if (trimmed.isEmpty()) allArchived else allArchived.filter { note ->
            note.title.lowercase().contains(trimmed) ||
                note.body.lowercase().contains(trimmed) ||
                note.normalizedTag.lowercase().contains(trimmed.removePrefix("#")) ||
                note.checklist.any { it.text.lowercase().contains(trimmed) }
        }
        ArchiveUiState(
            notes = filtered,
            totalCount = allArchived.size,
            searchQuery = q,
            isListMode = listMode,
            isLoaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ArchiveUiState(),
    )

    fun onSearchQueryChange(value: String) {
        query.value = value
    }

    fun onToggleLayout() {
        isListMode.value = !isListMode.value
    }

    fun onUnarchive(note: Note) {
        viewModelScope.launch {
            notesRepo.setArchived(note.id, false)
        }
    }

    fun onReArchive(noteId: String) {
        viewModelScope.launch {
            notesRepo.setArchived(noteId, true)
        }
    }

    fun onMoveToTrash(note: Note) {
        viewModelScope.launch {
            notesRepo.moveToTrash(note.id)
        }
    }

    fun onRestoreFromTrash(noteId: String) {
        viewModelScope.launch {
            notesRepo.restoreFromTrash(noteId)
        }
    }

    class Factory(private val notesRepo: NotesDataSource) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ArchiveViewModel(notesRepo) as T
    }
}
