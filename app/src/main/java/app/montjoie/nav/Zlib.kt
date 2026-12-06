package app.montjoie.nav

import java.io.ByteArrayOutputStream
import java.util.zip.Inflater

/** zlib on Android, for the summit tiles ([PeakTiles] takes it as its `inflate`). */
object Zlib {
    fun inflate(data: ByteArray): ByteArray {
        val inflater = Inflater()
        try {
            inflater.setInput(data)
            val out = ByteArrayOutputStream(data.size * 3)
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
}
