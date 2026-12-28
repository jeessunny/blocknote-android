package com.blocknote.app.ui.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.prefs.SettingsDataSource
import com.blocknote.app.data.repository.NotesDataSource
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TrashUiState(
    val notes: List<Note> = emptyList(),
    val confirmBeforeDelete: Boolean = true,
    val autoPurgeTrash: Boolean = false,
    val isLoaded: Boolean = false,
)

class TrashViewModel(
    private val notesRepo: NotesDataSource,
    private val settingsRepo: SettingsDataSource,
) : ViewModel() {

    init {
        viewModelScope.launch {
            notesRepo.purgeOldTrashIfEnabled()
        }
    }

    val uiState: StateFlow<TrashUiState> = combine(
        notesRepo.observeTrashedNotes(),
        settingsRepo.settings,
    ) { notes, settings ->
        TrashUiState(
            notes = notes,
            confirmBeforeDelete = settings.confirmBeforeDelete,
            autoPurgeTrash = settings.autoPurgeTrash,
            isLoaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrashUiState(),
    )

    fun onRestore(note: Note) {
        viewModelScope.launch {
            notesRepo.restoreFromTrash(note.id)
        }
    }

    fun onDeleteForever(note: Note) {
        viewModelScope.launch {
            notesRepo.deleteNoteForever(note.id)
        }
    }

    fun onEmptyTrash() {
        viewModelScope.launch {
            notesRepo.emptyTrash()
        }
    }

    class Factory(
        private val notesRepo: NotesDataSource,
        private val settingsRepo: SettingsDataSource,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TrashViewModel(notesRepo, settingsRepo) as T
    }
}
