package com.blocknote.app.data.local

import com.blocknote.app.data.model.Note
import com.blocknote.app.data.model.NoteColor
import com.blocknote.app.util.WordCounter

object SeedData {
    val DEFAULT_TAGS = listOf("WORK", "LIST", "IDEAS")

    /**
     * Single welcome guide note seeded on first launch (Archive and Trash start empty).
     */
    fun buildInitialNotes(now: Long = System.currentTimeMillis()): List<Note> {
        val body = buildString {
            appendLine("Tap the orange icon at the top left to open the sidebar for Archive and Trash.")
            appendLine()
            appendLine("Mix normal text and to-do items in the same note:")
            appendLine("Select any line (or place your cursor on it) and tap the checklist icon at the bottom bar.")
            appendLine()
            appendLine("[x] Open this welcome guide")
            appendLine("[ ] Select this line and tap the checklist icon to turn it back to text")
            appendLine("[ ] Tap the square width icon next to it to switch half vs full-width card on Home")
            appendLine()
            appendLine("Tips:")
            appendLine("• Assign any tag in the editor (or leave a note untagged)")
            appendLine("• Search notes or type #tag in the search bar")
            appendLine("• Manage or delete any tag in Settings (top-right gear icon)")
            append("• Export or import JSON backups offline from Settings")
        }
        val title = "Welcome to BLOCKNOTE"
        return listOf(
            Note(
                id = "welcome-guide-note",
                title = title,
                body = body,
                tag = "",
                color = NoteColor.BUTTER,
                isPinned = true,
                isFullWidth = true,
                wordCount = WordCounter.countWords(title, body),
                createdAt = now,
                updatedAt = now,
            ),
        )
    }
}
