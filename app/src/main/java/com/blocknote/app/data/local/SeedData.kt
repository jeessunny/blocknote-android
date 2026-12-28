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
            appendLine("Tap the **orange icon** at the top left to open the sidebar for Archive, Trash, and Settings.")
            appendLine("Use the **Sort** button at the top right to sort by updated date, created date, or A–Z.")
            appendLine()
            appendLine("Format text right inside any note: **bold**, *italic*, and __underline__ using the bottom toolbar.")
            appendLine("Mix normal text and to-do items by selecting any line and tapping the checklist icon.")
            appendLine()
            appendLine("[x] Open this welcome guide")
            appendLine("[ ] **Long-press** any card on Home for quick Pin, Color, Archive, or Trash actions")
            appendLine("[ ] Create a new note — it picks a fresh random color automatically")
            appendLine()
            appendLine("Tips:")
            appendLine("• Cards resize between half-width and full-width automatically based on note length")
            appendLine("• Assign any tag in the editor (or leave a note untagged)")
            appendLine("• Manage tags, theme, and 30-day Trash auto-purge in Settings")
            append("• Export or import offline JSON backups from Settings")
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
                wordCount = WordCounter.countWords(title, body),
                createdAt = now,
                updatedAt = now,
            ),
        )
    }
}
