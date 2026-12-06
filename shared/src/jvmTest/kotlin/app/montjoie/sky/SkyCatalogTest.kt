package app.montjoie.sky

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SkyCatalogTest {
    private val assets = File("../app/src/main/assets/sky")

    @Test
    fun parsesRows() {
        val stars = SkyCatalog.stars(
            sequenceOf(
                "# comment",
                "7001\t279.2346\t38.7836\t0.03\t0.00\tLyr\tVega\tVéga",
                "15\t2.0965\t29.0904\t2.06\t-0.11\t\t\t",
                "broken",
            )
        )
        assertEquals(2, stars.size)
        assertEquals("Véga", stars[0].name(french = true))
        assertEquals("Vega", stars[0].name(french = false))
        assertEquals(-0.11, stars[1].colorIndex!!, 1e-9)
        assertEquals("", stars[1].name(french = true))

        val lines = SkyCatalog.lines(sequenceOf("Ori\t88.793,7.407 81.283,6.350 83.002,-0.299"))
        assertEquals(3, lines.single().points.size)
        assertEquals(Equatorial(81.283, 6.350), lines.single().points[1])
    }

    @Test
    fun bundledDataIsComplete() {
        val stars = SkyCatalog.stars(File(assets, "stars.tsv").readLines().asSequence())
        assertTrue("${stars.size} stars", stars.size > 9_000)
        assertEquals("Sirius", stars.minBy { it.magnitude }.name)
        assertTrue(stars.count { it.name.isNotEmpty() } > 300)

        val constellations = SkyCatalog.constellations(File(assets, "constellations.tsv").readLines().asSequence())
        assertTrue(constellations.size >= 88)
        assertEquals("Grande Ourse", constellations.single { it.abbreviation == "UMa" }.name(french = true))

        val lines = SkyCatalog.lines(File(assets, "lines.tsv").readLines().asSequence())
        // Every constellation with lines is a known one.
        val known = constellations.map { it.abbreviation }.toSet()
        assertTrue(lines.all { it.abbreviation in known })
    }
}
