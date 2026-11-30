package com.example.speedo.ui

import com.example.speedo.GpsReading
import com.example.speedo.SpeedUnit
import java.util.Locale

/** Speed with two decimals, or "--" when there is no GPS fix. */
internal fun formatSpeed(mps: Double?, unit: SpeedUnit): String =
    mps?.let { formatTwoDecimals(unit.convertSpeed(it)) } ?: "--"

/** Distance with two decimals in the unit the user picked. */
internal fun formatDistance(meters: Double, unit: SpeedUnit): String =
    formatTwoDecimals(unit.convertDistance(meters))

/** Elapsed time as hh:mm:ss. */
internal fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
}

/** Local clock time of a reading, as hh:mm:ss, from epoch milliseconds. */
internal fun formatClock(epochMs: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String =
    java.time.Instant.ofEpochMilli(epochMs).atZone(zone).toLocalTime()
        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US))

/** One-line summary of the last GPS reading, for the diagnostics panel. */
internal fun formatReading(reading: GpsReading?): String {
    if (reading == null) return "No reading yet"
    val speed = reading.reportedMps
        ?.let { String.format(Locale.US, "%.2f m/s", it) }
        ?: "none reported"
    val accuracy = reading.accuracyM
        ?.let { String.format(Locale.US, "%.1f m", it) }
        ?: "unknown"
    return "Speed $speed, accuracy $accuracy"
}

private fun formatTwoDecimals(value: Double): String = String.format(Locale.US, "%.2f", value)
