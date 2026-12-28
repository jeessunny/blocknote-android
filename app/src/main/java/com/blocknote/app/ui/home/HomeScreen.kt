package com.blocknote.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import com.blocknote.app.BuildConfig
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.model.SortOrder
import com.blocknote.app.ui.components.BrutalBadge
import com.blocknote.app.ui.components.BrutalButton
import com.blocknote.app.ui.components.BrutalChip
import com.blocknote.app.ui.components.BrutalEmptyState
import com.blocknote.app.ui.components.BrutalIconButton
import com.blocknote.app.ui.components.BrutalSearchBar
import com.blocknote.app.ui.components.BrutalSnackbarHost
import com.blocknote.app.ui.components.BrutalSurface
import com.blocknote.app.ui.components.NoteCard
import com.blocknote.app.ui.theme.BlockNoteThemeTokens
import java.util.Locale
import kotlin.math.abs

private sealed interface GridRow {
    data class SingleWide(val note: Note) : GridRow
    data class PairRow(val left: Note, val right: Note?) : GridRow
}

private fun buildMixedGridRows(notes: List<Note>): List<GridRow> {
    val rows = mutableListOf<GridRow>()
    var pendingLeft: Note? = null
    for (note in notes) {
        if (note.autoFullWidth) {
            if (pendingLeft != null) {
                rows.add(GridRow.PairRow(pendingLeft, null))
                pendingLeft = null
            }
            rows.add(GridRow.SingleWide(note))
        } else {
            if (pendingLeft == null) {
                pendingLeft = note
            } else {
                rows.add(GridRow.PairRow(pendingLeft, note))
                pendingLeft = null
            }
        }
    }
    if (pendingLeft != null) {
        rows.add(GridRow.PairRow(pendingLeft, null))
    }
    return rows
}

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    snackbarHostState: SnackbarHostState,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (String) -> Unit,
    onResetFilters: () -> Unit,
    onToggleLayout: () -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onReorderSection: (List<String>) -> Unit,
    onStartSelection: (String) -> Unit,
    onToggleSelection: (String) -> Unit,
    onToggleSelectAllVisible: () -> Unit,
    onClearSelection: () -> Unit,
    onPinSelected: () -> Unit,
    onArchiveSelected: () -> Unit,
    onTrashSelected: () -> Unit,
    onSwipeArchive: (Note) -> Unit,
    onSwipeTrash: (Note) -> Unit,
    onOpenNewNote: () -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenArchive: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val palette = BlockNoteThemeTokens.palette
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    var drawerOpen by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }

    // Live drag-to-reorder state for Pinned and Recent sections
    var draggingNoteId by remember { mutableStateOf<String?>(null) }
    var draggingSection by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var totalDragDistance by remember { mutableFloatStateOf(0f) }
    val itemHeights = remember { mutableStateMapOf<String, Int>() }

    var livePinnedNotes by remember { mutableStateOf(uiState.pinnedNotes) }
    var liveRecentNotes by remember { mutableStateOf(uiState.recentNotes) }

    LaunchedEffect(uiState.pinnedNotes, draggingSection) {
        if (draggingSection != "pinned") livePinnedNotes = uiState.pinnedNotes
    }
    LaunchedEffect(uiState.recentNotes, draggingSection) {
        if (draggingSection != "recent") liveRecentNotes = uiState.recentNotes
    }

    BackHandler(enabled = drawerOpen || uiState.isSelectionMode) {
        when {
            drawerOpen -> drawerOpen = false
            uiState.isSelectionMode -> onClearSelection()
        }
    }

    val handleCardTap: (Note) -> Unit = { note ->
        if (uiState.isSelectionMode) {
            onToggleSelection(note.id)
        } else {
            onOpenNote(note.id)
        }
    }

    val handleCardLongPress: (Note) -> Unit = { note ->
        if (uiState.isSelectionMode) {
            onToggleSelection(note.id)
        } else {
            onStartSelection(note.id)
        }
    }

    fun dragModifierFor(note: Note, section: String): Modifier = Modifier
        .onSizeChanged { size ->
            if (size.height > 0) itemHeights[note.id] = size.height
        }
        .pointerInput(note.id, section, uiState.isSelectionMode) {
            detectDragGesturesAfterLongPress(
                onDragStart = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    draggingNoteId = note.id
                    draggingSection = section
                    dragOffsetY = 0f
                    totalDragDistance = 0f
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    dragOffsetY += dragAmount.y
                    totalDragDistance += abs(dragAmount.x) + abs(dragAmount.y)

                    val list = (if (section == "pinned") livePinnedNotes else liveRecentNotes).toMutableList()
                    val currentIdx = list.indexOfFirst { it.id == note.id }
                    if (currentIdx == -1) return@detectDragGesturesAfterLongPress

                    if (dragOffsetY > 0f && currentIdx < list.lastIndex) {
                        val nextNote = list[currentIdx + 1]
                        val threshold = (itemHeights[nextNote.id] ?: 260) * 0.55f
                        if (dragOffsetY >= threshold) {
                            list.add(currentIdx + 1, list.removeAt(currentIdx))
                            if (section == "pinned") livePinnedNotes = list else liveRecentNotes = list
                            dragOffsetY -= (itemHeights[nextNote.id] ?: 260)
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    } else if (dragOffsetY < 0f && currentIdx > 0) {
                        val prevNote = list[currentIdx - 1]
                        val threshold = (itemHeights[prevNote.id] ?: 260) * 0.55f
                        if (abs(dragOffsetY) >= threshold) {
                            list.add(currentIdx - 1, list.removeAt(currentIdx))
                            if (section == "pinned") livePinnedNotes = list else liveRecentNotes = list
                            dragOffsetY += (itemHeights[prevNote.id] ?: 260)
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                },
                onDragEnd = {
                    val wasDragged = totalDragDistance >= 20f
                    val finalList = if (section == "pinned") livePinnedNotes else liveRecentNotes
                    val noteId = note.id
                    draggingNoteId = null
                    draggingSection = null
                    dragOffsetY = 0f
                    totalDragDistance = 0f

                    if (wasDragged) {
                        onReorderSection(finalList.map { it.id })
                    } else {
                        // Press-and-hold without dragging activates multi-select cleanly
                        if (uiState.isSelectionMode) {
                            onToggleSelection(noteId)
                        } else {
                            onStartSelection(noteId)
                        }
                    }
                },
                onDragCancel = {
                    draggingNoteId = null
                    draggingSection = null
                    dragOffsetY = 0f
                    totalDragDistance = 0f
                    livePinnedNotes = uiState.pinnedNotes
                    liveRecentNotes = uiState.recentNotes
                },
            )
        }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        Scaffold(
            containerColor = palette.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                BrutalSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 80.dp),
                )
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding(),
                userScrollEnabled = draggingNoteId == null,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 0.dp,
                    bottom = 116.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Scrollable Home header
                item(key = "home_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                BrutalIconButton(
                                    icon = Icons.Outlined.EditNote,
                                    contentDescription = "Open menu",
                                    onClick = { drawerOpen = true },
                                    containerColor = palette.primaryContainer,
                                    contentColor = palette.onPrimaryContainer,
                                    size = 36.dp,
                                    iconSize = 20.dp,
                                    cornerRadius = 5.dp,
                                    shadowOffset = 2.dp,
                                )
                                Text(
                                    text = "BLOCKNOTE",
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                    ),
                                    color = palette.onSurface,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                BrutalIconButton(
                                    icon = if (uiState.isListMode) Icons.Outlined.GridView else Icons.Outlined.ViewAgenda,
                                    contentDescription = if (uiState.isListMode) "Switch to grid view" else "Switch to list view",
                                    onClick = onToggleLayout,
                                    containerColor = palette.surfaceElevated,
                                    contentColor = palette.onSurface,
                                )
                                BrutalIconButton(
                                    icon = Icons.AutoMirrored.Outlined.Sort,
                                    contentDescription = "Sort notes (${uiState.sortOrder.label})",
                                    onClick = { showSortDialog = true },
                                    containerColor = palette.noteButter,
                                    contentColor = palette.onNoteButter,
                                )
                            }
                        }
                        HorizontalDivider(thickness = 2.dp, color = palette.outline)
                    }
                }

                // Search + filter chips
                item(key = "search_and_chips") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        BrutalSearchBar(
                            query = uiState.searchQuery,
                            onQueryChange = onSearchQueryChange,
                            onSubmit = { focusManager.clearFocus() },
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 2.dp, end = 6.dp, top = 2.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BrutalChip(
                                label = "ALL (${uiState.totalActiveCount})",
                                selected = uiState.activeFilter == HomeFilterKey.ALL.slug,
                                onClick = { onSelectFilter(HomeFilterKey.ALL.slug) },
                            )
                            BrutalChip(
                                label = "PINNED",
                                selected = uiState.activeFilter == HomeFilterKey.PINNED.slug,
                                onClick = { onSelectFilter(HomeFilterKey.PINNED.slug) },
                                leadingIcon = Icons.Outlined.PushPin,
                            )
                            uiState.availableTags.forEach { tag ->
                                val slug = tag.lowercase(Locale.ROOT)
                                BrutalChip(
                                    label = tag,
                                    selected = uiState.activeFilter == slug,
                                    onClick = { onSelectFilter(slug) },
                                )
                            }
                        }
                    }
                }

                // Pinned section
                if (livePinnedNotes.isNotEmpty()) {
                    item(key = "pinned_header") {
                        SectionHeader(
                            title = "Pinned",
                            count = livePinnedNotes.size,
                            countBg = palette.noteButter,
                            countFg = palette.onNoteButter,
                            trailingLabel = "QUICK ACCESS",
                        )
                    }
                    if (uiState.isListMode) {
                        items(
                            count = livePinnedNotes.size,
                            key = { "pin_list_${livePinnedNotes[it].id}" },
                        ) { index ->
                            val note = livePinnedNotes[index]
                            val isDragging = draggingNoteId == note.id
                            val scale by animateFloatAsState(
                                targetValue = if (isDragging) 1.04f else 1f,
                                animationSpec = tween(120),
                                label = "drag_scale_pin",
                            )
                            val tilt by animateFloatAsState(
                                targetValue = if (isDragging) 1.1f else 0f,
                                animationSpec = tween(120),
                                label = "drag_tilt_pin",
                            )
                            SwipeableListNoteCard(
                                note = note,
                                isSelected = note.id in uiState.selectedNoteIds,
                                isDragging = isDragging,
                                swipeEnabled = !uiState.isSelectionMode && draggingNoteId == null,
                                onClick = { handleCardTap(note) },
                                onLongClick = { handleCardLongPress(note) },
                                onSwipeArchive = { onSwipeArchive(note) },
                                onSwipeTrash = { onSwipeTrash(note) },
                                modifier = Modifier
                                    .then(if (isDragging) Modifier else Modifier.animateItem())
                                    .zIndex(if (isDragging) 20f else 0f)
                                    .graphicsLayer {
                                        translationY = if (isDragging) dragOffsetY else 0f
                                        scaleX = scale
                                        scaleY = scale
                                        rotationZ = tilt
                                    }
                                    .then(dragModifierFor(note, "pinned")),
                            )
                        }
                    } else {
                        val rows = buildMixedGridRows(livePinnedNotes)
                        items(
                            count = rows.size,
                            key = { idx ->
                                when (val r = rows[idx]) {
                                    is GridRow.SingleWide -> "pin_wide_${r.note.id}"
                                    is GridRow.PairRow -> "pin_pair_${r.left.id}"
                                }
                            },
                        ) { idx ->
                            when (val row = rows[idx]) {
                                is GridRow.SingleWide -> NoteCard(
                                    note = row.note,
                                    wideLayout = true,
                                    isSelected = row.note.id in uiState.selectedNoteIds,
                                    onClick = { handleCardTap(row.note) },
                                    onLongClick = { handleCardLongPress(row.note) },
                                )
                                is GridRow.PairRow -> Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    NoteCard(
                                        note = row.left,
                                        wideLayout = false,
                                        isSelected = row.left.id in uiState.selectedNoteIds,
                                        onClick = { handleCardTap(row.left) },
                                        onLongClick = { handleCardLongPress(row.left) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                    )
                                    if (row.right != null) {
                                        NoteCard(
                                            note = row.right,
                                            wideLayout = false,
                                            isSelected = row.right.id in uiState.selectedNoteIds,
                                            onClick = { handleCardTap(row.right) },
                                            onLongClick = { handleCardLongPress(row.right) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Recent Notes section
                if (liveRecentNotes.isNotEmpty()) {
                    item(key = "recent_header") {
                        SectionHeader(
                            title = "Recent Notes",
                            count = liveRecentNotes.size,
                            countBg = palette.badgeBg,
                            countFg = palette.badgeText,
                            trailingLabel = when (uiState.sortOrder) {
                                SortOrder.UPDATED -> "RECENT"
                                SortOrder.CREATED -> "NEWEST"
                                SortOrder.CUSTOM -> "CUSTOM"
                            },
                        )
                    }
                    if (uiState.isListMode) {
                        items(
                            count = liveRecentNotes.size,
                            key = { "rec_list_${liveRecentNotes[it].id}" },
                        ) { index ->
                            val note = liveRecentNotes[index]
                            val isDragging = draggingNoteId == note.id
                            val scale by animateFloatAsState(
                                targetValue = if (isDragging) 1.04f else 1f,
                                animationSpec = tween(120),
                                label = "drag_scale_rec",
                            )
                            val tilt by animateFloatAsState(
                                targetValue = if (isDragging) 1.1f else 0f,
                                animationSpec = tween(120),
                                label = "drag_tilt_rec",
                            )
                            SwipeableListNoteCard(
                                note = note,
                                isSelected = note.id in uiState.selectedNoteIds,
                                isDragging = isDragging,
                                swipeEnabled = !uiState.isSelectionMode && draggingNoteId == null,
                                onClick = { handleCardTap(note) },
                                onLongClick = { handleCardLongPress(note) },
                                onSwipeArchive = { onSwipeArchive(note) },
                                onSwipeTrash = { onSwipeTrash(note) },
                                modifier = Modifier
                                    .then(if (isDragging) Modifier else Modifier.animateItem())
                                    .zIndex(if (isDragging) 20f else 0f)
                                    .graphicsLayer {
                                        translationY = if (isDragging) dragOffsetY else 0f
                                        scaleX = scale
                                        scaleY = scale
                                        rotationZ = tilt
                                    }
                                    .then(dragModifierFor(note, "recent")),
                            )
                        }
                    } else {
                        val rows = buildMixedGridRows(liveRecentNotes)
                        items(
                            count = rows.size,
                            key = { idx ->
                                when (val r = rows[idx]) {
                                    is GridRow.SingleWide -> "rec_wide_${r.note.id}"
                                    is GridRow.PairRow -> "rec_pair_${r.left.id}"
                                }
                            },
                        ) { idx ->
                            when (val row = rows[idx]) {
                                is GridRow.SingleWide -> NoteCard(
                                    note = row.note,
                                    wideLayout = true,
                                    isSelected = row.note.id in uiState.selectedNoteIds,
                                    onClick = { handleCardTap(row.note) },
                                    onLongClick = { handleCardLongPress(row.note) },
                                )
                                is GridRow.PairRow -> Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    NoteCard(
                                        note = row.left,
                                        wideLayout = false,
                                        isSelected = row.left.id in uiState.selectedNoteIds,
                                        onClick = { handleCardTap(row.left) },
                                        onLongClick = { handleCardLongPress(row.left) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                    )
                                    if (row.right != null) {
                                        NoteCard(
                                            note = row.right,
                                            wideLayout = false,
                                            isSelected = row.right.id in uiState.selectedNoteIds,
                                            onClick = { handleCardTap(row.right) },
                                            onLongClick = { handleCardLongPress(row.right) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Empty state
                if (uiState.isEmptyResult) {
                    item(key = "empty_state") {
                        val isFiltered = uiState.searchQuery.isNotBlank() ||
                            uiState.activeFilter != HomeFilterKey.ALL.slug
                        BrutalEmptyState(
                            icon = Icons.Outlined.SearchOff,
                            title = if (isFiltered) "No matching notes" else "Your desk is clear",
                            subtitle = if (isFiltered) {
                                "Try another keyword or clear your active filter."
                            } else {
                                "Tap + New Note to jot down your first idea or checklist."
                            },
                            actionLabel = if (isFiltered) "Clear filters" else "New Note",
                            onAction = if (isFiltered) onResetFilters else onOpenNewNote,
                        )
                    }
                }
            }
        }

        // Contextual Multi-Select Action Bar (covers the Home header and its black divider line cleanly)
        AnimatedVisibility(
            visible = uiState.isSelectionMode,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(8f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.noteButter)
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BrutalIconButton(
                            icon = Icons.Outlined.Close,
                            contentDescription = "Exit selection",
                            onClick = onClearSelection,
                            containerColor = palette.surfaceElevated,
                            contentColor = palette.onSurface,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shadowOffset = 2.dp,
                        )
                        BrutalBadge(
                            text = "${uiState.selectedNoteIds.size} selected",
                            backgroundColor = palette.noteWhite,
                            contentColor = palette.onNoteButter,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BrutalIconButton(
                            icon = Icons.Outlined.SelectAll,
                            contentDescription = "Select all visible notes",
                            onClick = onToggleSelectAllVisible,
                            containerColor = palette.surfaceElevated,
                            contentColor = palette.onSurface,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shadowOffset = 2.dp,
                        )
                        BrutalIconButton(
                            icon = if (uiState.allSelectedArePinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (uiState.allSelectedArePinned) "Unpin selected" else "Pin selected",
                            onClick = onPinSelected,
                            containerColor = palette.surfaceElevated,
                            contentColor = palette.onSurface,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shadowOffset = 2.dp,
                        )
                        BrutalIconButton(
                            icon = Icons.Outlined.Inventory2,
                            contentDescription = "Archive selected",
                            onClick = onArchiveSelected,
                            containerColor = palette.noteSky,
                            contentColor = palette.onNoteSky,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shadowOffset = 2.dp,
                        )
                        BrutalIconButton(
                            icon = Icons.Outlined.DeleteOutline,
                            contentDescription = "Move selected to trash",
                            onClick = onTrashSelected,
                            containerColor = palette.errorContainer,
                            contentColor = palette.onErrorContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shadowOffset = 2.dp,
                        )
                    }
                }
                HorizontalDivider(thickness = 2.dp, color = palette.outline)
            }
        }

        // Floating + New Note Button
        AnimatedVisibility(
            visible = !uiState.isSelectionMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 20.dp)
                .zIndex(2f),
        ) {
            BrutalButton(
                label = "New Note",
                icon = Icons.Outlined.Add,
                onClick = onOpenNewNote,
                containerColor = palette.primaryContainer,
                contentColor = palette.onPrimaryContainer,
                shadowOffset = 4.dp,
                padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            )
        }

        // Sidebar Drawer overlay
        AnimatedVisibility(
            visible = drawerOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(10f),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { drawerOpen = false },
                    ),
            )
        }

        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInHorizontally(initialOffsetX = { -it }),
            exit = slideOutHorizontally(targetOffsetX = { -it }),
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 300.dp)
                .fillMaxWidth(0.82f)
                .zIndex(11f),
        ) {
            HomeSidebarDrawer(
                archivedCount = uiState.archivedCount,
                trashedCount = uiState.trashedCount,
                onClose = { drawerOpen = false },
                onOpenArchive = {
                    drawerOpen = false
                    onOpenArchive()
                },
                onOpenTrash = {
                    drawerOpen = false
                    onOpenTrash()
                },
                onOpenSettings = {
                    drawerOpen = false
                    onOpenSettings()
                },
            )
        }
    }

    if (showSortDialog) {
        SortOptionsDialog(
            currentOrder = uiState.sortOrder,
            onSelect = { order ->
                onSortOrderChange(order)
                showSortDialog = false
            },
            onDismiss = { showSortDialog = false },
        )
    }
}

@Composable
private fun SortOptionsDialog(
    currentOrder: SortOrder,
    onSelect: (SortOrder) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = BlockNoteThemeTokens.palette
    Dialog(onDismissRequest = onDismiss) {
        BrutalSurface(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = palette.surface,
            cornerRadius = 12.dp,
            shadowOffset = 6.dp,
            contentPadding = PaddingValues(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Sort Notes",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.onSurface,
                )
                SortOrder.entries.forEach { order ->
                    val selected = order == currentOrder
                    BrutalSurface(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = if (selected) palette.noteButter else palette.surfaceElevated,
                        cornerRadius = 8.dp,
                        shadowOffset = 2.dp,
                        onClick = { onSelect(order) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = order.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) palette.onNoteButter else palette.onSurface,
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Selected",
                                    tint = palette.onNoteButter,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int,
    countBg: Color,
    countFg: Color,
    trailingLabel: String,
) {
    val palette = BlockNoteThemeTokens.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.onSurface,
            )
            BrutalBadge(
                text = String.format(Locale.US, "%02d", count),
                backgroundColor = countBg,
                contentColor = countFg,
            )
        }
        Text(
            text = trailingLabel,
            style = MaterialTheme.typography.labelSmall,
            color = palette.onSurfaceVariant,
        )
    }
}

@Composable
private fun HomeSidebarDrawer(
    archivedCount: Int,
    trashedCount: Int,
    onClose: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val palette = BlockNoteThemeTokens.palette
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(palette.surface)
            .border(width = 2.dp, color = palette.outline)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BrutalIconButton(
                        icon = Icons.Outlined.EditNote,
                        contentDescription = "Close menu",
                        onClick = onClose,
                        containerColor = palette.primaryContainer,
                        contentColor = palette.onPrimaryContainer,
                        size = 36.dp,
                        iconSize = 20.dp,
                        cornerRadius = 5.dp,
                        shadowOffset = 2.dp,
                    )
                    Text(
                        text = "BLOCKNOTE",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onSurface,
                    )
                }
                HorizontalDivider(thickness = 2.dp, color = palette.outline)
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DrawerNavCard(
                    label = "Archive",
                    icon = Icons.Outlined.Inventory2,
                    count = archivedCount,
                    containerColor = palette.noteSky,
                    contentColor = palette.onNoteSky,
                    onClick = onOpenArchive,
                )
                DrawerNavCard(
                    label = "Trash",
                    icon = Icons.Outlined.DeleteOutline,
                    count = trashedCount,
                    containerColor = palette.errorContainer,
                    contentColor = palette.onErrorContainer,
                    onClick = onOpenTrash,
                )
                DrawerNavCard(
                    label = "Settings",
                    icon = Icons.Outlined.Settings,
                    count = null,
                    containerColor = palette.noteButter,
                    contentColor = palette.onNoteButter,
                    onClick = onOpenSettings,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HorizontalDivider(thickness = 1.dp, color = palette.outline)
            Text(
                text = "BLOCKNOTE V${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DrawerNavCard(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Int?,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    val palette = BlockNoteThemeTokens.palette
    BrutalSurface(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = containerColor,
        cornerRadius = 8.dp,
        shadowOffset = 4.dp,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor,
                )
            }
            if (count != null) {
                BrutalBadge(
                    text = count.toString(),
                    backgroundColor = palette.noteWhite,
                    contentColor = palette.onNoteButter,
                )
            }
        }
    }
}

@Composable
private fun SwipeableListNoteCard(
    note: Note,
    isSelected: Boolean,
    isDragging: Boolean,
    swipeEnabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSwipeArchive: () -> Unit,
    onSwipeTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = BlockNoteThemeTokens.palette
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    onSwipeArchive()
                    true
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    onSwipeTrash()
                    true
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
    )

    SwipeToDismissBox(
        modifier = modifier,
        state = dismissState,
        enableDismissFromStartToEnd = swipeEnabled,
        enableDismissFromEndToStart = swipeEnabled,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val bgColor = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> palette.noteSky
                SwipeToDismissBoxValue.EndToStart -> palette.errorContainer
                SwipeToDismissBoxValue.Settled -> palette.background
            }
            val fgColor = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> palette.onNoteSky
                SwipeToDismissBoxValue.EndToStart -> palette.onErrorContainer
                SwipeToDismissBoxValue.Settled -> palette.onSurface
            }
            val alignment = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                SwipeToDismissBoxValue.Settled -> Alignment.Center
            }
            BrutalSurface(
                modifier = Modifier.fillMaxSize(),
                backgroundColor = bgColor,
                cornerRadius = 8.dp,
                shadowOffset = 0.dp,
                borderWidth = if (direction == SwipeToDismissBoxValue.Settled) 0.dp else 2.dp,
                contentPadding = PaddingValues(horizontal = 20.dp),
            ) {
                if (direction != SwipeToDismissBoxValue.Settled) {
                    Row(
                        modifier = Modifier.align(alignment),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (direction == SwipeToDismissBoxValue.StartToEnd) {
                            Icon(
                                imageVector = Icons.Outlined.Inventory2,
                                contentDescription = "Archive",
                                tint = fgColor,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = "ARCHIVE",
                                style = MaterialTheme.typography.labelMedium,
                                color = fgColor,
                            )
                        } else {
                            Text(
                                text = "TRASH",
                                style = MaterialTheme.typography.labelMedium,
                                color = fgColor,
                            )
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Trash",
                                tint = fgColor,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        },
        content = {
            NoteCard(
                note = note,
                wideLayout = true,
                isSelected = isSelected,
                isDragging = isDragging,
                onClick = onClick,
                onLongClick = onLongClick,
            )
        },
    )
}
