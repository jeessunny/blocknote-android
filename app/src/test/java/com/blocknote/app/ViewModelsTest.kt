package com.blocknote.app

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import app.cash.turbine.test
import com.blocknote.app.data.model.LayoutMode
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.model.NoteColor
import com.blocknote.app.data.model.SortOrder
import com.blocknote.app.ui.editor.EditorViewModel
import com.blocknote.app.ui.home.HomeFilterKey
import com.blocknote.app.ui.home.HomeViewModel
import com.blocknote.app.ui.settings.SettingsViewModel
import com.blocknote.app.util.TextFormat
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
    fun homeViewModelSortsAndHandlesQuickActionsAndDeletableTags() = runTest {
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
            assertEquals("Zebra Note", loaded.recentNotes.first().title) // default UPDATED desc

            // Sort by Title A-Z
            homeVm.onSortOrderChange(SortOrder.TITLE)
            val titleSorted = awaitItem()
            assertEquals("Alpha Note", titleSorted.recentNotes.first().title)

            // Sort by Newest Created
            homeVm.onSortOrderChange(SortOrder.CREATED)
            val createdSorted = awaitItem()
            assertEquals("Alpha Note", createdSorted.recentNotes.first().title)

            // Quick Action: change color and pin
            homeVm.onChangeColor(createdSorted.recentNotes.first(), NoteColor.CORAL)
            val recolored = awaitItem()
            assertEquals(NoteColor.CORAL, recolored.recentNotes.first().color)

            homeVm.onTogglePin(recolored.recentNotes.first())
            val pinnedState = awaitItem()
            assertEquals(1, pinnedState.pinnedNotes.size)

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
        val longNote = Note(
            id = "l",
            title = "Architecture",
            body = "A".repeat(120),
            wordCount = 1,
        )
        assertFalse(shortNote.autoFullWidth)
        assertTrue(longNote.autoFullWidth)
    }

    @Test
    fun editorUsesRandomColorSupportsFormattingAndStartsUntagged() = runTest {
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

            // Bold / Italic / Underline formatting
            vm.onBodyValueChange(TextFieldValue("Hello world", TextRange(6, 11)))
            awaitItem()
            vm.onToggleFormat(TextFormat.BOLD)
            assertEquals("Hello **world**", awaitItem().bodyValue.text)

            vm.onToggleFormat(TextFormat.ITALIC)
            assertEquals("Hello ***world***", awaitItem().bodyValue.text)

            vm.onToggleFormat(TextFormat.UNDERLINE)
            assertEquals("Hello ***__world__***", awaitItem().bodyValue.text)

            // Inline checklist toggle
            val fullText = "Notes intro\nBuy coffee\nSummary"
            val start = fullText.indexOf("Buy coffee")
            vm.onBodyValueChange(TextFieldValue(fullText, TextRange(start, start + 10)))
            awaitItem()
            vm.onToggleTodoForSelection()
            val toggled = awaitItem()
            assertEquals("Notes intro\n[ ] Buy coffee\nSummary", toggled.bodyValue.text)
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

            vm.onTitleChange("Should Not Change")
            vm.onBodyValueChange(TextFieldValue("Mutated"))
            advanceUntilIdle()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
