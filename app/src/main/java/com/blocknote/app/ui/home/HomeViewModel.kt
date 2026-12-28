package com.blocknote.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.blocknote.app.data.model.LayoutMode
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.model.NoteColor
import com.blocknote.app.data.model.SortOrder
import com.blocknote.app.data.prefs.SettingsDataSource
import com.blocknote.app.data.repository.NotesDataSource
import com.blocknote.app.util.NoteBodyParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeFilterKey(val slug: String, val label: String) {
    ALL("all", "ALL"),
    PINNED("pinned", "PINNED"),
}

data class HomeUiState(
    val searchQuery: String = "",
    val activeFilter: String = HomeFilterKey.ALL.slug,
    val isListMode: Boolean = false,
    val sortOrder: SortOrder = SortOrder.UPDATED,
    val totalActiveCount: Int = 0,
    val pinnedNotes: List<Note> = emptyList(),
    val recentNotes: List<Note> = emptyList(),
    val availableTags: List<String> = emptyList(),
    val archivedCount: Int = 0,
    val trashedCount: Int = 0,
    val isLoaded: Boolean = false,
) {
    val isEmptyResult: Boolean get() = isLoaded && pinnedNotes.isEmpty() && recentNotes.isEmpty()
}

private data class HomeFilterState(
    val query: String = "",
    val filter: String = HomeFilterKey.ALL.slug,
)

class HomeViewModel(
    private val notesRepo: NotesDataSource,
    private val settingsRepo: SettingsDataSource,
) : ViewModel() {

    private val filterState = MutableStateFlow(HomeFilterState())

    val uiState: StateFlow<HomeUiState> = combine(
        notesRepo.observeActiveNotes(),
        notesRepo.observeTags(),
        notesRepo.observeArchivedCount(),
        notesRepo.observeTrashedCount(),
        combine(filterState, settingsRepo.settings) { f, s -> f to s },
    ) { allActive, dbTags, archivedCount, trashedCount, (f, settings) ->
        val isListMode = settings.defaultLayout == LayoutMode.LIST
        val trimmedQuery = f.query.trim().lowercase()
        val tagQuery = trimmedQuery.removePrefix("#")

        // If user deleted the active tag in Settings, fall back cleanly to ALL
        val validFilter = if (
            f.filter == HomeFilterKey.ALL.slug ||
            f.filter == HomeFilterKey.PINNED.slug ||
            dbTags.any { it.equals(f.filter, ignoreCase = true) }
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
                note.hasTag && note.normalizedTag.lowercase().contains(tagQuery)
            } else {
                val plainBody = NoteBodyParser.stripFormatMarkers(note.body).lowercase()
                note.title.lowercase().contains(trimmedQuery) ||
                    plainBody.contains(trimmedQuery) ||
                    (note.hasTag && note.normalizedTag.lowercase().contains(trimmedQuery))
            }
            matchesFilter && matchesQuery
        }

        val comparator: Comparator<Note> = when (settings.sortOrder) {
            SortOrder.UPDATED -> compareByDescending<Note> { it.updatedAt }
            SortOrder.CREATED -> compareByDescending<Note> { it.createdAt }
            SortOrder.TITLE -> compareBy<Note> { it.title.lowercase() }.thenByDescending { it.updatedAt }
        }

        val pinned = filtered.filter { it.isPinned }.sortedWith(comparator)
        val recent = filtered.filterNot { it.isPinned }.sortedWith(comparator)

        HomeUiState(
            searchQuery = f.query,
            activeFilter = validFilter,
            isListMode = isListMode,
            sortOrder = settings.sortOrder,
            totalActiveCount = allActive.size,
            pinnedNotes = pinned,
            recentNotes = recent,
            availableTags = dbTags,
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

    fun onSelectFilter(filterSlug: String) {
        filterState.value = filterState.value.copy(filter = filterSlug.lowercase())
    }

    fun onResetFilters() {
        filterState.value = filterState.value.copy(query = "", filter = HomeFilterKey.ALL.slug)
    }

    fun onToggleLayoutMode() {
        viewModelScope.launch {
            val next = if (uiState.value.isListMode) LayoutMode.GRID else LayoutMode.LIST
            settingsRepo.setDefaultLayout(next)
        }
    }

    fun onSortOrderChange(order: SortOrder) {
        viewModelScope.launch {
            settingsRepo.setSortOrder(order)
        }
    }

    fun onTogglePin(note: Note) {
        viewModelScope.launch {
            notesRepo.setPinned(note.id, !note.isPinned)
        }
    }

    fun onChangeColor(note: Note, color: NoteColor) {
        viewModelScope.launch {
            notesRepo.setColor(note.id, color)
        }
    }

    fun onArchiveNote(note: Note) {
        viewModelScope.launch {
            notesRepo.setArchived(note.id, true)
        }
    }

    fun onUnarchiveNote(noteId: String) {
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

    class Factory(
        private val notesRepo: NotesDataSource,
        private val settingsRepo: SettingsDataSource,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HomeViewModel(notesRepo, settingsRepo) as T
    }
}
