package com.example.speedo

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeedUnitTest {
    @Test
    fun kmhConvertsMetresPerSecond() {
        assertEquals(36.0, SpeedUnit.KMH.convertSpeed(10.0), 1e-9)
    }

    @Test
    fun mphConvertsMetresPerSecond() {
        // 10 m/s is about 22.37 mph.
        assertEquals(22.37, SpeedUnit.MPH.convertSpeed(10.0), 0.01)
    }

    @Test
    fun knotsUseExactNauticalMileDefinition() {
        // 1 knot = 1.852 km/h exactly, so 1 m/s = 3.6 / 1.852 knots.
        assertEquals(3.6 / 1.852 * 10.0, SpeedUnit.KNOTS.convertSpeed(10.0), 1e-9)
    }

    @Test
    fun distanceUsesUnitLengths() {
        assertEquals(1.5, SpeedUnit.KMH.convertDistance(1500.0), 1e-9)
        assertEquals(1.0, SpeedUnit.MPH.convertDistance(1609.344), 1e-9)
        assertEquals(1.0, SpeedUnit.KNOTS.convertDistance(1852.0), 1e-9)
    }

    @Test
    fun everyUnitHasLabels() {
        SpeedUnit.entries.forEach { u ->
            assert(u.label.isNotBlank()) { "missing speed label for $u" }
            assert(u.distanceLabel.isNotBlank()) { "missing distance label for $u" }
        }
    }
}
