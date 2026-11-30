package com.example.speedo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Scenarios for a person walking (about 0.8 to 1.6 m/s), fed through [TripCalculator]
 * one GPS fix at a time, the way the phone delivers them.
 */
class WalkingScenarioTest {
    private val calc = TripCalculator()

    private val metresPerDegreeLat = 111_320.0

    /**
     * Walks north. [speeds] gives the reported speed for each fix (null = no speed in the
     * fix). Each fix is [stepM] metres further north than the last, and [jitterM] metres
     * of GPS noise is added to every other fix. Returns the final trip and the speed shown
     * after each fix (null entries mean "no speed yet").
     */
    private data class Walk(val trip: Trip, val shown: List<Double?>)

    private fun walk(
        speeds: List<Double?>,
        stepM: Double,
        jitterM: Double = 0.0,
    ): Walk {
        var trip = Trip()
        var last: Fix? = null
        var shown: Double? = null
        val shownList = mutableListOf<Double?>()
        var lat = 52.0
        speeds.forEachIndexed { i, speed ->
            lat += stepM / metresPerDegreeLat
            val noise = if (i % 2 == 0) jitterM else -jitterM
            val fix = Fix(
                lat = lat + noise / metresPerDegreeLat,
                lon = 4.0,
                speedMps = speed,
                accuracyM = 5f,
            )
            val update = calc.apply(trip, last, fix)
            trip = update.trip
            last = update.last
            // Same display rule as SpeedTracker: unknown keeps the last value.
            update.speedMps?.let { shown = it }
            shownList += shown
        }
        return Walk(trip, shownList)
    }

    private fun steady(speed: Double, count: Int): List<Double?> = List(count) { speed }

    @Test
    fun steadyWalkAt1_4MpsCountsDistanceEverySecond() {
        // 60 fixes, 1 s apart, 1.4 m each: about 84 m walked.
        val walk = walk(steady(1.4, 60), stepM = 1.4)
        val expected = 1.4 * 59
        assertEquals("walked distance", expected, walk.trip.distanceM, expected * 0.05)
    }

    @Test
    fun steadyWalkAt1_4MpsCountsDistanceEveryHalfSecond() {
        // Faster reporting (0.5 s) means 0.7 m per fix, which is below the 2 m step filter.
        val walk = walk(steady(1.4, 120), stepM = 0.7)
        val expected = 0.7 * 119
        assertEquals("walked distance", expected, walk.trip.distanceM, expected * 0.05)
    }

    @Test
    fun steadyWalkAt1_4MpsCountsDistanceEveryTwoSeconds() {
        val walk = walk(steady(1.4, 30), stepM = 2.8)
        val expected = 2.8 * 29
        assertEquals("walked distance", expected, walk.trip.distanceM, expected * 0.05)
    }

    @Test
    fun slowWalkAt0_6MpsIsShownNotZeroed() {
        val walk = walk(steady(0.6, 20), stepM = 0.6)
        walk.shown.forEach { assertEquals(0.6, it!!, 0.0001) }
    }

    @Test
    fun walkingSpeedVariesBetween0_9And1_6AndIsShownEachFix() {
        val speeds = listOf(0.9, 1.1, 1.3, 1.6, 1.4, 1.0, 0.9, 1.2)
        val walk = walk(speeds, stepM = 1.2)
        assertEquals(speeds, walk.shown)
    }

    @Test
    fun standingStillWithGpsNoiseAddsNoDistance() {
        // Speed 0 from the receiver, position wobbling 3 m: nothing should be counted.
        val walk = walk(steady(0.0, 60), stepM = 0.0, jitterM = 3.0)
        assertEquals(0.0, walk.trip.distanceM, 0.0)
    }

    @Test
    fun standingStillShowsZeroAfterTheHold() {
        val walk = walk(steady(0.0, 5), stepM = 0.0)
        assertEquals(0.0, walk.shown.last()!!, 0.0)
    }

    @Test
    fun oneZeroGlitchDuringWalkDoesNotStopTheCount() {
        val speeds = steady(1.4, 60).toMutableList().also { it[30] = 0.0 }
        val walk = walk(speeds, stepM = 1.4)
        // One fix is lost to the glitch, the rest of the walk still counts.
        val expected = 1.4 * 58
        assertTrue("distance ${walk.trip.distanceM}", walk.trip.distanceM > expected * 0.9)
    }

    @Test
    fun speedWithoutAnyReadingIsUnknownNotZero() {
        val walk = walk(listOf(null, null, null), stepM = 1.4)
        walk.shown.forEach { assertNull(it) }
    }

    /**
     * Without a speed in the fix, a move must be at least twice the accuracy (about 10 m
     * here) to count, so up to that much recent walking is not counted yet. Allow for it.
     */
    @Test
    fun noSpeedFixesWhileWalkingStillCountDistance() {
        val walk = walk(List(60) { null }, stepM = 1.4)
        val expected = 1.4 * 59
        assertTrue("walked distance ${walk.trip.distanceM}", walk.trip.distanceM > expected * 0.9)
        assertTrue(walk.trip.distanceM <= expected)
    }

    @Test
    fun topSpeedIsTheFastestWalkingReading() {
        val walk = walk(listOf(1.0, 1.7, 1.2, 0.0), stepM = 1.0)
        assertEquals(1.7, walk.trip.maxMps, 0.0001)
    }
}
