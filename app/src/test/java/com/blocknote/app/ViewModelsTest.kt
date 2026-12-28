package com.blocknote.app

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import app.cash.turbine.test
import com.blocknote.app.data.model.LayoutMode
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.model.NoteColor
import com.blocknote.app.ui.editor.EditorViewModel
import com.blocknote.app.ui.home.HomeFilterKey
import com.blocknote.app.ui.home.HomeViewModel
import com.blocknote.app.ui.settings.SettingsViewModel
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
    fun homeViewModelSyncsLayoutAndDeletableStarterTags() = runTest {
        val seed = listOf(
            Note(id = "1", title = "Sprint Plan", body = "Ship v0.1.0", tag = "WORK", isPinned = true),
            Note(id = "2", title = "Untagged Draft", body = "Mixed ideas", tag = "", color = NoteColor.SKY),
        )
        val repo = FakeNotesDataSource(seed, initialTags = listOf("WORK", "LIST", "IDEAS"))
        val settings = FakeSettingsDataSource()
        val homeVm = HomeViewModel(repo, settings)
        val settingsVm = SettingsViewModel(repo, settings)

        homeVm.uiState.test {
            awaitItem() // initial
            val loaded = awaitItem()
            assertEquals(2, loaded.totalActiveCount)
            assertEquals(listOf("WORK", "LIST", "IDEAS"), loaded.availableTags)

            // Deleting starter tag WORK removes it from Home and falls back filter cleanly
            homeVm.onSelectFilter("work")
            assertEquals("work", awaitItem().activeFilter)
            settingsVm.onDeleteTag("WORK")
            advanceUntilIdle()
            val afterDelete = awaitItem()
            assertFalse("WORK" in afterDelete.availableTags)
            assertEquals(HomeFilterKey.ALL.slug, afterDelete.activeFilter)

            // Changing default layout in Settings immediately updates Home layout
            settings.setDefaultLayout(LayoutMode.LIST)
            assertTrue(awaitItem().isListMode)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun editorStartsUntaggedSupportsInlineSelectionTodoAndTagClear() = runTest {
        val repo = FakeNotesDataSource()
        val settings = FakeSettingsDataSource()
        val vm = EditorViewModel(noteIdArg = null, notesRepo = repo, settingsRepo = settings)

        vm.uiState.test {
            awaitItem() // initial
            val newNote = awaitItem()
            assertEquals("", newNote.tag) // No automatic tag!

            // Selecting a tag applies it; tapping again clears it
            vm.onTagToggle("WORK")
            assertEquals("WORK", awaitItem().tag)
            vm.onTagToggle("WORK")
            assertEquals("", awaitItem().tag)

            // Inline mixed text + checklist selection toggle
            val fullText = "Notes intro\nBuy coffee\nWrite tests\nSummary"
            val start = fullText.indexOf("Buy coffee")
            val end = fullText.indexOf("Write tests") + "Write tests".length
            vm.onTitleChange("Mixed Note")
            awaitItem()
            vm.onBodyValueChange(TextFieldValue(fullText, TextRange(start, end)))
            awaitItem()
            vm.onToggleTodoForSelection()
            val toggled = awaitItem()
            assertEquals(
                "Notes intro\n[ ] Buy coffee\n[ ] Write tests\nSummary",
                toggled.bodyValue.text,
            )
            assertEquals(0, toggled.doneCount)
            assertEquals(2, toggled.totalTaskCount)

            // Tapping checkbox toggles individual line cleanly
            vm.onToggleCheckboxAtLine(1)
            val checked = awaitItem()
            assertEquals(1, checked.doneCount)
            assertEquals(2, checked.totalTaskCount)

            vm.persistIfNeeded()
            advanceUntilIdle()
            val saved = repo.getNoteById(checked.noteId)
            assertEquals("", saved?.tag)
            assertEquals(1, saved?.checklistDoneCount)
            assertEquals(2, saved?.checklistTotalCount)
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
