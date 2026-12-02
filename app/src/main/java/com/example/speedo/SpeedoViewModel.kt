package com.example.speedo

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Owns the GPS tracker and the user's settings. Survives configuration changes.
 * Uses AndroidViewModel so it holds only the Application context, never an Activity.
 */
class SpeedoViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = AppPrefs(application)

    /** The process-wide tracker, shared with [SpeedService]. */
    val tracker: SpeedTracker = (application as SpeedoApplication).tracker

    private val _unit = MutableStateFlow(prefs.unit())
    val unit: StateFlow<SpeedUnit> = _unit.asStateFlow()

    private val _keepOn = MutableStateFlow(prefs.keepScreenOn())
    val keepOn: StateFlow<Boolean> = _keepOn.asStateFlow()

    private val _intervalMs = MutableStateFlow(prefs.gpsIntervalMs())
    val intervalMs: StateFlow<Long> = _intervalMs.asStateFlow()

    fun setUnit(value: SpeedUnit) {
        _unit.value = value
        prefs.setUnit(value)
    }

    fun setKeepOn(value: Boolean) {
        _keepOn.value = value
        prefs.setKeepScreenOn(value)
    }

    fun setIntervalMs(ms: Long) {
        prefs.setGpsIntervalMs(ms)
        val stored = prefs.gpsIntervalMs() // clamped value actually saved
        _intervalMs.value = stored
        tracker.setIntervalMs(stored)
    }

    /** Starts GPS and the location service, which keeps GPS on while the screen is locked. */
    fun startGps() {
        tracker.start()
        SpeedService.start(getApplication())
    }

    /** Stops GPS and the location service. Called when the app is closed, not when it is hidden. */
    fun stopGps() = SpeedService.stop(getApplication())

    fun resetTrip() = tracker.resetTrip()

    // Closing the app does not stop GPS: the location service keeps it on until the user
    // stops it in Settings, so the speed is ready when the app is opened again.
}
