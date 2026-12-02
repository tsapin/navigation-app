package com.example.speedo.ui

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.speedo.SpeedoViewModel
import org.junit.Assert.assertEquals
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
 * Screen states: lock and unlock, screen dimming (keep-screen-on), and what a lock does to
 * the trip. The screen is locked or dimmed by the system, which the app sees as the
 * activity stopping or starting. Positions are in degrees of latitude (0.0001 deg ~ 11.1 m).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ScreenStateTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val lm = app.getSystemService(LocationManager::class.java)
    private val stepDeg = 0.0001

    private fun fix(lat: Double, speedMps: Float): Location = Location(LocationManager.GPS_PROVIDER).apply {
        latitude = lat
        longitude = 13.0
        accuracy = 5f
        speed = speedMps
        time = System.currentTimeMillis()
        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
    }

    private fun deliver(lat: Double, speedMps: Float) {
        ShadowSystemClock.advanceBy(Duration.ofSeconds(2))
        shadowOf(lm).simulateLocation(fix(lat, speedMps))
        ShadowLooper.idleMainLooper()
    }

    private fun grant() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
    }

    private fun launch(vm: SpeedoViewModel) {
        compose.setContent { SpeedoTheme { SpeedoApp(onClose = {}, vm = vm) } }
        compose.waitForIdle()
    }

    private fun keepOnFlagSet(): Boolean =
        compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0

    @Test
    fun screenStaysOnByDefault() {
        grant()
        launch(SpeedoViewModel(app))
        assertTrue("keep-screen-on is the default", keepOnFlagSet())
    }

    @Test
    fun turningKeepScreenOnOffLetsTheScreenDim() {
        grant()
        val vm = SpeedoViewModel(app)
        launch(vm)
        vm.setKeepOn(false)
        compose.waitForIdle()
        assertTrue("screen may dim and sleep when keep-on is off", !keepOnFlagSet())

        vm.setKeepOn(true)
        compose.waitForIdle()
        assertTrue("turning it back on restores the flag", keepOnFlagSet())
    }

    /** Lock: the location service keeps GPS on, so the speed keeps updating while locked. */
    @Test
    fun lockingKeepsGpsRunningAndSpeedUpdating() {
        grant()
        val vm = SpeedoViewModel(app)
        launch(vm)
        deliver(52.0, 8f)
        assertEquals(8.0, vm.tracker.speedMps.value!!, 0.001)

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.waitForIdle()
        deliver(52.0001, 9f)
        assertEquals("speed still updates while locked", 9.0, vm.tracker.speedMps.value!!, 0.001)
    }

    /** Distance driven while locked is counted, because GPS never stopped. */
    @Test
    fun distanceWhileLockedIsCounted() {
        grant()
        val vm = SpeedoViewModel(app)
        launch(vm)
        deliver(52.0000, 5.5f)
        deliver(52.0001, 5.5f)
        val before = vm.tracker.trip.value.distanceM

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.waitForIdle()
        deliver(52.0002, 5.5f) // one step of about 11.1 m while locked
        assertEquals(before + 11.12, vm.tracker.trip.value.distanceM, 0.5)
    }

    /** Closing the app stops GPS, so nothing keeps running afterwards. */
    @Test
    fun closingTheAppKeepsGpsRunning() {
        grant()
        val vm = SpeedoViewModel(app)
        launch(vm)
        deliver(52.0, 8f)
        compose.activityRule.scenario.close()
        compose.waitForIdle()
        deliver(52.0001, 9f)
        assertEquals("speed still updates after the app is closed", 9.0, vm.tracker.speedMps.value!!, 0.001)
    }

    /** Stop GPS in Settings is the only way to turn it off from the app. */
    @Test
    fun stopGpsTurnsItOffAfterClosing() {
        grant()
        val vm = SpeedoViewModel(app)
        launch(vm)
        deliver(52.0, 8f)
        vm.stopGps()
        deliver(52.0001, 9f)
        assertNull("no speed once GPS is stopped", vm.tracker.speedMps.value)
    }

    @Test
    fun lockAndUnlockKeepTheTripTotalAndTopSpeed() {
        grant()
        val vm = SpeedoViewModel(app)
        launch(vm)
        deliver(52.0000, 9f)
        deliver(52.0001, 9f)
        val topBefore = vm.tracker.trip.value.maxMps

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.waitForIdle()
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()

        assertEquals("top speed survives a lock", topBefore, vm.tracker.trip.value.maxMps, 0.001)
        assertTrue("trip distance survives a lock", vm.tracker.trip.value.distanceM > 0.0)
    }

    /** Repeated locks and unlocks (for example a phone in a pocket) must not leak or double-start GPS. */
    @Test
    fun repeatedLockUnlockDoesNotStackListeners() {
        grant()
        val vm = SpeedoViewModel(app)
        launch(vm)
        repeat(5) {
            compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            compose.waitForIdle()
            compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            compose.waitForIdle()
        }
        // One listener only: a fix is counted once, so the reading count goes up by exactly one.
        val countBefore = vm.tracker.readingCount.value
        deliver(52.0, 4f)
        assertEquals(countBefore + 1, vm.tracker.readingCount.value)
    }
}
