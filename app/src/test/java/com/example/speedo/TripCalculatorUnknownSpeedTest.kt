package com.example.speedo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression tests for the reported bug: a fix without a speed was shown as 0.
 * An unknown speed must stay unknown, and distance must still be counted.
 */
class TripCalculatorUnknownSpeedTest {
    private val calc = TripCalculator()
    private val base = Fix(lat = 52.0, lon = 4.0, speedMps = 10.0, accuracyM = 5f)

    /** About 10 m north of [base]. */
    private fun north(metres: Double, speed: Double?) = base.copy(
        lat = base.lat + metres / 111_320.0,
        speedMps = speed,
    )

    @Test
    fun unknownSpeedIsReportedAsNullNotZero() {
        val u = calc.apply(Trip(), base, base.copy(speedMps = null))
        assertNull(u.speedMps)
    }

    @Test
    fun unknownSpeedAfterMovingDoesNotResetSpeedToZero() {
        val moving = calc.apply(Trip(), null, base.copy(speedMps = 13.14))
        val next = calc.apply(moving.trip, moving.last, north(20.0, null))
        assertNull(next.speedMps)
        // The caller keeps the previous reading, so the display still shows 13.14 m/s.
    }

    @Test
    fun unknownSpeedStillCountsDistanceForARealStep() {
        val first = calc.apply(Trip(), null, base)
        val next = calc.apply(first.trip, first.last, north(20.0, null))
        assertTrue("distance should grow, was ${next.trip.distanceM}", next.trip.distanceM > 19.0)
    }

    @Test
    fun unknownSpeedIgnoresJitterSmallerThanMinimumStep() {
        val first = calc.apply(Trip(), null, base)
        val next = calc.apply(first.trip, first.last, north(0.5, null))
        assertEquals(0.0, next.trip.distanceM, 0.0)
    }

    @Test
    fun unknownSpeedDoesNotChangeTopSpeed() {
        val fast = calc.apply(Trip(), null, base.copy(speedMps = 20.0))
        val next = calc.apply(fast.trip, fast.last, north(5.0, null))
        assertEquals(20.0, next.trip.maxMps, 0.0)
    }

    @Test
    fun explicitZeroSpeedStillShowsZero() {
        val u = calc.apply(Trip(), null, base.copy(speedMps = 0.0))
        assertEquals(0.0, u.speedMps!!, 0.0)
    }
}
