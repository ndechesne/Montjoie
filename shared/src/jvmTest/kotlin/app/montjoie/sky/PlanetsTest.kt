package app.montjoie.sky

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Instant
import kotlin.math.abs
import kotlin.math.cos

/** Reference positions computed with astropy 8.0 (get_body, builtin ephemeris, GCRS). */
class PlanetsTest {
    private fun planet(p: Planet, iso: String, ra: Double, dec: Double, distance: Double) {
        val pos = Planets.position(p, SkyMath.julianDay(Instant.parse(iso)))
        val dRa = abs(((pos.j2000.ra - ra) % 360 + 540) % 360 - 180) * cos(Math.toRadians(dec))
        val dDec = abs(pos.j2000.dec - dec)
        // JPL's approximate elements are good to a few arcminutes; allow 0.1°.
        assertTrue("$p $iso: ${pos.j2000} vs ($ra, $dec)", dRa < 0.1 && dDec < 0.1)
        assertEquals("$p $iso distance", distance, pos.distanceAu, 0.002 * distance)
    }

    @Test
    fun matchesTheReferenceOverFiftyYears() {
        planet(Planet.MERCURY, "1990-07-01T00:00:00Z", ra = 97.618, dec = 24.346, distance = 1.3217)
        planet(Planet.VENUS, "1990-07-01T00:00:00Z", ra = 65.689, dec = 20.008, distance = 1.3513)
        planet(Planet.MARS, "1990-07-01T00:00:00Z", ra = 21.252, dec = 6.723, distance = 1.1933)
        planet(Planet.JUPITER, "1990-07-01T00:00:00Z", ra = 111.059, dec = 22.239, distance = 6.2130)
        planet(Planet.SATURN, "1990-07-01T00:00:00Z", ra = 294.970, dec = -21.360, distance = 9.0227)
        planet(Planet.MERCURY, "2026-01-15T22:00:00Z", ra = 293.822, dec = -23.490, distance = 1.4302)
        planet(Planet.VENUS, "2026-01-15T22:00:00Z", ra = 299.893, dec = -21.623, distance = 1.7098)
        planet(Planet.MARS, "2026-01-15T22:00:00Z", ra = 295.884, dec = -22.296, distance = 2.3971)
        planet(Planet.JUPITER, "2026-01-15T22:00:00Z", ra = 110.602, dec = 22.362, distance = 4.2386)
        planet(Planet.SATURN, "2026-01-15T22:00:00Z", ra = 357.976, dec = -3.292, distance = 9.9446)
        planet(Planet.MERCURY, "2026-06-20T12:00:00Z", ra = 114.517, dec = 21.640, distance = 0.7458)
        planet(Planet.VENUS, "2026-06-20T12:00:00Z", ra = 130.763, dec = 20.243, distance = 1.1211)
        planet(Planet.MARS, "2026-06-20T12:00:00Z", ra = 51.389, dec = 18.277, distance = 2.1363)
        planet(Planet.JUPITER, "2026-06-20T12:00:00Z", ra = 119.732, dec = 21.064, distance = 6.1406)
        planet(Planet.SATURN, "2026-06-20T12:00:00Z", ra = 13.130, dec = 3.086, distance = 9.6680)
        planet(Planet.MERCURY, "2030-03-01T00:00:00Z", ra = 335.182, dec = -12.582, distance = 1.3768)
        planet(Planet.VENUS, "2030-03-01T00:00:00Z", ra = 295.939, dec = -17.208, distance = 0.5466)
        planet(Planet.MARS, "2030-03-01T00:00:00Z", ra = 0.719, dec = -0.392, distance = 2.2921)
        planet(Planet.JUPITER, "2030-03-01T00:00:00Z", ra = 234.935, dec = -18.392, distance = 5.1003)
        planet(Planet.SATURN, "2030-03-01T00:00:00Z", ra = 47.323, dec = 15.544, distance = 9.4173)
        planet(Planet.MERCURY, "2045-11-11T06:00:00Z", ra = 236.892, dec = -21.284, distance = 0.7008)
        planet(Planet.VENUS, "2045-11-11T06:00:00Z", ra = 274.158, dec = -27.418, distance = 0.5190)
        planet(Planet.MARS, "2045-11-11T06:00:00Z", ra = 169.963, dec = 6.064, distance = 1.9079)
        planet(Planet.JUPITER, "2045-11-11T06:00:00Z", ra = 334.560, dec = -11.875, distance = 4.6636)
        planet(Planet.SATURN, "2045-11-11T06:00:00Z", ra = 249.382, dec = -20.583, distance = 10.9277)
    }

    @Test
    fun magnitudesArePlausible() {
        val jan2026 = SkyMath.julianDay(Instant.parse("2026-01-15T22:00:00Z"))
        // Jupiter at opposition (10 January 2026) shines at about −2.7.
        assertEquals(-2.7, Planets.position(Planet.JUPITER, jan2026).magnitude, 0.2)
        // Venus, near greatest brilliancy in early 2030, is about −4.5.
        val mar2030 = SkyMath.julianDay(Instant.parse("2030-03-01T00:00:00Z"))
        assertEquals(-4.5, Planets.position(Planet.VENUS, mar2030).magnitude, 0.3)
        // Saturn stays between about −0.5 and +1.5 (here without its rings).
        val saturn = Planets.position(Planet.SATURN, jan2026).magnitude
        assertTrue("Saturn $saturn", saturn in -0.5..1.5)
    }
}
