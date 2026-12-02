package com.example.speedo

import android.app.Application

/**
 * Holds the one GPS tracker for the process, so the screen and the location service
 * share the same speed, trip and readings. Tied to the Application object, so each
 * test run starts with a fresh tracker.
 */
class SpeedoApplication : Application() {
    val tracker: SpeedTracker by lazy { SpeedTracker(this, AppPrefs(this).gpsIntervalMs()) }
}
