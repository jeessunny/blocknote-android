package com.blocknote.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.model.NoteColor
import com.blocknote.app.ui.theme.BlockNoteThemeTokens
import com.blocknote.app.util.NoteBlock
import com.blocknote.app.util.NoteBodyParser
import com.blocknote.app.util.TimeFormatter

@Composable
fun NoteCard(
    note: Note,
    wideLayout: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    footerExtra: (@Composable () -> Unit)? = null,
    showArrowOnWide: Boolean = true,
) {
    val palette = BlockNoteThemeTokens.palette
    val cardBg = palette.noteBackground(note.color)
    val contentColor = palette.noteContent(note.color)
    val dividerColor = palette.noteDivider(note.color)
    val metaColor = palette.noteMeta(note.color)
    val badgeBg = if (note.color == NoteColor.WHITE && !palette.isDark) {
        if (note.hasChecklist) palette.noteButter else palette.noteSky
    } else {
        if (palette.isDark && note.color == NoteColor.WHITE) palette.surfaceElevated else palette.noteWhite
    }
    val badgeText = if (palette.isDark && note.color == NoteColor.WHITE) palette.onSurface else palette.onNoteButter

    val formattedTitle = remember(note.title) {
        NoteBodyParser.buildFormattedPreview(note.title)
    }
    val mergedBody = remember(note.body, note.checklist) {
        NoteBodyParser.mergeLegacyChecklist(note.body, note.checklist)
    }
    val blocks = remember(mergedBody) {
        NoteBodyParser.parseBlocks(mergedBody).filter { block ->
            when (block) {
                is NoteBlock.TextLine -> block.text.isNotBlank()
                is NoteBlock.TaskLine -> true
            }
        }
    }

    BrutalSurface(
        modifier = modifier.fillMaxWidth(),
        backgroundColor = cardBg,
        borderColor = if (isSelected) palette.primaryContainer else palette.outline,
        shadowColor = if (isSelected) palette.primaryContainer else palette.shadow,
        borderWidth = if (isSelected) 3.dp else 2.dp,
        cornerRadius = 8.dp,
        shadowOffset = 4.dp,
        onClick = onClick,
        onLongClick = onLongClick,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (wideLayout) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = formattedTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = contentColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                        )
                        if (isSelected || note.isPinned || note.hasTag) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (isSelected) {
                                    BrutalBadge(
                                        text = "✓",
                                        backgroundColor = palette.primaryContainer,
                                        contentColor = palette.onPrimaryContainer,
                                    )
                                }
                                if (note.isPinned) {
                                    Icon(
                                        imageVector = Icons.Filled.PushPin,
                                        contentDescription = "Pinned",
                                        tint = contentColor,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                if (note.hasTag) {
                                    BrutalBadge(
                                        text = note.normalizedTag,
                                        backgroundColor = badgeBg,
                                        contentColor = badgeText,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (isSelected || note.hasTag || note.isPinned) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (note.hasTag) {
                                BrutalBadge(
                                    text = note.normalizedTag,
                                    backgroundColor = badgeBg,
                                    contentColor = badgeText,
                                )
                            } else {
                                Row {}
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (note.isPinned) {
                                    Icon(
                                        imageVector = Icons.Filled.PushPin,
                                        contentDescription = "Pinned",
                                        tint = contentColor,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                                if (isSelected) {
                                    BrutalBadge(
                                        text = "✓",
                                        backgroundColor = palette.primaryContainer,
                                        contentColor = palette.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = formattedTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (blocks.isNotEmpty()) {
                    val maxPreviewBlocks = if (wideLayout) 5 else 3
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        blocks.take(maxPreviewBlocks).forEach { block ->
                            when (block) {
                                is NoteBlock.TaskLine -> {
                                    val formatted = remember(block.text) {
                                        NoteBodyParser.buildFormattedPreview(block.text.ifBlank { " " })
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (block.checked) {
                                                Icons.Outlined.CheckBox
                                            } else {
                                                Icons.Outlined.CheckBoxOutlineBlank
                                            },
                                            contentDescription = null,
                                            tint = contentColor,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = formatted,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDecoration = if (block.checked) {
                                                    TextDecoration.LineThrough
                                                } else TextDecoration.None
                                            ),
                                            color = if (block.checked) contentColor.copy(alpha = 0.72f) else contentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                is NoteBlock.TextLine -> {
                                    val formatted = remember(block.text) {
                                        NoteBodyParser.buildFormattedPreview(block.text)
                                    }
                                    Text(
                                        text = formatted,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = contentColor,
                                        maxLines = if (wideLayout) 2 else 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HorizontalDivider(thickness = 1.dp, color = dividerColor)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val timeText = TimeFormatter.formatRelative(note.trashedAt ?: note.updatedAt)
                    if (note.hasChecklist) {
                        Text(
                            text = "${note.checklistDoneCount}/${note.checklistTotalCount} done",
                            style = MaterialTheme.typography.labelSmall,
                            color = metaColor,
                        )
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = metaColor,
                        )
                    } else if (wideLayout && note.wordCount >= 100 && footerExtra == null) {
                        Text(
                            text = "$timeText · ${note.wordCount} words",
                            style = MaterialTheme.typography.labelSmall,
                            color = metaColor,
                        )
                        if (showArrowOnWide) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = metaColor,
                        )
                        if (wideLayout && showArrowOnWide && footerExtra == null) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                if (footerExtra != null) {
                    footerExtra()
                }
            }
        }
    }
}
