package app.montjoie.astro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs

class AstroTest {
    private val paris = ZoneId.of("Europe/Paris")

    private fun assertNear(expected: ZonedDateTime, actual: ZonedDateTime?, tolerance: Duration) {
        assertNotNull(actual)
        val diff = Duration.between(expected, actual).abs()
        assertTrue("expected $expected, got $actual", diff <= tolerance)
    }

    @Test
    fun parisSummerSolstice() {
        // Almanac: sunrise 05:47, sunset 21:58 CEST on 2024-06-21.
        val now = ZonedDateTime.of(2024, 6, 21, 10, 0, 0, 0, paris)
        val sun = Astro.sun(48.8566, 2.3522, now)
        assertNear(ZonedDateTime.of(2024, 6, 21, 5, 47, 0, 0, paris), sun.rise, Duration.ofMinutes(2))
        assertNear(ZonedDateTime.of(2024, 6, 21, 21, 58, 0, 0, paris), sun.set, Duration.ofMinutes(2))
        assertTrue(sun.civilDawn!!.isBefore(sun.rise))
        assertTrue(sun.civilDusk!!.isAfter(sun.set))
        // Next event after 10:00 is today's sunset.
        assertNear(sun.set!!, sun.nextSet, Duration.ofMinutes(1))
        assertTrue(sun.nextRise!!.isAfter(sun.nextSet))
        assertEquals(SunEvent(false, sun.nextSet!!), sun.nextEvent)
        // Before dawn, the next event is the sunrise.
        val early = Astro.sun(48.8566, 2.3522, ZonedDateTime.of(2024, 6, 21, 4, 0, 0, 0, paris))
        assertEquals(true, early.nextEvent?.rise)
    }

    @Test
    fun azimuthIsNorthBased() {
        // Around solar noon in Paris the sun is due south.
        val noon = ZonedDateTime.of(2024, 6, 21, 13, 55, 0, 0, paris)
        val sun = Astro.sun(48.8566, 2.3522, noon)
        assertEquals(180.0, sun.azimuth, 5.0)
        assertEquals(64.6, sun.altitude, 1.0)
    }

    @Test
    fun riseAndSetDirections() {
        // Paris, summer solstice: the sun rises in the north-east (~52°) and sets in the north-west (~308°).
        val solstice = Astro.sun(48.8566, 2.3522, ZonedDateTime.of(2024, 6, 21, 10, 0, 0, 0, paris))
        assertEquals(52.0, solstice.riseAzimuth!!, 1.5)
        assertEquals(308.0, solstice.setAzimuth!!, 1.5)
        // On the equator at the equinox it rises due east and sets due west.
        val equinox = Astro.sun(0.0, 0.0, ZonedDateTime.of(2024, 3, 20, 12, 0, 0, 0, ZoneId.of("UTC")))
        assertEquals(90.0, equinox.riseAzimuth!!, 1.0)
        assertEquals(270.0, equinox.setAzimuth!!, 1.0)
        // The moon rises somewhere east and sets somewhere west.
        val moon = Astro.moon(48.8566, 2.3522, ZonedDateTime.of(2024, 12, 10, 12, 0, 0, 0, paris))
        assertTrue("moonrise at ${moon.riseAzimuth}", moon.riseAzimuth!! in 0.0..180.0)
        assertTrue("moonset at ${moon.setAzimuth}", moon.setAzimuth!! in 180.0..360.0)
    }

    @Test
    fun polarNightInTromso() {
        val now = ZonedDateTime.of(2024, 12, 21, 12, 0, 0, 0, ZoneId.of("Europe/Oslo"))
        val sun = Astro.sun(69.6492, 18.9553, now)
        assertTrue(sun.alwaysDown)
        assertFalse(sun.alwaysUp)
        assertEquals(Duration.ZERO, sun.dayLength)
        assertEquals(null, sun.riseAzimuth)
        assertEquals(null, sun.setAzimuth)
        // The sun comes back mid-January, so there's still a next sunrise within the search window or none.
        assertTrue(sun.nextEvent == null || sun.nextEvent!!.rise)
    }

    @Test
    fun moonPhases() {
        // Full moon 2024-12-15 09:02 UTC, new moon 2024-12-30 22:27 UTC.
        val now = ZonedDateTime.of(2024, 12, 10, 12, 0, 0, 0, paris)
        val moon = Astro.moon(48.8566, 2.3522, now)
        assertNear(ZonedDateTime.of(2024, 12, 15, 9, 2, 0, 0, ZoneId.of("UTC")), moon.nextFull, Duration.ofMinutes(10))
        assertNear(ZonedDateTime.of(2024, 12, 30, 22, 27, 0, 0, ZoneId.of("UTC")), moon.nextNew, Duration.ofMinutes(10))
        // 2024-12-10: waxing gibbous, ~71% lit, ~9.5 days old.
        assertTrue(moon.waxing)
        assertEquals(LunarPhase.WAXING_GIBBOUS, moon.phase)
        assertTrue("illumination ${moon.illumination}", abs(moon.illumination - 0.71) < 0.06)
        assertEquals(9.5, moon.ageDays, 1.0)
    }

    @Test
    fun waningMoon() {
        val now = ZonedDateTime.of(2024, 12, 20, 12, 0, 0, 0, paris)
        val moon = Astro.moon(48.8566, 2.3522, now)
        assertFalse(moon.waxing)
        assertTrue(moon.ageDays > 14.8)
    }
}
