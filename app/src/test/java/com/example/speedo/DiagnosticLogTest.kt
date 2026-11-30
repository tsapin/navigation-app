package com.example.speedo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class DiagnosticLogTest {
    private val t = LocalTime.of(12, 1, 5, 123_000_000)

    private fun entry(
        reported: Double? = 1.4,
        sd: Float? = 0.3f,
        acc: Float? = 4.8f,
        gap: Long? = 1000L,
        note: String = "counted",
        added: Double = 1.4,
        shown: Double? = 1.4,
        zeros: Int = 0,
        trip: Double = 12.34,
    ) = DiagnosticLog.ReadingEntry(reported, sd, acc, gap, note, added, shown, zeros, trip)

    @Test
    fun keepsOnlyTheMostRecentLines() {
        val log = DiagnosticLog(capacity = 3)
        listOf("a", "b", "c", "d", "e").forEach { log.add(it) }
        assertEquals(3, log.size())
        assertEquals("c\nd\ne", log.dump())
    }

    @Test
    fun readingLineShowsEverythingAboutTheReading() {
        assertEquals(
            "12:01:05.123 reading speed=1.40 m/s sd=0.30 acc=4.8 m gap=1000 ms note=counted " +
                "added=1.40 m shown=1.40 zeros=0 trip=12.34 m",
            DiagnosticLog.readingLine(entry(), now = t),
        )
    }

    @Test
    fun missingValuesAreMarkedAsNone() {
        assertEquals(
            "12:01:05.123 reading speed=none m/s sd=none acc=none m gap=none note=first " +
                "added=0.00 m shown=-- zeros=2 trip=0.00 m",
            DiagnosticLog.readingLine(
                entry(reported = null, sd = null, acc = null, gap = null, note = "first",
                    added = 0.0, shown = null, zeros = 2, trip = 0.0),
                now = t,
            ),
        )
    }

    @Test
    fun skippedReadingsSayWhy() {
        val line = DiagnosticLog.readingLine(entry(note = "jump", added = 0.0), now = t)
        assertTrue(line.contains("note=jump"))
        assertTrue(line.contains("added=0.00 m"))
    }

    @Test
    fun eventLineIsTimestamped() {
        assertEquals("12:01:05.123 event GPS stopped", DiagnosticLog.eventLine("GPS stopped", now = t))
    }

    @Test
    fun logNeverContainsCoordinates() {
        val log = DiagnosticLog()
        log.add(DiagnosticLog.readingLine(entry(), now = t))
        log.add(DiagnosticLog.eventLine("GPS started, interval=1000 ms, location on=true", now = t))
        assertFalse(log.dump().contains("lat", ignoreCase = true))
        assertFalse(log.dump().contains("lon", ignoreCase = true))
        assertTrue(log.dump().isNotEmpty())
    }
}
