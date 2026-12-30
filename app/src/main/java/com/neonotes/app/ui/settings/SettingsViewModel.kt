package com.neonotes.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.neonotes.app.data.model.AppSettings
import com.neonotes.app.data.model.HapticStrength
import com.neonotes.app.data.model.LayoutMode
import com.neonotes.app.data.model.ThemeMode
import com.neonotes.app.data.prefs.SettingsDataSource
import com.neonotes.app.data.repository.NotesDataSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val tags: List<String> = emptyList(),
    val activeCount: Int = 0,
    val archivedCount: Int = 0,
    val trashedCount: Int = 0,
    val statusMessage: String? = null,
)

class SettingsViewModel(
    private val notesRepo: NotesDataSource,
    private val settingsRepo: SettingsDataSource,
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepo.settings,
        notesRepo.observeTags(),
        notesRepo.observeActiveNotes(),
        notesRepo.observeArchivedCount(),
        combine(notesRepo.observeTrashedCount(), statusMessage) { t, m -> t to m },
    ) { settings, tags, activeNotes, archivedCount, (trashedCount, message) ->
        SettingsUiState(
            settings = settings,
            tags = tags,
            activeCount = activeNotes.size,
            archivedCount = archivedCount,
            trashedCount = trashedCount,
            statusMessage = message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun onThemeModeChange(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    }

    fun onDefaultLayoutChange(layout: LayoutMode) {
        viewModelScope.launch { settingsRepo.setDefaultLayout(layout) }
    }

    fun onConfirmBeforeDeleteChange(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setConfirmBeforeDelete(enabled) }
    }

    fun onAutoPurgeTrashChange(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setAutoPurgeTrash(enabled)
            if (enabled) {
                val purged = notesRepo.purgeOldTrashIfEnabled()
                if (purged > 0) {
                    statusMessage.value = "Purged $purged old item${if (purged == 1) "" else "s"} from Trash"
                }
            }
        }
    }

    fun onHapticsEnabledChange(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setHapticsEnabled(enabled) }
    }

    fun onHapticStrengthChange(strength: HapticStrength) {
        viewModelScope.launch { settingsRepo.setHapticStrength(strength) }
    }

    fun onAddTag(raw: String) {
        viewModelScope.launch {
            val added = notesRepo.addTag(raw)
            statusMessage.value = if (added != null) "Added #$added" else "Tag already exists or empty"
        }
    }

    fun onDeleteTag(tag: String) {
        viewModelScope.launch {
            notesRepo.deleteTag(tag)
            statusMessage.value = "Removed #$tag"
        }
    }

    suspend fun buildBackupJson(): String = notesRepo.exportBackupJson()

    fun onImportBackupJson(json: String) {
        viewModelScope.launch {
            val result = notesRepo.importBackupJson(json)
            statusMessage.value = result.fold(
                onSuccess = { count -> "Imported $count note${if (count == 1) "" else "s"}" },
                onFailure = { "Invalid backup file" },
            )
        }
    }

    fun onResetWelcomeNote() {
        viewModelScope.launch {
            notesRepo.resetDemoNotes()
            statusMessage.value = "Welcome note restored"
        }
    }

    fun onNotify(message: String) {
        statusMessage.value = message
    }

    fun onClearMessage() {
        statusMessage.value = null
    }

    class Factory(
        private val notesRepo: NotesDataSource,
        private val settingsRepo: SettingsDataSource,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(notesRepo, settingsRepo) as T
    }
}
