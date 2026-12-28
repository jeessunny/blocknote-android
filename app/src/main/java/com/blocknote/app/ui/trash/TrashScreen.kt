package com.blocknote.app.ui.trash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RestoreFromTrash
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
import androidx.compose.ui.unit.dp
import com.blocknote.app.data.model.Note
import com.blocknote.app.ui.components.BrutalBadge
import com.blocknote.app.ui.components.BrutalButton
import com.blocknote.app.ui.components.BrutalConfirmDialog
import com.blocknote.app.ui.components.BrutalEmptyState
import com.blocknote.app.ui.components.BrutalIconButton
import com.blocknote.app.ui.components.BrutalSnackbarHost
import com.blocknote.app.ui.components.BrutalSurface
import com.blocknote.app.ui.components.NoteCard
import com.blocknote.app.ui.theme.BlockNoteThemeTokens
import java.util.Locale

@Composable
fun TrashScreen(
    uiState: TrashUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onOpenNote: (String) -> Unit,
    onRestore: (Note) -> Unit,
    onDeleteForever: (Note) -> Unit,
    onEmptyTrash: () -> Unit,
) {
    val palette = BlockNoteThemeTokens.palette
    var confirmEmptyAll by remember { mutableStateOf(false) }
    var pendingDeleteNote by remember { mutableStateOf<Note?>(null) }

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
                            text = "Trash",
                            style = MaterialTheme.typography.headlineLarge,
                            color = palette.onSurface,
                        )
                        BrutalBadge(
                            text = String.format(Locale.US, "%02d", uiState.notes.size),
                            backgroundColor = palette.errorContainer,
                            contentColor = palette.onErrorContainer,
                        )
                    }

                    if (uiState.notes.isNotEmpty()) {
                        BrutalButton(
                            label = "Empty",
                            icon = Icons.Outlined.DeleteForever,
                            onClick = { confirmEmptyAll = true },
                            containerColor = palette.errorContainer,
                            contentColor = palette.onErrorContainer,
                            shadowOffset = 2.dp,
                            cornerRadius = 6.dp,
                            padding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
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
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "trash_banner") {
                BrutalSurface(
                    modifier = Modifier.fillMaxWidth(),
                    backgroundColor = palette.errorContainer,
                    cornerRadius = 8.dp,
                    shadowOffset = 3.dp,
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = palette.onErrorContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = if (uiState.autoPurgeTrash) {
                                "Auto-purge is on: notes in Trash older than 30 days are permanently deleted."
                            } else {
                                "Notes in Trash can be restored anytime or permanently removed."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onErrorContainer,
                        )
                    }
                }
            }

            if (uiState.isLoaded && uiState.notes.isEmpty()) {
                item(key = "trash_empty") {
                    BrutalEmptyState(
                        icon = Icons.Outlined.DeleteOutline,
                        title = "Trash is spotless",
                        subtitle = "Deleted notes will wait here until you clear them out.",
                    )
                }
            } else {
                items(
                    count = uiState.notes.size,
                    key = { "trash_${uiState.notes[it].id}" },
                ) { index ->
                    val note = uiState.notes[index]
                    NoteCard(
                        note = note,
                        wideLayout = true,
                        onClick = { onOpenNote(note.id) },
                        showArrowOnWide = false,
                        footerExtra = {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                BrutalButton(
                                    label = "Restore",
                                    icon = Icons.Outlined.RestoreFromTrash,
                                    onClick = { onRestore(note) },
                                    containerColor = palette.noteMint,
                                    contentColor = palette.onNoteMint,
                                    shadowOffset = 2.dp,
                                    cornerRadius = 6.dp,
                                    padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                BrutalButton(
                                    label = "Delete Forever",
                                    icon = Icons.Outlined.DeleteForever,
                                    onClick = {
                                        if (uiState.confirmBeforeDelete) {
                                            pendingDeleteNote = note
                                        } else {
                                            onDeleteForever(note)
                                        }
                                    },
                                    containerColor = palette.errorContainer,
                                    contentColor = palette.onErrorContainer,
                                    shadowOffset = 2.dp,
                                    cornerRadius = 6.dp,
                                    padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    if (confirmEmptyAll) {
        BrutalConfirmDialog(
            title = "Empty Trash?",
            message = "This permanently deletes all ${uiState.notes.size} note${if (uiState.notes.size == 1) "" else "s"} in Trash. This cannot be undone.",
            confirmLabel = "Empty",
            onConfirm = {
                confirmEmptyAll = false
                onEmptyTrash()
            },
            onDismiss = { confirmEmptyAll = false },
        )
    }

    pendingDeleteNote?.let { target ->
        BrutalConfirmDialog(
            title = "Delete Forever?",
            message = "\"${target.title}\" will be permanently deleted and cannot be recovered.",
            confirmLabel = "Delete",
            onConfirm = {
                pendingDeleteNote = null
                onDeleteForever(target)
            },
            onDismiss = { pendingDeleteNote = null },
        )
    }
}
