package com.example.speedo

/**
 * Average of the speed readings received in the last [windowMs] milliseconds.
 * Times are on the elapsed-realtime clock. Pure logic, so it is unit tested on the JVM.
 * At slow GPS rates (for example 5 s) the window holds only a reading or two.
 */
class SpeedWindow(private val windowMs: Long = DEFAULT_WINDOW_MS) {
    private val samples = ArrayDeque<Pair<Long, Double>>()

    fun add(nowMs: Long, speedMps: Double) {
        samples.addLast(nowMs to speedMps)
        prune(nowMs)
    }

    /** Average over the window ending at [nowMs], or null when no reading is in it. */
    fun average(nowMs: Long): Double? {
        prune(nowMs)
        if (samples.isEmpty()) return null
        return samples.sumOf { it.second } / samples.size
    }

    fun clear() = samples.clear()

    private fun prune(nowMs: Long) {
        while (samples.isNotEmpty() && nowMs - samples.first().first > windowMs) {
            samples.removeFirst()
        }
    }

    companion object {
        const val DEFAULT_WINDOW_MS = 5_000L
    }
}
