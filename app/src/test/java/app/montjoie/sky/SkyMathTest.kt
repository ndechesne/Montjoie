package app.montjoie.sky

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Instant
import kotlin.math.abs

/** Reference values computed with astropy 8.0 (AltAz without refraction, builtin ephemeris). */
class SkyMathTest {
    private fun jd(iso: String) = SkyMath.julianDay(Instant.parse(iso))

    @Test
    fun julianDayAndSiderealTime() {
        assertEquals(2_451_545.0, jd("2000-01-01T12:00:00Z"), 1e-9)
        assertEquals(85.3637, SkyMath.greenwichSiderealDeg(jd("2026-01-15T22:00:00Z")), 0.002)
        assertEquals(88.7138, SkyMath.greenwichSiderealDeg(jd("2026-06-20T12:00:00Z")), 0.002)
    }

    private fun star(ra: Double, dec: Double, lat: Double, lon: Double, iso: String, az: Double, alt: Double) {
        val j = jd(iso)
        val seen = SkyMath.horizontal(SkyMath.precessFromJ2000(Equatorial(ra, dec), j), lat, lon, j)
        // Within 0.03° (2'): nutation and aberration, left out, are under 1'.
        assertEquals(alt, seen.altitude, 0.03)
        val dAz = abs(((seen.azimuth - az) % 360 + 540) % 360 - 180)
        assertTrue("azimuth $seen vs $az", dAz < 0.05 / Math.cos(Math.toRadians(alt)).coerceAtLeast(0.02))
    }

    @Test
    fun starsFromParis() {
        val t = "2026-01-15T22:00:00Z"
        star(101.2871, -16.7161, 48.8566, 2.3522, t, az = 165.534, alt = 23.249) // Sirius
        star(279.2346, 38.7836, 48.8566, 2.3522, t, az = 350.880, alt = -1.726) // Vega, just set
        star(37.9529, 89.2642, 48.8566, 2.3522, t, az = 359.373, alt = 49.323) // Polaris
        star(88.7929, 7.4071, 48.8566, 2.3522, t, az = 177.851, alt = 48.537) // Betelgeuse
    }

    @Test
    fun starsFromSydney() {
        val t = "2026-06-20T12:00:00Z"
        star(95.9879, -52.6958, -33.8688, 151.2093, t, az = 200.982, alt = 2.145) // Canopus
        star(219.8996, -60.8353, -33.8688, 151.2093, t, az = 199.001, alt = 60.134) // Rigil Kentaurus
        star(279.2346, 38.7836, -33.8688, 151.2093, t, az = 30.117, alt = 8.613) // Vega
    }

    @Test
    fun precessionOverDecades() {
        // In 26 years the equinox moves ~0.36° along the ecliptic; Polaris's declination grows.
        val j = jd("2026-01-01T00:00:00Z")
        val polaris = SkyMath.precessFromJ2000(Equatorial(37.9529, 89.2642), j)
        assertTrue(polaris.dec > 89.264)
        assertEquals(Equatorial(10.0, 20.0), SkyMath.precessFromJ2000(Equatorial(10.0, 20.0), 2_451_545.0))
    }

    @Test
    fun refraction() {
        assertEquals(0.48, SkyMath.refractionDeg(0.0), 0.01)
        assertEquals(1.0 / 60, SkyMath.refractionDeg(45.0), 0.1 / 60)
        assertEquals(0.0, SkyMath.refractionDeg(-5.0), 0.0)
        // Seen positions include it: a star on the true horizon appears half a degree up.
        val j = jd("2026-01-15T22:00:00Z")
        val vega = SkyMath.see(Equatorial(279.2346, 38.7836), 48.8566, 2.3522, j)
        assertEquals(-1.726 + SkyMath.refractionDeg(-1.726), vega.altitude, 0.03)
    }
}
