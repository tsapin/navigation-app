package com.example.speedo

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppPrefsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun clearPrefs() {
        app.getSharedPreferences("speedo", 0).edit().clear().commit()
    }

    @Test
    fun defaults() {
        val prefs = AppPrefs(app)
        assertEquals(SpeedUnit.KMH, prefs.unit())
        assertEquals(SpeedTracker.DEFAULT_INTERVAL_MS, prefs.gpsIntervalMs())
        assertTrue(prefs.keepScreenOn())
    }

    @Test
    fun unknownStoredUnitFallsBackToKmh() {
        app.getSharedPreferences("speedo", 0).edit().putString("unit", "FURLONGS").commit()
        assertEquals(SpeedUnit.KMH, AppPrefs(app).unit())
    }

    @Test
    fun storedIntervalIsClampedOnRead() {
        // A value written by something else (out of range) must still be read as allowed.
        app.getSharedPreferences("speedo", 0).edit().putLong("gpsIntervalMs", 0L).commit()
        assertEquals(SpeedTracker.MIN_INTERVAL_MS, AppPrefs(app).gpsIntervalMs())
        app.getSharedPreferences("speedo", 0).edit().putLong("gpsIntervalMs", 999_999L).commit()
        assertEquals(SpeedTracker.MAX_INTERVAL_MS, AppPrefs(app).gpsIntervalMs())
    }

    @Test
    fun setIntervalClampsBeforeSaving() {
        val prefs = AppPrefs(app)
        prefs.setGpsIntervalMs(-5L)
        assertEquals(SpeedTracker.MIN_INTERVAL_MS, prefs.gpsIntervalMs())
        prefs.setGpsIntervalMs(2000L)
        assertEquals(2000L, prefs.gpsIntervalMs())
    }

    @Test
    fun keepScreenOnRoundTrips() {
        val prefs = AppPrefs(app)
        prefs.setKeepScreenOn(false)
        assertFalse(AppPrefs(app).keepScreenOn())
    }

    @Test
    fun unitRoundTrips() {
        AppPrefs(app).setUnit(SpeedUnit.MPH)
        assertEquals(SpeedUnit.MPH, AppPrefs(app).unit())
    }
}
