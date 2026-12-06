package app.montjoie.sky

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

class SkyViewTest {
    private val data by lazy {
        fun lines(name: String) = File("../app/src/main/assets/sky/$name").readLines().asSequence()
        SkyData(SkyCatalog.stars(lines("stars.tsv")), SkyCatalog.constellations(lines("constellations.tsv")), SkyCatalog.lines(lines("lines.tsv")))
    }

    @Test
    fun projectionPutsTheHeadingOnTop() {
        // Facing east, an east star at the horizon sits at the top edge; the zenith at the centre.
        val (x, y) = SkyView.project(Horizontal(90.0, 0.0), heading = 90.0, radius = 100f)
        assertEquals(0f, x, 1e-3f)
        assertEquals(-100f, y, 1e-3f)
        assertEquals(Pair(0f, 0f), SkyView.project(Horizontal(123.0, 90.0), 0.0, 100f).let { (a, b) -> Pair(a + 0f, b + 0f) })
        // East is to the right when facing north, as on the compass rose.
        assertTrue(SkyView.project(Horizontal(90.0, 30.0), 0.0, 100f).first > 0)

        val back = SkyView.unproject(37f, -52f, heading = 200.0, radius = 100f)!!
        val (x2, y2) = SkyView.project(back, 200.0, 100f)
        assertEquals(37f, x2, 1e-3f)
        assertEquals(-52f, y2, 1e-3f)
        assertNull(SkyView.unproject(90f, 90f, 0.0, 100f))
    }

    @Test
    fun snapshotFromChamonixOnAWinterNight() {
        val sky = SkyView.snapshot(data, 45.83, 6.87, Instant.parse("2026-01-15T22:00:00Z"), TimeZone.of("Europe/Paris"))
        val polaris = sky.stars.single { it.star.name == "Polaris" }
        // Polaris stands at about the latitude, due north.
        assertEquals(45.83, polaris.position.altitude, 1.0)
        assertTrue(polaris.position.azimuth < 2 || polaris.position.azimuth > 358)
        assertEquals("UMi", polaris.constellation?.abbreviation)
        assertTrue(sky.stars.all { it.position.altitude >= -3 })
        assertTrue(sky.sun.position.altitude < -18)
        // Jupiter, at opposition, is high in the south-east.
        val jupiter = sky.planets.single { it.planet.planet == Planet.JUPITER }
        assertTrue(jupiter.position.altitude > 40)
    }

    @Test
    fun tapFavoursBrightObjects() {
        val sky = SkyView.snapshot(data, 45.83, 6.87, Instant.parse("2026-01-15T22:00:00Z"), TimeZone.of("Europe/Paris"))
        val sirius = sky.stars.single { it.star.name == "Sirius" }
        val (x, y) = SkyView.project(sirius.position, 0.0, 500f)
        val hit = SkyView.objectAt(sky, x + 8, y + 8, 0.0, 500f, reach = 40f)
        assertNotNull(hit)
        assertEquals("Sirius", (hit as SkyObject.StarObject).star.name)
        // Far from everything at the horizon's edge, outside the dome, nothing is found.
        assertNull(SkyView.objectAt(sky, 900f, 900f, 0.0, 500f, reach = 40f))
    }
}
