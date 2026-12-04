package app.montjoie.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SummitsTest {
    // Observer at 45°N 6°E. One km north is ~0.009° of latitude, one km east ~0.0127° of longitude.
    private val lat = 45.0
    private val lon = 6.0
    private fun north(km: Double) = lat + km * 0.008993
    private fun east(km: Double) = lon + km * 0.012717

    private fun peak(name: String, la: Double, lo: Double, ele: Int, iso: Int? = 5_000) = Peak(la, lo, ele, iso, name)

    @Test
    fun parsesTheBundledFormat() {
        val peaks = Summits.parse(
            sequenceOf(
                "# comment",
                "45.83271\t6.86517\t4807\t0\tMont Blanc / Monte Bianco",
                "46.09391\t7.85887\t4545\t16914\tDom",
                "garbage",
            )
        )
        assertEquals(2, peaks.size)
        assertEquals(Peak(45.83271, 6.86517, 4807, null, "Mont Blanc / Monte Bianco"), peaks[0])
        assertEquals(16914, peaks[1].isolationM)
    }

    @Test
    fun elevationAngleAccountsForCurvature() {
        assertEquals(45.0, Summits.elevationAngle(1000.0, 1000.0), 0.01)
        // 100 km away, Earth's curvature (less refraction) hides ~680 m.
        assertEquals(Math.toDegrees(Math.atan2(1000.0 - 682.6, 100_000.0)), Summits.elevationAngle(1000.0, 100_000.0), 0.01)
    }

    @Test
    fun keepsPeaksInRangeAndNotTheOneYouStandOn() {
        val peaks = listOf(
            peak("Here", north(0.1), lon, 2000),
            peak("North", north(10.0), lon, 3000),
            peak("Too far", north(80.0), lon, 4000),
        )
        val seen = Summits.around(peaks, lat, lon, 2000.0)
        assertEquals(listOf("North"), seen.map { it.peak.name })
        assertEquals(10_000.0, seen[0].distanceM, 50.0)
        assertEquals(0.0, seen[0].bearingDeg, 0.5)
    }

    @Test
    fun aNearerHigherLookingPeakHidesTheOneBehind() {
        val peaks = listOf(
            peak("Near", north(5.0), lon, 2500),
            peak("Behind", north(20.0), east(0.3), 2600),
        )
        assertEquals(listOf("Near"), Summits.around(peaks, lat, lon, 1000.0).map { it.peak.name })
    }

    @Test
    fun aFarPeakThatLooksHigherStaysVisible() {
        val peaks = listOf(
            peak("Near", north(5.0), lon, 1200),
            peak("Behind", north(20.0), east(0.3), 4000, iso = 20_000),
        )
        // Not hidden, and in the same sector it looks higher, so it's the one shown.
        assertEquals(listOf("Behind"), Summits.around(peaks, lat, lon, 1000.0).map { it.peak.name })
    }

    @Test
    fun keepsOnlyTheHighestLookingPeakPerSector() {
        val peaks = listOf(
            peak("East low", north(0.875), east(10.0), 1500),
            peak("East high", north(1.5), east(10.0), 2500),
        )
        // At 85° and 81.5°: same 10° sector, too far apart for one to hide the other.
        assertEquals(listOf("East high"), Summits.around(peaks, lat, lon, 1000.0).map { it.peak.name })
    }

    @Test
    fun distantPeaksNeedMoreIsolation() {
        val peaks = listOf(
            peak("Distant bump", north(40.0), lon, 3000, iso = 1_000),
            peak("Distant landmark", lat, east(40.0), 3000, iso = 10_000),
            peak("Highest", north(-40.0), lon, 3000, iso = null),
        )
        val names = Summits.around(peaks, lat, lon, 1000.0).map { it.peak.name }
        assertEquals(listOf("Distant landmark", "Highest"), names)
    }

    @Test
    fun thinningKeepsTheHighestLookingPerWiderSector() {
        fun seen(name: String, bearing: Double, angle: Double) = SeenPeak(peak(name, lat, lon, 1000), 10_000.0, bearing, angle)
        val all = listOf(seen("A", 5.0, 1.0), seen("B", 15.0, 3.0), seen("C", 25.0, 2.0), seen("D", 35.0, 0.5), seen("E", 200.0, 0.1))
        assertEquals(listOf("B", "D", "E"), Summits.thin(all, 30.0).map { it.peak.name })
        assertEquals(listOf("B", "E"), Summits.thin(all, 60.0).map { it.peak.name })
        assertEquals(all, Summits.thin(all, Summits.SECTOR_DEG))
    }

    @Test
    fun facingPicksTheSummitAhead() {
        val seen = Summits.around(
            listOf(peak("North", north(10.0), lon, 3000), peak("East", lat, east(10.0), 3000)),
            lat, lon, 1000.0,
        )
        assertEquals("North", Summits.facing(seen, 357.0)?.peak?.name)
        assertEquals("East", Summits.facing(seen, 94.0)?.peak?.name)
        assertNull(Summits.facing(seen, 45.0))
        assertTrue(Summits.facing(emptyList(), 0.0) == null)
    }
}
