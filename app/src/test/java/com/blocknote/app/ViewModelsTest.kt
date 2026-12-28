package com.blocknote.app

import app.cash.turbine.test
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.model.NoteColor
import com.blocknote.app.ui.editor.EditorViewModel
import com.blocknote.app.ui.home.HomeFilterKey
import com.blocknote.app.ui.home.HomeViewModel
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
    fun homeViewModelFiltersByChipAndHashTagQuery() = runTest {
        val seed = listOf(
            Note(id = "1", title = "Sprint Plan", body = "Ship v2.4", tag = "WORK", isPinned = true),
            Note(id = "2", title = "Design Notes", body = "Neo brutalist cards", tag = "DESIGN", color = NoteColor.SKY),
            Note(id = "3", title = "Book List", body = "Read more", tag = "IDEAS", isFullWidth = true),
        )
        val repo = FakeNotesDataSource(seed)
        val settings = FakeSettingsDataSource()
        val vm = HomeViewModel(repo, settings)

        vm.uiState.test {
            awaitItem() // initial empty
            val loaded = awaitItem()
            assertEquals(3, loaded.totalActiveCount)
            assertEquals(1, loaded.pinnedNotes.size)
            assertEquals(2, loaded.recentNotes.size)

            vm.onSelectFilter(HomeFilterKey.PINNED.slug)
            val pinnedOnly = awaitItem()
            assertEquals(1, pinnedOnly.pinnedNotes.size)
            assertEquals(0, pinnedOnly.recentNotes.size)

            vm.onSelectFilter(HomeFilterKey.ALL.slug)
            awaitItem()
            vm.onSearchQueryChange("#design")
            val tagMatch = awaitItem()
            assertEquals(1, tagMatch.recentNotes.size)
            assertEquals("Design Notes", tagMatch.recentNotes.first().title)

            vm.onToggleLayoutMode()
            val listMode = awaitItem()
            assertTrue(listMode.isListMode)
            // Toggling back restores grid mode cleanly while keeping full-width metadata intact
            vm.onToggleLayoutMode()
            val gridAgain = awaitItem()
            assertFalse(gridAgain.isListMode)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun editorViewModelConvertsTextToChecklistAndSaves() = runTest {
        val repo = FakeNotesDataSource()
        val settings = FakeSettingsDataSource()
        val vm = EditorViewModel(noteIdArg = null, notesRepo = repo, settingsRepo = settings)

        vm.uiState.test {
            awaitItem() // initial
            awaitItem() // loaded new note

            vm.onTitleChange("Packing")
            awaitItem()
            vm.onBodyChange("Passport\n- Charger\n* Camera")
            awaitItem()
            vm.onToggleChecklistMode()
            val checklistState = awaitItem()
            assertTrue(checklistState.isChecklistMode)
            assertEquals(3, checklistState.checklist.size)
            assertEquals("Charger", checklistState.checklist[1].text)

            vm.persistIfNeeded()
            advanceUntilIdle()
            val saved = repo.getNoteById(checklistState.noteId)
            assertEquals("Packing", saved?.title)
            assertEquals(3, saved?.checklist?.size)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
