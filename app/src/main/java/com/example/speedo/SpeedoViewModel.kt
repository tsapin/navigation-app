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

    val tracker = SpeedTracker(application, prefs.gpsIntervalMs())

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

    fun startGps() = tracker.start()

    fun stopGps() = tracker.stop()

    fun resetTrip() = tracker.resetTrip()

    override fun onCleared() {
        tracker.stop()
    }
}
