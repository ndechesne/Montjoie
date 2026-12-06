package app.montjoie.sky

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PointingTest {
    // Rotation matrices, row-major, device axes (x right, y up the screen, z out of it) to ENU.
    private val flatTopNorth = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
    private val uprightFacingNorth = floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f)
    // Facing north, turned on its side with the top of the screen to the west (left).
    private val sidewaysFacingNorth = floatArrayOf(0f, -1f, 0f, 0f, 0f, -1f, 1f, 0f, 0f)
    // Facing straight up, top of the screen to the north.
    private val facingZenith = floatArrayOf(-1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, -1f)

    @Test
    fun aimFollowsTheBackOfThePhone() {
        assertEquals(-90.0, Pointing.camera(flatTopNorth, 0.0).aim.altitude, 1e-6)
        val upright = Pointing.camera(uprightFacingNorth, 0.0).aim
        assertEquals(0.0, upright.altitude, 1e-6)
        assertEquals(0.0, upright.azimuth, 1e-6)
        // With a declination of 10° east, magnetic north lies at true 10°.
        assertEquals(10.0, Pointing.camera(uprightFacingNorth, 10.0).aim.azimuth, 1e-6)
    }

    @Test
    fun projectsLikeAWindow() {
        val camera = Pointing.camera(uprightFacingNorth, 0.0)
        val (cx, cy) = Pointing.project(Horizontal(0.0, 0.0), camera, 1000f)!!
        assertEquals(0f, cx, 1e-3f)
        assertEquals(0f, cy, 1e-3f)
        // East of the aim is to the right, higher up is up the screen (negative y).
        assertTrue(Pointing.project(Horizontal(10.0, 0.0), camera, 1000f)!!.first > 0)
        assertTrue(Pointing.project(Horizontal(0.0, 10.0), camera, 1000f)!!.second < 0)
        // 45° to the side lands one focal length away.
        assertEquals(1000f, Pointing.project(Horizontal(45.0, 0.0), camera, 1000f)!!.first, 0.5f)
        // Behind the phone: not drawn.
        assertNull(Pointing.project(Horizontal(180.0, 0.0), camera, 1000f))
        assertEquals(30.0, Pointing.offAxis(Horizontal(0.0, 30.0), camera), 1e-6)
    }

    @Test
    fun rollKeepsTextLevel() {
        assertEquals(0.0, Pointing.camera(uprightFacingNorth, 0.0).roll!!, 1e-6)
        val sideways = Pointing.camera(sidewaysFacingNorth, 0.0)
        assertEquals(0.0, sideways.aim.azimuth, 1e-6)
        assertEquals(0.0, sideways.aim.altitude, 1e-6)
        assertEquals(90.0, sideways.roll!!, 1e-6)
        assertEquals(90.0, Pointing.camera(facingZenith, 0.0).aim.altitude, 1e-6)
        assertNull(Pointing.camera(facingZenith, 0.0).roll)
    }
}
