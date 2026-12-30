package com.neonotes.app.ui.editor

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.neonotes.app.data.model.NoteColor
import com.neonotes.app.ui.components.BrutalBadge
import com.neonotes.app.ui.components.BrutalButton
import com.neonotes.app.ui.components.BrutalChip
import com.neonotes.app.ui.components.BrutalConfirmDialog
import com.neonotes.app.ui.components.BrutalIconButton
import com.neonotes.app.ui.components.BrutalSurface
import com.neonotes.app.ui.components.HapticEvent
import com.neonotes.app.ui.components.LocalNeonotesHaptics
import com.neonotes.app.ui.theme.NeonotesThemeTokens
import com.neonotes.app.ui.theme.SourceCodePro
import com.neonotes.app.util.NoteBodyParser
import com.neonotes.app.util.StyleSpan
import com.neonotes.app.util.TextFormat
import com.neonotes.app.util.TimeFormatter
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Applies rich-text [StyleSpan] formatting (bold, italic, underline) directly on plain text
 * and visually hides inline task prefixes (`[ ] ` / `[x] `) with an exact 1:1 [OffsetMapping].
 * Zero markdown syntax characters (`**`, `*`, `__`) are ever stored or rendered.
 */
private class RichTaskVisualTransformation(
    private val styleSpans: List<StyleSpan>,
    private val contentColor: Color,
    private val monoFamily: FontFamily,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val len = raw.length
        if (len == 0) return TransformedText(text, OffsetMapping.Identity)

        val transformed = buildAnnotatedString {
            append(raw)

            // 1. Inline rich-text formatting spans (1:1 offset mapping!)
            for (span in styleSpans) {
                val s = span.start.coerceIn(0, len)
                val e = span.end.coerceIn(0, len)
                if (e > s) {
                    addStyle(
                        style = SpanStyle(
                            fontWeight = if (span.format == TextFormat.BOLD) FontWeight.Bold else null,
                            fontStyle = if (span.format == TextFormat.ITALIC) FontStyle.Italic else null,
                            textDecoration = if (span.format == TextFormat.UNDERLINE) TextDecoration.Underline else null,
                        ),
                        start = s,
                        end = e,
                    )
                }
            }

            // 2. Visually hide task prefixes `[ ] ` / `[x] ` and strikethrough checked lines
            val lines = raw.split('\n')
            var lineOffset = 0
            for (line in lines) {
                val pLen = NoteBodyParser.taskPrefixLength(line)
                if (pLen > 0) {
                    val pEnd = (lineOffset + pLen).coerceAtMost(len)
                    addStyle(
                        style = SpanStyle(
                            color = Color.Transparent,
                            fontFamily = monoFamily,
                            fontSize = 10.sp,
                        ),
                        start = lineOffset,
                        end = pEnd,
                    )
                    if (NoteBodyParser.isCheckedLine(line)) {
                        val contentEnd = (lineOffset + line.length).coerceAtMost(len)
                        if (contentEnd > pEnd) {
                            val hasUnderline = styleSpans.any {
                                it.format == TextFormat.UNDERLINE && it.end > pEnd && it.start < contentEnd
                            }
                            addStyle(
                                style = SpanStyle(
                                    color = contentColor.copy(alpha = 0.62f),
                                    textDecoration = if (hasUnderline) {
                                        TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                                    } else {
                                        TextDecoration.LineThrough
                                    },
                                ),
                                start = pEnd,
                                end = contentEnd,
                            )
                        }
                    }
                }
                lineOffset += line.length + 1
            }
        }

        return TransformedText(transformed, OffsetMapping.Identity)
    }
}

