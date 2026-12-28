package com.blocknote.app

import com.blocknote.app.data.model.ChecklistItem
import com.blocknote.app.util.NoteBlock
import com.blocknote.app.util.NoteBodyParser
import com.blocknote.app.util.TextFormat
import com.blocknote.app.util.WordCounter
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
    fun togglesBoldItalicAndUnderlineFormatting() {
        val base = "Hello world"
        val wStart = base.indexOf("world")
        val wEnd = wStart + 5

        val bold = NoteBodyParser.toggleFormatForSelection(base, wStart, wEnd, TextFormat.BOLD)
        assertEquals("Hello **world**", bold.text)
        val unbold = NoteBodyParser.toggleFormatForSelection(bold.text, bold.selectionStart, bold.selectionEnd, TextFormat.BOLD)
        assertEquals(base, unbold.text)

        val italic = NoteBodyParser.toggleFormatForSelection(base, wStart, wEnd, TextFormat.ITALIC)
        assertEquals("Hello *world*", italic.text)
        val unitalic = NoteBodyParser.toggleFormatForSelection(italic.text, italic.selectionStart, italic.selectionEnd, TextFormat.ITALIC)
        assertEquals(base, unitalic.text)

        val underline = NoteBodyParser.toggleFormatForSelection(base, wStart, wEnd, TextFormat.UNDERLINE)
        assertEquals("Hello __world__", underline.text)
        val ununderline = NoteBodyParser.toggleFormatForSelection(underline.text, underline.selectionStart, underline.selectionEnd, TextFormat.UNDERLINE)
        assertEquals(base, ununderline.text)
    }

    @Test
    fun stripsMarkersInPreviewAndWordCount() {
        val formatted = "A **bold**, *italic*, and __underlined__ note."
        assertEquals("A bold, italic, and underlined note.", NoteBodyParser.stripFormatMarkers(formatted))
        assertEquals("A bold, italic, and underlined note.", NoteBodyParser.buildFormattedPreview(formatted).text)
        assertEquals(6, WordCounter.countWords("Title", formatted))
    }

    @Test
    fun boldOnBoldAndPartialOverlapNeverLeakMarkers() {
        val boldText = "Hello **world**"
        // 1. Cursor inside already-bold word -> unwraps cleanly
        val unwrappedCursor = NoteBodyParser.toggleFormatForSelection(boldText, 10, 10, TextFormat.BOLD)
        assertEquals("Hello world", unwrappedCursor.text)

        // 2. Partial selection inside already-bold word -> unwraps cleanly (no **** or broken markers!)
        val unwrappedPartial = NoteBodyParser.toggleFormatForSelection(boldText, 9, 12, TextFormat.BOLD)
        assertEquals("Hello world", unwrappedPartial.text)

        // 3. Selecting across plain + already-bold text -> merges into a single clean bold span
        val merged = NoteBodyParser.toggleFormatForSelection(boldText, 0, boldText.length, TextFormat.BOLD)
        assertEquals("**Hello world**", merged.text)
        assertTrue(TextFormat.BOLD in NoteBodyParser.activeFormatsAt(merged.text, 4, 4))

        // 4. Tapping bold again on the merged span -> completely plain text
        val plainAgain = NoteBodyParser.toggleFormatForSelection(merged.text, merged.selectionStart, merged.selectionEnd, TextFormat.BOLD)
        assertEquals("Hello world", plainAgain.text)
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
