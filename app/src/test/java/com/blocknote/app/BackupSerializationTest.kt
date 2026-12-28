package com.blocknote.app

import com.blocknote.app.data.model.BackupPayload
import com.blocknote.app.data.model.ChecklistItem
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.model.NoteColor
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupSerializationTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun roundTripsBackupPayloadAccurately() {
        val sample = BackupPayload(
            notes = listOf(
                Note(
                    id = "n1",
                    title = "Launch Checklist",
                    isChecklistMode = true,
                    checklist = listOf(
                        ChecklistItem("c1", "Sign APK", checked = true),
                        ChecklistItem("c2", "Push repo", checked = false),
                    ),
                    tag = "WORK",
                    color = NoteColor.MINT,
                    isPinned = true,
                    wordCount = 4,
                )
            ),
            customTags = listOf("ANDROID", "DESIGN"),
        )
        val encoded = json.encodeToString(sample)
        val decoded = json.decodeFromString<BackupPayload>(encoded)

        assertEquals(sample.notes, decoded.notes)
        assertEquals(sample.customTags, decoded.customTags)
        assertEquals(Note.normalizeTag("  #design "), "DESIGN")
        assertEquals(Note.normalizeTag("   "), "IDEAS")
    }
}
