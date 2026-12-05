package com.example.speedo

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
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

/** One raw reading as the phone reported it: speed (null if none) and accuracy. */
data class GpsReading(val reportedMps: Double?, val accuracyM: Float?)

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
        /** With no reading for this long, the speed is no longer current and is cleared. */
        const val STALE_MS = 5000L
        private const val CHECK_EVERY_MS = 1000L
        const val HEARTBEAT_EVERY_MS = 30_000L
    }

    /** Number of zero readings in a row. */
    private var zeroStreak = 0

    private val window = SpeedWindow()
    /** Receipt time (elapsed realtime, ms) of the last reading that carried a speed; 0 if none. */
    private var lastSpeedAtMs = 0L
    private val handler = Handler(Looper.getMainLooper())
    private var lastHeartbeatMs = 0L
    private val staleCheck = object : Runnable {
        override fun run() {
            expireStale()
            heartbeat()
            if (running) handler.postDelayed(this, CHECK_EVERY_MS)
        }
    }

    /** Every 30 s while GPS runs: shows whether readings are still arriving, even in the background. */
    private fun heartbeat(nowMs: Long = SystemClock.elapsedRealtime()) {
        if (!running || nowMs - lastHeartbeatMs < HEARTBEAT_EVERY_MS) return
        lastHeartbeatMs = nowMs
        val ageS = if (lastSpeedAtMs == 0L) "none" else "${(nowMs - lastSpeedAtMs) / 1000} s"
        diagnostics.add(
            DiagnosticLog.eventLine("heartbeat, readings=${_readingCount.value}, last speed reading $ageS ago")
        )
    }

    /** Adds a line to the diagnostics log, for app events such as the app being hidden or shown. */
    fun logEvent(event: String) = diagnostics.add(DiagnosticLog.eventLine(event))

    private val locationManager = context.getSystemService(LocationManager::class.java)
    private val calculator = TripCalculator()
    private var last: Fix? = null
    private var running = false
    private var intervalMs = initialIntervalMs.coerceIn(MIN_INTERVAL_MS, MAX_INTERVAL_MS)

    private val _speedMps = MutableStateFlow<Double?>(null)
    /** Current speed in m/s, or null when there is no GPS fix. */
    val speedMps: StateFlow<Double?> = _speedMps.asStateFlow()

    private val _lastReadingMs = MutableStateFlow<Long?>(null)
    /** Wall-clock time (epoch ms) when the most recent GPS reading arrived; null before the first. */
    val lastReadingMs: StateFlow<Long?> = _lastReadingMs.asStateFlow()

    private val _avg5sMps = MutableStateFlow<Double?>(null)
    /** Average speed in m/s over the last 5 seconds of readings, or null when there are none. */
    val avg5sMps: StateFlow<Double?> = _avg5sMps.asStateFlow()

    private val _trip = MutableStateFlow(Trip(startMs = System.currentTimeMillis()))
    val trip: StateFlow<Trip> = _trip.asStateFlow()

    /** Recent readings and events for the user to share when something looks wrong. */
    val diagnostics = DiagnosticLog()

    private val _lastReading = MutableStateFlow<GpsReading?>(null)
    /** The most recent raw reading from the phone, for diagnostics. */
    val lastReading: StateFlow<GpsReading?> = _lastReading.asStateFlow()

    private val _readingCount = MutableStateFlow(0)
    /** Number of readings received since the app started. */
    val readingCount: StateFlow<Int> = _readingCount.asStateFlow()

    private val _gpsEnabled = MutableStateFlow(true)
    /** False when the phone's location services for GPS are switched off. */
    val gpsEnabled: StateFlow<Boolean> = _gpsEnabled.asStateFlow()

    // onProviderEnabled/Disabled are deprecated on API 31+, but still the only callbacks for GPS state.
    @Suppress("DEPRECATION")
    private val listener = object : LocationListener {
        override fun onLocationChanged(loc: Location) = handle(loc)

        override fun onProviderEnabled(provider: String) {
            if (provider == LocationManager.GPS_PROVIDER) {
                _gpsEnabled.value = true
                diagnostics.add(DiagnosticLog.eventLine("location switched on"))
            }
        }

        override fun onProviderDisabled(provider: String) {
            if (provider == LocationManager.GPS_PROVIDER) {
                diagnostics.add(DiagnosticLog.eventLine("location switched off"))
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
            timeMs = loc.elapsedRealtimeNanos / 1_000_000L,
            speedAccuracyMps = if (loc.hasSpeedAccuracy()) loc.speedAccuracyMetersPerSecond else null,
        )
        // Raw values as the phone reported them, for the diagnostics panel. No position is kept.
        _lastReading.value = GpsReading(reportedMps = fix.speedMps, accuracyM = fix.accuracyM)
        _readingCount.value = _readingCount.value + 1
        _lastReadingMs.value = System.currentTimeMillis()
        val gapMs = if (last != null && fix.timeMs > 0L) fix.timeMs - last!!.timeMs else null
        val update = calculator.apply(_trip.value, last, fix)
        last = update.last
        val now = SystemClock.elapsedRealtime()
        update.speedMps?.let { reported ->
            lastSpeedAtMs = now
            window.add(now, reported)
            if (reported > 0.0) {
                zeroStreak = 0
                _speedMps.value = reported
            } else {
                // GPS sometimes reports one 0 while moving. One zero is held; two in a row
                // is a real stop. Counting readings works at any GPS rate (walking or driving).
                zeroStreak++
                if (zeroStreak >= 2 || _speedMps.value == null) _speedMps.value = 0.0
            }
        }
        _avg5sMps.value = window.average(now)
        diagnostics.add(
            DiagnosticLog.readingLine(
                DiagnosticLog.ReadingEntry(
                    reportedMps = fix.speedMps,
                    speedAccuracyMps = fix.speedAccuracyMps,
                    accuracyM = fix.accuracyM,
                    gapMs = gapMs,
                    note = update.note,
                    addedM = update.addedM,
                    shownMps = _speedMps.value,
                    zeroStreak = zeroStreak,
                    tripM = update.trip.distanceM,
                ),
            )
        )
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
        lastHeartbeatMs = 0L
        _gpsEnabled.value = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        diagnostics.add(
            DiagnosticLog.eventLine(
                "GPS started, interval=$intervalMs ms, location on=${_gpsEnabled.value}",
            )
        )
        if (running) handler.postDelayed(staleCheck, CHECK_EVERY_MS)
    }

    /** Stops GPS so the phone does not keep using location in the background. */
    fun stop() {
        if (!running) return
        diagnostics.add(DiagnosticLog.eventLine("GPS stopped"))
        running = false
        handler.removeCallbacks(staleCheck)
        locationManager.removeUpdates(listener)
        _speedMps.value = null
        _avg5sMps.value = null
        window.clear()
        // Forget the last fix so a restart does not count the gap as distance.
        last = null
    }

    /**
     * Clears the speed and average when no reading with a speed has arrived for [STALE_MS].
     * Old speed must not look current: without GPS the screen shows "Waiting for GPS" instead.
     * Called once a second while GPS runs; the trip is not changed.
     */
    fun expireStale(nowMs: Long = SystemClock.elapsedRealtime()) {
        if (!running) return
        _avg5sMps.value = window.average(nowMs)
        if (nowMs - lastSpeedAtMs > STALE_MS) {
            if (_speedMps.value != null) {
                diagnostics.add(DiagnosticLog.eventLine("no GPS reading for 5 s, speed cleared"))
            }
            _speedMps.value = null
            zeroStreak = 0
        }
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
