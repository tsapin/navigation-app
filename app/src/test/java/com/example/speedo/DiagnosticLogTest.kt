package com.example.speedo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class DiagnosticLogTest {
    private val t = LocalTime.of(12, 1, 5, 123_000_000)

    @Test
    fun keepsOnlyTheMostRecentLines() {
        val log = DiagnosticLog(capacity = 3)
        listOf("a", "b", "c", "d", "e").forEach { log.add(it) }
        assertEquals(3, log.size())
        assertEquals("c\nd\ne", log.dump())
    }

    @Test
    fun readingLineShowsWhatThePhoneSentAndWhatIsShown() {
        val line = DiagnosticLog.readingLine(
            reportedMps = 1.4, accuracyM = 4.8f, shownMps = 1.4, zeroStreak = 0, now = t,
        )
        assertEquals("12:01:05.123 reading reported=1.40 accuracy=4.8 shown=1.40 zeros=0", line)
    }

    @Test
    fun missingValuesAreMarkedAsNone() {
        val line = DiagnosticLog.readingLine(
            reportedMps = null, accuracyM = null, shownMps = null, zeroStreak = 2, now = t,
        )
        assertEquals("12:01:05.123 reading reported=none accuracy=none shown=-- zeros=2", line)
    }

    @Test
    fun eventLineIsTimestamped() {
        assertEquals("12:01:05.123 event GPS stopped", DiagnosticLog.eventLine("GPS stopped", now = t))
    }

    @Test
    fun logNeverContainsCoordinates() {
        val log = DiagnosticLog()
        log.add(DiagnosticLog.readingLine(1.4, 4.8f, 1.4, 0, now = t))
        log.add(DiagnosticLog.eventLine("GPS started, location on=true", now = t))
        assertFalse(log.dump().contains("lat", ignoreCase = true))
        assertFalse(log.dump().contains("lon", ignoreCase = true))
        assertTrue(log.dump().isNotEmpty())
    }
}
