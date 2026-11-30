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
)

/** Result of applying one fix to the trip. */
data class TripUpdate(
    /** Speed after this fix, or null when the fix carried no speed (the last known value should stay). */
    val speedMps: Double?,
    val trip: Trip,
    /** The last accepted fix; used to measure the next step. */
    val last: Fix?,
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
        val speed: Double? = fix.speedMps?.coerceAtLeast(0.0)?.let { if (it < minMoveSpeedMps) 0.0 else it }

        val accuracy = fix.accuracyM
        val accurate = accuracy == null || accuracy <= maxAccuracyM

        var added = 0.0
        var newLast = last
        if (accurate) {
            if (last == null) {
                newLast = fix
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
                if (moving && step >= threshold) {
                    added = step
                    newLast = fix
                }
            }
        }

        return TripUpdate(
            speedMps = speed,
            trip = trip.copy(
                maxMps = maxOf(trip.maxMps, speed ?: 0.0),
                distanceM = trip.distanceM + added,
            ),
            last = newLast,
        )
    }

    companion object {
        private const val EARTH_RADIUS_M = 6_371_000.0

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
