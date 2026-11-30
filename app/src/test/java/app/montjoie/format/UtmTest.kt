package app.montjoie.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UtmTest {
    /** Expected values from the independent USGS (Snyder) formulas; 1 m is far below GPS accuracy. */
    private fun check(lat: Double, lon: Double, zone: Int, band: Char, easting: Double, northing: Double) {
        val utm = Utm.fromLatLon(lat, lon)!!
        assertEquals(zone, utm.zone)
        assertEquals(band, utm.band)
        assertEquals(easting, utm.easting, 1.0)
        assertEquals(northing, utm.northing, 1.0)
    }

    @Test
    fun knownPlaces() {
        check(45.832622, 6.865175, 32, 'T', 334198.894, 5077667.087)     // Mont Blanc
        check(48.858370, 2.294481, 31, 'U', 448250.577, 5411951.588)     // Eiffel Tower
        check(38.889484, -77.035278, 18, 'S', 323479.932, 4306481.424)   // Washington Monument
        check(-33.856784, 151.215297, 56, 'H', 334900.261, 6252290.522)  // Sydney Opera House
        check(-54.801912, -68.302951, 19, 'F', 544808.234, 3927028.518)  // Ushuaia
        check(0.0, 0.0001, 31, 'N', 166032.586, 0.0)                     // Equator
    }

    @Test
    fun zoneExceptions() {
        check(60.391263, 5.322054, 32, 'V', 297351.170, 6700644.371)     // Bergen: zone 32, not 31
        check(78.223172, 15.626723, 33, 'X', 514279.273, 8683352.351)    // Longyearbyen: zone 33
    }

    @Test
    fun polarRegionsAreOutsideUtm() {
        assertNull(Utm.fromLatLon(85.0, 10.0))
        assertNull(Utm.fromLatLon(-81.0, 10.0))
    }

    @Test
    fun mgrs() {
        assertEquals("32T LR" to "34198 77667", Utm.mgrs(45.832622, 6.865175))
        // Matches the Wikipedia MGRS example for the Washington Monument (18S UJ 23483 06479) to a few metres.
        assertEquals("18S UJ" to "23479 06481", Utm.mgrs(38.889484, -77.035278))
        assertEquals("56H LH" to "34900 52290", Utm.mgrs(-33.856784, 151.215297))
    }
}
