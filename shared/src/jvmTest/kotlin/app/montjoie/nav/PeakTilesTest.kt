package app.montjoie.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile

/** Reads the bundled assets/peaks.bin, as the app does. */
class PeakTilesTest {
    private val file = File("../app/src/main/assets/peaks.bin")

    private fun tiles(language: String = "de") = PeakTiles(
        read = { offset, length ->
            RandomAccessFile(file, "r").use { f -> ByteArray(length).also { f.seek(offset); f.readFully(it) } }
        },
        inflate = Zlib::inflate,
        name = { local, english, french -> PeakTiles.pickName(local, english, french, language) { "latin:$it" } },
    )

    @Test
    fun findsTheSummitsAroundAPlace() {
        val chamonix = tiles().near(45.92, 6.87, Summits.MAX_DISTANCE_M)
        val montBlanc = chamonix.maxBy { it.elevationM }
        assertEquals(4807, montBlanc.elevationM)
        assertEquals(45.8327, montBlanc.latitude, 0.001)
        assertEquals(6.8652, montBlanc.longitude, 0.001)
        assertNull(montBlanc.isolationM) // nothing higher within 100 km
        assertTrue(montBlanc.name.startsWith("Mont Blanc"))
        // The Alps have thousands of summits within 50 km of Chamonix, across four tiles.
        assertTrue(chamonix.size > 1000)
        assertTrue(chamonix.any { it.longitude >= 7 } && chamonix.any { it.latitude >= 46 })
        // Isolation is in 10 m steps and at least the 500 m kept by tools/peaks.py.
        assertTrue(chamonix.all { it.isolationM == null || (it.isolationM!! >= 500 && it.isolationM!! % 10 == 0) })
    }

    @Test
    fun coversTheWorld() {
        val t = tiles()
        assertEquals(8849, t.near(27.99, 86.93, 10_000.0).maxOf { it.elevationM }) // Everest
        assertTrue(t.near(-3.07, 37.35, 10_000.0).maxOf { it.elevationM } > 5800) // Kilimanjaro
        assertTrue(t.near(63.07, -151.0, 10_000.0).maxOf { it.elevationM } > 6100) // Denali
        assertTrue(t.near(-32.65, -70.01, 10_000.0).maxOf { it.elevationM } > 6900) // Aconcagua
        // Volcanoes, tagged natural=volcano rather than peak.
        assertTrue(t.near(43.35, 42.44, 10_000.0).maxOf { it.elevationM } > 5600) // Elbrus
        assertTrue(t.near(35.36, 138.73, 10_000.0).maxOf { it.elevationM } > 3770) // Fuji
        // Across the date line: Fiji's tiles on both sides of 180°.
        val fiji = t.near(-16.8, 179.99, 60_000.0)
        assertTrue(fiji.containsAll(t.tile(-17, -180)) && fiji.containsAll(t.tile(-17, 179)))
        assertEquals(emptyList<Peak>(), t.tile(0, -30)) // mid-Atlantic
    }

    @Test
    fun picksNamesForThePhonesLanguage() {
        fun everest(language: String) = tiles(language).near(27.99, 86.93, 5_000.0).maxBy { it.elevationM }.name
        assertEquals("Mount Everest", everest("en"))
        assertEquals("Everest", everest("fr"))
        // Other languages: the local name is in other scripts, so the English one.
        assertEquals("Mount Everest", everest("de"))
    }

    @Test
    fun nameRules() {
        val latin = { s: String -> "latin:$s" }
        assertEquals("Cervin", PeakTiles.pickName("Matterhorn", "", "Cervin", "fr", latin))
        assertEquals("Matterhorn", PeakTiles.pickName("Matterhorn", "", "Cervin", "en", latin))
        assertEquals("Matterhorn", PeakTiles.pickName("Matterhorn", "", "Cervin", "it", latin))
        assertEquals("Tetnuldi", PeakTiles.pickName("თეთნულდი", "Tetnuldi", "", "fr", latin))
        assertEquals("latin:Казбек", PeakTiles.pickName("Казбек", "", "", "en", latin))
        assertTrue(PeakTiles.isLatin("Dôme du Goûter / Ödenwinkel 3"))
        assertTrue(!PeakTiles.isLatin("Кукуртли-Колбаши"))
        assertTrue(PeakTiles.isLatin("Loma El Chivo\uD83D\uDC10")) // an emoji isn't a letter
        assertTrue(!PeakTiles.isLatin("\uD840\uDC0B岳")) // a CJK letter beyond the BMP
    }
}
