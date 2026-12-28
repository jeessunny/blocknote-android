package com.blocknote.app.ui.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.blocknote.app.data.model.Note
import com.blocknote.app.ui.components.BrutalBadge
import com.blocknote.app.ui.components.BrutalButton
import com.blocknote.app.ui.components.BrutalEmptyState
import com.blocknote.app.ui.components.BrutalIconButton
import com.blocknote.app.ui.components.BrutalSearchBar
import com.blocknote.app.ui.components.BrutalSnackbarHost
import com.blocknote.app.ui.components.NoteCard
import com.blocknote.app.ui.theme.BlockNoteThemeTokens
import java.util.Locale

@Composable
fun ArchiveScreen(
    uiState: ArchiveUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleLayout: () -> Unit,
    onOpenNote: (String) -> Unit,
    onUnarchive: (Note) -> Unit,
    onMoveToTrash: (Note) -> Unit,
) {
    val palette = BlockNoteThemeTokens.palette
    val focusManager = LocalFocusManager.current

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            BrutalSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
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
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            onClick = onBack,
                            containerColor = palette.surfaceElevated,
                            contentColor = palette.onSurface,
                        )
                        Text(
                            text = "Archive",
                            style = MaterialTheme.typography.headlineLarge,
                            color = palette.onSurface,
                        )
                        BrutalBadge(
                            text = String.format(Locale.US, "%02d", uiState.totalCount),
                            backgroundColor = palette.noteSky,
                            contentColor = palette.onNoteSky,
                        )
                    }
                    BrutalIconButton(
                        icon = if (uiState.isListMode) Icons.Outlined.GridView else Icons.Outlined.ViewAgenda,
                        contentDescription = "Toggle layout",
                        onClick = onToggleLayout,
                        containerColor = palette.surfaceElevated,
                        contentColor = palette.onSurface,
                    )
                }
                HorizontalDivider(thickness = 2.dp, color = palette.outline)
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "archive_search") {
                BrutalSearchBar(
                    query = uiState.searchQuery,
                    onQueryChange = onSearchQueryChange,
                    onSubmit = { focusManager.clearFocus() },
                    placeholder = "Search archived notes...",
                )
            }

            if (uiState.isLoaded && uiState.notes.isEmpty()) {
                item(key = "archive_empty") {
                    BrutalEmptyState(
                        icon = Icons.Outlined.Inventory2,
                        title = if (uiState.searchQuery.isBlank()) "Archive is empty" else "No archived matches",
                        subtitle = if (uiState.searchQuery.isBlank()) {
                            "Notes you tuck away from Home show up here safely."
                        } else {
                            "Try a different search keyword."
                        },
                        actionLabel = if (uiState.searchQuery.isNotBlank()) "Clear search" else null,
                        onAction = if (uiState.searchQuery.isNotBlank()) ({ onSearchQueryChange("") }) else null,
                    )
                }
            } else if (uiState.isListMode) {
                items(
                    count = uiState.notes.size,
                    key = { "arch_list_${uiState.notes[it].id}" },
                ) { index ->
                    val note = uiState.notes[index]
                    ArchiveNoteCard(
                        note = note,
                        wideLayout = true,
                        onOpen = { onOpenNote(note.id) },
                        onUnarchive = { onUnarchive(note) },
                        onTrash = { onMoveToTrash(note) },
                    )
                }
            } else {
                val pairs = uiState.notes.chunked(2)
                items(
                    count = pairs.size,
                    key = { "arch_row_${pairs[it].first().id}" },
                ) { index ->
                    val pair = pairs[index]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ArchiveNoteCard(
                            note = pair[0],
                            wideLayout = false,
                            onOpen = { onOpenNote(pair[0].id) },
                            onUnarchive = { onUnarchive(pair[0]) },
                            onTrash = { onMoveToTrash(pair[0]) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        if (pair.size > 1) {
                            ArchiveNoteCard(
                                note = pair[1],
                                wideLayout = false,
                                onOpen = { onOpenNote(pair[1].id) },
                                onUnarchive = { onUnarchive(pair[1]) },
                                onTrash = { onMoveToTrash(pair[1]) },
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
}

@Composable
private fun ArchiveNoteCard(
    note: Note,
    wideLayout: Boolean,
    onOpen: () -> Unit,
    onUnarchive: () -> Unit,
    onTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = BlockNoteThemeTokens.palette
    NoteCard(
        note = note,
        wideLayout = wideLayout,
        onClick = onOpen,
        modifier = modifier,
        showArrowOnWide = false,
        footerExtra = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BrutalButton(
                    label = if (wideLayout) "Restore" else "Restore",
                    icon = if (wideLayout) Icons.Outlined.Unarchive else null,
                    onClick = onUnarchive,
                    containerColor = palette.noteWhite,
                    contentColor = palette.onNoteButter,
                    shadowOffset = 2.dp,
                    cornerRadius = 4.dp,
                    padding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f),
                )
                BrutalIconButton(
                    icon = Icons.Outlined.DeleteOutline,
                    contentDescription = "Move to trash",
                    onClick = onTrash,
                    containerColor = palette.errorContainer,
                    contentColor = palette.onErrorContainer,
                    size = 32.dp,
                    iconSize = 16.dp,
                    cornerRadius = 4.dp,
                    shadowOffset = 2.dp,
                )
            }
        },
    )
}
