package com.example.speedo

/**
 * The units the user can pick. Each unit defines its speed and distance conversions in one place.
 * Knots are exact: 1 knot = 1.852 km/h, so 1 m/s = 3.6 / 1.852 knots.
 */
enum class SpeedUnit(
    val label: String,
    val distanceLabel: String,
    private val mpsFactor: Double,
    private val metersPerDistanceUnit: Double,
) {
    KMH(label = "km/h", distanceLabel = "km", mpsFactor = 3.6, metersPerDistanceUnit = 1000.0),
    MPH(label = "mph", distanceLabel = "mi", mpsFactor = 2.2369362921, metersPerDistanceUnit = 1609.344),
    KNOTS(label = "knots", distanceLabel = "nmi", mpsFactor = 3.6 / 1.852, metersPerDistanceUnit = 1852.0);

    /** Converts a speed in metres per second into this unit. */
    fun convertSpeed(metersPerSecond: Double): Double = metersPerSecond * mpsFactor

    /** Converts a distance in metres into this unit's distance. */
    fun convertDistance(meters: Double): Double = meters / metersPerDistanceUnit
}
