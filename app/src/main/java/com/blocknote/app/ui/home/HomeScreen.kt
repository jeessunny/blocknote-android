package com.blocknote.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import com.blocknote.app.BuildConfig
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.model.NoteColor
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
    onTogglePin: (Note) -> Unit,
    onChangeColor: (Note, NoteColor) -> Unit,
    onArchiveNote: (Note) -> Unit,
    onTrashNote: (Note) -> Unit,
    onOpenNewNote: () -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenArchive: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val palette = BlockNoteThemeTokens.palette
    val focusManager = LocalFocusManager.current
    var drawerOpen by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var quickActionNote by remember { mutableStateOf<Note?>(null) }

    BackHandler(enabled = drawerOpen) {
        drawerOpen = false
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
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surface)
                        .statusBarsPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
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
                                cornerRadius = 4.dp,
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
                            // Top-right Sort button (replaces Settings gear; Settings lives in sidebar)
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
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = 116.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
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
                                .padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                if (uiState.pinnedNotes.isNotEmpty()) {
                    item(key = "pinned_header") {
                        SectionHeader(
                            title = "Pinned",
                            count = uiState.pinnedNotes.size,
                            countBg = palette.noteButter,
                            countFg = palette.onNoteButter,
                            trailingLabel = "QUICK ACCESS",
                        )
                    }
                    if (uiState.isListMode) {
                        items(
                            count = uiState.pinnedNotes.size,
                            key = { "pin_list_${uiState.pinnedNotes[it].id}" },
                        ) { index ->
                            val note = uiState.pinnedNotes[index]
                            NoteCard(
                                note = note,
                                wideLayout = true,
                                onClick = { onOpenNote(note.id) },
                                onLongClick = { quickActionNote = note },
                            )
                        }
                    } else {
                        val rows = buildMixedGridRows(uiState.pinnedNotes)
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
                                    onClick = { onOpenNote(row.note.id) },
                                    onLongClick = { quickActionNote = row.note },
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
                                        onClick = { onOpenNote(row.left.id) },
                                        onLongClick = { quickActionNote = row.left },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                    )
                                    if (row.right != null) {
                                        NoteCard(
                                            note = row.right,
                                            wideLayout = false,
                                            onClick = { onOpenNote(row.right.id) },
                                            onLongClick = { quickActionNote = row.right },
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
                if (uiState.recentNotes.isNotEmpty()) {
                    item(key = "recent_header") {
                        SectionHeader(
                            title = "Recent Notes",
                            count = uiState.recentNotes.size,
                            countBg = palette.badgeBg,
                            countFg = palette.badgeText,
                            trailingLabel = when (uiState.sortOrder) {
                                SortOrder.UPDATED -> "RECENT"
                                SortOrder.CREATED -> "NEWEST"
                                SortOrder.TITLE -> "A–Z"
                            },
                        )
                    }
                    if (uiState.isListMode) {
                        items(
                            count = uiState.recentNotes.size,
                            key = { "rec_list_${uiState.recentNotes[it].id}" },
                        ) { index ->
                            val note = uiState.recentNotes[index]
                            NoteCard(
                                note = note,
                                wideLayout = true,
                                onClick = { onOpenNote(note.id) },
                                onLongClick = { quickActionNote = note },
                            )
                        }
                    } else {
                        val rows = buildMixedGridRows(uiState.recentNotes)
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
                                    onClick = { onOpenNote(row.note.id) },
                                    onLongClick = { quickActionNote = row.note },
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
                                        onClick = { onOpenNote(row.left.id) },
                                        onLongClick = { quickActionNote = row.left },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                    )
                                    if (row.right != null) {
                                        NoteCard(
                                            note = row.right,
                                            wideLayout = false,
                                            onClick = { onOpenNote(row.right.id) },
                                            onLongClick = { quickActionNote = row.right },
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

        // Floating + New Note Button
        BrutalButton(
            label = "New Note",
            icon = Icons.Outlined.Add,
            onClick = onOpenNewNote,
            containerColor = palette.primaryContainer,
            contentColor = palette.onPrimaryContainer,
            shadowOffset = 4.dp,
            padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 20.dp)
                .zIndex(2f),
        )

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

    quickActionNote?.let { target ->
        QuickActionsDialog(
            note = target,
            onTogglePin = {
                quickActionNote = null
                onTogglePin(target)
            },
            onChangeColor = { color ->
                quickActionNote = target.copy(color = color)
                onChangeColor(target, color)
            },
            onArchive = {
                quickActionNote = null
                onArchiveNote(target)
            },
            onTrash = {
                quickActionNote = null
                onTrashNote(target)
            },
            onDismiss = { quickActionNote = null },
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
private fun QuickActionsDialog(
    note: Note,
    onTogglePin: () -> Unit,
    onChangeColor: (NoteColor) -> Unit,
    onArchive: () -> Unit,
    onTrash: () -> Unit,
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
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                // Quick color swatches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NoteColor.entries.forEach { color ->
                        val selected = color == note.color
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(palette.noteBackground(color), CircleShape)
                                .border(
                                    width = if (selected) 3.dp else 1.5.dp,
                                    color = palette.outline,
                                    shape = CircleShape,
                                )
                                .clickable { onChangeColor(color) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "${color.label} selected",
                                    tint = palette.noteContent(color),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = palette.outlineVariant)

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BrutalButton(
                        label = if (note.isPinned) "Unpin Note" else "Pin Note",
                        icon = if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        onClick = onTogglePin,
                        containerColor = palette.noteButter,
                        contentColor = palette.onNoteButter,
                        shadowOffset = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BrutalButton(
                            label = "Archive",
                            icon = Icons.Outlined.Inventory2,
                            onClick = onArchive,
                            containerColor = palette.noteSky,
                            contentColor = palette.onNoteSky,
                            shadowOffset = 2.dp,
                            modifier = Modifier.weight(1f),
                        )
                        BrutalButton(
                            label = "Trash",
                            icon = Icons.Outlined.DeleteOutline,
                            onClick = onTrash,
                            containerColor = palette.errorContainer,
                            contentColor = palette.onErrorContainer,
                            shadowOffset = 2.dp,
                            modifier = Modifier.weight(1f),
                        )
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
                        cornerRadius = 4.dp,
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
