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
        assertTrue(MilkyWay.brightness(0.0, 40.0) < 0.01)
        assertTrue(MilkyWay.brightness(301.5, -1.0) < MilkyWay.brightness(310.0, -1.0) / 2)
    }

    @Test
    fun cloudsFollowTheBand() {
        val clouds = MilkyWay.clouds()
        assertTrue(clouds.size in 1000..20000)
        assertTrue(clouds.all { it.alpha > 0f && it.alpha <= 0.5f })
        // All within the band, and the strongest one near the centre.
        val pole = Pointing.direction(Horizontal(192.859, 27.128))
        fun dir(p: Equatorial) = Pointing.direction(Horizontal(p.ra, p.dec))
        fun deg(a: Vec3, b: Vec3) = Math.toDegrees(kotlin.math.acos((a dot b).coerceIn(-1.0, 1.0)))
        assertTrue(clouds.all { kotlin.math.abs(90 - deg(dir(it.position), pole)) < 36 })
        val gc = Pointing.direction(Horizontal(266.405, -28.936))
        assertTrue(deg(dir(clouds.maxBy { it.alpha }.position), gc) < 25)
        // The noise is fixed: the same clouds every time.
        assertEquals(clouds.map { it.alpha }, MilkyWay.clouds().map { it.alpha })
    }
}
