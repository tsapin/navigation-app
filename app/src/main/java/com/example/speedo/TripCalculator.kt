package com.example.speedo

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** One GPS reading, reduced to the numbers the trip needs. Nothing else is kept. */
data class Fix(
    val lat: Double,
    val lon: Double,
    val speedMps: Double?,
    val accuracyM: Float?,
    /** Time of the fix in milliseconds on the elapsed-realtime clock; 0 when unknown. */
    val timeMs: Long = 0L,
    /** The phone's own estimate of its speed error, in m/s, when it gives one. */
    val speedAccuracyMps: Float? = null,
)

/** Result of applying one fix to the trip. */
data class TripUpdate(
    /** Speed after this fix, or null when the fix carried no speed (the last known value should stay). */
    val speedMps: Double?,
    val trip: Trip,
    /** The last accepted fix; used to measure the next step. */
    val last: Fix?,
    /**
     * Why this fix was used or skipped: "first", "inaccurate", "jump", "still", "short" or
     * "counted". Only for the diagnostics log.
     */
    val note: String = "",
    /** Distance added to the trip by this fix, in metres. */
    val addedM: Double = 0.0,
)

/**
 * Pure trip logic with no Android dependencies, so it can be unit tested on the JVM.
 *
 * - Speeds below [minMoveSpeedMps] are GPS jitter while standing still, so they count as 0.
 * - Fixes less accurate than [maxAccuracyM] never add distance.
 * - Steps shorter than [minStepM] are ignored, so a stationary phone does not drift.
 */
class TripCalculator(
    private val maxAccuracyM: Float = 25f,
    private val minMoveSpeedMps: Double = 0.28,
    private val minStepM: Double = 2.0,
) {
    fun apply(trip: Trip, last: Fix?, fix: Fix): TripUpdate {
        // A missing speed stays "unknown" (null). It must not be read as a stop, or the
        // display drops to 0 for every fix that carries no speed.
        // Readings above MAX_PLAUSIBLE_MPS are GPS errors: treat them as unknown, so they
        // neither show nor set the top speed.
        val speed: Double? = fix.speedMps
            ?.takeIf { it <= MAX_PLAUSIBLE_MPS }
            ?.coerceAtLeast(0.0)
            ?.let { if (it < minMoveSpeedMps) 0.0 else it }

        val accuracy = fix.accuracyM
        val accurate = accuracy == null || accuracy <= maxAccuracyM

        var added = 0.0
        var newLast = last
        val note: String
        if (!accurate) {
            note = "inaccurate"
        } else if (last == null) {
            newLast = fix
            note = "first"
        } else if (impliedSpeedMps(last, fix)?.let { it > MAX_PLAUSIBLE_MPS } == true) {
            // The position jumped further than any car could go in that time: a GPS
            // error. Do not count it and keep the old anchor.
            note = "jump"
        } else {
            // Measure from the last counted position, not the last fix. At 1 fix per
            // second a walker moves about 1.4 m per fix, so measuring fix-to-fix would
            // never reach the 2 m step and the distance would stay at 0.
            val moving = speed == null || speed > 0.0
            // Without a reported speed, GPS wobble of a few metres looks like movement
            // (a stopped car at a light counted hundreds of metres). Require a move of
            // at least twice the reported accuracy in that case.
            val threshold = if (speed == null) maxOf(minStepM, 2.0 * (fix.accuracyM ?: 0f)) else minStepM
            val step = distanceM(last, fix)
            note = when {
                !moving -> "still"
                step >= threshold -> {
                    added = step
                    newLast = fix
                    "counted"
                }
                else -> "short"
            }
        }

        return TripUpdate(
            speedMps = speed,
            trip = trip.copy(
                maxMps = maxOf(trip.maxMps, speed ?: 0.0),
                distanceM = trip.distanceM + added,
            ),
            last = newLast,
            note = note,
            addedM = added,
        )
    }

    companion object {
        private const val EARTH_RADIUS_M = 6_371_000.0

        /** About 250 km/h. Faster readings or position jumps are treated as GPS errors. */
        const val MAX_PLAUSIBLE_MPS = 70.0

        /** Distance over time between two fixes, or null when the times are unknown. */
        private fun impliedSpeedMps(from: Fix, to: Fix): Double? {
            if (from.timeMs <= 0L || to.timeMs <= from.timeMs) return null
            val seconds = (to.timeMs - from.timeMs) / 1000.0
            return distanceM(from, to) / seconds
        }

        /** Great-circle distance in metres (haversine). */
        fun distanceM(a: Fix, b: Fix): Double {
            val lat1 = Math.toRadians(a.lat)
            val lat2 = Math.toRadians(b.lat)
            val dLat = lat2 - lat1
            val dLon = Math.toRadians(b.lon - a.lon)
            val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
            return 2 * EARTH_RADIUS_M * asin(min(1.0, sqrt(h)))
        }
    }
}
