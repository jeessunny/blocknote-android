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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.model.NoteColor
import com.blocknote.app.ui.theme.BlockNoteThemeTokens
import com.blocknote.app.util.TimeFormatter

@Composable
fun NoteCard(
    note: Note,
    wideLayout: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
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

    BrutalSurface(
        modifier = modifier.fillMaxWidth(),
        backgroundColor = cardBg,
        cornerRadius = 8.dp,
        shadowOffset = 4.dp,
        onClick = onClick,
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
                            text = note.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = contentColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (note.isPinned) {
                                Icon(
                                    imageVector = Icons.Filled.PushPin,
                                    contentDescription = "Pinned",
                                    tint = contentColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            BrutalBadge(
                                text = note.normalizedTag,
                                backgroundColor = badgeBg,
                                contentColor = badgeText,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BrutalBadge(
                            text = note.normalizedTag,
                            backgroundColor = badgeBg,
                            contentColor = badgeText,
                        )
                        if (note.isPinned) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Pinned",
                                tint = contentColor,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                    Text(
                        text = note.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (note.hasChecklist && note.checklist.isNotEmpty()) {
                    val previewItems = note.checklist.take(if (wideLayout) 3 else 2)
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        previewItems.forEach { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (item.checked) {
                                        Icons.Outlined.CheckBox
                                    } else {
                                        Icons.Outlined.CheckBoxOutlineBlank
                                    },
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = if (item.checked) {
                                            TextDecoration.LineThrough
                                        } else TextDecoration.None
                                    ),
                                    color = if (item.checked) contentColor.copy(alpha = 0.72f) else contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                } else if (note.body.isNotBlank()) {
                    Text(
                        text = note.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor,
                        maxLines = if (wideLayout) 3 else 4,
                        overflow = TextOverflow.Ellipsis,
                    )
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
                    if (note.hasChecklist && note.checklist.isNotEmpty()) {
                        Text(
                            text = "${note.checklistDoneCount}/${note.checklist.size} done",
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
