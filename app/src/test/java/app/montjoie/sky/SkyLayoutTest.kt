package app.montjoie.sky

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkyLayoutTest {
    private fun assertNear(expected: Vec2, actual: Vec2, tolerance: Float = 1e-4f) {
        assertEquals(expected.x, actual.x, tolerance)
        assertEquals(expected.y, actual.y, tolerance)
    }

    @Test
    fun domeViewTurnsWithTheHeading() {
        val view = DomeView()
        // Facing east: east is at the top, north on the left.
        assertNear(Vec2(0f, -100f), view.toScreen(DomeView.unit(Horizontal(90.0, 0.0)), 90.0, 100f))
        assertNear(Vec2(-100f, 0f), view.toScreen(DomeView.unit(Horizontal(0.0, 0.0)), 90.0, 100f))
        // The zenith stays in the middle.
        assertNear(Vec2.ZERO, view.toScreen(DomeView.unit(Horizontal(123.0, 90.0)), 37.0, 100f))
        // toDome undoes toScreen, zoomed and moved too.
        val zoomed = DomeView(3f, Vec2(0.2f, -0.3f))
        val u = Vec2(0.4f, 0.1f)
        assertNear(u, zoomed.toDome(zoomed.toScreen(u, 47.0, 500f), 47.0, 500f))
    }

    @Test
    fun pinchingKeepsTheSkyUnderTheFingers() {
        val heading = 30.0
        val radius = 500f
        val fingers = Vec2(120f, -80f)
        val before = DomeView(1.5f, Vec2(0.1f, 0.05f))
        val under = before.toDome(fingers, heading, radius)
        val after = before.pinched(fingers, Vec2.ZERO, 2f, heading, radius)
        assertEquals(3f, after.zoom, 1e-6f)
        assertNear(under, after.toDome(fingers, heading, radius))
        // Panning moves the same point along with the fingers.
        val panned = after.pinched(fingers, Vec2(30f, 10f), 1f, heading, radius)
        assertNear(under, panned.toDome(fingers + Vec2(30f, 10f), heading, radius))
    }

    @Test
    fun theViewStaysOnTheDome() {
        assertEquals(DomeView.MAX_ZOOM, DomeView().pinched(Vec2.ZERO, Vec2.ZERO, 100f, 0.0, 500f).zoom, 0f)
        assertEquals(1f, DomeView(2f).pinched(Vec2.ZERO, Vec2.ZERO, 0.01f, 0.0, 500f).zoom, 0f)
        // At zoom 1 the whole dome shows, centred on the zenith.
        assertEquals(Vec2.ZERO, DomeView.clamp(Vec2(0.5f, 0.5f), 1f))
        // At zoom 4 the centre may move up to 3/4 of the way to the horizon.
        assertEquals(0.75f, DomeView.clamp(Vec2(0f, 0.9f), 4f).length, 1e-6f)
        assertEquals(Vec2(0.3f, 0f), DomeView.clamp(Vec2(0.3f, 0f), 4f))
    }

    @Test
    fun zoomingShowsMoreDetail() {
        val whole = SkyDetail.forDome(1f)
        assertEquals(SkyDetail(5.0, 1.6, 1, 1f), whole)
        val twice = SkyDetail.forDome(2f)
        assertEquals(5.5, twice.faintest, 1e-9)
        assertEquals(2, twice.maxRank)
        assertEquals(6.0, SkyDetail.forDome(DomeView.MAX_ZOOM).faintest, 0.0)
        assertEquals(3, SkyDetail.forDome(DomeView.MAX_ZOOM).maxRank)
        // The pointing view's default field shows as much as the whole dome, with bigger dots.
        assertEquals(SkyDetail(5.0, 1.6, 2, 1.3f), SkyDetail.forPointing(Pointing.DEFAULT_FOV))
        assertEquals(1, SkyDetail.forPointing(Pointing.MAX_FOV).maxRank)
        assertEquals(3, SkyDetail.forPointing(Pointing.MIN_FOV).maxRank)
    }

    @Test
    fun labelsDoNotOverlap() {
        val space = LabelSpace()
        assertTrue(space.claim(0f, 0f, 100f, 20f))
        assertFalse(space.claim(50f, 10f, 100f, 20f))
        // Within the 2 px margin of each box counts as overlapping...
        assertFalse(space.claim(103f, 0f, 50f, 20f))
        // ...beyond it, there's room.
        assertTrue(space.claim(105f, 0f, 50f, 20f))
        assertTrue(space.claim(0f, 25f, 100f, 20f))
    }

    @Test
    fun starsLook() {
        assertEquals(4.5f, SkyStyle.starRadius(-1.46), 0f) // Sirius
        assertEquals(0.7f, SkyStyle.starRadius(6.0), 0f)
        assertEquals(0xFFCCDAFF, SkyStyle.starColor(-0.2)) // hot, blue-white
        assertEquals(0xFFFFD2A8, SkyStyle.starColor(1.85)) // Betelgeuse, orange
        assertEquals(0xFFFFFFFF, SkyStyle.starColor(null))
    }

    @Test
    fun pointingSwitchesWithHysteresis() {
        assertTrue(Pointing.pointing(5.0, false))
        assertFalse(Pointing.pointing(-10.0, false)) // not yet raised to upright
        assertTrue(Pointing.pointing(-10.0, true)) // looking just under the horizon keeps it
        assertTrue(Pointing.pointing(-59.0, true))
        assertFalse(Pointing.pointing(-61.0, true)) // nearly flat: back to the map
    }

    @Test
    fun controlsTurnByQuarters() {
        assertEquals(0, Pointing.quarterTurns(50.0, 0)) // not past 60°: no flicker at 45°
        assertEquals(1, Pointing.quarterTurns(70.0, 0))
        assertEquals(1, Pointing.quarterTurns(40.0, 1))
        assertEquals(0, Pointing.quarterTurns(20.0, 1))
        assertEquals(3, Pointing.quarterTurns(-90.0, 0))
        assertEquals(2, Pointing.quarterTurns(180.0, 1))
        assertEquals(2, Pointing.quarterTurns(-170.0, 3))
    }
}
