package com.example.speedo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripCalculatorTest {
    private val calc = TripCalculator()
    private val base = Fix(lat = 52.0, lon = 4.0, speedMps = 10.0, accuracyM = 5f)

    @Test
    fun speedBelowJitterThresholdCountsAsZero() {
        val u = calc.apply(Trip(), null, base.copy(speedMps = 0.1))
        assertEquals(0.0, u.speedMps, 0.0)
    }

    @Test
    fun speedAboveThresholdIsKept() {
        val u = calc.apply(Trip(), null, base.copy(speedMps = 5.0))
        assertEquals(5.0, u.speedMps, 0.0)
    }

    @Test
    fun missingSpeedIsTreatedAsZero() {
        val u = calc.apply(Trip(), null, base.copy(speedMps = null))
        assertEquals(0.0, u.speedMps, 0.0)
    }

    @Test
    fun negativeSpeedIsTreatedAsZero() {
        val u = calc.apply(Trip(), null, base.copy(speedMps = -3.0))
        assertEquals(0.0, u.speedMps, 0.0)
    }

    @Test
    fun topSpeedOnlyGoesUp() {
        val t1 = calc.apply(Trip(), null, base.copy(speedMps = 20.0)).trip
        val t2 = calc.apply(t1, null, base.copy(speedMps = 5.0)).trip
        assertEquals(20.0, t2.maxMps, 0.0)
    }

    @Test
    fun distanceAccumulatesBetweenAccurateFixes() {
        // 0.001 degrees of latitude is about 111 m.
        val first = base
        val second = base.copy(lat = base.lat + 0.001)
        val u1 = calc.apply(Trip(), null, first)
        val u2 = calc.apply(u1.trip, u1.last, second)
        assertEquals(111.2, u2.trip.distanceM, 1.0)
    }

    @Test
    fun inaccurateFixAddsNoDistanceAndIsNotUsedAsAnchor() {
        val u1 = calc.apply(Trip(), null, base)
        val bad = base.copy(lat = base.lat + 0.001, accuracyM = 60f)
        val u2 = calc.apply(u1.trip, u1.last, bad)
        assertEquals(0.0, u2.trip.distanceM, 0.0)
        assertEquals(base, u2.last)
    }

    @Test
    fun noDistanceWhenStationary() {
        val u1 = calc.apply(Trip(), null, base.copy(speedMps = 0.0))
        val u2 = calc.apply(u1.trip, u1.last, base.copy(lat = base.lat + 0.001, speedMps = 0.0))
        assertEquals(0.0, u2.trip.distanceM, 0.0)
    }

    @Test
    fun tinyStepBelowMinimumIsIgnored() {
        // 0.00001 degrees is about 1.1 m, below the 2 m minimum step.
        val u1 = calc.apply(Trip(), null, base)
        val u2 = calc.apply(u1.trip, u1.last, base.copy(lat = base.lat + 0.00001))
        assertEquals(0.0, u2.trip.distanceM, 0.0)
    }

    @Test
    fun firstFixHasNoAnchorSoNoDistance() {
        val u = calc.apply(Trip(), null, base)
        assertEquals(0.0, u.trip.distanceM, 0.0)
        assertTrue(u.last != null)
    }

    @Test
    fun fixWithoutAccuracyIsAccepted() {
        val u = calc.apply(Trip(), null, base.copy(accuracyM = null))
        assertEquals(base.copy(accuracyM = null), u.last)
    }

    @Test
    fun haversineMatchesKnownDistance() {
        // One degree of longitude on the equator is about 111.19 km.
        val a = Fix(0.0, 0.0, null, null)
        val b = Fix(0.0, 1.0, null, null)
        assertEquals(111_195.0, TripCalculator.distanceM(a, b), 50.0)
        assertNull(a.speedMps)
    }
}
