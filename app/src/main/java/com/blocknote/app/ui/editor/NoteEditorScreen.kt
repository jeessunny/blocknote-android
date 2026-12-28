package com.blocknote.app.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.WidthFull
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.blocknote.app.data.model.NoteColor
import com.blocknote.app.ui.components.BrutalBadge
import com.blocknote.app.ui.components.BrutalButton
import com.blocknote.app.ui.components.BrutalChip
import com.blocknote.app.ui.components.BrutalConfirmDialog
import com.blocknote.app.ui.components.BrutalIconButton
import com.blocknote.app.ui.components.BrutalSurface
import com.blocknote.app.ui.theme.BlockNoteThemeTokens
import com.blocknote.app.util.TimeFormatter

@Composable
fun NoteEditorScreen(
    uiState: EditorUiState,
    onBack: () -> Unit,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onColorChange: (NoteColor) -> Unit,
    onTagChange: (String) -> Unit,
    onAddCustomTag: (String) -> Unit,
    onTogglePin: () -> Unit,
    onToggleFullWidth: () -> Unit,
    onToggleChecklistMode: () -> Unit,
    onAddChecklistItem: () -> Unit,
    onUpdateChecklistItemText: (String, String) -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onRemoveChecklistItem: (String) -> Unit,
    onSaveNow: (onComplete: () -> Unit) -> Unit,
    onArchive: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onUnarchive: () -> Unit,
    onPersistOnExit: () -> Unit,
) {
    val palette = BlockNoteThemeTokens.palette
    val cardBg = palette.noteBackground(uiState.color)
    val contentColor = palette.noteContent(uiState.color)
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showNewTagDialog by remember { mutableStateOf(false) }
    var newTagDraft by remember { mutableStateOf("") }

    val navigateBackWithSave = {
        onSaveNow { onBack() }
    }

    BackHandler(onBack = navigateBackWithSave)

    DisposableEffect(Unit) {
        onDispose { onPersistOnExit() }
    }

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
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
                            contentDescription = "Save and go back",
                            onClick = navigateBackWithSave,
                            containerColor = palette.surfaceElevated,
                            contentColor = palette.onSurface,
                        )
                        BrutalBadge(
                            text = uiState.saveStatusText,
                            backgroundColor = if (uiState.isDirty) palette.noteButter else palette.badgeBg,
                            contentColor = if (uiState.isDirty) palette.onNoteButter else palette.badgeText,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!uiState.isTrashed) {
                            BrutalIconButton(
                                icon = if (uiState.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (uiState.isPinned) "Unpin note" else "Pin note",
                                onClick = onTogglePin,
                                containerColor = if (uiState.isPinned) palette.noteButter else palette.surfaceElevated,
                                contentColor = if (uiState.isPinned) palette.onNoteButter else palette.onSurface,
                            )
                            BrutalIconButton(
                                icon = if (uiState.isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Inventory2,
                                contentDescription = if (uiState.isArchived) "Unarchive note" else "Archive note",
                                onClick = if (uiState.isArchived) onUnarchive else onArchive,
                                containerColor = palette.noteSky,
                                contentColor = palette.onNoteSky,
                            )
                            BrutalIconButton(
                                icon = Icons.Outlined.DeleteOutline,
                                contentDescription = "Move to trash",
                                onClick = {
                                    if (uiState.confirmBeforeDelete && !uiState.isNewNote) {
                                        showDeleteConfirm = true
                                    } else {
                                        onTrash()
                                    }
                                },
                                containerColor = palette.errorContainer,
                                contentColor = palette.onErrorContainer,
                            )
                        } else {
                            BrutalIconButton(
                                icon = Icons.Outlined.RestoreFromTrash,
                                contentDescription = "Restore note",
                                onClick = onRestore,
                                containerColor = palette.noteMint,
                                contentColor = palette.onNoteMint,
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 2.dp, color = palette.outline)
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .imePadding()
                    .navigationBarsPadding(),
            ) {
                HorizontalDivider(thickness = 2.dp, color = palette.outline)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Color swatches + checklist/width toggles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NoteColor.entries.forEach { color ->
                                val selected = color == uiState.color
                                val swatchColor = palette.noteBackground(color)
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor, CircleShape)
                                        .border(
                                            width = if (selected) 2.5.dp else 1.5.dp,
                                            color = palette.outline,
                                            shape = CircleShape,
                                        )
                                        .clickable { onColorChange(color) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = "${color.label} selected",
                                            tint = palette.noteContent(color),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BrutalIconButton(
                                icon = if (uiState.isChecklistMode) Icons.AutoMirrored.Outlined.Notes else Icons.Outlined.Checklist,
                                contentDescription = if (uiState.isChecklistMode) "Switch to text note" else "Switch to checklist",
                                onClick = onToggleChecklistMode,
                                containerColor = if (uiState.isChecklistMode) palette.noteMint else palette.surfaceElevated,
                                contentColor = if (uiState.isChecklistMode) palette.onNoteMint else palette.onSurface,
                                size = 34.dp,
                                iconSize = 18.dp,
                                cornerRadius = 6.dp,
                                shadowOffset = 2.dp,
                            )
                            BrutalIconButton(
                                icon = Icons.Outlined.WidthFull,
                                contentDescription = "Toggle full-width card on Home grid",
                                onClick = onToggleFullWidth,
                                containerColor = if (uiState.isFullWidth) palette.noteButter else palette.surfaceElevated,
                                contentColor = if (uiState.isFullWidth) palette.onNoteButter else palette.onSurface,
                                size = 34.dp,
                                iconSize = 18.dp,
                                cornerRadius = 6.dp,
                                shadowOffset = 2.dp,
                            )
                        }
                    }

                    // Footer metadata
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val meta = if (uiState.isChecklistMode) {
                            "${uiState.doneCount}/${uiState.checklist.size} DONE · ${uiState.wordCount} WORDS"
                        } else {
                            "${uiState.wordCount} WORDS"
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onSurfaceVariant,
                        )
                        Text(
                            text = TimeFormatter.formatFullDateTime(uiState.updatedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (uiState.isTrashed) {
                BrutalSurface(
                    modifier = Modifier.fillMaxWidth(),
                    backgroundColor = palette.errorContainer,
                    cornerRadius = 8.dp,
                    shadowOffset = 2.dp,
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Text(
                        text = "This note is in Trash. Restore it to keep editing normally.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onErrorContainer,
                    )
                }
            }

            // Tag selector strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                uiState.availableTags.forEach { tag ->
                    BrutalChip(
                        label = tag,
                        selected = uiState.tag.equals(tag, ignoreCase = true),
                        onClick = { onTagChange(tag) },
                    )
                }
                BrutalChip(
                    label = "TAG",
                    selected = false,
                    onClick = {
                        newTagDraft = ""
                        showNewTagDialog = true
                    },
                    leadingIcon = Icons.Outlined.Add,
                )
            }

            // Main tactile note canvas card
            BrutalSurface(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = cardBg,
                cornerRadius = 10.dp,
                shadowOffset = 4.dp,
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Title input
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (uiState.title.isEmpty()) {
                            Text(
                                text = "Note title...",
                                style = MaterialTheme.typography.headlineLarge,
                                color = contentColor.copy(alpha = 0.45f),
                            )
                        }
                        BasicTextField(
                            value = uiState.title,
                            onValueChange = onTitleChange,
                            textStyle = MaterialTheme.typography.headlineLarge.copy(color = contentColor),
                            cursorBrush = SolidColor(contentColor),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    HorizontalDivider(thickness = 1.5.dp, color = contentColor.copy(alpha = 0.85f))

                    if (uiState.isChecklistMode) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            uiState.checklist.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = if (item.checked) {
                                            Icons.Outlined.CheckBox
                                        } else {
                                            Icons.Outlined.CheckBoxOutlineBlank
                                        },
                                        contentDescription = if (item.checked) "Uncheck item" else "Check item",
                                        tint = contentColor,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clickable { onToggleChecklistItem(item.id) },
                                    )
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (item.text.isEmpty()) {
                                            Text(
                                                text = "List item...",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = contentColor.copy(alpha = 0.45f),
                                            )
                                        }
                                        BasicTextField(
                                            value = item.text,
                                            onValueChange = { onUpdateChecklistItemText(item.id, it) },
                                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                                color = if (item.checked) contentColor.copy(alpha = 0.65f) else contentColor,
                                                textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                                            ),
                                            cursorBrush = SolidColor(contentColor),
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                            keyboardActions = KeyboardActions(onNext = { onAddChecklistItem() }),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Remove item",
                                        tint = contentColor.copy(alpha = 0.7f),
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clickable { onRemoveChecklistItem(item.id) },
                                    )
                                }
                            }

                            Spacer(Modifier.height(4.dp))
                            BrutalButton(
                                label = "Add item",
                                icon = Icons.Outlined.Add,
                                onClick = onAddChecklistItem,
                                containerColor = palette.noteWhite,
                                contentColor = palette.onNoteButter,
                                shadowOffset = 2.dp,
                                padding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp),
                        ) {
                            if (uiState.body.isEmpty()) {
                                Text(
                                    text = "Start writing your thoughts...",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = contentColor.copy(alpha = 0.45f),
                                )
                            }
                            BasicTextField(
                                value = uiState.body,
                                onValueChange = onBodyChange,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = contentColor),
                                cursorBrush = SolidColor(contentColor),
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            // Explicit Save button
            BrutalButton(
                label = if (uiState.isNewNote) "Create Note" else "Save Changes",
                icon = Icons.Outlined.Check,
                onClick = navigateBackWithSave,
                containerColor = palette.primaryContainer,
                contentColor = palette.onPrimaryContainer,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showDeleteConfirm) {
        BrutalConfirmDialog(
            title = "Move to Trash?",
            message = "You can restore this note anytime from Trash.",
            confirmLabel = "Move",
            onConfirm = {
                showDeleteConfirm = false
                onTrash()
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    if (showNewTagDialog) {
        Dialog(onDismissRequest = { showNewTagDialog = false }) {
            BrutalSurface(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = palette.surface,
                cornerRadius = 12.dp,
                shadowOffset = 6.dp,
                contentPadding = PaddingValues(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "New #TAG",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.onSurface,
                    )
                    val fieldShape = RoundedCornerShape(8.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surfaceElevated, fieldShape)
                            .border(2.dp, palette.outline, fieldShape)
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        if (newTagDraft.isEmpty()) {
                            Text(
                                text = "e.g. DESIGN, READING...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSurfaceVariant,
                            )
                        }
                        BasicTextField(
                            value = newTagDraft,
                            onValueChange = { if (it.length <= 18) newTagDraft = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurface),
                            cursorBrush = SolidColor(palette.onSurface),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BrutalButton(
                            label = "Cancel",
                            onClick = { showNewTagDialog = false },
                            containerColor = palette.surfaceElevated,
                            contentColor = palette.onSurface,
                            shadowOffset = 2.dp,
                            modifier = Modifier.weight(1f),
                        )
                        BrutalButton(
                            label = "Add",
                            onClick = {
                                onAddCustomTag(newTagDraft)
                                showNewTagDialog = false
                            },
                            containerColor = palette.noteButter,
                            contentColor = palette.onNoteButter,
                            shadowOffset = 2.dp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
