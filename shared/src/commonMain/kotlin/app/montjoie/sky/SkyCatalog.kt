package app.montjoie.sky

/** A star from the Yale Bright Star Catalogue (see tools/sky.py). */
data class Star(
    val hr: Int,
    val j2000: Equatorial,
    val magnitude: Double,
    /** B–V colour index (negative: bluish, above ~1: orange to red), null when unknown. */
    val colorIndex: Double?,
    /** Constellation abbreviation (e.g. "Ori"), known for named stars only. */
    val constellation: String,
    /** IAU name and its French spelling (empty when the star has no proper name). */
    val name: String,
    val frenchName: String,
) {
    fun name(french: Boolean): String = if (french && frenchName.isNotEmpty()) frenchName else name
}

data class Constellation(
    val abbreviation: String,
    val name: String,
    val frenchName: String,
    val label: Equatorial,
    /** 1 for the major, best-known constellations, up to 3 for the faintest. */
    val rank: Int,
) {
    fun name(french: Boolean): String = if (french) frenchName else name
}

/** A constellation line, as a polyline of J2000 positions. */
data class ConstellationLine(val abbreviation: String, val points: List<Equatorial>)

/** Parsers for the tab-separated files in assets/sky. Lines starting with '#' are comments. */
object SkyCatalog {
    fun stars(lines: Sequence<String>): List<Star> = rows(lines).mapNotNull { f ->
        if (f.size < 8) return@mapNotNull null
        Star(
            hr = f[0].toIntOrNull() ?: return@mapNotNull null,
            j2000 = Equatorial(f[1].toDoubleOrNull() ?: return@mapNotNull null, f[2].toDoubleOrNull() ?: return@mapNotNull null),
            magnitude = f[3].toDoubleOrNull() ?: return@mapNotNull null,
            colorIndex = f[4].toDoubleOrNull(),
            constellation = f[5],
            name = f[6],
            frenchName = f[7],
        )
    }.toList()

    fun constellations(lines: Sequence<String>): List<Constellation> = rows(lines).mapNotNull { f ->
        if (f.size < 6) return@mapNotNull null
        Constellation(
            abbreviation = f[0],
            name = f[1],
            frenchName = f[2],
            label = Equatorial(f[3].toDoubleOrNull() ?: return@mapNotNull null, f[4].toDoubleOrNull() ?: return@mapNotNull null),
            rank = f[5].toIntOrNull() ?: 3,
        )
    }.toList()

    fun lines(lines: Sequence<String>): List<ConstellationLine> = rows(lines).mapNotNull { f ->
        if (f.size < 2) return@mapNotNull null
        val points = f[1].split(' ').mapNotNull { pair ->
            val (ra, dec) = pair.split(',').takeIf { it.size == 2 } ?: return@mapNotNull null
            Equatorial(ra.toDoubleOrNull() ?: return@mapNotNull null, dec.toDoubleOrNull() ?: return@mapNotNull null)
        }
        ConstellationLine(f[0], points).takeIf { points.size >= 2 }
    }.toList()

    private fun rows(lines: Sequence<String>) =
        lines.filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }
}
