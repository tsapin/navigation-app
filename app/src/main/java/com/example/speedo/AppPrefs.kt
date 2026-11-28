package com.example.speedo

import android.content.Context

/** Small per-device settings store. Holds only unit and GPS-rate settings, never location data. */
class AppPrefs(context: Context) {
    private val sp = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun unit(): SpeedUnit {
        val stored = sp.getString(KEY_UNIT, null) ?: return SpeedUnit.KMH
        return SpeedUnit.entries.firstOrNull { it.name == stored } ?: SpeedUnit.KMH
    }

    fun setUnit(unit: SpeedUnit) {
        sp.edit().putString(KEY_UNIT, unit.name).apply()
    }

    fun keepScreenOn(): Boolean = sp.getBoolean(KEY_KEEP_ON, true)

    fun setKeepScreenOn(value: Boolean) {
        sp.edit().putBoolean(KEY_KEEP_ON, value).apply()
    }

    /** GPS reporting interval in milliseconds, always within the allowed range. */
    fun gpsIntervalMs(): Long = sp.getLong(KEY_INTERVAL_MS, SpeedTracker.DEFAULT_INTERVAL_MS)
        .coerceIn(SpeedTracker.MIN_INTERVAL_MS, SpeedTracker.MAX_INTERVAL_MS)

    fun setGpsIntervalMs(ms: Long) {
        val clamped = ms.coerceIn(SpeedTracker.MIN_INTERVAL_MS, SpeedTracker.MAX_INTERVAL_MS)
        sp.edit().putLong(KEY_INTERVAL_MS, clamped).apply()
    }

    private companion object {
        const val FILE_NAME = "speedo"
        const val KEY_UNIT = "unit"
        const val KEY_KEEP_ON = "keepOn"
        const val KEY_INTERVAL_MS = "gpsIntervalMs"
    }
}
