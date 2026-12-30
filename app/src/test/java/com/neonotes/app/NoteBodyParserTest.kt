package com.neonotes.app

import com.neonotes.app.data.model.ChecklistItem
import com.neonotes.app.util.NoteBlock
import com.neonotes.app.util.NoteBodyParser
import com.neonotes.app.util.TextFormat
import com.neonotes.app.util.WordCounter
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
    fun autoContinueChecklistOnEnterAndExitOnEmpty() {
        val afterEnter = NoteBodyParser.handleSmartBodyEdit(
            oldText = "[ ] Buy milk",
            newText = "[ ] Buy milk\n",
            newSelectionStart = 13,
            newSelectionEnd = 13,
        )
        assertEquals("[ ] Buy milk\n[ ] ", afterEnter?.text)
        assertEquals(afterEnter?.text?.length, afterEnter?.selectionStart)

        // Pressing Enter on an empty task line converts it back to a plain empty line
        val afterEmptyEnter = NoteBodyParser.handleSmartBodyEdit(
            oldText = "[ ] Buy milk\n[ ] ",
            newText = "[ ] Buy milk\n[ ] \n",
            newSelectionStart = 18,
            newSelectionEnd = 18,
        )
        assertEquals("[ ] Buy milk\n", afterEmptyEnter?.text)
    }

    @Test
    fun backspaceRemovesCheckboxPrefixAtomicallyWithoutExposingBrackets() {
        // Simulates user placing cursor right before "Milk" (after "[ ] ") and hitting Backspace
        val broken = NoteBodyParser.handleSmartBodyEdit(
            oldText = "Header\n[ ] Milk",
            newText = "Header\n[ ]Milk",
            newSelectionStart = 10,
            newSelectionEnd = 10,
        )
        assertEquals("Header\nMilk", broken?.text)
        assertEquals(7, broken?.selectionStart)

        // Same for checked task line "[x] Done" -> "[x]Done"
        val brokenChecked = NoteBodyParser.handleSmartBodyEdit(
            oldText = "[x] Done",
            newText = "[x]Done",
            newSelectionStart = 3,
            newSelectionEnd = 3,
        )
        assertEquals("Done", brokenChecked?.text)
        assertEquals(0, brokenChecked?.selectionStart)

        // Empty task line "[ ] " -> "[ ]"
        val brokenEmpty = NoteBodyParser.handleSmartBodyEdit(
            oldText = "[ ] ",
            newText = "[ ]",
            newSelectionStart = 3,
            newSelectionEnd = 3,
        )
        assertEquals("", brokenEmpty?.text)
    }

    @Test
    fun mergesLegacyChecklistWithoutLosingText() {
        val merged = NoteBodyParser.mergeLegacyChecklist(
            "Notes header",
            listOf(ChecklistItem("1", "Oat milk", true), ChecklistItem("2", "Bread", false)),
        )
        assertEquals("Notes header\n[x] Oat milk\n[ ] Bread", merged)
    }

    @Test
    fun stripsFormattingAndCheckboxesForPlainCopy() {
        val mixed = "Title\n**Bold** and *italic* and __underlined__\n[ ] Buy milk\n[x] Done task"
        assertEquals(
            "Title\nBold and italic and underlined\nBuy milk\nDone task",
            NoteBodyParser.toPlainCopyText(mixed),
        )
        // Partial selections with dangling markers
        assertEquals("hello", NoteBodyParser.toPlainCopyText("**hello"))
        assertEquals("world", NoteBodyParser.toPlainCopyText("world**"))
        assertEquals("ital", NoteBodyParser.toPlainCopyText("*ital"))
        assertEquals("ic", NoteBodyParser.toPlainCopyText("ic*"))
        assertEquals("under", NoteBodyParser.toPlainCopyText("__under"))
        // Preserves literal math and snake_case
        assertEquals("2 * 3 = 6 and my_var", NoteBodyParser.toPlainCopyText("2 * 3 = 6 and my_var"))
    }
}
