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
    fun extractsLegacyMarkdownIntoPlainTextAndSpans() {
        val legacy = "A **bold**, *italic*, and __underlined__ note."
        val rich = NoteBodyParser.extractPlainTextAndSpans(legacy)
        assertEquals("A bold, italic, and underlined note.", rich.text)
        assertFalse(rich.text.contains("*"))
        assertFalse(rich.text.contains("__"))
        assertEquals(3, rich.spans.size)

        val bold = rich.spans.first { it.format == TextFormat.BOLD }
        assertEquals("bold", rich.text.substring(bold.start, bold.end))
        val italic = rich.spans.first { it.format == TextFormat.ITALIC }
        assertEquals("italic", rich.text.substring(italic.start, italic.end))
        val underline = rich.spans.first { it.format == TextFormat.UNDERLINE }
        assertEquals("underlined", rich.text.substring(underline.start, underline.end))

        val rendered = NoteBodyParser.buildStyledText(rich.text, rich.spans)
        assertEquals(rich.text, rendered.text)
        assertEquals(3, rendered.spanStyles.size)
    }

    @Test
    fun togglesStyleSpansAndNeverMutatesPlainText() {
        val base = "Hello world"
        val wStart = base.indexOf("world")
        val wEnd = wStart + 5

        val bold = NoteBodyParser.toggleStyleSpan(emptyList(), base.length, wStart, wEnd, TextFormat.BOLD)
        assertEquals(1, bold.size)
        assertEquals(wStart, bold[0].start)
        assertEquals(wEnd, bold[0].end)

        // Toggle partial inside existing span -> splits cleanly without any marker leaks
        val split = NoteBodyParser.toggleStyleSpan(bold, base.length, wStart + 1, wEnd - 1, TextFormat.BOLD)
        assertEquals(2, split.size)
        assertEquals("w", base.substring(split[0].start, split[0].end))
        assertEquals("d", base.substring(split[1].start, split[1].end))

        // Merge across entire line -> single span
        val merged = NoteBodyParser.toggleStyleSpan(split, base.length, 0, base.length, TextFormat.BOLD)
        assertEquals(1, merged.size)
        assertEquals(0, merged[0].start)
        assertEquals(base.length, merged[0].end)

        // Collapsed cursor inside span -> removes span
        val cleared = NoteBodyParser.toggleStyleSpan(merged, base.length, 4, 4, TextFormat.BOLD)
        assertTrue(cleared.isEmpty())
    }

    @Test
    fun backspaceCharByCharShrinksAndDropsSpansWithZeroStars() {
        var text = "Hi"
        var spans = NoteBodyParser.toggleStyleSpan(emptyList(), text.length, 0, 2, TextFormat.BOLD)
        assertEquals(1, spans.size)

        // Backspace 'i' -> "H" (span shrinks to 0..1, zero stars)
        spans = NoteBodyParser.adjustStyleSpansForEdit(spans, text, "H")
        text = "H"
        assertFalse(text.contains("*"))
        assertEquals(1, spans.size)
        assertEquals(0, spans[0].start)
        assertEquals(1, spans[0].end)

        // Backspace 'H' -> "" (span dropped cleanly, zero stars)
        spans = NoteBodyParser.adjustStyleSpansForEdit(spans, text, "")
        text = ""
        assertEquals("", text)
        assertTrue(spans.isEmpty())
    }

    @Test
    fun insertAndActiveFormatsRespectPendingAndSuppressedFormats() {
        val text = "Hi"
        val afterInsert = NoteBodyParser.adjustStyleSpansForEdit(
            spans = emptyList(),
            oldText = "",
            newText = text,
            pendingFormats = setOf(TextFormat.BOLD),
        )
        assertEquals(1, afterInsert.size)
        assertTrue(
            TextFormat.BOLD in NoteBodyParser.activeFormatsForSpans(
                spans = afterInsert,
                selectionStart = 2,
                selectionEnd = 2,
            )
        )
        assertFalse(
            TextFormat.BOLD in NoteBodyParser.activeFormatsForSpans(
                spans = afterInsert,
                selectionStart = 2,
                selectionEnd = 2,
                suppressedFormats = setOf(TextFormat.BOLD),
            )
        )

        // Typing inside existing bold span expands it
        val expanded = NoteBodyParser.adjustStyleSpansForEdit(afterInsert, "Hi", "Hxi")
        assertEquals(0, expanded[0].start)
        assertEquals(3, expanded[0].end)

        // STT paste replacing middle of text shifts trailing span cleanly
        val trailing = NoteBodyParser.toggleStyleSpan(emptyList(), "a b".length, 2, 3, TextFormat.ITALIC)
        val afterStt = NoteBodyParser.adjustStyleSpansForEdit(trailing, "a b", "alpha b")
        assertEquals(6, afterStt[0].start)
        assertEquals(7, afterStt[0].end)
    }

    @Test
    fun stripsMarkersInPreviewAndWordCount() {
        val formatted = "A **bold**, *italic*, and __underlined__ note."
        assertEquals("A bold, italic, and underlined note.", NoteBodyParser.stripFormatMarkers(formatted))
        assertEquals("A bold, italic, and underlined note.", NoteBodyParser.buildFormattedPreview(formatted).text)
        assertEquals(6, WordCounter.countWords("Title", formatted))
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
