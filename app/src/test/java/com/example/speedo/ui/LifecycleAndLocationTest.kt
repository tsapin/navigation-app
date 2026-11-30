package com.example.speedo.ui

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.speedo.SpeedoViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/**
 * What happens when the app is hidden, and when location is switched off during a trip.
 * GPS must stop when the app is in the background and resume when it comes back.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LifecycleAndLocationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val lm = app.getSystemService(LocationManager::class.java)

    private fun fix(speedMps: Float): Location = Location(LocationManager.GPS_PROVIDER).apply {
        latitude = 52.0
        longitude = 13.0
        accuracy = 5f
        speed = speedMps
        time = System.currentTimeMillis()
        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
    }

    private fun deliver(speedMps: Float) {
        ShadowSystemClock.advanceBy(Duration.ofSeconds(2))
        shadowOf(lm).simulateLocation(fix(speedMps))
        ShadowLooper.idleMainLooper()
    }

    private fun grant() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
    }

    @Test
    fun gpsStopsWhenTheAppIsHiddenAndResumesWhenShown() {
        grant()
        val vm = SpeedoViewModel(app)
        compose.setContent {
            SpeedoTheme { SpeedoApp(onClose = {}, vm = vm) }
        }
        compose.waitForIdle()

        deliver(5f)
        assertEquals(5.0, vm.tracker.speedMps.value!!, 0.001)

        // Hidden: GPS stops, so a fix that arrives now is not received.
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.waitForIdle()
        deliver(9f)
        // Stopping GPS clears the speed to "--", and the hidden app receives no fix.
        assertNull("no speed while hidden", vm.tracker.speedMps.value)

        // Shown again: GPS restarts and the next fix is used.
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        deliver(7f)
        assertEquals(7.0, vm.tracker.speedMps.value!!, 0.001)
    }

    @Test
    fun locationSwitchedOffMidTripShowsNoSpeedAndReportsOff() {
        grant()
        val vm = SpeedoViewModel(app)
        vm.startGps()
        deliver(10f)
        assertEquals(10.0, vm.tracker.speedMps.value!!, 0.001)

        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        ShadowLooper.idleMainLooper()

        assertFalse("gpsEnabled after switching off", vm.tracker.gpsEnabled.value)
        assertNull("no stale speed once location is off", vm.tracker.speedMps.value)
        vm.stopGps()
    }

    @Test
    fun locationSwitchedBackOnResumesReadings() {
        grant()
        val vm = SpeedoViewModel(app)
        vm.startGps()
        deliver(10f)
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        ShadowLooper.idleMainLooper()

        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        ShadowLooper.idleMainLooper()
        assertTrue("gpsEnabled after switching on", vm.tracker.gpsEnabled.value)

        deliver(12f)
        assertEquals(12.0, vm.tracker.speedMps.value!!, 0.001)
        vm.stopGps()
    }
}
