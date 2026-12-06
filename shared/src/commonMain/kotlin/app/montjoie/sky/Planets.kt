package app.montjoie.sky

import app.montjoie.toRadians
import app.montjoie.toDegrees
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

/** The planets visible to the naked eye. */
enum class Planet { MERCURY, VENUS, MARS, JUPITER, SATURN }

/** A planet as seen from Earth: J2000 position, distance in astronomical units and visual magnitude. */
data class PlanetPosition(val planet: Planet, val j2000: Equatorial, val distanceAu: Double, val magnitude: Double)

/**
 * Planet positions from JPL's "Keplerian Elements for Approximate Positions of the Major Planets"
 * (E. M. Standish, Table 1, valid 1800–2050), accurate to a few arcminutes at worst, and
 * magnitudes from the classic formulas in Meeus, "Astronomical Algorithms" (Saturn without its
 * rings, so up to half a magnitude too faint).
 */
object Planets {
    private class Elements(
        val a: Double, val aRate: Double,
        val e: Double, val eRate: Double,
        val i: Double, val iRate: Double,
        val l: Double, val lRate: Double,
        val peri: Double, val periRate: Double,
        val node: Double, val nodeRate: Double,
    )

    // a (au), e, I (°), mean longitude L (°), longitude of perihelion (°), ascending node (°),
    // each with its rate per Julian century.
    private val MERCURY = Elements(0.38709927, 0.00000037, 0.20563593, 0.00001906, 7.00497902, -0.00594749,
        252.25032350, 149472.67411175, 77.45779628, 0.16047689, 48.33076593, -0.12534081)
    private val VENUS = Elements(0.72333566, 0.00000390, 0.00677672, -0.00004107, 3.39467605, -0.00078890,
        181.97909950, 58517.81538729, 131.60246718, 0.00268329, 76.67984255, -0.27769418)
    private val EARTH = Elements(1.00000261, 0.00000562, 0.01671123, -0.00004392, -0.00001531, -0.01294668,
        100.46457166, 35999.37244981, 102.93768193, 0.32327364, 0.0, 0.0)
    private val MARS = Elements(1.52371034, 0.00001847, 0.09339410, 0.00007882, 1.84969142, -0.00813131,
        -4.55343205, 19140.30268499, -23.94362959, 0.44441088, 49.55953891, -0.29257343)
    private val JUPITER = Elements(5.20288700, -0.00011607, 0.04838624, -0.00013253, 1.30439695, -0.00183714,
        34.39644051, 3034.74612775, 14.72847983, 0.21252668, 100.47390909, 0.20469106)
    private val SATURN = Elements(9.53667594, -0.00125060, 0.05386179, -0.00050991, 2.48599187, 0.00193609,
        49.95424423, 1222.49362201, 92.59887831, -0.41897216, 113.66242448, -0.28867794)

    private fun elements(p: Planet) = when (p) {
        Planet.MERCURY -> MERCURY
        Planet.VENUS -> VENUS
        Planet.MARS -> MARS
        Planet.JUPITER -> JUPITER
        Planet.SATURN -> SATURN
    }

    private const val OBLIQUITY_J2000 = 23.43928

    fun position(planet: Planet, jd: Double): PlanetPosition {
        val t = (jd - 2_451_545.0) / 36_525
        val p = heliocentric(elements(planet), t)
        val earth = heliocentric(EARTH, t)
        val x = p[0] - earth[0]
        val y = p[1] - earth[1]
        val z = p[2] - earth[2]
        val distance = sqrt(x * x + y * y + z * z)
        // Ecliptic to equatorial (both J2000).
        val eps = toRadians(OBLIQUITY_J2000)
        val xe = x
        val ye = cos(eps) * y - sin(eps) * z
        val ze = sin(eps) * y + cos(eps) * z
        val ra = SkyMath.norm(toDegrees(atan2(ye, xe)))
        val dec = toDegrees(asin(ze / distance))

        val r = sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2])
        val rEarth = sqrt(earth[0] * earth[0] + earth[1] * earth[1] + earth[2] * earth[2])
        // Phase angle: Sun–planet–Earth.
        val phase = toDegrees(acos(((r * r + distance * distance - rEarth * rEarth) / (2 * r * distance)).coerceIn(-1.0, 1.0)))
        return PlanetPosition(planet, Equatorial(ra, dec), distance, magnitude(planet, r, distance, phase))
    }

    private fun magnitude(planet: Planet, r: Double, delta: Double, i: Double): Double {
        val base = 5 * log10(r * delta)
        return base + when (planet) {
            Planet.MERCURY -> -0.42 + 0.0380 * i - 0.000273 * i * i + 0.000002 * i * i * i
            Planet.VENUS -> -4.40 + 0.0009 * i + 0.000239 * i * i - 0.00000065 * i * i * i
            Planet.MARS -> -1.52 + 0.016 * i
            Planet.JUPITER -> -9.40 + 0.005 * i
            Planet.SATURN -> -8.88
        }
    }

    /** Heliocentric ecliptic J2000 position in au, [t] in Julian centuries from J2000. */
    private fun heliocentric(el: Elements, t: Double): DoubleArray {
        val a = el.a + el.aRate * t
        val e = el.e + el.eRate * t
        val i = toRadians(el.i + el.iRate * t)
        val l = el.l + el.lRate * t
        val peri = el.peri + el.periRate * t
        val node = el.node + el.nodeRate * t
        val w = toRadians(peri - node)
        val om = toRadians(node)
        val m = toRadians(((l - peri) % 360 + 540) % 360 - 180)
        // Kepler's equation by Newton's method.
        var ea = m + e * sin(m)
        for (step in 0 until 10) {
            val d = (ea - e * sin(ea) - m) / (1 - e * cos(ea))
            ea -= d
            if (abs(d) < 1e-12) break
        }
        val xp = a * (cos(ea) - e)
        val yp = a * sqrt(1 - e * e) * sin(ea)
        return doubleArrayOf(
            (cos(w) * cos(om) - sin(w) * sin(om) * cos(i)) * xp + (-sin(w) * cos(om) - cos(w) * sin(om) * cos(i)) * yp,
            (cos(w) * sin(om) + sin(w) * cos(om) * cos(i)) * xp + (-sin(w) * sin(om) + cos(w) * cos(om) * cos(i)) * yp,
            sin(w) * sin(i) * xp + cos(w) * sin(i) * yp,
        )
    }
}
