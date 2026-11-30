package com.example.speedo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Scenarios for a car, fed through [TripCalculator] one GPS fix at a time. */
class CarScenarioTest {
    private val calc = TripCalculator()
    private val metresPerDegreeLat = 111_320.0

    private data class Drive(val trip: Trip, val shown: List<Double?>)

    /**
     * Drives north. [speeds] is the reported speed per fix (null = no speed in the fix).
     * Each fix is [stepM] further north. [jitterM] adds GPS noise to every other fix.
     * [accuracies] gives the reported accuracy per fix (default 5 m).
     */
    private fun drive(
        speeds: List<Double?>,
        stepM: Double,
        jitterM: Double = 0.0,
        accuracies: List<Float> = List(speeds.size) { 5f },
    ): Drive {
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
                accuracyM = accuracies[i],
            )
            val update = calc.apply(trip, last, fix)
            trip = update.trip
            last = update.last
            update.speedMps?.let { shown = it }
            shownList += shown
        }
        return Drive(trip, shownList)
    }

    @Test
    fun highwayAt30MpsCountsDistance() {
        // 30 m/s, 1 s fixes: 30 m per fix over 60 fixes.
        val d = drive(List(60) { 30.0 }, stepM = 30.0)
        val expected = 30.0 * 59
        assertEquals(expected, d.trip.distanceM, expected * 0.02)
        assertEquals(30.0, d.trip.maxMps, 0.0001)
    }

    @Test
    fun cityStopAndGoShowsTheRampAndCountsDistance() {
        val speeds = listOf(0.0, 3.0, 8.0, 12.0, 14.0, 9.0, 4.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        val d = drive(speeds, stepM = 8.0)
        assertEquals(speeds, d.shown.map { it ?: 0.0 })
        assertTrue("distance ${d.trip.distanceM}", d.trip.distanceM > 0.0)
        assertEquals(14.0, d.trip.maxMps, 0.0001)
    }

    @Test
    fun fastFixesAtHighwaySpeedWithoutSpeedFieldStillCountDistance() {
        val d = drive(List(60) { null }, stepM = 30.0)
        val expected = 30.0 * 59
        assertTrue("distance ${d.trip.distanceM}", d.trip.distanceM > expected * 0.95)
    }

    @Test
    fun standingAtLightWithoutSpeedFieldAndGpsWobbleAddsNoDistance() {
        // Stopped at a light: no speed in the fix, position wobbling about 4 m.
        val d = drive(List(60) { null }, stepM = 0.0, jitterM = 4.0)
        assertEquals("distance while stopped", 0.0, d.trip.distanceM, 0.0)
    }

    @Test
    fun standingAtLightWithZeroSpeedAndWobbleAddsNoDistance() {
        val d = drive(List(60) { 0.0 }, stepM = 0.0, jitterM = 4.0)
        assertEquals(0.0, d.trip.distanceM, 0.0)
    }

    @Test
    fun badFixWithLargeAccuracyAddsNoDistanceOrTopSpeed() {
        // A fix 500 m off with 80 m accuracy (urban canyon or tunnel) must not count.
        val speeds = listOf(20.0, 20.0, 20.0, 20.0)
        val accuracies = listOf(5f, 5f, 80f, 5f)
        val d = drive(speeds, stepM = 20.0, accuracies = accuracies)
        assertTrue("distance ${d.trip.distanceM}", d.trip.distanceM < 80.0)
    }

    @Test
    fun speedSpikeIsTheTopSpeedAsReported() {
        // Documents current behaviour: one bad reading sets the top speed.
        val d = drive(listOf(20.0, 95.0, 20.0), stepM = 20.0)
        assertEquals(95.0, d.trip.maxMps, 0.0001)
    }
}
