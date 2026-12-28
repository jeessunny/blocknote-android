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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.blocknote.app.data.model.NoteColor
import com.blocknote.app.ui.components.BrutalBadge
import com.blocknote.app.ui.components.BrutalButton
import com.blocknote.app.ui.components.BrutalChip
import com.blocknote.app.ui.components.BrutalConfirmDialog
import com.blocknote.app.ui.components.BrutalIconButton
import com.blocknote.app.ui.components.BrutalSurface
import com.blocknote.app.ui.theme.BlockNoteThemeTokens
import com.blocknote.app.ui.theme.SourceCodePro
import com.blocknote.app.util.NoteBodyParser
import com.blocknote.app.util.TimeFormatter
import kotlin.math.roundToInt

/**
 * Keeps character offsets 1:1 with the raw note text so native Android text selection handles
 * work seamlessly across both normal text and inline to-do items.
 * Visually hides `[ ] ` / `[x] ` prefixes (reserved width for clickable checkbox overlay)
 * and strikes through completed task lines.
 */
private class InlineTaskVisualTransformation(
    private val contentColor: Color,
    private val monoFamily: FontFamily,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val annotated = buildAnnotatedString {
            append(raw)
            val lines = raw.split('\n')
            var offset = 0
            for (line in lines) {
                val pLen = NoteBodyParser.taskPrefixLength(line)
                if (pLen > 0) {
                    // Reserve crisp space (~24dp) for the interactive checkbox overlay
                    addStyle(
                        style = SpanStyle(
                            color = Color.Transparent,
                            fontFamily = monoFamily,
                            fontSize = if (pLen == 6) 6.5.sp else 10.sp,
                        ),
                        start = offset,
                        end = (offset + pLen).coerceAtMost(raw.length),
                    )
                    if (NoteBodyParser.isCheckedLine(line) && line.length > pLen) {
                        addStyle(
                            style = SpanStyle(
                                color = contentColor.copy(alpha = 0.62f),
                                textDecoration = TextDecoration.LineThrough,
                            ),
                            start = offset + pLen,
                            end = offset + line.length,
                        )
                    }
                }
                offset += line.length + 1
            }
        }
        return TransformedText(annotated, OffsetMapping.Identity)
    }
}

