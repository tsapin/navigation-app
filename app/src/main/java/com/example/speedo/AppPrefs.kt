package com.example.speedo

import android.content.Context

enum class SpeedUnit(val label: String, private val mpsFactor: Double) {
    KMH("km/h", 3.6),
    MPH("mph", 2.2369362921),
    // 1 knot = 1.852 km/h exactly, so 1 m/s = 3.6 / 1.852 knots.
    KNOTS("knots", 3.6 / 1.852);

    fun convert(metersPerSecond: Double): Double = metersPerSecond * mpsFactor
}

/** Small per-device settings store (survives app restarts). */
class AppPrefs(context: Context) {
    private val sp = context.getSharedPreferences("speedo", Context.MODE_PRIVATE)

    fun unit(): SpeedUnit =
        try {
            SpeedUnit.valueOf(sp.getString("unit", SpeedUnit.KMH.name) ?: SpeedUnit.KMH.name)
        } catch (_: IllegalArgumentException) {
            SpeedUnit.KMH
        }

    fun setUnit(unit: SpeedUnit) {
        sp.edit().putString("unit", unit.name).apply()
    }

    fun keepScreenOn(): Boolean = sp.getBoolean("keepOn", true)

    fun setKeepScreenOn(value: Boolean) {
        sp.edit().putBoolean("keepOn", value).apply()
    }

    /** GPS reporting interval in milliseconds. Default 1000 (1 per second). */
    fun gpsIntervalMs(): Long = sp.getLong("gpsIntervalMs", SpeedTracker.DEFAULT_INTERVAL_MS)
        .coerceIn(SpeedTracker.MIN_INTERVAL_MS, SpeedTracker.MAX_INTERVAL_MS)

    fun setGpsIntervalMs(ms: Long) {
        sp.edit().putLong("gpsIntervalMs", ms.coerceIn(SpeedTracker.MIN_INTERVAL_MS, SpeedTracker.MAX_INTERVAL_MS)).apply()
    }
}
