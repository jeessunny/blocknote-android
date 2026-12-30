package com.neonotes.app.data.local

import com.neonotes.app.data.model.Note
import com.neonotes.app.data.model.NoteColor
import com.neonotes.app.util.NoteBodyParser
import com.neonotes.app.util.WordCounter

object SeedData {
    val DEFAULT_TAGS = listOf("WORK", "LIST", "IDEAS")

    /**
     * Single welcome guide note seeded on first launch (Archive and Trash start empty).
     * Stored as pure plain text + StyleSpans (zero markdown stars).
     */
    fun buildInitialNotes(now: Long = System.currentTimeMillis()): List<Note> {
        val rawBody = buildString {
            appendLine("Tap the **orange icon** at the top left to open the sidebar for Archive, Trash, and Settings.")
            appendLine("Use the top-right buttons to switch between **List / Grid** view and **Sort** by Recently Updated, Newest Created, or Custom.")
            appendLine()
            appendLine("**Gestures on Home:**")
            appendLine("• **Press and hold** (~1s) any note to open the multi-select bar (Select All, Pin, Archive, Trash)")
            appendLine("• **Hold and drag to rearrange** notes in both List and Grid layouts — dragging near the top or bottom edge auto-scrolls the screen")
            appendLine("• **Swipe right** on any note to Archive, or **swipe left** to move it to Trash (with Undo)")
            appendLine()
            appendLine("**Editor & Formatting:**")
            appendLine("• Format body text using **bold**, *italic*, and __underline__ from the bottom toolbar (headings stay clean automatically)")
            appendLine("• Use **Undo / Redo** in the top bar while editing")
            appendLine("• Mix normal text and checklists by selecting lines and tapping the checklist icon; press Enter to auto-continue, or Backspace after a box to clear it")
            appendLine()
            appendLine("[x] Open this welcome guide")
            appendLine("[ ] Try holding a note to select or dragging it to rearrange")
            appendLine("[ ] Create a new note — it picks a fresh random color and resizes automatically")
            appendLine()
            appendLine("**Settings & Extras:**")
            appendLine("• Search notes by keyword or filter with tag chips (new notes start untagged)")
            appendLine("• Add or delete any tag (including defaults) in Settings")
            appendLine("• Copy formatted text cleanly — pure plain text with zero stars or brackets")
            appendLine("• Customize Haptic Feedback and vibration strength (Light, Medium, Strong) in Settings")
            appendLine("• Switch Light / Dark theme and enable 30-day Trash auto-purge")
            appendLine("• Export or import offline JSON backups")
            append("• Check for app updates directly from GitHub Releases in Settings")
        }
        val rich = NoteBodyParser.extractPlainTextAndSpans(rawBody)
        val title = "Welcome to Neonotes"
        return listOf(
            Note(
                id = "welcome-guide-note",
                title = title,
                body = rich.text,
                styleSpans = rich.spans,
                tag = "",
                color = NoteColor.BUTTER,
                isPinned = true,
                wordCount = WordCounter.countWords(title, rich.text),
                createdAt = now,
                updatedAt = now,
            ),
        )
    }
}
