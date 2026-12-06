package app.montjoie.nav

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Inflater
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * The bundled world summit list (assets/peaks.bin, written by tools/peaks.py, which describes
 * the format), read one 1°×1° tile at a time so only the summits around the position are in
 * memory.
 *
 * @param read the bytes of the file at an offset, [length] of them.
 * @param name the name to show, from the main (local) name and the English and French ones
 *   (empty when OSM has none, or the same as the main one).
 */
class PeakTiles(
    private val read: (offset: Long, length: Int) -> ByteArray,
    private val name: (local: String, english: String, french: String) -> String,
) {
    private class Entry(val offset: Long, val length: Int)

    private val index: Map<Int, Entry>
    private val cache = object : LinkedHashMap<Int, List<Peak>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, List<Peak>>) = size > CACHED_TILES
    }

    init {
        val head = le(read(0, 7))
        val magic = ByteArray(4).also { head.get(it) }
        require(magic.contentEquals("MJPK".toByteArray()) && head.get().toInt() == 1) { "not a version 1 summit file" }
        val creditLength = head.short.toInt() and 0xFFFF
        val count = le(read(7L + creditLength, 4)).int
        val entries = le(read(11L + creditLength, 12 * count))
        index = HashMap<Int, Entry>(count * 2).apply {
            repeat(count) {
                val key = key(entries.short.toInt(), entries.short.toInt())
                put(key, Entry(entries.int.toLong() and 0xFFFFFFFFL, entries.int))
            }
        }
    }

    /** Summits in the tile whose south-west corner is at [south]°, [west]°, highest first. */
    @Synchronized
    fun tile(south: Int, west: Int): List<Peak> {
        val key = key(south, west)
        cache[key]?.let { return it }
        val peaks = index[key]?.let { decode(south, west, inflate(read(it.offset, it.length))) } ?: emptyList()
        cache[key] = peaks
        return peaks
    }

    /** Summits in the tiles covering [radiusM] around [latitude], [longitude]. */
    fun near(latitude: Double, longitude: Double, radiusM: Double): List<Peak> {
        val dLat = radiusM / M_PER_DEG_LAT
        val dLon = min(180.0, radiusM / (M_PER_DEG_LAT * max(0.01, cos(Math.toRadians(latitude)))))
        val south = floor(max(-90.0, latitude - dLat)).toInt()
        val north = floor(min(89.999, latitude + dLat)).toInt()
        val west = floor(longitude - dLon).toInt()
        val east = min(west + 359, floor(longitude + dLon).toInt())
        return (south..north).flatMap { y -> (west..east).flatMap { x -> tile(y, Math.floorMod(x + 180, 360) - 180) } }
    }

    private fun decode(south: Int, west: Int, data: ByteArray): List<Peak> {
        val b = le(data)
        val count = b.short.toInt() and 0xFFFF
        fun text(): String {
            val n = b.get().toInt() and 0xFF
            return String(data, b.position(), n, Charsets.UTF_8).also { b.position(b.position() + n) }
        }
        return List(count) {
            val lat = south + (b.short.toInt() and 0xFFFF) / 65536.0
            val lon = west + (b.short.toInt() and 0xFFFF) / 65536.0
            val elevation = b.short.toInt()
            val isolation = b.short.toInt() and 0xFFFF
            val flags = b.get().toInt()
            val local = text()
            val english = if (flags and 1 != 0) text() else ""
            val french = if (flags and 2 != 0) text() else ""
            Peak(lat, lon, elevation, if (isolation == NO_ISOLATION) null else isolation * 10, name(local, english, french))
        }
    }

    companion object {
        private const val NO_ISOLATION = 0xFFFF
        private const val CACHED_TILES = 24
        private const val M_PER_DEG_LAT = 111_195.0

        private fun key(south: Int, west: Int) = (south + 90) * 360 + (west + 180)
        private fun le(bytes: ByteArray) = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

        private fun inflate(data: ByteArray): ByteArray {
            val inflater = Inflater()
            try {
                inflater.setInput(data)
                val out = java.io.ByteArrayOutputStream(data.size * 3)
                val buf = ByteArray(16 * 1024)
                while (!inflater.finished()) {
                    val n = inflater.inflate(buf)
                    if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) error("truncated summit tile")
                    out.write(buf, 0, n)
                }
                return out.toByteArray()
            } finally {
                inflater.end()
            }
        }

        /**
         * The name to show for a phone in [language] (ISO 639 code): the French or English name
         * when that's the language, else the local one, unless it's in another script than Latin;
         * then the English or French one, or the local one spelled in Latin letters by [latin].
         */
        fun pickName(local: String, english: String, french: String, language: String, latin: (String) -> String): String {
            if (language == "fr" && french.isNotEmpty()) return french
            if (language == "en" && english.isNotEmpty()) return english
            if (isLatin(local)) return local
            return english.ifEmpty { french }.ifEmpty { latin(local) }
        }

        /** Whether every letter of [text] is a Latin one. */
        fun isLatin(text: String): Boolean = text.codePoints().allMatch { c ->
            !Character.isLetter(c) || Character.UnicodeScript.of(c) == Character.UnicodeScript.LATIN
        }
    }
}
