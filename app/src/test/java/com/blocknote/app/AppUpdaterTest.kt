package com.blocknote.app

import com.blocknote.app.update.AppUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {
    @Test
    fun comparesSemanticVersionsCorrectly() {
        assertTrue(AppUpdater.compareVersions("0.1.1", "v0.1.2") > 0)
        assertTrue(AppUpdater.compareVersions("0.1.2", "0.2.0") > 0)
        assertTrue(AppUpdater.compareVersions("0.9.9", "1.0.0") > 0)
        assertEquals(0, AppUpdater.compareVersions("0.1.2", "v0.1.2"))
        assertTrue(AppUpdater.compareVersions("0.2.0", "0.1.9") < 0)
    }

    @Test
    fun stripsMarkdownMarkupFromReleaseChangelog() {
        val raw = """
            ## What's Changed
            * **Fix:** inline `checklist` backspace by @jeessunny in [PR #12](https://github.com/jeessunny/blocknote-android/pull/12)
            - Added *Undo/Redo* and __Swipe Actions__

            **Full Changelog**: https://github.com/jeessunny/blocknote-android/compare/v0.1.3...v0.1.4
        """.trimIndent()

        val clean = AppUpdater.stripReleaseNotesMarkup(raw)
        assertFalse(clean.contains("##"))
        assertFalse(clean.contains("**"))
        assertFalse(clean.contains("__"))
        assertFalse(clean.contains("`"))
        assertFalse(clean.contains("Full Changelog"))
        assertFalse(clean.contains("https://"))
        assertTrue(clean.contains("What's Changed"))
        assertTrue(clean.contains("• Fix: inline checklist backspace by @jeessunny in PR #12"))
        assertTrue(clean.contains("• Added Undo/Redo and Swipe Actions"))
    }
}
