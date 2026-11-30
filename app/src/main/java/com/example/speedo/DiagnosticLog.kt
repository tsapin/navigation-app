package com.example.speedo

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Short, bounded, in-memory log of GPS readings and events, for finding problems on a
 * device. It is kept only while the app runs, holds the most recent [capacity] lines, and
 * is only ever shared by the user through the system share sheet. It never contains
 * positions (latitude or longitude): only times, speeds, accuracy and state changes.
 */
class DiagnosticLog(private val capacity: Int = 500) {
    private val lines = ArrayDeque<String>()

    @Synchronized
    fun add(line: String) {
        if (lines.size == capacity) lines.removeFirst()
        lines.addLast(line)
    }

    @Synchronized
    fun size(): Int = lines.size

    @Synchronized
    fun dump(): String = lines.joinToString("\n")

    companion object {
        private val TIME = DateTimeFormatter.ofPattern("HH:mm:ss.SSS", Locale.US)

        /** One line per GPS reading: what the phone sent and what the screen now shows. */
        fun readingLine(
            reportedMps: Double?,
            accuracyM: Float?,
            shownMps: Double?,
            zeroStreak: Int,
            now: LocalTime = LocalTime.now(),
        ): String = buildString {
            append(now.format(TIME))
            append(" reading reported=")
            append(reportedMps?.let { String.format(Locale.US, "%.2f", it) } ?: "none")
            append(" accuracy=")
            append(accuracyM?.let { String.format(Locale.US, "%.1f", it) } ?: "none")
            append(" shown=")
            append(shownMps?.let { String.format(Locale.US, "%.2f", it) } ?: "--")
            append(" zeros=")
            append(zeroStreak)
        }

        /** One line for a state change, such as GPS starting, stopping or being switched off. */
        fun eventLine(event: String, now: LocalTime = LocalTime.now()): String =
            "${now.format(TIME)} event $event"
    }
}
