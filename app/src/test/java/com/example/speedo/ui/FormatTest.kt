package com.example.speedo.ui

import com.example.speedo.SpeedUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test
    fun missingSpeedShowsDashes() {
        assertEquals("--", formatSpeed(null, SpeedUnit.KMH))
        assertEquals("--", formatSpeed(null, SpeedUnit.MPH))
        assertEquals("--", formatSpeed(null, SpeedUnit.KNOTS))
    }

    @Test
    fun speedHasTwoDecimalsInEachUnit() {
        assertEquals("47.30", formatSpeed(13.14, SpeedUnit.KMH))
        assertEquals("29.39", formatSpeed(13.14, SpeedUnit.MPH))
        assertEquals("25.54", formatSpeed(13.14, SpeedUnit.KNOTS))
    }

    @Test
    fun zeroSpeedShowsZeroNotDashes() {
        assertEquals("0.00", formatSpeed(0.0, SpeedUnit.KMH))
    }

    @Test
    fun distanceUsesTheUnitsOwnLength() {
        assertEquals("1.00", formatDistance(1000.0, SpeedUnit.KMH))
        assertEquals("1.00", formatDistance(1609.344, SpeedUnit.MPH))
        assertEquals("1.00", formatDistance(1852.0, SpeedUnit.KNOTS))
    }

    @Test
    fun readingSummaryShowsRawValuesAndNoPosition() {
        assertEquals("No reading yet", formatReading(null))
        assertEquals(
            "Speed 0.00 m/s, accuracy 4.8 m",
            formatReading(com.example.speedo.GpsReading(0.0, 4.8f)),
        )
        assertEquals(
            "Speed none reported, accuracy unknown",
            formatReading(com.example.speedo.GpsReading(null, null)),
        )
    }

    @Test
    fun clockShowsHoursMinutesSecondsInTheGivenZone() {
        val utc = java.time.ZoneId.of("UTC")
        assertEquals("12:04:33", formatClock(java.time.Instant.parse("2026-11-30T12:04:33Z").toEpochMilli(), utc))
        assertEquals("00:00:01", formatClock(1_000L, utc))
    }

    @Test
    fun clockAtMidnightAndLastSecondOfDay() {
        val utc = java.time.ZoneId.of("UTC")
        assertEquals("00:00:00", formatClock(0L, utc))
        assertEquals("23:59:59", formatClock(86_399_000L, utc))
    }

    @Test
    fun durationIsHoursMinutesSeconds() {
        assertEquals("00:00:00", formatDuration(0L))
        assertEquals("00:00:59", formatDuration(59_999L))
        assertEquals("01:02:03", formatDuration(3_723_000L))
        assertEquals("100:00:00", formatDuration(360_000_000L))
    }
}