@Composable
fun NoteEditorScreen(
    uiState: EditorUiState,
    onBack: () -> Unit,
    onActiveFieldChange: (EditorField) -> Unit,
    onTitleValueChange: (TextFieldValue) -> Unit,
    onBodyValueChange: (TextFieldValue) -> Unit,
    onColorChange: (NoteColor) -> Unit,
    onTagToggle: (String) -> Unit,
    onAddCustomTag: (String) -> Unit,
    onTogglePin: () -> Unit,
    onToggleFormat: (TextFormat) -> Unit,
    onToggleTodoForSelection: () -> Unit,
    onToggleCheckboxAtLine: (Int) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSaveNow: (onComplete: () -> Unit) -> Unit,
    onArchive: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onUnarchive: () -> Unit,
    onPersistOnExit: () -> Unit,
) {
    val palette = NeonotesThemeTokens.palette
    val haptics = LocalNeonotesHaptics.current
    val density = LocalDensity.current
    val cardBg = palette.noteBackground(uiState.color)
    val contentColor = palette.noteContent(uiState.color)
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showNewTagDialog by remember { mutableStateOf(false) }
    var newTagDraft by remember { mutableStateOf("") }
    var isExiting by remember { mutableStateOf(false) }
    var bodyTextLayout by remember { mutableStateOf<TextLayoutResult?>(null) }

    val windowInfo = LocalWindowInfo.current
    val titleFocusRequester = remember { FocusRequester() }
    val bodyFocusRequester = remember { FocusRequester() }
    var lastUserFocusedField by remember { mutableStateOf<EditorField?>(null) }
    var wasWindowFocused by remember { mutableStateOf(windowInfo.isWindowFocused) }
    var isRestoringFocus by remember { mutableStateOf(false) }

    // Restore focus to the exact field (Title or Body) when a floating STT/dictation overlay
    // (such as Whisperflow) closes and returns window focus to Neonotes. Without this, Android
    // falls back to the first editable field in the layout tree (the Title/Heading).
    LaunchedEffect(windowInfo.isWindowFocused, showNewTagDialog, showDeleteConfirm) {
        val regainsFocus = !wasWindowFocused && windowInfo.isWindowFocused
        wasWindowFocused = windowInfo.isWindowFocused
        if (regainsFocus && !showNewTagDialog && !showDeleteConfirm && !uiState.isTrashed) {
            isRestoringFocus = true
            try {
                when (lastUserFocusedField) {
                    EditorField.BODY -> {
                        runCatching { bodyFocusRequester.requestFocus() }
                        onActiveFieldChange(EditorField.BODY)
                    }
                    EditorField.TITLE -> {
                        runCatching { titleFocusRequester.requestFocus() }
                        onActiveFieldChange(EditorField.TITLE)
                    }
                    null -> Unit
                }
                delay(200)
            } finally {
                isRestoringFocus = false
            }
        }
    }

    val bodyTransformation = remember(uiState.styleSpans, contentColor) {
        RichTaskVisualTransformation(
            styleSpans = uiState.styleSpans,
            contentColor = contentColor,
            monoFamily = SourceCodePro,
        )
    }
    val taskSpans = remember(uiState.bodyValue.text) {
        NoteBodyParser.findTaskLineSpans(uiState.bodyValue.text)
    }
    val activeFormats = remember(
        uiState.styleSpans,
        uiState.bodyValue.selection,
        uiState.pendingFormats,
        uiState.suppressedFormats,
        uiState.activeField,
    ) {
        if (uiState.activeField == EditorField.BODY) {
            NoteBodyParser.activeFormatsForSpans(
                spans = uiState.styleSpans,
                selectionStart = uiState.bodyValue.selection.start,
                selectionEnd = uiState.bodyValue.selection.end,
                pendingFormats = uiState.pendingFormats,
                suppressedFormats = uiState.suppressedFormats,
            )
        } else emptySet()
    }
    val isBodyFocused = uiState.activeField == EditorField.BODY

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
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BrutalIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Save and go back",
                            onClick = navigateBackWithSave,
                            containerColor = palette.surfaceElevated,
                            contentColor = palette.onSurface,
                            size = 38.dp,
                            iconSize = 19.dp,
                            shadowOffset = 2.dp,
                        )
                        if (!uiState.isTrashed) {
                            BrutalIconButton(
                                icon = Icons.AutoMirrored.Outlined.Undo,
                                contentDescription = "Undo",
                                onClick = { if (uiState.canUndo) onUndo() },
                                containerColor = if (uiState.canUndo) palette.surfaceElevated else palette.surfaceSubtle,
                                contentColor = if (uiState.canUndo) palette.onSurface else palette.onSurfaceVariant.copy(alpha = 0.4f),
                                size = 34.dp,
                                iconSize = 18.dp,
                                cornerRadius = 6.dp,
                                shadowOffset = if (uiState.canUndo) 2.dp else 0.dp,
                                hapticFeedback = uiState.canUndo,
                            )
                            BrutalIconButton(
                                icon = Icons.AutoMirrored.Outlined.Redo,
                                contentDescription = "Redo",
                                onClick = { if (uiState.canRedo) onRedo() },
                                containerColor = if (uiState.canRedo) palette.surfaceElevated else palette.surfaceSubtle,
                                contentColor = if (uiState.canRedo) palette.onSurface else palette.onSurfaceVariant.copy(alpha = 0.4f),
                                size = 34.dp,
                                iconSize = 18.dp,
                                cornerRadius = 6.dp,
                                shadowOffset = if (uiState.canRedo) 2.dp else 0.dp,
                                hapticFeedback = uiState.canRedo,
                            )
                        } else {
                            BrutalBadge(
                                text = "Trashed",
                                backgroundColor = palette.badgeBg,
                                contentColor = palette.badgeText,
                            )
                        }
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NoteColor.entries.forEach { color ->
                                val selected = color == uiState.color
                                val swatchColor = palette.noteBackground(color)
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor, CircleShape)
                                        .border(
                                            width = if (selected) 2.5.dp else 1.5.dp,
                                            color = palette.outline,
                                            shape = CircleShape,
                                        )
                                        .clickable(enabled = !uiState.isTrashed) {
                                            haptics.perform(HapticEvent.TICK)
                                            onColorChange(color)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = "${color.label} selected",
                                            tint = palette.noteContent(color),
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            }
                        }

                        if (!uiState.isTrashed) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val boldActive = TextFormat.BOLD in activeFormats
                                val italicActive = TextFormat.ITALIC in activeFormats
                                val underlineActive = TextFormat.UNDERLINE in activeFormats
                                val dimBg = palette.surfaceSubtle
                                val dimFg = palette.onSurfaceVariant.copy(alpha = 0.45f)

                                BrutalIconButton(
                                    icon = Icons.Outlined.FormatBold,
                                    contentDescription = "Bold",
                                    onClick = { if (isBodyFocused) onToggleFormat(TextFormat.BOLD) },
                                    containerColor = when {
                                        !isBodyFocused -> dimBg
                                        boldActive -> palette.noteButter
                                        else -> palette.surfaceElevated
                                    },
                                    contentColor = when {
                                        !isBodyFocused -> dimFg
                                        boldActive -> palette.onNoteButter
                                        else -> palette.onSurface
                                    },
                                    size = 33.dp,
                                    iconSize = 18.dp,
                                    cornerRadius = 6.dp,
                                    shadowOffset = if (isBodyFocused) 2.dp else 0.dp,
                                    hapticFeedback = isBodyFocused,
                                )
                                BrutalIconButton(
                                    icon = Icons.Outlined.FormatItalic,
                                    contentDescription = "Italic",
                                    onClick = { if (isBodyFocused) onToggleFormat(TextFormat.ITALIC) },
                                    containerColor = when {
                                        !isBodyFocused -> dimBg
                                        italicActive -> palette.noteButter
                                        else -> palette.surfaceElevated
                                    },
                                    contentColor = when {
                                        !isBodyFocused -> dimFg
                                        italicActive -> palette.onNoteButter
                                        else -> palette.onSurface
                                    },
                                    size = 33.dp,
                                    iconSize = 18.dp,
                                    cornerRadius = 6.dp,
                                    shadowOffset = if (isBodyFocused) 2.dp else 0.dp,
                                    hapticFeedback = isBodyFocused,
                                )
                                BrutalIconButton(
                                    icon = Icons.Outlined.FormatUnderlined,
                                    contentDescription = "Underline",
                                    onClick = { if (isBodyFocused) onToggleFormat(TextFormat.UNDERLINE) },
                                    containerColor = when {
                                        !isBodyFocused -> dimBg
                                        underlineActive -> palette.noteButter
                                        else -> palette.surfaceElevated
                                    },
                                    contentColor = when {
                                        !isBodyFocused -> dimFg
                                        underlineActive -> palette.onNoteButter
                                        else -> palette.onSurface
                                    },
                                    size = 33.dp,
                                    iconSize = 18.dp,
                                    cornerRadius = 6.dp,
                                    shadowOffset = if (isBodyFocused) 2.dp else 0.dp,
                                    hapticFeedback = isBodyFocused,
                                )
                                BrutalIconButton(
                                    icon = Icons.Outlined.Checklist,
                                    contentDescription = "Toggle to-do checkbox for selected lines",
                                    onClick = { if (isBodyFocused) onToggleTodoForSelection() },
                                    containerColor = if (isBodyFocused) palette.noteMint else dimBg,
                                    contentColor = if (isBodyFocused) palette.onNoteMint else dimFg,
                                    size = 33.dp,
                                    iconSize = 18.dp,
                                    cornerRadius = 6.dp,
                                    shadowOffset = if (isBodyFocused) 2.dp else 0.dp,
                                    hapticFeedback = isBodyFocused,
                                )
                            }
                        }
                    }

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

            // Optional tag selector strip with generous bottom/end padding so shadow & bounce never clip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 2.dp, end = 6.dp, top = 2.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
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

            // Main tactile note canvas card — copy/cut strips **, *, __, and [ ]/[x] markers
            val baseClipboard = LocalClipboardManager.current
            val plainCopyClipboard = remember(baseClipboard) {
                object : ClipboardManager {
                    override fun setText(annotatedString: AnnotatedString) {
                        val cleaned = NoteBodyParser.toPlainCopyText(annotatedString.text)
                        baseClipboard.setText(AnnotatedString(cleaned))
                    }

                    override fun getText(): AnnotatedString? = baseClipboard.getText()

                    override fun hasText(): Boolean = baseClipboard.hasText()
                }
            }
            CompositionLocalProvider(LocalClipboardManager provides plainCopyClipboard) {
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
                    // Title input (plain text heading)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        if (event.changes.any { it.pressed }) {
                                            lastUserFocusedField = EditorField.TITLE
                                        }
                                    }
                                }
                            },
                    ) {
                        if (uiState.titleValue.text.isEmpty()) {
                            Text(
                                text = "Note title...",
                                style = MaterialTheme.typography.headlineLarge,
                                color = contentColor.copy(alpha = 0.45f),
                            )
                        }
                        BasicTextField(
                            value = uiState.titleValue,
                            onValueChange = onTitleValueChange,
                            readOnly = uiState.isTrashed,
                            textStyle = MaterialTheme.typography.headlineLarge.copy(color = contentColor),
                            cursorBrush = SolidColor(contentColor),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(titleFocusRequester)
                                .semantics { contentDescription = "Note title" }
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused) {
                                        // Ignore Android's fallback focus jump to the first editable field (Title)
                                        // when returning from a floating STT overlay (e.g. Whisperflow) while Body was active.
                                        val blockAutoJump = (isRestoringFocus || !windowInfo.isWindowFocused) &&
                                            lastUserFocusedField == EditorField.BODY
                                        if (!blockAutoJump) {
                                            lastUserFocusedField = EditorField.TITLE
                                            onActiveFieldChange(EditorField.TITLE)
                                        }
                                    }
                                },
                        )
                    }

                    HorizontalDivider(thickness = 1.5.dp, color = contentColor.copy(alpha = 0.85f))

                    // Unified mixed text + inline formatting + inline checkbox editor
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 320.dp)
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        if (event.changes.any { it.pressed }) {
                                            lastUserFocusedField = EditorField.BODY
                                        }
                                    }
                                }
                            },
                    ) {
                        if (uiState.bodyValue.text.isEmpty()) {
                            Text(
                                text = "Write freely — select text for Bold, Italic, Underline, or tap the checklist icon for to-dos.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = contentColor.copy(alpha = 0.45f),
                            )
                        }

                        BasicTextField(
                            value = uiState.bodyValue,
                            onValueChange = onBodyValueChange,
                            readOnly = uiState.isTrashed,
                            visualTransformation = bodyTransformation,
                            onTextLayout = { bodyTextLayout = it },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = contentColor),
                            cursorBrush = SolidColor(contentColor),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 320.dp)
                                .focusRequester(bodyFocusRequester)
                                .semantics { contentDescription = "Note body" }
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused) {
                                        if (windowInfo.isWindowFocused || lastUserFocusedField == null) {
                                            lastUserFocusedField = EditorField.BODY
                                        }
                                        onActiveFieldChange(EditorField.BODY)
                                    }
                                },
                        )

                        val layoutResult = bodyTextLayout
                        if (layoutResult != null) {
                            val iconBoxPx = with(density) { 22.dp.toPx() }
                            val transLen = layoutResult.layoutInput.text.length
                            // 1:1 OffsetMapping.Identity: span.startOffset matches transformed layout offset directly
                            taskSpans.forEach { span ->
                                val transOffset = span.startOffset
                                if (transOffset in 0 until transLen) {
                                    val box = layoutResult.getBoundingBox(transOffset)
                                    val lineIndex = layoutResult.getLineForOffset(transOffset)
                                    val lineTop = layoutResult.getLineTop(lineIndex)
                                    val lineBottom = layoutResult.getLineBottom(lineIndex)
                                    val centerY = ((lineTop + lineBottom - iconBoxPx) / 2f).roundToInt()
                                    val leftX = box.left.roundToInt().coerceAtLeast(0)

                                    Box(
                                        modifier = Modifier
                                            .offset { IntOffset(x = leftX, y = centerY) }
                                            .size(22.dp)
                                            .clickable(enabled = !uiState.isTrashed) {
                                                haptics.perform(HapticEvent.TOGGLE)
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
        val focusRequester = remember { FocusRequester() }
        val keyboardController = LocalSoftwareKeyboardController.current

        LaunchedEffect(Unit) {
            delay(100)
            focusRequester.requestFocus()
            keyboardController?.show()
        }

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
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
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
