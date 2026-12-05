package com.example.speedo

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SpeedTrackerTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val lm = app.getSystemService(LocationManager::class.java)

    private fun fix(speedMps: Float?, latOffset: Double = 0.0): Location =
        Location(LocationManager.GPS_PROVIDER).apply {
            latitude = 52.0 + latOffset
            longitude = 13.0
            accuracy = 5f
            if (speedMps != null) speed = speedMps
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = android.os.SystemClock.elapsedRealtimeNanos()
        }

    private fun deliver(tracker: SpeedTracker, speedMps: Float?, latOffset: Double = 0.0) {
        ShadowSystemClock.advanceBy(Duration.ofSeconds(2))
        shadowOf(lm).simulateLocation(fix(speedMps, latOffset))
        ShadowLooper.idleMainLooper()
    }

    private fun grant() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
    }

    @Test
    fun noSpeedBeforeAnyFix() {
        grant()
        val tracker = SpeedTracker(app)
        assertNull(tracker.speedMps.value)
    }

    @Test
    fun fixUpdatesSpeedWhileRunning() {
        grant()
        val tracker = SpeedTracker(app)
        tracker.start()
        deliver(tracker, 5f)
        assertEquals(5.0, tracker.speedMps.value!!, 0.001)
        tracker.stop()
    }

    @Test
    fun diagnosticsShowTheRawReadingAndCount() {
        grant()
        val tracker = SpeedTracker(app)
        tracker.start()
        deliver(tracker, 5f)
        assertEquals(5.0, tracker.lastReading.value!!.reportedMps!!, 0.001)
        assertEquals(1, tracker.readingCount.value)

        deliver(tracker, null)
        assertNull("no speed reported", tracker.lastReading.value!!.reportedMps)
        assertEquals(2, tracker.readingCount.value)
        tracker.stop()
    }

    @Test
    fun stopClearsSpeedAndIgnoresLaterFixes() {
        grant()
        val tracker = SpeedTracker(app)
        tracker.start()
        deliver(tracker, 5f)
        tracker.stop()
        assertNull(tracker.speedMps.value)

        deliver(tracker, 9f, latOffset = 0.001)
        assertNull("no updates after stop", tracker.speedMps.value)
    }

    /**
     * Robolectric does not enforce runtime permissions, so this only checks that starting
     * without the permission does not throw. On a real phone the platform raises
     * SecurityException, which SpeedTracker catches.
     */
    @Test
    fun startWithoutPermissionDoesNotCrash() {
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        val tracker = SpeedTracker(app)
        tracker.start()
        tracker.stop()
    }

    @Test
    fun gpsOffAtStartIsReported() {
        grant()
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        val tracker = SpeedTracker(app)
        tracker.start()
        assertFalse(tracker.gpsEnabled.value)
        tracker.stop()
    }

    @Test
    fun gpsOnAtStartIsReported() {
        grant()
        val tracker = SpeedTracker(app)
        tracker.start()
        assertTrue(tracker.gpsEnabled.value)
        tracker.stop()
    }

    /** Walking, the phone briefly reports 0. That must not flash to 0 on the screen. */
    @Test
    fun shortZeroReadingWhileMovingIsHeld() {
        grant()
        val tracker = SpeedTracker(app)
        tracker.start()
        deliver(tracker, 1.4f)
        deliver(tracker, 0f) // 2 s after the last moving reading: still held
        assertEquals(1.4, tracker.speedMps.value!!, 0.001)

        deliver(tracker, 0f) // 4 s after the last moving reading: a real stop
        assertEquals(0.0, tracker.speedMps.value!!, 0.001)
        tracker.stop()
    }

    /** Car at a 5 s GPS interval: one zero reading is a glitch, two in a row is a stop. */
    @Test
    fun carAtFiveSecondIntervalHoldsOneZeroAndShowsTwo() {
        grant()
        val tracker = SpeedTracker(app, initialIntervalMs = 5000L)
        tracker.start()
        deliverEvery(tracker, 5, 25f)
        deliverEvery(tracker, 5, 0f)
        assertEquals("single zero held", 25.0, tracker.speedMps.value!!, 0.001)
        deliverEvery(tracker, 5, 0f)
        assertEquals("second zero is a stop", 0.0, tracker.speedMps.value!!, 0.001)
        tracker.stop()
    }

    private fun deliverEvery(tracker: SpeedTracker, seconds: Long, speedMps: Float) {
        ShadowSystemClock.advanceBy(Duration.ofSeconds(seconds))
        shadowOf(lm).simulateLocation(fix(speedMps))
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun resetTripZeroesDistanceAndTopSpeed() {
        grant()
        val tracker = SpeedTracker(app)
        tracker.start()
        deliver(tracker, 20f)
        deliver(tracker, 20f, latOffset = 0.001)
        assertTrue(tracker.trip.value.distanceM > 0.0)

        tracker.resetTrip()
        assertEquals(0.0, tracker.trip.value.distanceM, 0.0)
        assertEquals(0.0, tracker.trip.value.maxMps, 0.0)
        tracker.stop()
    }

    @Test
    fun changingIntervalWhileRunningKeepsDelivering() {
        grant()
        val tracker = SpeedTracker(app)
        tracker.start()
        tracker.setIntervalMs(2000L)
        deliver(tracker, 7f)
        assertEquals(7.0, tracker.speedMps.value!!, 0.001)
        tracker.stop()
    }

    @Test
    fun intervalIsClampedOnChange() {
        grant()
        val tracker = SpeedTracker(app)
        tracker.start()
        // Out-of-range values must not throw; delivery continues.
        tracker.setIntervalMs(0L)
        tracker.setIntervalMs(999_999L)
        deliver(tracker, 3f)
        assertEquals(3.0, tracker.speedMps.value!!, 0.001)
        tracker.stop()
    }

    private fun silence(seconds: Long) {
        ShadowSystemClock.advanceBy(Duration.ofSeconds(seconds))
        tracker.expireStale()
    }

    private lateinit var tracker: SpeedTracker

    /** 5 s average: readings 10, 20, 30, 40 at 2 s spacing; at the last one only 20-40 are in the 5 s window. */
    @Test
    fun fiveSecondAverageUsesReadingsInTheWindow() {
        grant()
        tracker = SpeedTracker(app)
        tracker.start()
        deliver(tracker, 10f)
        deliver(tracker, 20f)
        deliver(tracker, 30f)
        deliver(tracker, 40f)
        assertEquals(30.0, tracker.avg5sMps.value!!, 0.001)
        tracker.stop()
    }

    @Test
    fun averageIsNullBeforeAnyReading() {
        grant()
        tracker = SpeedTracker(app)
        tracker.start()
        assertNull(tracker.avg5sMps.value)
        tracker.stop()
    }

    /** Losing GPS: no reading for over 5 s must not leave the old speed on screen. */
    @Test
    fun noSpeedForFiveSecondsClearsSpeedAndAverage() {
        grant()
        tracker = SpeedTracker(app)
        tracker.start()
        deliver(tracker, 12f)
        silence(3)
        assertEquals("still fresh at 3 s", 12.0, tracker.speedMps.value!!, 0.001)
        silence(3)
        assertNull("stale at 6 s", tracker.speedMps.value)
        assertNull("average expires with it", tracker.avg5sMps.value)
        tracker.stop()
    }

    /** Fixes that arrive without any speed for 5 s also count as "no speed" and clear the value. */
    @Test
    fun fixesWithoutSpeedForFiveSecondsClearTheOldSpeed() {
        grant()
        tracker = SpeedTracker(app)
        tracker.start()
        deliver(tracker, 12f)
        deliver(tracker, null)
        deliver(tracker, null)
        deliver(tracker, null)
        assertNull("no speed in 6 s of fixes", tracker.speedMps.value)
        tracker.stop()
    }

    @Test
    fun speedFromAFreshReadingIsNotClearedByTheCheck() {
        grant()
        tracker = SpeedTracker(app)
        tracker.start()
        deliver(tracker, 7f)
        tracker.expireStale()
        assertEquals(7.0, tracker.speedMps.value!!, 0.001)
        tracker.stop()
    }

    /** After a dropout, the first zero shows 0 right away, not the old speed. */
    @Test
    fun resumingAfterDropoutShowsNewReadingNotOldOne() {
        grant()
        tracker = SpeedTracker(app)
        tracker.start()
        deliver(tracker, 12f)
        silence(10)
        assertNull(tracker.speedMps.value)
        deliver(tracker, 3f)
        assertEquals(3.0, tracker.speedMps.value!!, 0.001)
        tracker.stop()
    }

    @Test
    fun lastReadingTimeIsSetByEachReading() {
        grant()
        tracker = SpeedTracker(app)
        tracker.start()
        assertNull(tracker.lastReadingMs.value)
        deliver(tracker, 5f)
        val first = tracker.lastReadingMs.value!!
        deliver(tracker, null)
        assertTrue("time moves on with each reading", tracker.lastReadingMs.value!! >= first)
        tracker.stop()
    }

    @Test
    fun stopClearsTheAverage() {
        grant()
        tracker = SpeedTracker(app)
        tracker.start()
        deliver(tracker, 9f)
        tracker.stop()
        assertNull(tracker.avg5sMps.value)
    }

    @Test
    fun expireStaleDoesNothingWhenGpsIsStopped() {
        grant()
        tracker = SpeedTracker(app)
        tracker.expireStale()
        assertNull(tracker.speedMps.value)
        assertNull(tracker.avg5sMps.value)
    }

    /** The log gets a heartbeat every 30 s while GPS runs, so a silent phone shows up in the log. */
    @Test
    fun heartbeatIsLoggedEvery30SecondsWhileGpsRuns() {
        grant()
        tracker = SpeedTracker(app)
        tracker.start()
        ShadowLooper.idleMainLooper()
        deliver(tracker, 5f)
        fun beats() = tracker.diagnostics.dump().lines().count { "heartbeat" in it }
        val atStart = beats()
        // Each 30 s window adds exactly one heartbeat (the one-second check runs inside it).
        ShadowLooper.idleMainLooper(30, java.util.concurrent.TimeUnit.SECONDS)
        assertEquals("one heartbeat per 30 s", atStart + 1, beats())
        ShadowLooper.idleMainLooper(30, java.util.concurrent.TimeUnit.SECONDS)
        assertEquals("heartbeat keeps coming", atStart + 2, beats())
        tracker.stop()
    }
}
