package com.blocknote.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.blocknote.app.BuildConfig
import com.blocknote.app.ui.theme.BlockNoteThemeTokens
import com.blocknote.app.update.AppUpdater
import com.blocknote.app.update.UpdateInfo
import com.blocknote.app.update.UpdateState
import java.io.File

@Composable
fun UpdateDialog(
    state: UpdateState,
    onStartDownload: (UpdateInfo) -> Unit,
    onInstall: (File) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = BlockNoteThemeTokens.palette
    val info = when (state) {
        is UpdateState.Available -> state.info
        is UpdateState.Downloading -> state.info
        is UpdateState.ReadyToInstall -> state.info
        else -> return
    }

    Dialog(
        onDismissRequest = { if (state !is UpdateState.Downloading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BrutalSurface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 24.dp),
            backgroundColor = palette.surface,
            cornerRadius = 12.dp,
            shadowOffset = 6.dp,
            contentPadding = PaddingValues(22.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = when (state) {
                            is UpdateState.Downloading -> "Downloading..."
                            is UpdateState.ReadyToInstall -> "Ready to Install"
                            else -> "Update Available"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.onSurface,
                    )
                    BrutalBadge(
                        text = "V${info.versionName}",
                        backgroundColor = palette.noteMint,
                        contentColor = palette.onNoteMint,
                    )
                }

                Text(
                    text = "Current: v${BuildConfig.VERSION_NAME} → Latest: v${info.versionName} · ${AppUpdater.formatMb(info.apkSizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onSurfaceVariant,
                )

                when (state) {
                    is UpdateState.Available -> {
                        val plainNotes = AppUpdater.stripReleaseNotesMarkup(info.releaseNotes)
                        Text(
                            text = "CHANGELOG",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.onSurfaceVariant,
                        )
                        BrutalSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 180.dp, max = 380.dp),
                            backgroundColor = palette.surfaceElevated,
                            cornerRadius = 8.dp,
                            shadowOffset = 2.dp,
                            contentPadding = PaddingValues(16.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                Text(
                                    text = plainNotes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onSurface,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BrutalButton(
                                label = "Later",
                                onClick = onDismiss,
                                containerColor = palette.surfaceElevated,
                                contentColor = palette.onSurface,
                                shadowOffset = 2.dp,
                                modifier = Modifier.weight(1f),
                            )
                            BrutalButton(
                                label = "Download",
                                icon = Icons.Outlined.Download,
                                onClick = { onStartDownload(info) },
                                containerColor = palette.primaryContainer,
                                contentColor = palette.onPrimaryContainer,
                                shadowOffset = 2.dp,
                                modifier = Modifier.weight(1.3f),
                            )
                        }
                    }

                    is UpdateState.Downloading -> {
                        val pct = (state.fraction * 100).toInt()
                        val barShape = RoundedCornerShape(6.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .clip(barShape)
                                .background(palette.surfaceSubtle, barShape)
                                .border(2.dp, palette.outline, barShape),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(state.fraction.coerceAtLeast(0.02f))
                                    .background(palette.noteMint),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onSurface,
                            )
                            Text(
                                text = "${AppUpdater.formatMb(state.bytesRead)} / ${AppUpdater.formatMb(state.totalBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onSurfaceVariant,
                            )
                        }
                    }

                    is UpdateState.ReadyToInstall -> {
                        Text(
                            text = "Download complete! Tap Install to update BLOCKNOTE.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onSurface,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BrutalButton(
                                label = "Later",
                                onClick = onDismiss,
                                containerColor = palette.surfaceElevated,
                                contentColor = palette.onSurface,
                                shadowOffset = 2.dp,
                                modifier = Modifier.weight(1f),
                            )
                            BrutalButton(
                                label = "Install",
                                icon = Icons.Outlined.InstallMobile,
                                onClick = { onInstall(state.file) },
                                containerColor = palette.noteMint,
                                contentColor = palette.onNoteMint,
                                shadowOffset = 2.dp,
                                modifier = Modifier.weight(1.3f),
                            )
                        }
                    }

                    else -> {}
                }
            }
        }
    }
}
