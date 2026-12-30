package com.neonotes.app

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import app.cash.turbine.test
import com.neonotes.app.data.model.HapticStrength
import com.neonotes.app.data.model.LayoutMode
import com.neonotes.app.data.model.Note
import com.neonotes.app.data.model.NoteColor
import com.neonotes.app.data.model.SortOrder
import com.neonotes.app.ui.editor.EditorField
import com.neonotes.app.ui.editor.EditorViewModel
import com.neonotes.app.ui.home.HomeFilterKey
import com.neonotes.app.ui.home.HomeViewModel
import com.neonotes.app.ui.settings.SettingsViewModel
import com.neonotes.app.util.TextFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun homeViewModelSortsMultiSelectsAndHandlesDeletableTags() = runTest {
        val seed = listOf(
            Note(id = "1", title = "Zebra Note", body = "Short", tag = "WORK", updatedAt = 300, createdAt = 100),
            Note(id = "2", title = "Alpha Note", body = "Short", tag = "", color = NoteColor.SKY, updatedAt = 200, createdAt = 400),
        )
        val repo = FakeNotesDataSource(seed, initialTags = listOf("WORK", "LIST", "IDEAS"))
        val settings = FakeSettingsDataSource()
        val homeVm = HomeViewModel(repo, settings)
        val settingsVm = SettingsViewModel(repo, settings)

        homeVm.uiState.test {
            awaitItem() // initial
            val loaded = awaitItem()
            assertEquals("Zebra Note", loaded.recentNotes.first().title)

            // Sort by Newest Created
            homeVm.onSortOrderChange(SortOrder.CREATED)
            assertEquals("Alpha Note", awaitItem().recentNotes.first().title)

            // Multi-select: long-press first, tap second, bulk pin
            homeVm.onStartSelection("1")
            val oneSel = awaitItem()
            assertTrue(oneSel.isSelectionMode)
            assertEquals(setOf("1"), oneSel.selectedNoteIds)

            homeVm.onToggleSelection("2")
            val twoSel = awaitItem()
            assertEquals(setOf("1", "2"), twoSel.selectedNoteIds)

            homeVm.onPinSelected()
            advanceUntilIdle()
            val afterPin = expectMostRecentItem()
            assertFalse(afterPin.isSelectionMode)
            assertEquals(2, afterPin.pinnedNotes.size)

            // Bulk trash selected + undo restore
            homeVm.onToggleSelectAllVisible()
            assertEquals(2, awaitItem().selectedNoteIds.size)
            var trashedIds: List<String> = emptyList()
            homeVm.onTrashSelected { trashedIds = it }
            advanceUntilIdle()
            val afterTrash = expectMostRecentItem()
            assertEquals(0, afterTrash.totalActiveCount)
            assertEquals(2, trashedIds.size)

            homeVm.onRestoreManyFromTrash(trashedIds)
            advanceUntilIdle()
            assertEquals(2, expectMostRecentItem().totalActiveCount)

            // Deleting starter tag WORK removes it from Home and resets filter cleanly
            homeVm.onSelectFilter("work")
            assertEquals("work", awaitItem().activeFilter)
            settingsVm.onDeleteTag("WORK")
            advanceUntilIdle()
            val afterDelete = awaitItem()
            assertFalse("WORK" in afterDelete.availableTags)
            assertEquals(HomeFilterKey.ALL.slug, afterDelete.activeFilter)

            // Layout toggle syncs with Settings
            settings.setDefaultLayout(LayoutMode.LIST)
            assertTrue(awaitItem().isListMode)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun noteAutoWidthScalesWithContentLength() {
        val shortNote = Note(id = "s", title = "Milk", body = "2 gallons", wordCount = 2)
        val longNote = Note(id = "l", title = "Architecture", body = "A".repeat(120), wordCount = 1)
        assertFalse(shortNote.autoFullWidth)
        assertTrue(longNote.autoFullWidth)
    }

    @Test
    fun editorDisablesHeadingFormattingAndFormatsBodyCleanly() = runTest {
        val repo = FakeNotesDataSource()
        val settings = FakeSettingsDataSource()
        val vm = EditorViewModel(
            noteIdArg = null,
            notesRepo = repo,
            settingsRepo = settings,
            randomColorProvider = { NoteColor.SKY },
        )

        vm.uiState.test {
            awaitItem() // initial
            val newNote = awaitItem()
            assertEquals("", newNote.tag)
            assertEquals(NoteColor.SKY, newNote.color)

            // Focus TITLE and try Bold — must be completely ignored!
            vm.onActiveFieldChange(EditorField.TITLE)
            awaitItem()
            vm.onTitleValueChange(TextFieldValue("Heading", TextRange(0, 7)))
            awaitItem()
            vm.onToggleFormat(TextFormat.BOLD)
            advanceUntilIdle()
            val afterBoldAttempt = expectMostRecentItem()
            assertEquals("Heading", afterBoldAttempt.titleValue.text)
            assertEquals("", afterBoldAttempt.bodyValue.text)

            // Focus BODY and apply Italic
            vm.onActiveFieldChange(EditorField.BODY)
            awaitItem()
            vm.onBodyValueChange(TextFieldValue("Hello world", TextRange(6, 11)))
            awaitItem()
            vm.onToggleFormat(TextFormat.ITALIC)
            assertEquals("Hello *world*", awaitItem().bodyValue.text)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun editorIgnoresEditsWhenNoteIsTrashed() = runTest {
        val trashed = Note(id = "t1", title = "Old Note", body = "Keep me", isTrashed = true)
        val repo = FakeNotesDataSource(listOf(trashed))
        val settings = FakeSettingsDataSource()
        val vm = EditorViewModel(noteIdArg = "t1", notesRepo = repo, settingsRepo = settings)

        vm.uiState.test {
            awaitItem() // initial
            val loaded = awaitItem()
            assertEquals("Old Note", loaded.title)
            assertEquals("Keep me", loaded.body)

            vm.onTitleValueChange(TextFieldValue("Should Not Change"))
            vm.onBodyValueChange(TextFieldValue("Mutated"))
            advanceUntilIdle()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun editorUndoAndRedoRestorePreviousSnapshots() = runTest {
        val repo = FakeNotesDataSource()
        val settings = FakeSettingsDataSource()
        val vm = EditorViewModel(noteIdArg = null, notesRepo = repo, settingsRepo = settings)

        vm.uiState.test {
            awaitItem() // initial
            awaitItem() // loaded new note

            vm.onBodyValueChange(TextFieldValue("First", TextRange(5)))
            val step1 = awaitItem()
            assertEquals("First", step1.body)
            assertTrue(step1.canUndo)
            assertFalse(step1.canRedo)

            vm.onBodyValueChange(TextFieldValue("First Second", TextRange(12)))
            assertEquals("First Second", awaitItem().body)

            vm.onUndo()
            val undone = awaitItem()
            assertEquals("First", undone.body)
            assertTrue(undone.canRedo)

            vm.onRedo()
            val redone = awaitItem()
            assertEquals("First Second", redone.body)
            assertFalse(redone.canRedo)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun homeViewModelPersistsCustomDragReorder() = runTest {
        val seed = listOf(
            Note(id = "a", title = "Top", body = "1", updatedAt = 300),
            Note(id = "b", title = "Middle", body = "2", updatedAt = 200),
            Note(id = "c", title = "Bottom", body = "3", updatedAt = 100),
        )
        val repo = FakeNotesDataSource(seed)
        val settings = FakeSettingsDataSource()
        val vm = HomeViewModel(repo, settings)

        vm.uiState.test {
            awaitItem() // initial
            val loaded = awaitItem()
            assertEquals(listOf("a", "b", "c"), loaded.recentNotes.map { it.id })

            // Drag "c" to the top position
            vm.onReorderSection(listOf("c", "a", "b"))
            advanceUntilIdle()
            val reordered = expectMostRecentItem()
            assertEquals(SortOrder.CUSTOM, reordered.sortOrder)
            assertEquals(listOf("c", "a", "b"), reordered.recentNotes.map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun settingsViewModelUpdatesHapticsPreferences() = runTest {
        val repo = FakeNotesDataSource()
        val settings = FakeSettingsDataSource()
        val vm = SettingsViewModel(repo, settings)

        vm.uiState.test {
            awaitItem() // initial
            val loaded = awaitItem()
            assertTrue(loaded.settings.hapticsEnabled)
            assertEquals(HapticStrength.MEDIUM, loaded.settings.hapticStrength)

            vm.onHapticsEnabledChange(false)
            advanceUntilIdle()
            assertFalse(expectMostRecentItem().settings.hapticsEnabled)

            vm.onHapticStrengthChange(HapticStrength.STRONG)
            advanceUntilIdle()
            assertEquals(HapticStrength.STRONG, expectMostRecentItem().settings.hapticStrength)

            vm.onHapticsEnabledChange(true)
            advanceUntilIdle()
            assertTrue(expectMostRecentItem().settings.hapticsEnabled)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
