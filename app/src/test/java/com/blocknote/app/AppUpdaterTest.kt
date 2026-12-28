package com.blocknote.app

import com.blocknote.app.update.AppUpdater
import org.junit.Assert.assertEquals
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
}
