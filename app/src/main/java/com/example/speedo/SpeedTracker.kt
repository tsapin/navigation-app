package com.example.speedo

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Distance and top speed since the app was started (or since the last reset). */
data class Trip(
    val maxMps: Double = 0.0,
    val distanceM: Double = 0.0,
    /** Wall-clock start of the trip, in epoch milliseconds. */
    val startMs: Long = 0L,
)

/**
 * Reads GPS speed from the phone's GNSS receiver through the platform LocationManager.
 * No third-party or Google Play Services library is used. Only numbers are kept:
 * no positions or route are stored. The trip maths lives in [TripCalculator].
 */
class SpeedTracker(context: Context, initialIntervalMs: Long = DEFAULT_INTERVAL_MS) {
    companion object {
        const val DEFAULT_INTERVAL_MS = 1000L
        const val MIN_INTERVAL_MS = 500L
        const val MAX_INTERVAL_MS = 5000L
        /** How long a zero reading is held after the last moving reading before showing 0. */
        const val STOP_HOLD_MS = 3000L
    }

    /** Time of the last reading above zero, on the elapsed-realtime clock. */
    private var lastMovingAt: Long? = null

    private val locationManager = context.getSystemService(LocationManager::class.java)
    private val calculator = TripCalculator()
    private var last: Fix? = null
    private var running = false
    private var intervalMs = initialIntervalMs.coerceIn(MIN_INTERVAL_MS, MAX_INTERVAL_MS)

    private val _speedMps = MutableStateFlow<Double?>(null)
    /** Current speed in m/s, or null when there is no GPS fix. */
    val speedMps: StateFlow<Double?> = _speedMps.asStateFlow()

    private val _trip = MutableStateFlow(Trip(startMs = System.currentTimeMillis()))
    val trip: StateFlow<Trip> = _trip.asStateFlow()

    private val _gpsEnabled = MutableStateFlow(true)
    /** False when the phone's location services for GPS are switched off. */
    val gpsEnabled: StateFlow<Boolean> = _gpsEnabled.asStateFlow()

    // onProviderEnabled/Disabled are deprecated on API 31+, but still the only callbacks for GPS state.
    @Suppress("DEPRECATION")
    private val listener = object : LocationListener {
        override fun onLocationChanged(loc: Location) = handle(loc)

        override fun onProviderEnabled(provider: String) {
            if (provider == LocationManager.GPS_PROVIDER) _gpsEnabled.value = true
        }

        override fun onProviderDisabled(provider: String) {
            if (provider == LocationManager.GPS_PROVIDER) {
                _gpsEnabled.value = false
                _speedMps.value = null
            }
        }
    }

    private fun handle(loc: Location) {
        val fix = Fix(
            lat = loc.latitude,
            lon = loc.longitude,
            speedMps = if (loc.hasSpeed()) loc.speed.toDouble() else null,
            accuracyM = if (loc.hasAccuracy()) loc.accuracy else null,
        )
        val update = calculator.apply(_trip.value, last, fix)
        last = update.last
        val now = SystemClock.elapsedRealtime()
        update.speedMps?.let { reported ->
            if (reported > 0.0) {
                lastMovingAt = now
                _speedMps.value = reported
            } else {
                // GPS sometimes reports 0 for a moment while moving. Hold the last moving
                // speed for a short time; a real stop shows 0 once the hold has passed.
                val moving = lastMovingAt
                if (moving == null || now - moving >= STOP_HOLD_MS) _speedMps.value = 0.0
            }
        }
        _trip.value = update.trip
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
        _gpsEnabled.value = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
    }

    /** Stops GPS so the phone does not keep using location in the background. */
    fun stop() {
        if (!running) return
        running = false
        locationManager.removeUpdates(listener)
        _speedMps.value = null
        // Forget the last fix so a restart does not count the gap as distance.
        last = null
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
        _trip.value = Trip(startMs = System.currentTimeMillis())
        last = null
    }
}
