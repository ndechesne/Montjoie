package app.montjoie.nav

import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max

/**
 * A summit from the bundled list (see tools/peaks.py). [isolationM] is the distance to the
 * nearest higher summit, null for the highest one in the data.
 */
data class Peak(
    val latitude: Double,
    val longitude: Double,
    val elevationM: Int,
    val isolationM: Int?,
    val name: String,
)

/** A summit as seen from somewhere: how far, in which direction and how high above the horizon. */
data class SeenPeak(
    val peak: Peak,
    val distanceM: Double,
    val bearingDeg: Double,
    /** Angle above (negative: below) the observer's horizon, after Earth's curvature and refraction. */
    val elevationDeg: Double,
)

/**
 * Picks which summits to show around a position, from the peak list alone (no terrain data):
 * notable peaks within range, those not hidden behind a nearer peak that looks higher in the
 * same direction, and only the most prominent-looking one in each direction sector.
 * Ridges and valley walls aren't in the data, so results mean "in this direction", not "visible".
 */
object Summits {
    const val MAX_DISTANCE_M = 50_000.0
    const val SECTOR_DEG = 10.0

    /** Zoom levels for [thin]: sector widths giving 6, 8, 12, 18, 24 and 36 summits at most. */
    val ZOOM_SECTORS_DEG = listOf(60.0, 45.0, 30.0, 20.0, 15.0, 10.0)
    const val DEFAULT_ZOOM = 2

    /** Closer than this, you're on the summit: it isn't shown. */
    private const val ON_SUMMIT_M = 300.0
    private const val EARTH_RADIUS_M = 6_371_008.8
    private const val REFRACTION = 0.13
    private const val M_PER_DEG_LAT = 111_195.0

    /** Parses peaks.tsv: latitude, longitude, elevation, isolation (0 = highest), name. */
    fun parse(lines: Sequence<String>): List<Peak> = lines
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .mapNotNull { line ->
            val f = line.split('\t', limit = 5)
            if (f.size != 5) return@mapNotNull null
            val isolation = f[3].toIntOrNull() ?: return@mapNotNull null
            Peak(
                latitude = f[0].toDoubleOrNull() ?: return@mapNotNull null,
                longitude = f[1].toDoubleOrNull() ?: return@mapNotNull null,
                elevationM = f[2].toIntOrNull() ?: return@mapNotNull null,
                isolationM = isolation.takeIf { it > 0 },
                name = f[4],
            )
        }
        .toList()

    /**
     * Summits to show from [latitude], [longitude] at [altitudeM] (sea level when unknown),
     * sorted by bearing, at most one per [SECTOR_DEG] sector.
     */
    fun around(
        peaks: List<Peak>,
        latitude: Double,
        longitude: Double,
        altitudeM: Double?,
        maxDistanceM: Double = MAX_DISTANCE_M,
    ): List<SeenPeak> {
        val eye = altitudeM ?: 0.0
        val dLat = maxDistanceM / M_PER_DEG_LAT
        val dLon = maxDistanceM / (M_PER_DEG_LAT * max(0.01, cos(Math.toRadians(latitude))))
        val inRange = peaks.asSequence()
            .filter { abs(it.latitude - latitude) <= dLat && abs(wrap(it.longitude - longitude)) <= dLon }
            .map { p ->
                val d = Geo.distanceM(latitude, longitude, p.latitude, p.longitude)
                SeenPeak(p, d, Geo.bearingDeg(latitude, longitude, p.latitude, p.longitude), elevationAngle(p.elevationM - eye, d))
            }
            .filter { it.distanceM in ON_SUMMIT_M..maxDistanceM }
            .sortedBy { it.distanceM }
            .toList()

        // Every peak in range can hide the ones behind it, notable or not.
        val unhidden = inRange.filterIndexed { i, far ->
            (0 until i).none { j -> hides(inRange[j], far) }
        }
        return unhidden
            .filter { isNotable(it) }
            .groupBy { (it.bearingDeg / SECTOR_DEG).toInt() }
            .values
            .map { sector -> sector.maxBy { it.elevationDeg } }
            .sortedBy { it.bearingDeg }
    }

    /**
     * Fewer summits from [around]'s list: the highest-looking one in each [sectorDeg] sector.
     * Sectors start at north, so a wider one always holds whole [SECTOR_DEG] sectors.
     */
    fun thin(seen: List<SeenPeak>, sectorDeg: Double): List<SeenPeak> =
        seen.groupBy { (it.bearingDeg / sectorDeg).toInt() }
            .values
            .map { sector -> sector.maxBy { it.elevationDeg } }
            .sortedBy { it.bearingDeg }

    /** The shown summit closest to [heading], if one lies within half a sector of it. */
    fun facing(seen: List<SeenPeak>, heading: Double): SeenPeak? =
        seen.map { it to abs(wrap(it.bearingDeg - heading)) }
            .filter { it.second <= SECTOR_DEG / 2 }
            .minByOrNull { it.second }
            ?.first

    /** Farther peaks need more isolation to be worth showing, so distant bumps don't crowd out landmarks. */
    private fun isNotable(p: SeenPeak): Boolean {
        val isolation = p.peak.isolationM ?: return true
        return isolation >= p.distanceM / 15
    }

    /**
     * Whether [near] (closer) hides [far]: in nearly the same direction, it looks at least as high.
     * A summit is taken to be about 1 km wide, so nearer ones cover a wider angle.
     */
    private fun hides(near: SeenPeak, far: SeenPeak): Boolean {
        val halfWidth = Math.toDegrees(atan(500.0 / near.distanceM)).coerceIn(0.5, 8.0)
        return abs(wrap(near.bearingDeg - far.bearingDeg)) <= halfWidth && near.elevationDeg >= far.elevationDeg
    }

    /** Apparent elevation of something [height] metres above the eye, [distance] metres away. */
    fun elevationAngle(height: Double, distance: Double): Double {
        val drop = distance * distance * (1 - REFRACTION) / (2 * EARTH_RADIUS_M)
        return Math.toDegrees(atan2(height - drop, distance))
    }

    /** Angle difference folded into -180..180. */
    private fun wrap(deg: Double): Double = ((deg % 360) + 540) % 360 - 180
}
