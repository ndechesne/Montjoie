package app.montjoie.nav

import app.montjoie.toRadians
import app.montjoie.toDegrees
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Great-circle distance and direction between two positions (spherical Earth, plenty for walking or sailing). */
object Geo {
    private const val EARTH_RADIUS_M = 6_371_008.8

    /** Distance in metres (haversine). */
    fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = toRadians(lat1)
        val p2 = toRadians(lat2)
        val dp = p2 - p1
        val dl = toRadians(lon2 - lon1)
        val h = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
        return 2 * EARTH_RADIUS_M * asin(min(1.0, sqrt(h)))
    }

    /** Initial bearing from the first position to the second, in degrees clockwise from true north (0..360). */
    fun bearingDeg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = toRadians(lat1)
        val p2 = toRadians(lat2)
        val dl = toRadians(lon2 - lon1)
        val y = sin(dl) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        return (toDegrees(atan2(y, x)) + 360) % 360
    }
}
