package com.example.speedo

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Distance and top speed since the app was started (or since the last reset). */
data class Trip(
    val maxMps: Double = 0.0,
    val distanceM: Double = 0.0,
    val startMs: Long = System.currentTimeMillis(),
)

/**
 * Reads GPS speed directly from the phone's GNSS receiver through the platform
 * LocationManager. No third-party or Google Play Services library is used.
 * Only numbers are kept: no positions or route are stored.
 */
class SpeedTracker(context: Context, initialIntervalMs: Long = DEFAULT_INTERVAL_MS) {
    companion object {
        const val DEFAULT_INTERVAL_MS = 1000L
        const val MIN_INTERVAL_MS = 500L
        const val MAX_INTERVAL_MS = 5000L
        /** Ignore fixes less accurate than this for speed and distance. */
        private const val MAX_ACCURACY_M = 25f
    }

    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private var lastLocation: Location? = null
    private var running = false
    private var intervalMs = initialIntervalMs.coerceIn(MIN_INTERVAL_MS, MAX_INTERVAL_MS)

    private val _speedMps = MutableStateFlow<Double?>(null)
    /** Current speed in m/s, or null when there is no GPS fix. */
    val speedMps: StateFlow<Double?> = _speedMps.asStateFlow()

    private val _trip = MutableStateFlow(Trip())
    val trip: StateFlow<Trip> = _trip.asStateFlow()

    private val listener = LocationListener { loc -> handle(loc) }

    private fun handle(loc: Location) {
        val raw = if (loc.hasSpeed()) loc.speed.toDouble() else 0.0
        // Below ~1 km/h is GPS jitter while standing still.
        val speed = if (raw < 0.28) 0.0 else raw
        _speedMps.value = speed

        var addedM = 0.0
        val accurate = !loc.hasAccuracy() || loc.accuracy <= MAX_ACCURACY_M
        if (accurate) {
            val prev = lastLocation
            if (prev != null && speed > 0.0) {
                val d = prev.distanceTo(loc).toDouble()
                if (d >= 2.0) addedM = d
            }
            lastLocation = loc
        }
        _trip.update { t ->
            t.copy(maxMps = maxOf(t.maxMps, speed), distanceM = t.distanceM + addedM)
        }
    }

    /** Changes how often GPS reports. Takes effect immediately if GPS is running. */
    fun setIntervalMs(ms: Long) {
        val clamped = ms.coerceIn(MIN_INTERVAL_MS, MAX_INTERVAL_MS)
        if (clamped == intervalMs) return
        intervalMs = clamped
        if (running) {
            locationManager.removeUpdates(listener)
            running = requestUpdates()
        }
    }

    /**
     * Starts GNSS updates at the chosen rate. GPS_PROVIDER only uses satellites, so no
     * location data is sent to a network service. Caller must hold location permission.
     */
    fun start() {
        if (running) return
        running = requestUpdates()
    }

    /** Stops GPS so the phone does not keep using location in the background. */
    fun stop() {
        if (!running) return
        running = false
        locationManager.removeUpdates(listener)
        _speedMps.value = null
        // Forget the last fix so a restart does not count the gap as distance.
        lastLocation = null
    }

    @SuppressLint("MissingPermission")
    private fun requestUpdates(): Boolean = try {
        locationManager.requestLocationUpdates(
            LocationManager.GPS_PROVIDER,
            intervalMs,
            0f,
            listener,
            Looper.getMainLooper(),
        )
        true
    } catch (_: SecurityException) {
        // Permission was revoked; the UI shows the permission prompt instead.
        false
    } catch (_: IllegalArgumentException) {
        // GPS provider is not available on this device.
        false
    }

    fun resetTrip() {
        _trip.value = Trip()
        lastLocation = null
    }
}
