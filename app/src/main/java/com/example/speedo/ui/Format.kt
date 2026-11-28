package com.example.speedo.ui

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

private fun formatTwoDecimals(value: Double): String = String.format(Locale.US, "%.2f", value)
