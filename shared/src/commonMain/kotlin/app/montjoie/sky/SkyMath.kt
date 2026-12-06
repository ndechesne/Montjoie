package app.montjoie.sky

import app.montjoie.toRadians
import app.montjoie.toDegrees
import kotlin.math.PI
import kotlin.time.Instant
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** A direction in the sky: azimuth clockwise from true north and altitude above the horizon, in degrees. */
data class Horizontal(val azimuth: Double, val altitude: Double)

/** Equatorial coordinates in degrees: right ascension 0..360 and declination. */
data class Equatorial(val ra: Double, val dec: Double)

/**
 * Turns catalogue positions (equatorial, J2000) into directions in the sky for a place and time.
 * Accurate to about an arcminute, far more than a sky map needs: precession is applied, while
 * nutation and aberration (under half an arcminute) are left out.
 */
object SkyMath {
    private const val J2000 = 2_451_545.0

    fun julianDay(instant: Instant): Double =
        instant.epochSeconds / 86_400.0 + instant.nanosecondsOfSecond / 86_400e9 + 2_440_587.5

    /** Greenwich mean sidereal time in degrees (IAU 1982). */
    fun greenwichSiderealDeg(jd: Double): Double {
        val d = jd - J2000
        val t = d / 36_525
        return norm(280.46061837 + 360.98564736629 * d + 0.000387933 * t * t - t * t * t / 38_710_000)
    }

    /** J2000 coordinates precessed to the equator and equinox of [jd] (IAU 1976 angles). */
    fun precessFromJ2000(p: Equatorial, jd: Double): Equatorial {
        val t = (jd - J2000) / 36_525
        val arcsec = PI / 180 / 3600
        val zeta = (2306.2181 * t + 0.30188 * t * t + 0.017998 * t * t * t) * arcsec
        val z = (2306.2181 * t + 1.09468 * t * t + 0.018203 * t * t * t) * arcsec
        val theta = (2004.3109 * t - 0.42665 * t * t - 0.041833 * t * t * t) * arcsec
        val ra = toRadians(p.ra)
        val dec = toRadians(p.dec)
        val a = cos(dec) * sin(ra + zeta)
        val b = cos(theta) * cos(dec) * cos(ra + zeta) - sin(theta) * sin(dec)
        val c = sin(theta) * cos(dec) * cos(ra + zeta) + cos(theta) * sin(dec)
        return Equatorial(norm(toDegrees(atan2(a, b) + z)), toDegrees(asin(c.coerceIn(-1.0, 1.0))))
    }

    /**
     * Where [p] (equatorial, of date) appears from [latitude], [longitude] (east positive) at [jd],
     * without refraction.
     */
    fun horizontal(p: Equatorial, latitude: Double, longitude: Double, jd: Double): Horizontal {
        val hourAngle = toRadians(greenwichSiderealDeg(jd) + longitude - p.ra)
        val dec = toRadians(p.dec)
        val lat = toRadians(latitude)
        val alt = asin((sin(lat) * sin(dec) + cos(lat) * cos(dec) * cos(hourAngle)).coerceIn(-1.0, 1.0))
        val az = atan2(-cos(dec) * sin(hourAngle), sin(dec) * cos(lat) - cos(dec) * sin(lat) * cos(hourAngle))
        return Horizontal(norm(toDegrees(az)), toDegrees(alt))
    }

    /** J2000 catalogue position to a direction in the sky, including precession and refraction. */
    fun see(j2000: Equatorial, latitude: Double, longitude: Double, jd: Double): Horizontal {
        val h = horizontal(precessFromJ2000(j2000, jd), latitude, longitude, jd)
        return h.copy(altitude = h.altitude + refractionDeg(h.altitude))
    }

    /**
     * How much the atmosphere lifts an object at true [altitude] (Sæmundsson's formula, standard
     * conditions): about half a degree at the horizon, an arcminute at 45°.
     */
    fun refractionDeg(altitude: Double): Double {
        if (altitude < -1.5) return 0.0
        val a = altitude.coerceAtLeast(-1.0)
        return 1.02 / tan(toRadians(a + 10.3 / (a + 5.11))) / 60
    }

    fun norm(deg: Double): Double = ((deg % 360) + 360) % 360
}
