package app.montjoie.format

/**
 * How numbers are written in a language: the [decimal] mark, the [grouping] separator between
 * thousands, and the [language] code for abbreviations such as compass points. The platform
 * provides it ([NumberStyle.current]); the digits themselves are formatted here, the same way on
 * every platform.
 */
data class NumberStyle(val language: String, val decimal: Char, val grouping: String) {
    /** [value] with [decimals] digits after the mark and at least [intDigits] before it, zero-padded. */
    fun fixed(value: Double, decimals: Int, intDigits: Int = 1): String {
        val (negative, digits) = roundHalfUp(value, decimals) ?: return value.toString()
        val padded = digits.padStart(decimals + intDigits, '0')
        val int = padded.dropLast(decimals)
        val frac = padded.takeLast(decimals)
        return (if (negative) "-" else "") + int + (if (decimals > 0) "$decimal$frac" else "")
    }

    /** [value] with its thousands grouped: "4,809" or "4 809". */
    fun grouped(value: Long): String {
        val digits = value.toString().removePrefix("-")
        val groups = digits.reversed().chunked(3).joinToString(grouping.reversed()).reversed()
        return if (value < 0) "-$groups" else groups
    }

    companion object {
        /** Plain digits for machines: a point and no grouping. */
        val PLAIN = NumberStyle("en", '.', "")
    }
}

/**
 * The digits of |[value]| rounded half up to [decimals] places, as an integer string (the mark
 * goes [decimals] digits from the right), and whether it's negative; null for NaN and infinities.
 * Rounds the shortest decimal form of the double, as Java's String.format does, so 1.25 gives
 * 1.3 and 0.15 gives 0.2.
 */
internal fun roundHalfUp(value: Double, decimals: Int): Pair<Boolean, String>? {
    if (value.isNaN() || value.isInfinite()) return null
    val negative = value < 0 || (value == 0.0 && 1.0 / value < 0)
    // Shortest round-trip form, e.g. "1250.0", "1.0E-5" (JVM) or "1e-5" (JS).
    val text = (if (negative) -value else value).toString().lowercase()
    val mantissa = text.substringBefore('e')
    val exponent = text.substringAfter('e', "0").removePrefix("+").toInt()
    val intPart = mantissa.substringBefore('.')
    val fracPart = mantissa.substringAfter('.', "")
    // All the digits, and where the decimal point falls among them.
    val all = intPart + fracPart
    val point = intPart.length + exponent
    // Digits to keep: everything left of the point plus [decimals] after it.
    val keep = point + decimals
    val kept: String
    val roundUp: Boolean
    when {
        keep < 0 -> { kept = ""; roundUp = false }
        else -> {
            val withZeros = all.padEnd(keep + 1, '0')
            kept = withZeros.take(keep)
            roundUp = withZeros[keep] >= '5'
        }
    }
    var result = increment(kept, roundUp).trimStart('0')
    if (result.isEmpty()) result = "0"
    return negative to result
}

/** [digits] plus one in the last place when [up]. */
private fun increment(digits: String, up: Boolean): String {
    if (!up) return digits
    val chars = digits.toCharArray()
    var i = chars.size - 1
    while (i >= 0) {
        if (chars[i] == '9') {
            chars[i] = '0'
            i--
        } else {
            chars[i] = chars[i] + 1
            return chars.concatToString()
        }
    }
    return "1" + chars.concatToString()
}

/** The number style of the phone's language, from the platform. */
expect fun NumberStyle.Companion.current(): NumberStyle
