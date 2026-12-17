package app.montjoie.wear

import android.content.Context
import android.content.res.AssetManager
import android.icu.text.Transliterator
import app.montjoie.nav.PeakTiles
import app.montjoie.nav.Zlib
import java.nio.ByteBuffer
import java.util.Locale

private const val PEAKS_ASSET = "peaks.bin"

private val transliterator by lazy { Transliterator.getInstance("Any-Latin") }

/**
 * The bundled world summit list (assets/peaks.bin, shared with the phone app, stored
 * uncompressed in the APK so a tile can be read without the rest). Names are picked for the
 * watch's language when read, and spelled in Latin letters when they're in another script.
 */
fun openPeakTiles(context: Context): PeakTiles {
    val assets: AssetManager = context.applicationContext.assets
    return PeakTiles(
        read = { offset, length ->
            assets.openFd(PEAKS_ASSET).use { fd ->
                fd.createInputStream().use { input ->
                    val buf = ByteBuffer.allocate(length)
                    while (buf.hasRemaining()) {
                        if (input.channel.read(buf, fd.startOffset + offset + buf.position()) < 0) error("short summit file")
                    }
                    buf.array()
                }
            }
        },
        inflate = Zlib::inflate,
        name = { local, english, french ->
            PeakTiles.pickName(local, english, french, Locale.getDefault().language) { synchronized(transliterator) { transliterator.transliterate(it) } }
        },
    )
}
