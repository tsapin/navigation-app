package com.example.speedo.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsReportTest {
    @Test
    fun reportHasHeaderAndLog() {
        val report = diagnosticsReport("12:00:00.000 reading reported=1.40", "1.0")
        assertTrue(report.contains("Speedometer diagnostics"))
        assertTrue(report.contains("App version: 1.0"))
        assertTrue(report.contains("12:00:00.000 reading reported=1.40"))
        assertTrue(report.contains("No positions are included."))
    }

    @Test
    fun emptyLogSaysSo() {
        assertTrue(diagnosticsReport("", "1.0").endsWith("(no readings yet)"))
    }

    @Test
    fun reportNeverContainsCoordinateWords() {
        val report = diagnosticsReport("12:00:00.000 reading reported=1.40", "1.0")
        assertFalse(report.contains("lat", ignoreCase = true))
        assertFalse(report.contains("lon", ignoreCase = true))
    }
}
