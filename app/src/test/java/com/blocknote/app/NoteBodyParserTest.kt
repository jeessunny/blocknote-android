package com.blocknote.app

import com.blocknote.app.data.model.ChecklistItem
import com.blocknote.app.util.NoteBlock
import com.blocknote.app.util.NoteBodyParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteBodyParserTest {
    @Test
    fun togglesOnlySelectedLinesToTasksAndPreservesPlainText() {
        val body = "Intro paragraph\nBuy milk\nCall Alex\nClosing thought"
        val start = body.indexOf("Buy milk")
        val end = body.indexOf("Call Alex") + "Call Alex".length

        val converted = NoteBodyParser.toggleTaskLinesForSelection(body, start, end)
        assertEquals(
            "Intro paragraph\n[ ] Buy milk\n[ ] Call Alex\nClosing thought",
            converted.text,
        )

        // Toggling the same selection again turns only those lines back to plain text
        val reverted = NoteBodyParser.toggleTaskLinesForSelection(
            converted.text,
            converted.selectionStart,
            converted.selectionEnd,
        )
        assertEquals(body, reverted.text)
    }

    @Test
    fun togglesSingleEmptyLineToTask() {
        val res = NoteBodyParser.toggleTaskLinesForSelection("Hello\n", 6, 6)
        assertEquals("Hello\n[ ] ", res.text)
        assertEquals(res.text.length, res.selectionStart)
    }

    @Test
    fun togglesCheckboxStateOnSpecificLine() {
        val body = "Header\n[ ] First\n[x] Second"
        val after = NoteBodyParser.toggleCheckboxAtLine(body, 1)
        assertEquals("Header\n[x] First\n[x] Second", after)
        val afterSecond = NoteBodyParser.toggleCheckboxAtLine(after, 2)
        assertEquals("Header\n[x] First\n[ ] Second", afterSecond)
    }

    @Test
    fun parsesMixedBlocksAndCountsTasks() {
        val body = "Summary\n[x] Done item\n[ ] Pending item\nFooter"
        val blocks = NoteBodyParser.parseBlocks(body)
        assertEquals(4, blocks.size)
        assertTrue(blocks[0] is NoteBlock.TextLine)
        assertTrue((blocks[1] as NoteBlock.TaskLine).checked)
        assertFalse((blocks[2] as NoteBlock.TaskLine).checked)
        assertEquals(1 to 2, NoteBodyParser.countTasks(body))
    }

    @Test
    fun mergesLegacyChecklistWithoutLosingText() {
        val merged = NoteBodyParser.mergeLegacyChecklist(
            "Notes header",
            listOf(ChecklistItem("1", "Oat milk", true), ChecklistItem("2", "Bread", false)),
        )
        assertEquals("Notes header\n[x] Oat milk\n[ ] Bread", merged)
    }
}
