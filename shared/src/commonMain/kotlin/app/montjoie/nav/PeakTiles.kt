package app.montjoie.nav

import app.montjoie.Synchronized
import kotlin.math.PI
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
 * @param inflate the zlib-compressed tile data uncompressed (each platform has zlib).
 * @param name the name to show, from the main (local) name and the English and French ones
 *   (empty when OSM has none, or the same as the main one).
 */
class PeakTiles(
    private val read: (offset: Long, length: Int) -> ByteArray,
    private val inflate: (ByteArray) -> ByteArray,
    private val name: (local: String, english: String, french: String) -> String,
) {
    private class Entry(val offset: Long, val length: Int)

    private val index: Map<Int, Entry>
    /** Recently used tiles, least recently used first. */
    private val cache = LinkedHashMap<Int, List<Peak>>()

    init {
        val head = Bytes(read(0, 7))
        require(head.text(4) == "MJPK" && head.u8() == 1) { "not a version 1 summit file" }
        val creditLength = head.u16()
        val count = Bytes(read(7L + creditLength, 4)).i32()
        val entries = Bytes(read(11L + creditLength, 12 * count))
        index = HashMap<Int, Entry>(count * 2).apply {
            repeat(count) {
                val key = key(entries.i16(), entries.i16())
                put(key, Entry(entries.i32().toLong() and 0xFFFFFFFFL, entries.i32()))
            }
        }
    }

    /**
     * Summits in the tile whose south-west corner is at [south]°, [west]°, highest first. Safe from
     * several threads on the JVM only (see [Synchronized]).
     */
    @Synchronized
    fun tile(south: Int, west: Int): List<Peak> {
        val key = key(south, west)
        val peaks = cache.remove(key)
            ?: index[key]?.let { decode(south, west, inflate(read(it.offset, it.length))) }
            ?: emptyList()
        cache[key] = peaks
        if (cache.size > CACHED_TILES) cache.remove(cache.keys.first())
        return peaks
    }

    /** Summits in the tiles covering [radiusM] around [latitude], [longitude]. */
    fun near(latitude: Double, longitude: Double, radiusM: Double): List<Peak> {
        val dLat = radiusM / M_PER_DEG_LAT
        val dLon = min(180.0, radiusM / (M_PER_DEG_LAT * max(0.01, cos(latitude * PI / 180))))
        val south = floor(max(-90.0, latitude - dLat)).toInt()
        val north = floor(min(89.999, latitude + dLat)).toInt()
        val west = floor(longitude - dLon).toInt()
        val east = min(west + 359, floor(longitude + dLon).toInt())
        return (south..north).flatMap { y -> (west..east).flatMap { x -> tile(y, (x + 180).mod(360) - 180) } }
    }

    private fun decode(south: Int, west: Int, data: ByteArray): List<Peak> {
        val b = Bytes(data)
        val count = b.u16()
        fun text() = b.text(b.u8())
        return List(count) {
            val lat = south + b.u16() / 65536.0
            val lon = west + b.u16() / 65536.0
            val elevation = b.i16()
            val isolation = b.u16()
            val flags = b.u8()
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
        fun isLatin(text: String): Boolean {
            var i = 0
            while (i < text.length) {
                val c = text[i]
                val code = if (c.isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()) {
                    i++
                    0x10000 + ((c.code - 0xD800) shl 10) + (text[i].code - 0xDC00)
                } else {
                    c.code
                }
                i++
                if (isLatinLetter(code)) continue
                if (if (code > 0xFFFF) isOtherLetter(code) else c.isLetter()) return false
            }
            return true
        }

        /**
         * Whether [code], beyond the Basic Multilingual Plane, may be a letter of another script
         * than Latin: anything but emoji and symbols (which some OSM names have, "Loma El
         * Chivo🐐"), tags, variation selectors and private use.
         */
        private fun isOtherLetter(code: Int): Boolean = code !in 0x1F000..0x1FBFF && code < 0xE0000

        private fun isLatinLetter(code: Int): Boolean {
            var lo = 0
            var hi = LATIN_LETTERS.size / 2 - 1
            while (lo <= hi) {
                val mid = (lo + hi) / 2
                when {
                    code < LATIN_LETTERS[2 * mid] -> hi = mid - 1
                    code > LATIN_LETTERS[2 * mid + 1] -> lo = mid + 1
                    else -> return true
                }
            }
            return false
        }

        /**
         * The letters of the Latin script, as first..last pairs of code points, from Java 21's
         * Unicode data (Character.isLetter and UnicodeScript.LATIN).
         */
        private val LATIN_LETTERS = intArrayOf(
            0x0041, 0x005A, 0x0061, 0x007A, 0x00AA, 0x00AA, 0x00BA, 0x00BA, 0x00C0, 0x00D6,
            0x00D8, 0x00F6, 0x00F8, 0x02B8, 0x02E0, 0x02E4, 0x1D00, 0x1D25, 0x1D2C, 0x1D5C,
            0x1D62, 0x1D65, 0x1D6B, 0x1D77, 0x1D79, 0x1DBE, 0x1E00, 0x1EFF, 0x2071, 0x2071,
            0x207F, 0x207F, 0x2090, 0x209C, 0x212A, 0x212B, 0x2132, 0x2132, 0x214E, 0x214E,
            0x2183, 0x2184, 0x2C60, 0x2C7F, 0xA722, 0xA787, 0xA78B, 0xA7CA, 0xA7D0, 0xA7D1,
            0xA7D3, 0xA7D3, 0xA7D5, 0xA7D9, 0xA7F2, 0xA7FF, 0xAB30, 0xAB5A, 0xAB5C, 0xAB64,
            0xAB66, 0xAB69, 0xFB00, 0xFB06, 0xFF21, 0xFF3A, 0xFF41, 0xFF5A, 0x10780, 0x10785,
            0x10787, 0x107B0, 0x107B2, 0x107BA, 0x1DF00, 0x1DF1E, 0x1DF25, 0x1DF2A,
        )
    }
}

/** Reads little-endian numbers and UTF-8 text from [data], moving along. */
private class Bytes(private val data: ByteArray) {
    private var at = 0

    fun u8(): Int = data[at++].toInt() and 0xFF
    fun u16(): Int = u8() or (u8() shl 8)
    fun i16(): Int = u16().toShort().toInt()
    fun i32(): Int = u16() or (u16() shl 16)
    fun text(length: Int): String = data.decodeToString(at, at + length).also { at += length }
}
