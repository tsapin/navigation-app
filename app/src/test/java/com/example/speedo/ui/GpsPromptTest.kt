package com.example.speedo.ui

import android.Manifest
import android.app.Application
import android.location.LocationManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.speedo.SpeedoViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The "Turn on GPS?" prompt when the app opens, and the Stop GPS button in Settings. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GpsPromptTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val lm = app.getSystemService(LocationManager::class.java)

    private fun grant(gpsOn: Boolean) {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, gpsOn)
    }

    @Test
    fun opensWithAPromptWhenGpsIsOff() {
        grant(gpsOn = false)
        val vm = SpeedoViewModel(app)
        compose.setContent { SpeedoTheme { SpeedoApp(onClose = {}, vm = vm) } }
        compose.waitForIdle()
        compose.onNodeWithText("Turn on GPS?").assertIsDisplayed()
        compose.onAllNodesWithText("Open location settings")[0].assertIsDisplayed()
    }

    @Test
    fun noPromptWhenGpsIsOn() {
        grant(gpsOn = true)
        val vm = SpeedoViewModel(app)
        compose.setContent { SpeedoTheme { SpeedoApp(onClose = {}, vm = vm) } }
        compose.waitForIdle()
        compose.onAllNodesWithText("Turn on GPS?").assertCountEquals(0)
    }

    @Test
    fun notNowClosesThePrompt() {
        grant(gpsOn = false)
        val vm = SpeedoViewModel(app)
        compose.setContent { SpeedoTheme { SpeedoApp(onClose = {}, vm = vm) } }
        compose.waitForIdle()
        compose.onNodeWithText("Not now").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Turn on GPS?").assertCountEquals(0)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StopGpsSettingsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun stopGpsButtonCallsBack() {
        var stopped = 0
        compose.setContent {
            SpeedoTheme {
                SettingsScreen(
                    unit = com.example.speedo.SpeedUnit.KMH,
                    onUnitChange = {},
                    keepOn = true,
                    onKeepOnChange = {},
                    intervalMs = 1000L,
                    onIntervalChange = {},
                    onStopGps = { stopped++ },
                )
            }
        }
        compose.onNodeWithText("Stop GPS").performScrollTo().performClick()
        assertEquals(1, stopped)
    }
}
