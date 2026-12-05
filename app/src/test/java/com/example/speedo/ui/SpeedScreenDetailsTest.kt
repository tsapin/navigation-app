package com.example.speedo.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.speedo.SpeedUnit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Speed screen details: the 5 s average, the reading time, and the no-GPS states. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SpeedScreenDetailsTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(
        speedMps: Double?,
        unit: SpeedUnit = SpeedUnit.KMH,
        avg5sMps: Double? = null,
        lastReadingMs: Long? = null,
        gpsEnabled: Boolean = true,
        onOpenLocationSettings: () -> Unit = {},
        onCopyDiagnostics: () -> Unit = {},
    ) {
        compose.setContent {
            SpeedoTheme {
                SpeedScreen(
                    speedMps = speedMps,
                    unit = unit,
                    granted = true,
                    gpsEnabled = gpsEnabled,
                    avg5sMps = avg5sMps,
                    lastReadingMs = lastReadingMs,
                    onRequestPermission = {},
                    onOpenAppSettings = {},
                    onCopyDiagnostics = onCopyDiagnostics,
                    onOpenLocationSettings = onOpenLocationSettings,
                )
            }
        }
    }

    @Test
    fun averageIsShownInTheChosenUnit() {
        show(speedMps = 6.0, avg5sMps = 6.0)
        compose.onNodeWithText("5 s average: 21.60 km/h").assertIsDisplayed()
    }

    @Test
    fun averageIsHiddenWhenThereIsNoReadingInTheWindow() {
        show(speedMps = null, avg5sMps = null)
        compose.onAllNodesWithText("5 s average", substring = true).assertCountEquals(0)
    }

    @Test
    fun averageFollowsTheUnitSetting() {
        show(speedMps = 6.0, unit = SpeedUnit.MPH, avg5sMps = 6.0)
        compose.onNodeWithText("5 s average: 13.42 mph").assertIsDisplayed()
    }

    @Test
    fun lastReadingTimeIsShown() {
        val ms = java.time.LocalDateTime.of(2026, 11, 30, 9, 5, 7)
            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        show(speedMps = 3.0, lastReadingMs = ms)
        compose.onNodeWithText("Last reading 09:05:07").assertIsDisplayed()
    }

    @Test
    fun lastReadingLineIsHiddenBeforeAnyReading() {
        show(speedMps = null, lastReadingMs = null)
        compose.onAllNodesWithText("Last reading", substring = true).assertCountEquals(0)
    }

    /** GPS gone quiet: the screen shows dashes and waiting text, not the old number. */
    @Test
    fun quietGpsShowsDashesAndWaiting() {
        show(speedMps = null, avg5sMps = null, lastReadingMs = 0L)
        compose.onNodeWithText("--").assertIsDisplayed()
        compose.onNodeWithText("Waiting for GPS").assertIsDisplayed()
    }

    @Test
    fun locationOffOffersASettingsButton() {
        var opened = 0
        show(speedMps = null, gpsEnabled = false, onOpenLocationSettings = { opened++ })
        compose.onNodeWithText("Location is turned off. Turn it on to see your speed.").assertIsDisplayed()
        compose.onNodeWithText("Open location settings").performClick()
        org.junit.Assert.assertEquals(1, opened)
    }

    @Test
    fun locationOnWithoutSpeedDoesNotOfferSettings() {
        show(speedMps = null, gpsEnabled = true)
        compose.onAllNodesWithText("Open location settings").assertCountEquals(0)
    }

    /** The home screen has a Copy diagnostics button, so a problem can be reported in two taps. */
    @Test
    fun homeScreenHasCopyDiagnosticsButton() {
        var copied = 0
        show(speedMps = 5.0, onCopyDiagnostics = { copied++ })
        compose.onNodeWithText("Copy diagnostics").performClick()
        org.junit.Assert.assertEquals(1, copied)
    }
}
