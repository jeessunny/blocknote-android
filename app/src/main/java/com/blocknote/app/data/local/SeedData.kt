package com.blocknote.app.data.local

import com.blocknote.app.data.model.ChecklistItem
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.model.NoteColor
import com.blocknote.app.util.WordCounter

object SeedData {
    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR

    /**
     * Exact seed notes matching screen.png & code.html:
     * 6 active Home notes (2 pinned + 4 recent), 4 Archive notes, 3 Trash notes.
     */
    fun buildInitialNotes(now: Long = System.currentTimeMillis()): List<Note> = listOf(
        // --- Pinned (2) ---
        Note(
            id = "seed-q3-launch-sync",
            title = "Q3 Launch Sync",
            body = "Finalize offline sync spec before Thursday sprint review.",
            tag = "WORK",
            color = NoteColor.BUTTER,
            isPinned = true,
            wordCount = WordCounter.countWords(
                "Q3 Launch Sync",
                "Finalize offline sync spec before Thursday sprint review."
            ),
            createdAt = now - 2 * DAY,
            updatedAt = now - 10 * MINUTE,
        ),
        Note(
            id = "seed-grocery-run",
            title = "Grocery Run",
            isChecklistMode = true,
            checklist = listOf(
                ChecklistItem("g1", "Oat milk", checked = true),
                ChecklistItem("g2", "Sourdough", checked = false),
                ChecklistItem("g3", "Whole coffee beans", checked = true),
                ChecklistItem("g4", "Avocados", checked = false),
                ChecklistItem("g5", "Cherry tomatoes", checked = false),
            ),
            tag = "LIST",
            color = NoteColor.MINT,
            isPinned = true,
            wordCount = 9,
            createdAt = now - DAY,
            updatedAt = now - HOUR,
        ),
        // --- Recent (4) ---
        Note(
            id = "seed-book-quotes",
            title = "Book Quotes: Design & Craft",
            body = "Good tools disappear into the hand until you need precision. Simplicity is about subtracting the obvious and adding the meaningful.",
            tag = "IDEAS",
            color = NoteColor.WHITE,
            isFullWidth = true,
            wordCount = 420,
            createdAt = now - 5 * DAY,
            updatedAt = now - DAY - 2 * HOUR,
        ),
        Note(
            id = "seed-podcast-topics",
            title = "Podcast Topics",
            body = "1. Indie hardware revival. 2. Why tactile UI is back.",
            tag = "IDEAS",
            color = NoteColor.CORAL,
            wordCount = WordCounter.countWords(
                "Podcast Topics",
                "1. Indie hardware revival. 2. Why tactile UI is back."
            ),
            createdAt = now - 4 * DAY,
            updatedAt = now - 3 * DAY,
        ),
        Note(
            id = "seed-design-critique",
            title = "Design Critique",
            body = "Tighten card padding on 390px viewports and verify tag contrast.",
            tag = "WORK",
            color = NoteColor.SKY,
            wordCount = WordCounter.countWords(
                "Design Critique",
                "Tighten card padding on 390px viewports and verify tag contrast."
            ),
            createdAt = now - 5 * DAY,
            updatedAt = now - 4 * DAY,
        ),
        Note(
            id = "seed-morning-routine",
            title = "Morning Routine Checklist",
            isChecklistMode = true,
            checklist = listOf(
                ChecklistItem("m1", "20 min outdoor walk", checked = true),
                ChecklistItem("m2", "Espresso + 3-bullet daily journal", checked = false),
            ),
            tag = "LIST",
            color = NoteColor.WHITE,
            isFullWidth = true,
            wordCount = 9,
            createdAt = now - 7 * DAY,
            updatedAt = now - 6 * DAY,
        ),
        // --- Archive (4) ---
        Note(
            id = "seed-arch-1",
            title = "V2.3 Release Retrospective",
            body = "Cold start dropped by 240ms after bundling static fonts. Next cycle: tighten empty states.",
            tag = "WORK",
            color = NoteColor.SKY,
            isArchived = true,
            wordCount = 15,
            createdAt = now - 16 * DAY,
            updatedAt = now - 12 * DAY,
        ),
        Note(
            id = "seed-arch-2",
            title = "Kyoto Packing List",
            isChecklistMode = true,
            checklist = listOf(
                ChecklistItem("k1", "JR Pass voucher", checked = true),
                ChecklistItem("k2", "Compact rain shell", checked = true),
                ChecklistItem("k3", "Film camera + 400 ISO rolls", checked = true),
            ),
            tag = "LIST",
            color = NoteColor.MINT,
            isArchived = true,
            wordCount = 11,
            createdAt = now - 25 * DAY,
            updatedAt = now - 18 * DAY,
        ),
        Note(
            id = "seed-arch-3",
            title = "Typography Pairing Notes",
            body = "Red Hat Display 800 anchors headers; Source Code Pro keeps metadata tabular and sharp.",
            tag = "IDEAS",
            color = NoteColor.BUTTER,
            isArchived = true,
            wordCount = 15,
            createdAt = now - 30 * DAY,
            updatedAt = now - 22 * DAY,
        ),
        Note(
            id = "seed-arch-4",
            title = "Apartment Lease Summary",
            body = "Renewal window opens 60 days prior. Security deposit receipt saved in local folder.",
            tag = "WORK",
            color = NoteColor.WHITE,
            isArchived = true,
            wordCount = 13,
            createdAt = now - 40 * DAY,
            updatedAt = now - 35 * DAY,
        ),
        // --- Trash (3) ---
        Note(
            id = "seed-trash-1",
            title = "Old Scratchpad",
            body = "Temporary draft for homepage headline variations — superseded by final copy.",
            tag = "IDEAS",
            color = NoteColor.CORAL,
            isTrashed = true,
            wordCount = 11,
            createdAt = now - 14 * DAY,
            updatedAt = now - 3 * DAY,
            trashedAt = now - 2 * DAY,
        ),
        Note(
            id = "seed-trash-2",
            title = "Duplicate Meeting Notes",
            body = "Merged action items into Q3 Launch Sync.",
            tag = "WORK",
            color = NoteColor.WHITE,
            isTrashed = true,
            wordCount = 7,
            createdAt = now - 10 * DAY,
            updatedAt = now - 5 * DAY,
            trashedAt = now - 4 * DAY,
        ),
        Note(
            id = "seed-trash-3",
            title = "Weekend Errands (Old)",
            isChecklistMode = true,
            checklist = listOf(
                ChecklistItem("e1", "Drop off dry cleaning", checked = true),
                ChecklistItem("e2", "Return library books", checked = true),
            ),
            tag = "LIST",
            color = NoteColor.BUTTER,
            isTrashed = true,
            wordCount = 7,
            createdAt = now - 18 * DAY,
            updatedAt = now - 9 * DAY,
            trashedAt = now - 7 * DAY,
        ),
    )
}
