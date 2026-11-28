package com.example.speedo.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import com.example.speedo.SpeedUnit
import com.example.speedo.Trip
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * Compose UI tests that run on the JVM with Robolectric. No phone or emulator is needed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ScreensTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun speedScreenAsksForPermissionWhenNotGranted() {
        var asked = 0
        compose.setContent {
            SpeedoTheme {
                SpeedScreen(
                    speedMps = null,
                    unit = SpeedUnit.KMH,
                    granted = false,
                    onRequestPermission = { asked++ },
                    onOpenAppSettings = {},
                )
            }
        }
        compose.onNodeWithText("Allow location").performClick()
        assertEquals(1, asked)
    }

    @Test
    fun speedScreenShowsPlaceholderWithoutFix() {
        compose.setContent {
            SpeedoTheme {
                SpeedScreen(
                    speedMps = null,
                    unit = SpeedUnit.KMH,
                    granted = true,
                    onRequestPermission = {},
                    onOpenAppSettings = {},
                )
            }
        }
        compose.onNodeWithText("--").assertIsDisplayed()
        compose.onNodeWithText("Waiting for GPS").assertIsDisplayed()
    }

    @Test
    fun speedScreenShowsTwoDecimalsInChosenUnit() {
        compose.setContent {
            SpeedoTheme {
                SpeedScreen(
                    speedMps = 10.0,
                    unit = SpeedUnit.KMH,
                    granted = true,
                    onRequestPermission = {},
                    onOpenAppSettings = {},
                )
            }
        }
        compose.onNodeWithText("36.00").assertIsDisplayed()
    }

    @Test
    fun tripScreenShowsDistanceInChosenUnit() {
        compose.setContent {
            SpeedoTheme {
                TripScreen(
                    trip = Trip(maxMps = 0.0, distanceM = 1500.0, startMs = System.currentTimeMillis()),
                    speedMps = null,
                    unit = SpeedUnit.KMH,
                    onReset = {},
                )
            }
        }
        compose.onNodeWithText("1.50").assertIsDisplayed()
        compose.onNodeWithText("km").assertIsDisplayed()
    }

    @Test
    fun resetTripAsksForConfirmationBeforeResetting() {
        var resets = 0
        compose.setContent {
            SpeedoTheme {
                TripScreen(
                    trip = Trip(startMs = System.currentTimeMillis()),
                    speedMps = null,
                    unit = SpeedUnit.KMH,
                    onReset = { resets++ },
                )
            }
        }
        compose.onNodeWithText("Reset trip").performClick()
        compose.onNodeWithText("Reset trip?").assertIsDisplayed()
        assertEquals("Reset must not run before confirmation", 0, resets)

        compose.onNodeWithText("Reset").performClick()
        assertEquals(1, resets)
    }

    @Test
    fun settingsScreenReportsChosenGpsRate() {
        var chosen = -1L
        compose.setContent {
            SpeedoTheme {
                SettingsScreen(
                    unit = SpeedUnit.KMH,
                    onUnitChange = {},
                    keepOn = true,
                    onKeepOnChange = {},
                    intervalMs = 1000L,
                    onIntervalChange = { chosen = it },
                )
            }
        }
        compose.onNodeWithText("5 s").performClick()
        assertTrue("expected 5000 ms, got $chosen", chosen == 5000L)
    }
}
