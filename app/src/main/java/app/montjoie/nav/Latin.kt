package app.montjoie.nav

import android.icu.text.Transliterator
import android.os.Build

/**
 * Spells names in other scripts with Latin letters, offline, with the ICU transliterator built
 * into Android 10 and later ("Эльбрус" → "Èlʹbrus", Chinese in pinyin); earlier versions keep the
 * name as it is.
 */
object Latin {
    private val transliterator by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Transliterator.getInstance("Any-Latin") else null
    }

    @Synchronized
    fun spell(text: String): String = transliterator?.transliterate(text) ?: text
}
