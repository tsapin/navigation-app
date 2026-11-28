package com.example.speedo.ui

import com.example.speedo.SpeedUnit
import java.util.Locale

/** Speed with two decimals, or "--" when there is no GPS fix. */
internal fun formatSpeed(mps: Double?, unit: SpeedUnit): String =
    mps?.let { String.format(Locale.US, "%.2f", unit.convert(it)) } ?: "--"

/** Distance in the unit the user picked: km, mi, or nautical miles for knots. */
internal fun formatDistance(meters: Double, unit: SpeedUnit): String {
    val value = when (unit) {
        SpeedUnit.KMH -> meters / 1000.0
        SpeedUnit.MPH -> meters / 1609.344
        SpeedUnit.KNOTS -> meters / 1852.0
    }
    return String.format(Locale.US, "%.2f", value)
}

internal fun distanceUnitLabel(unit: SpeedUnit): String = when (unit) {
    SpeedUnit.KMH -> "km"
    SpeedUnit.MPH -> "mi"
    SpeedUnit.KNOTS -> "nmi"
}

internal fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
}
