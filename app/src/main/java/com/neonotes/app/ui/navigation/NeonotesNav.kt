package com.neonotes.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.neonotes.app.AppContainer
import com.neonotes.app.ui.archive.ArchiveScreen
import com.neonotes.app.ui.archive.ArchiveViewModel
import com.neonotes.app.ui.editor.EditorViewModel
import com.neonotes.app.ui.editor.NoteEditorScreen
import com.neonotes.app.ui.home.HomeScreen
import com.neonotes.app.ui.home.HomeViewModel
import com.neonotes.app.ui.settings.SettingsScreen
import com.neonotes.app.ui.settings.SettingsViewModel
import com.neonotes.app.ui.trash.TrashScreen
import com.neonotes.app.ui.trash.TrashViewModel
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val EDITOR_NEW = "editor"
    const val EDITOR_EDIT = "editor?noteId={noteId}"
    const val ARCHIVE = "archive"
    const val TRASH = "trash"
    const val SETTINGS = "settings"

    fun editorFor(noteId: String?): String =
        if (noteId == null) EDITOR_NEW else "editor?noteId=$noteId"
}

@Composable
fun NeonotesNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val homeSnackbar = remember { SnackbarHostState() }
    val archiveSnackbar = remember { SnackbarHostState() }
    val trashSnackbar = remember { SnackbarHostState() }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        enterTransition = {
            fadeIn(tween(200)) + slideInHorizontally(tween(200)) { it / 12 }
        },
        exitTransition = { fadeOut(tween(140)) },
        popEnterTransition = { fadeIn(tween(200)) },
        popExitTransition = {
            fadeOut(tween(140)) + slideOutHorizontally(tween(140)) { it / 12 }
        },
    ) {
        composable(Routes.HOME) {
            val vm: HomeViewModel = viewModel(
                factory = HomeViewModel.Factory(container.notes, container.settings),
            )
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            HomeScreen(
                uiState = uiState,
                snackbarHostState = homeSnackbar,
                onSearchQueryChange = vm::onSearchQueryChange,
                onSelectFilter = vm::onSelectFilter,
                onResetFilters = vm::onResetFilters,
                onToggleLayout = vm::onToggleLayoutMode,
                onSortOrderChange = vm::onSortOrderChange,
                onReorderSection = vm::onReorderSection,
                onStartSelection = vm::onStartSelection,
                onToggleSelection = vm::onToggleSelection,
                onToggleSelectAllVisible = vm::onToggleSelectAllVisible,
                onClearSelection = vm::onClearSelection,
                onPinSelected = vm::onPinSelected,
                onArchiveSelected = {
                    vm.onArchiveSelected { ids ->
                        scope.launch {
                            val label = if (ids.size == 1) "Moved to Archive" else "Archived ${ids.size} notes"
                            val res = homeSnackbar.showSnackbar(
                                message = label,
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short,
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                vm.onUnarchiveMany(ids)
                            }
                        }
                    }
                },
                onTrashSelected = {
                    vm.onTrashSelected { ids ->
                        scope.launch {
                            val label = if (ids.size == 1) "Moved to Trash" else "Moved ${ids.size} notes to Trash"
                            val res = homeSnackbar.showSnackbar(
                                message = label,
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short,
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                vm.onRestoreManyFromTrash(ids)
                            }
                        }
                    }
                },
                onSwipeArchive = { note ->
                    vm.onArchiveSingle(note.id) { ids ->
                        scope.launch {
                            val res = homeSnackbar.showSnackbar(
                                message = "Moved to Archive",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short,
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                vm.onUnarchiveMany(ids)
                            }
                        }
                    }
                },
                onSwipeTrash = { note ->
                    vm.onTrashSingle(note.id) { ids ->
                        scope.launch {
                            val res = homeSnackbar.showSnackbar(
                                message = "Moved to Trash",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short,
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                vm.onRestoreManyFromTrash(ids)
                            }
                        }
                    }
                },
                onOpenNewNote = { navController.navigate(Routes.editorFor(null)) },
                onOpenNote = { id -> navController.navigate(Routes.editorFor(id)) },
                onOpenArchive = { navController.navigate(Routes.ARCHIVE) },
                onOpenTrash = { navController.navigate(Routes.TRASH) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }

        composable(
            route = Routes.EDITOR_EDIT,
            arguments = listOf(
                navArgument("noteId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { backStackEntry ->
            val noteId = backStackEntry.arguments?.getString("noteId")
            val vm: EditorViewModel = viewModel(
                factory = EditorViewModel.Factory(noteId, container.notes, container.settings),
            )
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            NoteEditorScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onActiveFieldChange = vm::onActiveFieldChange,
                onTitleValueChange = vm::onTitleValueChange,
                onBodyValueChange = vm::onBodyValueChange,
                onColorChange = vm::onColorChange,
                onTagToggle = vm::onTagToggle,
                onAddCustomTag = vm::onAddCustomTag,
                onTogglePin = vm::onTogglePin,
                onToggleFormat = vm::onToggleFormat,
                onToggleTodoForSelection = vm::onToggleTodoForSelection,
                onToggleCheckboxAtLine = vm::onToggleCheckboxAtLine,
                onUndo = vm::onUndo,
                onRedo = vm::onRedo,
                onSaveNow = { onDone -> vm.saveNow(onDone) },
                onArchive = {
                    val savedId = uiState.noteId
                    vm.archiveAndClose {
                        navController.popBackStack()
                        scope.launch {
                            val result = homeSnackbar.showSnackbar(
                                message = "Moved to Archive",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short,
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                container.notes.setArchived(savedId, false)
                            }
                        }
                    }
                },
                onTrash = {
                    val savedId = uiState.noteId
                    vm.trashAndClose {
                        navController.popBackStack()
                        scope.launch {
                            val result = homeSnackbar.showSnackbar(
                                message = "Moved to Trash",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short,
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                container.notes.restoreFromTrash(savedId)
                            }
                        }
                    }
                },
                onRestore = {
                    vm.restoreFromTrash {
                        navController.popBackStack()
                        scope.launch {
                            trashSnackbar.showSnackbar("Note restored")
                        }
                    }
                },
                onUnarchive = {
                    vm.unarchive {
                        navController.popBackStack()
                        scope.launch {
                            archiveSnackbar.showSnackbar("Note restored to Home")
                        }
                    }
                },
                onPersistOnExit = {
                    scope.launch { vm.persistIfNeeded() }
                },
            )
        }

        composable(Routes.ARCHIVE) {
            val vm: ArchiveViewModel = viewModel(
                factory = ArchiveViewModel.Factory(container.notes),
            )
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            ArchiveScreen(
                uiState = uiState,
                snackbarHostState = archiveSnackbar,
                onBack = { navController.popBackStack() },
                onSearchQueryChange = vm::onSearchQueryChange,
                onToggleLayout = vm::onToggleLayout,
                onOpenNote = { id -> navController.navigate(Routes.editorFor(id)) },
                onUnarchive = { note ->
                    vm.onUnarchive(note)
                    scope.launch {
                        val res = archiveSnackbar.showSnackbar(
                            message = "Restored to Home",
                            actionLabel = "Undo",
                            duration = SnackbarDuration.Short,
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            vm.onReArchive(note.id)
                        }
                    }
                },
                onMoveToTrash = { note ->
                    vm.onMoveToTrash(note)
                    scope.launch {
                        val res = archiveSnackbar.showSnackbar(
                            message = "Moved to Trash",
                            actionLabel = "Undo",
                            duration = SnackbarDuration.Short,
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            vm.onRestoreFromTrash(note.id)
                        }
                    }
                },
            )
        }

        composable(Routes.TRASH) {
            val vm: TrashViewModel = viewModel(
                factory = TrashViewModel.Factory(container.notes, container.settings),
            )
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            TrashScreen(
                uiState = uiState,
                snackbarHostState = trashSnackbar,
                onBack = { navController.popBackStack() },
                onOpenNote = { id -> navController.navigate(Routes.editorFor(id)) },
                onRestore = { note ->
                    vm.onRestore(note)
                    scope.launch { trashSnackbar.showSnackbar("Restored to Home") }
                },
                onDeleteForever = { note ->
                    vm.onDeleteForever(note)
                    scope.launch { trashSnackbar.showSnackbar("Permanently deleted") }
                },
                onEmptyTrash = {
                    vm.onEmptyTrash()
                    scope.launch { trashSnackbar.showSnackbar("Trash emptied") }
                },
            )
        }

        composable(Routes.SETTINGS) {
            val vm: SettingsViewModel = viewModel(
                factory = SettingsViewModel.Factory(container.notes, container.settings),
            )
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            val updateState by container.updateState.collectAsStateWithLifecycle()
            SettingsScreen(
                uiState = uiState,
                updateState = updateState,
                onBack = { navController.popBackStack() },
                onThemeModeChange = vm::onThemeModeChange,
                onDefaultLayoutChange = vm::onDefaultLayoutChange,
                onConfirmBeforeDeleteChange = vm::onConfirmBeforeDeleteChange,
                onAutoPurgeTrashChange = vm::onAutoPurgeTrashChange,
                onHapticsEnabledChange = vm::onHapticsEnabledChange,
                onHapticStrengthChange = vm::onHapticStrengthChange,
                onAddTag = vm::onAddTag,
                onDeleteTag = vm::onDeleteTag,
                onBuildBackupJson = vm::buildBackupJson,
                onImportBackupJson = vm::onImportBackupJson,
                onResetWelcomeNote = vm::onResetWelcomeNote,
                onCheckForUpdates = {
                    container.checkForUpdates(manual = true) { message ->
                        vm.onNotify(message)
                    }
                },
                onNotify = vm::onNotify,
                onClearMessage = vm::onClearMessage,
            )
        }
    }
}