@Composable
fun NoteEditorScreen(
    uiState: EditorUiState,
    onBack: () -> Unit,
    onTitleChange: (String) -> Unit,
    onBodyValueChange: (TextFieldValue) -> Unit,
    onColorChange: (NoteColor) -> Unit,
    onTagToggle: (String) -> Unit,
    onAddCustomTag: (String) -> Unit,
    onTogglePin: () -> Unit,
    onToggleFullWidth: () -> Unit,
    onToggleTodoForSelection: () -> Unit,
    onToggleCheckboxAtLine: (Int) -> Unit,
    onSaveNow: (onComplete: () -> Unit) -> Unit,
    onArchive: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onUnarchive: () -> Unit,
    onPersistOnExit: () -> Unit,
) {
    val palette = BlockNoteThemeTokens.palette
    val density = LocalDensity.current
    val cardBg = palette.noteBackground(uiState.color)
    val contentColor = palette.noteContent(uiState.color)
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showNewTagDialog by remember { mutableStateOf(false) }
    var newTagDraft by remember { mutableStateOf("") }
    var isExiting by remember { mutableStateOf(false) }
    var bodyTextLayout by remember { mutableStateOf<TextLayoutResult?>(null) }

    val taskTransformation = remember(contentColor) {
        InlineTaskVisualTransformation(contentColor = contentColor, monoFamily = SourceCodePro)
    }
    val taskSpans = remember(uiState.bodyValue.text) {
        NoteBodyParser.findTaskLineSpans(uiState.bodyValue.text)
    }

    val navigateBackWithSave = {
        if (!isExiting) {
            isExiting = true
            onSaveNow { onBack() }
        }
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
                            text = if (uiState.isTrashed) "Trashed" else uiState.saveStatusText,
                            backgroundColor = if (uiState.isDirty && !uiState.isTrashed) {
                                palette.noteButter
                            } else palette.badgeBg,
                            contentColor = if (uiState.isDirty && !uiState.isTrashed) {
                                palette.onNoteButter
                            } else palette.badgeText,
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
                    // Color swatches + selection-based to-do toggle & card width toggle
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
                                        .clickable(enabled = !uiState.isTrashed) { onColorChange(color) },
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

                        if (!uiState.isTrashed) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Turns selected line(s) (or current cursor line) into inline to-do items
                                BrutalIconButton(
                                    icon = Icons.Outlined.Checklist,
                                    contentDescription = "Toggle to-do checkbox for selected lines",
                                    onClick = onToggleTodoForSelection,
                                    containerColor = palette.noteMint,
                                    contentColor = palette.onNoteMint,
                                    size = 34.dp,
                                    iconSize = 18.dp,
                                    cornerRadius = 6.dp,
                                    shadowOffset = 2.dp,
                                )
                                // Toggles full-width card span vs half-width 2-column card on the Home grid
                                BrutalIconButton(
                                    icon = Icons.Outlined.WidthFull,
                                    contentDescription = if (uiState.isFullWidth) {
                                        "Home card width: Full width (tap for half width)"
                                    } else {
                                        "Home card width: Half width (tap for full width)"
                                    },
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
                    }

                    // Footer metadata
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val meta = if (uiState.hasTasks) {
                            "${uiState.doneCount}/${uiState.totalTaskCount} DONE · ${uiState.wordCount} WORDS"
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
                        text = "This note is in Trash and is read-only. Restore it to edit.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onErrorContainer,
                    )
                }
            }

            // Optional tag selector strip (tap active tag again to clear it!)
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
                        onClick = { if (!uiState.isTrashed) onTagToggle(tag) },
                    )
                }
                if (!uiState.isTrashed) {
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
                            readOnly = uiState.isTrashed,
                            textStyle = MaterialTheme.typography.headlineLarge.copy(color = contentColor),
                            cursorBrush = SolidColor(contentColor),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    HorizontalDivider(thickness = 1.5.dp, color = contentColor.copy(alpha = 0.85f))

                    // Unified mixed text + inline checkbox editor
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 320.dp),
                    ) {
                        if (uiState.bodyValue.text.isEmpty()) {
                            Text(
                                text = "Write freely — select any line and tap the checklist icon below to turn it into a to-do.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = contentColor.copy(alpha = 0.45f),
                            )
                        }

                        BasicTextField(
                            value = uiState.bodyValue,
                            onValueChange = onBodyValueChange,
                            readOnly = uiState.isTrashed,
                            visualTransformation = taskTransformation,
                            onTextLayout = { bodyTextLayout = it },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = contentColor),
                            cursorBrush = SolidColor(contentColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 320.dp),
                        )

                        // Interactive Neo-Brutalist checkboxes aligned beside every inline task line
                        val layoutResult = bodyTextLayout
                        if (layoutResult != null) {
                            val iconBoxPx = with(density) { 22.dp.toPx() }
                            taskSpans.forEach { span ->
                                if (span.startOffset < layoutResult.layoutInput.text.length) {
                                    val box = layoutResult.getBoundingBox(span.startOffset)
                                    val lineIndex = layoutResult.getLineForOffset(span.startOffset)
                                    val lineTop = layoutResult.getLineTop(lineIndex)
                                    val lineBottom = layoutResult.getLineBottom(lineIndex)
                                    val centerY = ((lineTop + lineBottom - iconBoxPx) / 2f).roundToInt()
                                    val leftX = box.left.roundToInt().coerceAtLeast(0)

                                    Box(
                                        modifier = Modifier
                                            .offset { IntOffset(x = leftX, y = centerY) }
                                            .size(22.dp)
                                            .clickable(enabled = !uiState.isTrashed) {
                                                onToggleCheckboxAtLine(span.lineIndex)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (span.checked) {
                                                Icons.Outlined.CheckBox
                                            } else {
                                                Icons.Outlined.CheckBoxOutlineBlank
                                            },
                                            contentDescription = if (span.checked) "Mark incomplete" else "Mark complete",
                                            tint = if (span.checked) contentColor.copy(alpha = 0.72f) else contentColor,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!uiState.isTrashed) {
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
