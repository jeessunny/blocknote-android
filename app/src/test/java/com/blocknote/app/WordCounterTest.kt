package com.blocknote.app

import com.blocknote.app.data.model.ChecklistItem
import com.blocknote.app.util.WordCounter
import org.junit.Assert.assertEquals
import org.junit.Test

class WordCounterTest {
    @Test
    fun countsPlainBodyWords() {
        assertEquals(4, WordCounter.countWords("Title", "One two three four"))
    }

    @Test
    fun fallsBackToTitleWhenBodyEmpty() {
        assertEquals(3, WordCounter.countWords("Q3 Launch Sync", "   "))
    }

    @Test
    fun excludesInlineTaskPrefixesFromWordCount() {
        assertEquals(5, WordCounter.countWords("Mixed", "Intro\n[x] Oat milk\n[ ] Sourdough bread"))
    }

    @Test
    fun countsLegacyChecklistItems() {
        val items = listOf(
            ChecklistItem(text = "Oat milk", checked = true),
            ChecklistItem(text = "Sourdough bread", checked = false),
        )
        assertEquals(4, WordCounter.countWords("Groceries", "", items))
    }

    @Test
    fun returnsZeroForEmptyNote() {
        assertEquals(0, WordCounter.countWords("", "", emptyList()))
    }
}
