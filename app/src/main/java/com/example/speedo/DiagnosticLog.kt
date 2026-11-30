package com.example.speedo

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Bounded, in-memory log of GPS readings and events, for finding problems on a device.
 * It is kept only while the app runs, holds the most recent [capacity] lines, and is only
 * shown or copied when the user asks. It never contains positions (latitude or longitude):
 * only times, speeds, accuracy, timing and the trip's own numbers.
 */
class DiagnosticLog(private val capacity: Int = 2000) {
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

    /** Everything about one GPS reading that helps explain what the screen showed. */
    data class ReadingEntry(
        val reportedMps: Double?,
        val speedAccuracyMps: Float?,
        val accuracyM: Float?,
        /** Time since the previous reading, in milliseconds. */
        val gapMs: Long?,
        /** Why the reading was used or skipped (see [TripUpdate.note]). */
        val note: String,
        val addedM: Double,
        val shownMps: Double?,
        val zeroStreak: Int,
        val tripM: Double,
    )

    companion object {
        private val TIME = DateTimeFormatter.ofPattern("HH:mm:ss.SSS", Locale.US)

        private fun f2(v: Double?): String = v?.let { String.format(Locale.US, "%.2f", it) } ?: "none"

        /** One line per GPS reading: what the phone sent, how it was used, and what is shown. */
        fun readingLine(entry: ReadingEntry, now: LocalTime = LocalTime.now()): String = buildString {
            append(now.format(TIME))
            append(" reading speed=").append(f2(entry.reportedMps)).append(" m/s")
            append(" sd=").append(entry.speedAccuracyMps?.let { String.format(Locale.US, "%.2f", it) } ?: "none")
            append(" acc=").append(entry.accuracyM?.let { String.format(Locale.US, "%.1f", it) } ?: "none").append(" m")
            append(" gap=").append(entry.gapMs?.let { "$it ms" } ?: "none")
            append(" note=").append(entry.note)
            append(" added=").append(f2(entry.addedM)).append(" m")
            append(" shown=").append(entry.shownMps?.let { String.format(Locale.US, "%.2f", it) } ?: "--")
            append(" zeros=").append(entry.zeroStreak)
            append(" trip=").append(f2(entry.tripM)).append(" m")
        }

        /** One line for a state change, such as GPS starting, stopping or being switched off. */
        fun eventLine(event: String, now: LocalTime = LocalTime.now()): String =
            "${now.format(TIME)} event $event"
    }
}
