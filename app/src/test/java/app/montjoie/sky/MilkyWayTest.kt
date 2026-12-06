package app.montjoie.sky

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MilkyWayTest {
    @Test
    fun galacticCoordinatesMatchTheReferencePoints() {
        // The galactic centre and north pole, J2000.
        val centre = MilkyWay.equatorial(0.0, 0.0)
        assertEquals(266.405, centre.ra, 0.01)
        assertEquals(-28.936, centre.dec, 0.01)
        assertEquals(27.128, MilkyWay.equatorial(0.0, 90.0).dec, 0.01)
        assertEquals(192.859, MilkyWay.equatorial(0.0, 90.0).ra, 0.01)
    }

    @Test
    fun brightestTowardsTheCentreAndDarkInTheCoalsack() {
        val centre = MilkyWay.brightness(2.0, -4.0)
        val cygnus = MilkyWay.brightness(75.0, -2.0)
        val anticentre = MilkyWay.brightness(180.0, 0.0)
        assertTrue(centre > cygnus && cygnus > anticentre)
        assertTrue(MilkyWay.brightness(0.0, 40.0) < MilkyWay.LEVELS.first())
        assertTrue(MilkyWay.brightness(301.5, -1.0) < MilkyWay.brightness(310.0, -1.0) / 2)
    }

    @Test
    fun levelsNarrowAsTheyBrighten() {
        val levels = MilkyWay.levels()
        assertEquals(MilkyWay.LEVELS.size, levels.size)
        for (level in levels) {
            assertEquals(0, level.quads.size % 4)
            assertTrue(level.quads.isNotEmpty())
            assertTrue(level.quads.all { it in level.points.indices })
        }
        // The faintest level goes all the way round; the brightest only in the centre's clouds.
        assertTrue(levels.first().points.size > levels.last().points.size)
        val gc = Pointing.direction(Horizontal(266.405, -28.936))
        for (p in levels.last().points) {
            val v = Pointing.direction(Horizontal(p.ra, p.dec))
            assertTrue(Math.toDegrees(kotlin.math.acos(v dot gc)) < 40)
        }
    }
}
