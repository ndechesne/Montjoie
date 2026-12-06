package app.montjoie.nav

import org.junit.Assert.assertEquals
import org.junit.Test

class GeoTest {
    @Test
    fun oneDegreeOfLatitudeIsAbout111Km() {
        assertEquals(111_195.0, Geo.distanceM(0.0, 0.0, 1.0, 0.0), 10.0)
        assertEquals(0.0, Geo.distanceM(45.8, 6.8, 45.8, 6.8), 1e-6)
    }

    @Test
    fun parisToLondon() {
        assertEquals(343_500.0, Geo.distanceM(48.8566, 2.3522, 51.5074, -0.1278), 1_000.0)
        assertEquals(330.0, Geo.bearingDeg(48.8566, 2.3522, 51.5074, -0.1278), 1.0)
    }

    @Test
    fun cardinalBearings() {
        assertEquals(0.0, Geo.bearingDeg(0.0, 0.0, 1.0, 0.0), 1e-9)
        assertEquals(90.0, Geo.bearingDeg(0.0, 0.0, 0.0, 1.0), 1e-9)
        assertEquals(180.0, Geo.bearingDeg(1.0, 0.0, 0.0, 0.0), 1e-9)
        assertEquals(270.0, Geo.bearingDeg(0.0, 0.0, 0.0, -1.0), 1e-9)
    }

    @Test
    fun acrossTheAntimeridian() {
        // 179.5°E to 179.5°W is 1° of longitude east, not 359° west.
        assertEquals(111_195.0, Geo.distanceM(0.0, 179.5, 0.0, -179.5), 10.0)
        assertEquals(90.0, Geo.bearingDeg(0.0, 179.5, 0.0, -179.5), 1e-9)
    }
}
