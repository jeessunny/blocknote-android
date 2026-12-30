package com.neonotes.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.neonotes.app.data.model.LayoutMode
import com.neonotes.app.data.model.Note
import com.neonotes.app.data.model.SortOrder
import com.neonotes.app.data.prefs.SettingsDataSource
import com.neonotes.app.data.repository.NotesDataSource
import com.neonotes.app.util.NoteBodyParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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
    val selectedNoteIds: Set<String> = emptySet(),
    val archivedCount: Int = 0,
    val trashedCount: Int = 0,
    val isLoaded: Boolean = false,
) {
    val isSelectionMode: Boolean get() = selectedNoteIds.isNotEmpty()
    val visibleNoteIds: Set<String> get() = (pinnedNotes + recentNotes).map { it.id }.toSet()
    val allSelectedArePinned: Boolean
        get() {
            val selected = (pinnedNotes + recentNotes).filter { it.id in selectedNoteIds }
            return selected.isNotEmpty() && selected.all { it.isPinned }
        }
    val isEmptyResult: Boolean get() = isLoaded && pinnedNotes.isEmpty() && recentNotes.isEmpty()
}

private data class HomeFilterState(
    val query: String = "",
    val filter: String = HomeFilterKey.ALL.slug,
    val selectedIds: Set<String> = emptySet(),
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
                val plainTitle = NoteBodyParser.stripFormatMarkers(note.title).lowercase()
                val plainBody = NoteBodyParser.stripFormatMarkers(note.body).lowercase()
                plainTitle.contains(trimmedQuery) ||
                    plainBody.contains(trimmedQuery) ||
                    (note.hasTag && note.normalizedTag.lowercase().contains(trimmedQuery))
            }
            matchesFilter && matchesQuery
        }

        val comparator: Comparator<Note> = when (settings.sortOrder) {
            SortOrder.UPDATED -> compareByDescending<Note> { it.updatedAt }
            SortOrder.CREATED -> compareByDescending<Note> { it.createdAt }
            SortOrder.CUSTOM -> compareBy<Note> { it.sortIndex }.thenByDescending { it.updatedAt }
        }

        val pinned = filtered.filter { it.isPinned }.sortedWith(comparator)
        val recent = filtered.filterNot { it.isPinned }.sortedWith(comparator)
        val cleanedSelection = if (f.selectedIds.isEmpty()) {
            emptySet()
        } else {
            f.selectedIds.intersect(allActive.mapTo(HashSet(allActive.size)) { it.id })
        }

        HomeUiState(
            searchQuery = f.query,
            activeFilter = validFilter,
            isListMode = isListMode,
            sortOrder = settings.sortOrder,
            totalActiveCount = allActive.size,
            pinnedNotes = pinned,
            recentNotes = recent,
            availableTags = dbTags,
            selectedNoteIds = cleanedSelection,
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
        filterState.update { it.copy(query = query) }
    }

    fun onSelectFilter(filterSlug: String) {
        filterState.update { it.copy(filter = filterSlug.lowercase()) }
    }

    fun onResetFilters() {
        filterState.update { it.copy(query = "", filter = HomeFilterKey.ALL.slug) }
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

    fun onReorderSection(orderedIds: List<String>) {
        if (orderedIds.isEmpty()) return
        viewModelScope.launch {
            notesRepo.reorderNotes(orderedIds)
            settingsRepo.setSortOrder(SortOrder.CUSTOM)
        }
    }

    fun onStartSelection(noteId: String) {
        filterState.update { it.copy(selectedIds = it.selectedIds + noteId) }
    }

    fun onToggleSelection(noteId: String) {
        filterState.update { current ->
            val next = if (noteId in current.selectedIds) {
                current.selectedIds - noteId
            } else {
                current.selectedIds + noteId
            }
            current.copy(selectedIds = next)
        }
    }

    fun onToggleSelectAllVisible() {
        val visible = uiState.value.visibleNoteIds
        filterState.update { current ->
            val allSelected = visible.isNotEmpty() && visible.all { it in current.selectedIds }
            current.copy(selectedIds = if (allSelected) emptySet() else visible)
        }
    }

    fun onClearSelection() {
        filterState.update { it.copy(selectedIds = emptySet()) }
    }

    fun onPinSelected() {
        val snapshot = uiState.value
        val ids = snapshot.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        val targetPinned = !snapshot.allSelectedArePinned
        filterState.update { it.copy(selectedIds = emptySet()) }
        viewModelScope.launch {
            ids.forEach { notesRepo.setPinned(it, targetPinned) }
        }
    }

    fun onArchiveSelected(onDone: (List<String>) -> Unit = {}) {
        val ids = uiState.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        filterState.update { it.copy(selectedIds = emptySet()) }
        viewModelScope.launch {
            ids.forEach { notesRepo.setArchived(it, true) }
            onDone(ids)
        }
    }

    fun onTrashSelected(onDone: (List<String>) -> Unit = {}) {
        val ids = uiState.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        filterState.update { it.copy(selectedIds = emptySet()) }
        viewModelScope.launch {
            ids.forEach { notesRepo.moveToTrash(it) }
            onDone(ids)
        }
    }

    fun onArchiveSingle(noteId: String, onDone: (List<String>) -> Unit = {}) {
        viewModelScope.launch {
            notesRepo.setArchived(noteId, true)
            onDone(listOf(noteId))
        }
    }

    fun onTrashSingle(noteId: String, onDone: (List<String>) -> Unit = {}) {
        viewModelScope.launch {
            notesRepo.moveToTrash(noteId)
            onDone(listOf(noteId))
        }
    }

    fun onUnarchiveMany(ids: List<String>) {
        viewModelScope.launch {
            ids.forEach { notesRepo.setArchived(it, false) }
        }
    }

    fun onRestoreManyFromTrash(ids: List<String>) {
        viewModelScope.launch {
            ids.forEach { notesRepo.restoreFromTrash(it) }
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
