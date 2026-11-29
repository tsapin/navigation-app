package com.example.speedo.ui

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.speedo.SpeedoViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** End-to-end flows through the whole app: navigation, units, trip and reset. JVM only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppFlowsE2ETest {
    @get:Rule
    val compose = createComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val lm = app.getSystemService(LocationManager::class.java)

    private fun start() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        val vm = SpeedoViewModel(app)
        compose.setContent {
            SpeedoTheme { SpeedoApp(onClose = {}, vm = vm) }
        }
        compose.waitForIdle()
    }

    private fun fix(speedMps: Float?, latOffset: Double = 0.0): Location =
        Location(LocationManager.GPS_PROVIDER).apply {
            latitude = 52.0 + latOffset
            longitude = 13.0
            accuracy = 5f
            if (speedMps != null) speed = speedMps
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = android.os.SystemClock.elapsedRealtimeNanos()
        }

    private fun deliver(speedMps: Float?, latOffset: Double = 0.0) {
        ShadowSystemClock.advanceBy(Duration.ofSeconds(2))
        shadowOf(lm).simulateLocation(fix(speedMps, latOffset))
        compose.waitForIdle()
    }

    @Test
    fun switchingToMphChangesTheDisplayedUnit() {
        start()
        deliver(13.14f)
        compose.onNodeWithText("47.30").assertIsDisplayed()

        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("mph").performClick()
        compose.onNodeWithText("Speed").performClick()
        compose.waitForIdle()

        // 13.14 m/s = 29.39 mph
        compose.onNodeWithText("29.39").assertIsDisplayed()
        compose.onNodeWithText("mph").assertIsDisplayed()
    }

    @Test
    fun speedScreenShowsWaitingBeforeAnyFix() {
        start()
        compose.onNodeWithText("Waiting for GPS").assertIsDisplayed()
        compose.onNodeWithText("--").assertIsDisplayed()
    }

    @Test
    fun resetTripAsksForConfirmationAndCloses() {
        start()
        compose.onNodeWithText("Trip").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Reset trip").performClick()
        compose.onNodeWithText("Reset trip?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Reset trip?").assertCountEquals(0)

        compose.onNodeWithText("Reset trip").performClick()
        compose.onNodeWithText("Reset").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Reset trip?").assertCountEquals(0)
    }

    @Test
    fun speedStaysVisibleWhenAFixHasNoSpeed() {
        start()
        deliver(5f)
        compose.onNodeWithText("18.00").assertIsDisplayed()

        deliver(null, latOffset = 0.0002)
        compose.onNodeWithText("18.00").assertIsDisplayed()
        compose.onAllNodesWithText("0.00").assertCountEquals(0)
    }
}
