package app.montjoie.format

import java.text.DecimalFormatSymbols
import java.util.Locale

/** The phone's number style, from the locale data of Android (or the JVM). */
actual fun NumberStyle.Companion.current(): NumberStyle = of(Locale.getDefault())

fun NumberStyle.Companion.of(locale: Locale): NumberStyle {
    val symbols = DecimalFormatSymbols.getInstance(locale)
    return NumberStyle(locale.language, symbols.decimalSeparator, symbols.groupingSeparator.toString())
}
