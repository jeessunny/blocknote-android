package com.blocknote.app

import com.blocknote.app.util.TimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class TimeFormatterTest {
    private val min = 60_000L
    private val hour = 60 * min

    @Test
    fun formatsJustNowAndMinutes() {
        val now = fixedTimestamp(2026, Calendar.DECEMBER, 28, 12, 0)
        assertEquals("Just now", TimeFormatter.formatRelative(now - 20_000L, now))
        assertEquals("10m ago", TimeFormatter.formatRelative(now - 10 * min, now))
    }

    @Test
    fun formatsSameDayHours() {
        val now = fixedTimestamp(2026, Calendar.DECEMBER, 28, 12, 0)
        assertEquals("3h ago", TimeFormatter.formatRelative(now - 3 * hour, now))
    }

    @Test
    fun formatsYesterday() {
        val now = fixedTimestamp(2026, Calendar.DECEMBER, 28, 12, 0)
        val yesterday = fixedTimestamp(2026, Calendar.DECEMBER, 27, 9, 0)
        assertEquals("Yesterday", TimeFormatter.formatRelative(yesterday, now))
    }

    @Test
    fun formatsOlderDateInSameYear() {
        val now = fixedTimestamp(2026, Calendar.DECEMBER, 28, 12, 0)
        val dec22 = fixedTimestamp(2026, Calendar.DECEMBER, 22, 10, 0)
        val formatted = TimeFormatter.formatRelative(dec22, now)
        assertTrue("Expected date containing 22, got '$formatted'", formatted.contains("22"))
    }

    private fun fixedTimestamp(year: Int, month: Int, day: Int, h: Int, m: Int): Long =
        Calendar.getInstance().apply {
            set(year, month, day, h, m, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
