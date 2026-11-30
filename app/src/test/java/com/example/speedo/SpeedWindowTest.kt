package com.example.speedo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeedWindowTest {
    @Test
    fun noReadingsGivesNull() {
        assertNull(SpeedWindow().average(1_000L))
    }

    @Test
    fun averagesReadingsInsideTheWindow() {
        val w = SpeedWindow()
        w.add(0L, 10.0)
        w.add(1_000L, 20.0)
        w.add(2_000L, 30.0)
        assertEquals(20.0, w.average(2_000L)!!, 1e-9)
    }

    @Test
    fun readingsOlderThanFiveSecondsAreDropped() {
        val w = SpeedWindow()
        w.add(0L, 100.0)      // too old by t = 6 s
        w.add(2_000L, 10.0)
        w.add(6_000L, 20.0)
        assertEquals("only 2 s and 6 s readings remain", 15.0, w.average(6_000L)!!, 1e-9)
    }

    @Test
    fun exactlyFiveSecondsOldIsStillInside() {
        val w = SpeedWindow()
        w.add(0L, 8.0)
        assertEquals(8.0, w.average(5_000L)!!, 1e-9)
        assertNull(w.average(5_001L))
    }

    @Test
    fun fiveSecondSpacedReadingsBothFitTheWindow() {
        // At a 5 s GPS interval the window holds the last two readings (the first is exactly 5 s old).
        val w = SpeedWindow()
        w.add(0L, 4.0)
        w.add(5_000L, 9.0)
        assertEquals(6.5, w.average(5_000L)!!, 1e-9)
    }

    @Test
    fun clearEmptiesTheWindow() {
        val w = SpeedWindow()
        w.add(0L, 5.0)
        w.clear()
        assertNull(w.average(0L))
    }

    @Test
    fun readingsAtTheSameTimeAreAllCounted() {
        val w = SpeedWindow()
        w.add(1_000L, 2.0)
        w.add(1_000L, 4.0)
        assertEquals(3.0, w.average(1_000L)!!, 1e-9)
    }

    @Test
    fun averageOfManyReadingsIsExact() {
        val w = SpeedWindow()
        for (i in 0 until 10) w.add(i * 500L, i.toDouble())
        // Readings at 0..4.5 s are all within 5 s of 4.5 s: values 0..9, average 4.5.
        assertEquals(4.5, w.average(4_500L)!!, 1e-9)
    }

    @Test
    fun customWindowLengthIsRespected() {
        val w = SpeedWindow(windowMs = 1_000L)
        w.add(0L, 10.0)
        w.add(1_500L, 20.0)
        assertEquals(20.0, w.average(1_500L)!!, 1e-9)
    }

    @Test
    fun averageDropsToNullOnceAllReadingsAgeOut() {
        val w = SpeedWindow()
        w.add(0L, 7.0)
        assertEquals(7.0, w.average(5_000L)!!, 1e-9)
        assertNull(w.average(10_000L))
    }
}
