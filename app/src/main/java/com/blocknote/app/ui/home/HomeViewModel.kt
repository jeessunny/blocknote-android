package com.blocknote.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.blocknote.app.data.model.LayoutMode
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.prefs.SettingsDataSource
import com.blocknote.app.data.repository.BUILT_IN_TAGS
import com.blocknote.app.data.repository.NotesDataSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeFilterKey(val slug: String, val label: String) {
    ALL("all", "ALL"),
    PINNED("pinned", "PINNED"),
    WORK("work", "WORK"),
    LIST("list", "LISTS"),
    IDEAS("ideas", "IDEAS"),
}

data class HomeUiState(
    val searchQuery: String = "",
    val activeFilter: String = HomeFilterKey.ALL.slug,
    val isListMode: Boolean = false,
    val totalActiveCount: Int = 0,
    val pinnedNotes: List<Note> = emptyList(),
    val recentNotes: List<Note> = emptyList(),
    val customTags: List<String> = emptyList(),
    val archivedCount: Int = 0,
    val trashedCount: Int = 0,
    val isLoaded: Boolean = false,
) {
    val isEmptyResult: Boolean get() = isLoaded && pinnedNotes.isEmpty() && recentNotes.isEmpty()
}

private data class HomeFilterState(
    val query: String = "",
    val filter: String = HomeFilterKey.ALL.slug,
    val listModeOverride: Boolean? = null,
)

class HomeViewModel(
    private val notesRepo: NotesDataSource,
    private val settingsRepo: SettingsDataSource,
) : ViewModel() {

    private val filterState = MutableStateFlow(HomeFilterState())

    val uiState: StateFlow<HomeUiState> = combine(
        notesRepo.observeActiveNotes(),
        notesRepo.observeCustomTags(),
        notesRepo.observeArchivedCount(),
        notesRepo.observeTrashedCount(),
        combine(filterState, settingsRepo.settings) { f, s -> f to s },
    ) { allActive, customTags, archivedCount, trashedCount, (f, settings) ->
        val effectiveListMode = f.listModeOverride ?: (settings.defaultLayout == LayoutMode.LIST)
        val trimmedQuery = f.query.trim().lowercase()
        val tagQuery = trimmedQuery.removePrefix("#")

        // Ensure custom tags referenced on active notes appear even if DB tag table wasn't populated
        val mergedTags = (customTags + allActive.map { it.normalizedTag }
            .filter { it !in BUILT_IN_TAGS })
            .distinct()

        // If user deleted the active custom filter tag, fall back gracefully to ALL
        val validFilter = if (
            f.filter in HomeFilterKey.entries.map { it.slug } ||
            mergedTags.any { it.equals(f.filter, ignoreCase = true) }
        ) f.filter else HomeFilterKey.ALL.slug

        val filtered = allActive.filter { note ->
            val matchesFilter = when (validFilter) {
                HomeFilterKey.ALL.slug -> true
                HomeFilterKey.PINNED.slug -> note.isPinned
                else -> note.normalizedTag.equals(validFilter, ignoreCase = true)
            }
            val matchesQuery = if (trimmedQuery.isEmpty()) {
                true
            } else if (trimmedQuery.startsWith("#")) {
                note.normalizedTag.lowercase().contains(tagQuery)
            } else {
                note.title.lowercase().contains(trimmedQuery) ||
                    note.body.lowercase().contains(trimmedQuery) ||
                    note.normalizedTag.lowercase().contains(trimmedQuery) ||
                    note.checklist.any { it.text.lowercase().contains(trimmedQuery) }
            }
            matchesFilter && matchesQuery
        }

        val pinned = filtered.filter { it.isPinned }
        val recent = filtered.filterNot { it.isPinned }

        HomeUiState(
            searchQuery = f.query,
            activeFilter = validFilter,
            isListMode = effectiveListMode,
            totalActiveCount = allActive.size,
            pinnedNotes = pinned,
            recentNotes = recent,
            customTags = mergedTags,
            archivedCount = archivedCount,
            trashedCount = trashedCount,
            isLoaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun onSearchQueryChange(query: String) {
        filterState.value = filterState.value.copy(query = query)
    }

    fun onClearSearch() {
        filterState.value = filterState.value.copy(query = "")
    }

    fun onSelectFilter(filterSlug: String) {
        filterState.value = filterState.value.copy(filter = filterSlug.lowercase())
    }

    fun onResetFilters() {
        filterState.value = filterState.value.copy(query = "", filter = HomeFilterKey.ALL.slug)
    }

    fun onToggleLayoutMode() {
        viewModelScope.launch {
            val current = uiState.value.isListMode
            val next = !current
            filterState.value = filterState.value.copy(listModeOverride = next)
            settingsRepo.setDefaultLayout(if (next) LayoutMode.LIST else LayoutMode.GRID)
        }
    }

    fun onTogglePin(note: Note) {
        viewModelScope.launch {
            notesRepo.setPinned(note.id, !note.isPinned)
        }
    }

    fun onArchiveNote(note: Note) {
        viewModelScope.launch {
            notesRepo.setArchived(note.id, true)
        }
    }

    fun onRestoreFromArchive(noteId: String) {
        viewModelScope.launch {
            notesRepo.setArchived(noteId, false)
        }
    }

    fun onTrashNote(note: Note) {
        viewModelScope.launch {
            notesRepo.moveToTrash(note.id)
        }
    }

    fun onRestoreFromTrash(noteId: String) {
        viewModelScope.launch {
            notesRepo.restoreFromTrash(noteId)
        }
    }

    fun syncDefaultLayoutIfUnset() {
        viewModelScope.launch {
            val settings = settingsRepo.settings.first()
            filterState.value = filterState.value.copy(
                listModeOverride = settings.defaultLayout == LayoutMode.LIST
            )
        }
    }

    class Factory(
        private val notesRepo: NotesDataSource,
        private val settingsRepo: SettingsDataSource,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HomeViewModel(notesRepo, settingsRepo) as T
    }
}
