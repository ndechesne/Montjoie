package app.montjoie.format

import app.montjoie.toRadians
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt

/** A UTM position on WGS 84. [band] is the latitude band letter (C..X; N and above is north). */
data class UtmPosition(val zone: Int, val band: Char, val easting: Double, val northing: Double)

/**
 * WGS 84 to UTM and MGRS, using the Krüger series (accurate to well under a millimetre within
 * a zone). Includes the Norway and Svalbard zone exceptions. UTM covers 80° S to 84° N; beyond
 * that (polar UPS) it returns null.
 */
object Utm {
    private const val A = 6378137.0
    private const val F = 1 / 298.257223563
    private const val K0 = 0.9996
    private const val BANDS = "CDEFGHJKLMNPQRSTUVWX"
    private val n = F / (2 - F)
    private val rectifyingRadius = A / (1 + n) * (1 + n * n / 4 + n * n * n * n / 64)
    private val alpha = doubleArrayOf(
        n / 2 - 2 * n * n / 3 + 5 * n * n * n / 16,
        13 * n * n / 48 - 3 * n * n * n / 5,
        61 * n * n * n / 240,
    )
    private val k = 2 * sqrt(n) / (1 + n)

    fun zone(lat: Double, lon: Double): Int {
        var zone = (floor((lon + 180) / 6).toInt() + 1).coerceIn(1, 60)
        if (lat >= 56 && lat < 64 && lon >= 3 && lon < 12) zone = 32 // south-west Norway
        if (lat >= 72 && lat < 84 && lon >= 0 && lon < 42) {          // Svalbard
            zone = when {
                lon < 9 -> 31
                lon < 21 -> 33
                lon < 33 -> 35
                else -> 37
            }
        }
        return zone
    }

    fun fromLatLon(lat: Double, lon: Double): UtmPosition? {
        if (lat < -80 || lat > 84) return null
        val zone = zone(lat, lon)
        val centralMeridian = (zone - 1) * 6 - 180 + 3
        val phi = toRadians(lat)
        val dLambda = toRadians(normalizeLongitude(lon - centralMeridian))

        val sinPhi = sin(phi)
        val t = sinh(atanh(sinPhi) - k * atanh(k * sinPhi))
        val xi = atan(t / cos(dLambda))
        val eta = atanh(sin(dLambda) / sqrt(1 + t * t))
        var e = eta
        var nn = xi
        for (j in 1..3) {
            e += alpha[j - 1] * cos(2 * j * xi) * sinh(2 * j * eta)
            nn += alpha[j - 1] * sin(2 * j * xi) * cosh(2 * j * eta)
        }
        val easting = 500_000 + K0 * rectifyingRadius * e
        val northing = K0 * rectifyingRadius * nn + if (lat < 0) 10_000_000 else 0
        val band = BANDS[floor((lat + 80) / 8).toInt().coerceIn(0, BANDS.length - 1)]
        return UtmPosition(zone, band, easting, northing)
    }

    /** MGRS grid reference to 1 m, as (grid zone + 100 km square, "easting northing"), e.g. ("32T LR", "34198 77667"). */
    fun mgrs(lat: Double, lon: Double): Pair<String, String>? {
        val utm = fromLatLon(lat, lon) ?: return null
        // MGRS truncates rather than rounds, so a reference always names the square it's in.
        val e = floor(utm.easting).toLong()
        val north = floor(utm.northing).toLong()
        val columns = when (utm.zone % 3) {
            1 -> "ABCDEFGH"
            2 -> "JKLMNPQR"
            else -> "STUVWXYZ"
        }
        val rows = "ABCDEFGHJKLMNPQRSTUV"
        val column = columns[((e / 100_000).toInt() - 1).coerceIn(0, 7)]
        val row = rows[((north / 100_000).toInt() + if (utm.zone % 2 == 0) 5 else 0) % 20]
        return "${utm.zone}${utm.band} $column$row" to (e % 100_000).toString().padStart(5, '0') + " " + (north % 100_000).toString().padStart(5, '0')
    }

    private fun atanh(x: Double) = 0.5 * kotlin.math.ln((1 + x) / (1 - x))

    private fun normalizeLongitude(d: Double) = ((d + 540) % 360) - 180
}
