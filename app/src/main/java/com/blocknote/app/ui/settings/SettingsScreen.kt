package com.blocknote.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.blocknote.app.BuildConfig
import com.blocknote.app.data.model.LayoutMode
import com.blocknote.app.data.model.NoteColor
import com.blocknote.app.data.model.ThemeMode
import com.blocknote.app.ui.components.BrutalBadge
import com.blocknote.app.ui.components.BrutalButton
import com.blocknote.app.ui.components.BrutalChip
import com.blocknote.app.ui.components.BrutalConfirmDialog
import com.blocknote.app.ui.components.BrutalIconButton
import com.blocknote.app.ui.components.BrutalSnackbarHost
import com.blocknote.app.ui.components.BrutalSurface
import com.blocknote.app.ui.theme.BlockNoteThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDefaultLayoutChange: (LayoutMode) -> Unit,
    onDefaultColorChange: (NoteColor) -> Unit,
    onConfirmBeforeDeleteChange: (Boolean) -> Unit,
    onAddCustomTag: (String) -> Unit,
    onDeleteCustomTag: (String) -> Unit,
    onBuildBackupJson: suspend () -> String,
    onImportBackupJson: (String) -> Unit,
    onResetDemoNotes: () -> Unit,
    onNotify: (String) -> Unit,
    onClearMessage: () -> Unit,
) {
    val palette = BlockNoteThemeTokens.palette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var tagInput by remember { mutableStateOf("") }
    var confirmReset by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onClearMessage()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = onBuildBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open destination file")
                }
            }.onSuccess {
                onNotify("Backup exported")
            }.onFailure {
                onNotify("Export failed")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Unable to read backup file")
                }
            }.onSuccess { rawJson ->
                onImportBackupJson(rawJson)
            }.onFailure {
                onNotify("Could not read file")
            }
        }
    }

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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrutalIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                        containerColor = palette.surfaceElevated,
                        contentColor = palette.onSurface,
                    )
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.onSurface,
                    )
                }
                HorizontalDivider(thickness = 2.dp, color = palette.outline)
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Appearance card
            SettingsSectionCard(title = "Appearance", badge = "THEME") {
                Text(
                    text = "Color Mode",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        BrutalChip(
                            label = mode.label,
                            selected = uiState.settings.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Defaults card
            SettingsSectionCard(title = "Defaults", badge = "EDITOR") {
                Text(
                    text = "Home Layout",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LayoutMode.entries.forEach { mode ->
                        BrutalChip(
                            label = mode.label,
                            selected = uiState.settings.defaultLayout == mode,
                            onClick = { onDefaultLayoutChange(mode) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = palette.outlineVariant)

                Text(
                    text = "Default Note Color",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NoteColor.entries.forEach { color ->
                        val selected = uiState.settings.defaultNoteColor == color
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable { onDefaultColorChange(color) },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(palette.noteBackground(color), CircleShape)
                                    .border(
                                        width = if (selected) 3.dp else 1.5.dp,
                                        color = palette.outline,
                                        shape = CircleShape,
                                    ),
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
                            Text(
                                text = color.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onSurfaceVariant,
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = palette.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Confirm before delete",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onSurface,
                        )
                        Text(
                            text = "Show a prompt before trashing or deleting notes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = uiState.settings.confirmBeforeDelete,
                        onCheckedChange = onConfirmBeforeDeleteChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.noteWhite,
                            checkedTrackColor = palette.primaryContainer,
                            checkedBorderColor = palette.outline,
                            uncheckedThumbColor = palette.onSurface,
                            uncheckedTrackColor = palette.surfaceSubtle,
                            uncheckedBorderColor = palette.outline,
                        ),
                    )
                }
            }

            // Custom tags management
            SettingsSectionCard(title = "Custom Tags", badge = "${uiState.customTags.size}") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val shape = RoundedCornerShape(8.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(palette.surfaceSubtle, shape)
                            .border(2.dp, palette.outline, shape)
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                    ) {
                        if (tagInput.isEmpty()) {
                            Text(
                                text = "Add #tag name...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSurfaceVariant,
                            )
                        }
                        BasicTextField(
                            value = tagInput,
                            onValueChange = { if (it.length <= 18) tagInput = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurface),
                            cursorBrush = SolidColor(palette.onSurface),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    BrutalIconButton(
                        icon = Icons.Outlined.Add,
                        contentDescription = "Add custom tag",
                        onClick = {
                            onAddCustomTag(tagInput)
                            tagInput = ""
                        },
                        containerColor = palette.noteButter,
                        contentColor = palette.onNoteButter,
                    )
                }

                if (uiState.customTags.isEmpty()) {
                    Text(
                        text = "Built-in tags: WORK, LIST, IDEAS. Add your own tags to filter Home notes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurfaceVariant,
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        uiState.customTags.forEach { tag ->
                            BrutalSurface(
                                backgroundColor = palette.noteMint,
                                cornerRadius = 4.dp,
                                shadowOffset = 2.dp,
                                borderWidth = 1.5.dp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "#$tag",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.onNoteMint,
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Delete $tag",
                                        tint = palette.onNoteMint,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { onDeleteCustomTag(tag) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Backup & Data
            SettingsSectionCard(title = "Backup & Data", badge = "OFFLINE") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatTile("ACTIVE", uiState.activeCount, palette.noteButter, palette.onNoteButter, Modifier.weight(1f))
                    StatTile("ARCHIVE", uiState.archivedCount, palette.noteSky, palette.onNoteSky, Modifier.weight(1f))
                    StatTile("TRASH", uiState.trashedCount, palette.errorContainer, palette.onErrorContainer, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BrutalButton(
                        label = "Export JSON",
                        icon = Icons.Outlined.Download,
                        onClick = { exportLauncher.launch("blocknote-backup.json") },
                        containerColor = palette.noteMint,
                        contentColor = palette.onNoteMint,
                        shadowOffset = 2.dp,
                        modifier = Modifier.weight(1f),
                    )
                    BrutalButton(
                        label = "Import JSON",
                        icon = Icons.Outlined.Upload,
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        containerColor = palette.noteSky,
                        contentColor = palette.onNoteSky,
                        shadowOffset = 2.dp,
                        modifier = Modifier.weight(1f),
                    )
                }
                BrutalButton(
                    label = "Reset Demo Notes",
                    icon = Icons.Outlined.RestartAlt,
                    onClick = { confirmReset = true },
                    containerColor = palette.surfaceSubtle,
                    contentColor = palette.onSurface,
                    shadowOffset = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // About footer card
            BrutalSurface(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = palette.noteButter,
                cornerRadius = 8.dp,
                shadowOffset = 4.dp,
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "BLOCKNOTE",
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.onNoteButter,
                        )
                        Text(
                            text = "Tactile offline-first notes built with Kotlin & Compose.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onNoteButter.copy(alpha = 0.85f),
                        )
                    }
                    BrutalBadge(
                        text = "V${BuildConfig.VERSION_NAME}",
                        backgroundColor = palette.noteWhite,
                        contentColor = palette.onNoteButter,
                    )
                }
            }
        }
    }

    if (confirmReset) {
        BrutalConfirmDialog(
            title = "Reset Demo Notes?",
            message = "This replaces all current notes and custom tags with the original sample workspace.",
            confirmLabel = "Reset",
            onConfirm = {
                confirmReset = false
                onResetDemoNotes()
            },
            onDismiss = { confirmReset = false },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    badge: String,
    content: @Composable () -> Unit,
) {
    val palette = BlockNoteThemeTokens.palette
    BrutalSurface(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = palette.surfaceElevated,
        cornerRadius = 8.dp,
        shadowOffset = 4.dp,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onSurface,
                )
                BrutalBadge(
                    text = badge,
                    backgroundColor = palette.surfaceSubtle,
                    contentColor = palette.onSurface,
                )
            }
            HorizontalDivider(thickness = 1.dp, color = palette.outlineVariant)
            content()
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: Int,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    BrutalSurface(
        modifier = modifier,
        backgroundColor = bg,
        cornerRadius = 6.dp,
        shadowOffset = 2.dp,
        borderWidth = 1.5.dp,
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = fg,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
            )
        }
    }
}
