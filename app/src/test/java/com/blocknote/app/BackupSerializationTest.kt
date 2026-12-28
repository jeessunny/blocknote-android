package com.blocknote.app

import com.blocknote.app.data.model.BackupPayload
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
    fun roundTripsBackupPayloadAndAllowsEmptyTag() {
        val sample = BackupPayload(
            notes = listOf(
                Note(
                    id = "n1",
                    title = "Mixed Note",
                    body = "Context\n[x] Sign APK\n[ ] Push repo",
                    tag = "",
                    color = NoteColor.MINT,
                    isPinned = true,
                    wordCount = 5,
                )
            ),
            customTags = listOf("WORK", "DESIGN"),
        )
        val encoded = json.encodeToString(sample)
        val decoded = json.decodeFromString<BackupPayload>(encoded)

        assertEquals(sample.notes, decoded.notes)
        assertEquals(sample.customTags, decoded.customTags)
        assertEquals("DESIGN", Note.normalizeTag("  #design "))
        assertEquals("", Note.normalizeTag("   "))
    }
}
