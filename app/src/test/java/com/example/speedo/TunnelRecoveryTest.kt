package com.example.speedo

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Recovery after GPS gaps and bad fixes: a tunnel with no fixes, and a single wrong fix.
 * Positions are metres north of the start, at the given times in milliseconds.
 */
class TunnelRecoveryTest {
    private val calc = TripCalculator()
    private val metresPerDegreeLat = 111_320.0

    private fun run(points: List<Pair<Long, Double>>, speedMps: Double): Double {
        var trip = Trip()
        var last: Fix? = null
        for ((timeMs, metres) in points) {
            val fix = Fix(
                lat = 52.0 + metres / metresPerDegreeLat,
                lon = 4.0,
                speedMps = speedMps,
                accuracyM = 5f,
                timeMs = timeMs,
            )
            val update = calc.apply(trip, last, fix)
            trip = update.trip
            last = update.last
        }
        return trip.distanceM
    }

    /** Driving at 20 m/s, 1 s fixes, for 10 s; then a 30 s tunnel; then 1 s fixes again. */
    @Test
    fun distanceAfterATunnelIsCountedForTheGap() {
        val before = (0..10).map { it * 1000L to it * 20.0 }           // 0 .. 200 m
        val after = (40..50).map { it * 1000L to 800.0 + (it - 40) * 20.0 } // 800 .. 1000 m
        // Real path is 0 -> 200 m, then 600 m during the tunnel, then 800 -> 1000 m.
        val distance = run(before + after, speedMps = 20.0)
        assertEquals(1000.0, distance, 1000.0 * 0.02)
    }

    /** One wrong fix (a 700 m jump in 1 s) is ignored and the next true fix is still counted. */
    @Test
    fun aSingleBadFixDoesNotStopLaterDistance() {
        val good = (0..10).map { it * 1000L to it * 20.0 }   // 0 .. 200 m
        val bad = listOf(11_000L to 900.0)                    // wrong position
        val recovered = listOf(12_000L to 240.0, 13_000L to 260.0) // back on the true path
        val distance = run(good + bad + recovered, speedMps = 20.0)
        assertEquals(260.0, distance, 260.0 * 0.02)
    }

    /** A wrong fix far from the path, followed by a long run: the error is not added. */
    @Test
    fun badFixIsNotAddedToTheTotal() {
        val good = (0..10).map { it * 1000L to it * 20.0 }
        val bad = listOf(11_000L to 1_500.0)
        val distance = run(good + bad, speedMps = 20.0)
        assertEquals(200.0, distance, 200.0 * 0.02)
    }
}
