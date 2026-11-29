package com.example.speedo.ui

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToLog
import androidx.test.core.app.ApplicationProvider
import com.example.speedo.SpeedoViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.annotation.Config

/**
 * End-to-end tests of the whole app: the real [SpeedoApp], the real [SpeedoViewModel] and
 * [com.example.speedo.SpeedTracker], with the GPS provider simulated by Robolectric.
 * They run on the JVM, so no phone or emulator is needed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SpeedoAppE2ETest {
    @get:Rule
    val compose = createComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val lm = app.getSystemService(LocationManager::class.java)

    private fun launchApp() {
        val vm = SpeedoViewModel(app)
        compose.setContent {
            com.example.speedo.ui.SpeedoTheme {
                SpeedoApp(onClose = {}, vm = vm)
            }
        }
    }

    private fun gpsFix(speedMps: Float?): Location = Location(LocationManager.GPS_PROVIDER).apply {
        latitude = 52.0
        longitude = 13.0
        accuracy = 5f
        if (speedMps != null) speed = speedMps
        time = System.currentTimeMillis()
        elapsedRealtimeNanos = android.os.SystemClock.elapsedRealtimeNanos()
    }

    @Test
    fun grantedAndGpsOn_showsLiveSpeedInKmh() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        launchApp()
        compose.waitForIdle()

        // 13.14 m/s = 47.304 km/h, shown with two decimals.
        shadowOf(lm).simulateLocation(gpsFix(13.14f))
        compose.waitForIdle()

        compose.onNodeWithText("47.30").assertIsDisplayed()
        compose.onNodeWithText("km/h").assertIsDisplayed()
    }

    /**
     * Reported bug: the speed shows a value, then drops to 0 after the next update.
     * A fix that carries no speed must not be shown as 0; it should keep the last
     * known speed or show "--".
     */
    @Test
    fun fixWithoutSpeed_doesNotShowZero() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        launchApp()
        compose.waitForIdle()

        shadowOf(lm).simulateLocation(gpsFix(13.14f))
        compose.waitForIdle()
        compose.onNodeWithText("47.30").assertIsDisplayed()

        ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(2))
        shadowOf(lm).simulateLocation(gpsFix(5f))
        compose.waitForIdle()
        compose.onNodeWithText("18.00").assertIsDisplayed()

        ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(2))
        shadowOf(lm).simulateLocation(gpsFix(null))
        compose.waitForIdle()

        // The last known speed stays on screen; no 0 is shown.
        compose.onNodeWithText("18.00").assertIsDisplayed()
        compose.onAllNodesWithText("0.00").assertCountEquals(0)
    }

    /** With location services off, the app explains why and offers the settings button. */
    @Test
    fun gpsTurnedOff_tellsUserToTurnLocationOn() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        launchApp()
        compose.waitForIdle()

        compose.onNodeWithText("Waiting for GPS").assertIsDisplayed()
        compose.onNodeWithText("Location is turned off", substring = true).assertIsDisplayed()
    }
}
