package app.montjoie.settings

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.LocaleManagerCompat
import androidx.core.os.LocaleListCompat
import java.util.Locale

/** In-app language selection; null means "follow the phone's language". */
object AppLanguage {
    /** Must match res/xml/locales_config.xml and the res/values-* folders. */
    val SUPPORTED = listOf("en", "fr")

    /** Language tag chosen in the app, or null when following the phone. */
    fun current(): String? {
        val locales = AppCompatDelegate.getApplicationLocales()
        return if (locales.isEmpty) null else locales[0]?.language
    }

    /** Applies the language; the activity is recreated with the new resources. */
    fun set(tag: String?) {
        AppCompatDelegate.setApplicationLocales(
            if (tag == null) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag)
        )
    }

    /** The phone's own language, unaffected by the in-app choice. */
    fun systemLocale(context: Context): Locale =
        LocaleManagerCompat.getSystemLocales(context)[0] ?: Locale.getDefault()

    /** A language's name in that language, e.g. "Français", so people can always find their own. */
    fun nativeName(locale: Locale): String =
        locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }

    fun nativeName(tag: String): String = nativeName(Locale.forLanguageTag(tag))
}
