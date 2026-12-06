package app.montjoie.format

import kotlin.time.Duration
import kotlin.math.abs
import kotlin.math.roundToLong

enum class UnitSystem { METRIC, IMPERIAL }

/** Latitude/longitude formats, plus the UTM and MGRS grids printed on hiking and military maps. */
enum class CoordinateFormat { DECIMAL, DDM, DMS, UTM, MGRS }

/** AUTO follows [UnitSystem]: km/h for metric, mph for imperial. */
enum class SpeedUnit { AUTO, KNOTS }

/** Pure formatting helpers, kept free of Android dependencies so they can be unit tested. */
object Format {
    const val FEET_PER_METER = 3.280839895
    const val KMH_PER_MPS = 3.6
    const val MPH_PER_MPS = 2.2369362921
    const val KNOTS_PER_MPS = 1.9438444924

    /** Language-dependent abbreviations that live in code rather than in Android resources. */
    private class Symbols(val compassPoints: List<String>, val west: String, val day: String, val knots: String)

    private val ENGLISH = Symbols(
        compassPoints = listOf(
            "N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE",
            "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW",
        ),
        west = "W", day = "d", knots = "kn",
    )

    // French uses O (ouest) for west, j (jour) for day and nd (nœud) for knot.
    private val FRENCH = Symbols(
        compassPoints = listOf(
            "N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE",
            "S", "SSO", "SO", "OSO", "O", "ONO", "NO", "NNO",
        ),
        west = "O", day = "j", knots = "nd",
    )

    private fun symbols(style: NumberStyle) = if (style.language == "fr") FRENCH else ENGLISH

    fun altitude(meters: Double, units: UnitSystem, style: NumberStyle = NumberStyle.current()): String =
        when (units) {
            UnitSystem.METRIC -> style.grouped(meters.roundToLong()) + " m"
            UnitSystem.IMPERIAL -> style.grouped((meters * FEET_PER_METER).roundToLong()) + " ft"
        }

    /** Signed altitude difference like "+350 m" or "−120 m" (true minus sign). */
    fun altitudeDifference(meters: Double, units: UnitSystem, style: NumberStyle = NumberStyle.current()): String {
        val value = if (units == UnitSystem.IMPERIAL) meters * FEET_PER_METER else meters
        val sign = when {
            value.roundToLong() > 0 -> "+"
            value.roundToLong() < 0 -> "\u2212"
            else -> ""
        }
        return sign + altitude(abs(meters), units, style)
    }

    /**
     * Distance to a place: metres then kilometres, feet then miles, or nautical miles when the
     * speed unit is knots (at sea).
     */
    fun distance(meters: Double, units: UnitSystem, speedUnit: SpeedUnit, style: NumberStyle = NumberStyle.current()): String =
        when {
            speedUnit == SpeedUnit.KNOTS -> scaled(meters / 1852.0, "NM", style)
            units == UnitSystem.IMPERIAL -> {
                val feet = meters * FEET_PER_METER
                if (feet < 1000) style.grouped(feet.roundToLong()) + " ft"
                else scaled(meters / 1609.344, "mi", style)
            }
            meters < 1000 -> style.grouped(meters.roundToLong()) + " m"
            else -> scaled(meters / 1000.0, "km", style)
        }

    /** A range in whole units, e.g. "50 km", "31 mi", "27 NM" (same units as [distance] far away). */
    fun range(meters: Double, units: UnitSystem, speedUnit: SpeedUnit, style: NumberStyle = NumberStyle.current()): String =
        when {
            speedUnit == SpeedUnit.KNOTS -> style.grouped((meters / 1852.0).roundToLong()) + " NM"
            units == UnitSystem.IMPERIAL -> style.grouped((meters / 1609.344).roundToLong()) + " mi"
            else -> style.grouped((meters / 1000.0).roundToLong()) + " km"
        }

    private fun scaled(value: Double, symbol: String, style: NumberStyle): String = when {
        value < 1 -> style.fixed(value, 2) + " " + symbol
        value < 100 -> style.fixed(value, 1) + " " + symbol
        else -> style.grouped(value.roundToLong()) + " " + symbol
    }

    fun accuracy(meters: Double, units: UnitSystem, style: NumberStyle = NumberStyle.current()): String =
        "±" + altitude(meters, units, style)

    /** Speed with one decimal, e.g. "12.3 km/h", "6.5 kn". */
    fun speed(
        metersPerSecond: Double,
        units: UnitSystem,
        speedUnit: SpeedUnit,
        style: NumberStyle = NumberStyle.current(),
    ): String {
        val (factor, symbol) = when {
            speedUnit == SpeedUnit.KNOTS -> KNOTS_PER_MPS to symbols(style).knots
            units == UnitSystem.IMPERIAL -> MPH_PER_MPS to "mph"
            else -> KMH_PER_MPS to "km/h"
        }
        return style.fixed(metersPerSecond * factor, 1) + " " + symbol
    }

    /**
     * A position as two lines: latitude and longitude, or for the grids
     * ("32T 334199 mE", "5077667 mN") and ("32T LR", "34198 77667"). Grids fall back to decimal
     * degrees near the poles, where UTM doesn't apply.
     */
    fun coordinates(lat: Double, lon: Double, format: CoordinateFormat, style: NumberStyle = NumberStyle.current()): Pair<String, String> {
        when (format) {
            CoordinateFormat.UTM -> Utm.fromLatLon(lat, lon)?.let {
                return "${it.zone}${it.band} ${it.easting.roundToLong()} mE" to "${it.northing.roundToLong()} mN"
            }
            CoordinateFormat.MGRS -> Utm.mgrs(lat, lon)?.let { return it }
            else -> {}
        }
        val degrees = if (format == CoordinateFormat.UTM || format == CoordinateFormat.MGRS) CoordinateFormat.DECIMAL else format
        return latitude(lat, degrees, style) to longitude(lon, degrees, style)
    }

    fun latitude(lat: Double, format: CoordinateFormat, style: NumberStyle = NumberStyle.current()): String =
        coordinate(lat, if (lat >= 0) "N" else "S", format, style)

    fun longitude(lon: Double, format: CoordinateFormat, style: NumberStyle = NumberStyle.current()): String =
        coordinate(lon, if (lon >= 0) "E" else symbols(style).west, format, style)

    private fun coordinate(value: Double, hemisphere: String, format: CoordinateFormat, style: NumberStyle): String {
        val a = abs(value)
        return when (format) {
            CoordinateFormat.DECIMAL, CoordinateFormat.UTM, CoordinateFormat.MGRS ->
                style.fixed(a, 5) + "° " + hemisphere
            CoordinateFormat.DDM -> {
                // Round once on an integer grid so 59.9996′ never shows up as 60.000′.
                val thousandthsOfMinute = (a * 60_000).roundToLong()
                val deg = thousandthsOfMinute / 60_000
                val min = (thousandthsOfMinute % 60_000) / 1000.0
                "$deg° " + style.fixed(min, 3, intDigits = 2) + "′ " + hemisphere
            }
            CoordinateFormat.DMS -> {
                val tenthsOfSecond = (a * 36_000).roundToLong()
                val deg = tenthsOfSecond / 36_000
                val rem = tenthsOfSecond % 36_000
                val min = rem / 600
                val sec = (rem % 600) / 10.0
                "$deg° " + min.toString().padStart(2, '0') + "′ " + style.fixed(sec, 1, intDigits = 2) + "″ " + hemisphere
            }
        }
    }

    /** Signed decimal "lat, lon" that pastes cleanly into any map app or search box. */
    fun plainCoordinates(lat: Double, lon: Double): String = plainDegrees(lat) + ", " + plainDegrees(lon)

    /** Compact countdown: "42 min", "3 h 05 min", "4 d 7 h" ("4 j 7 h" in French). */
    fun duration(d: Duration, style: NumberStyle = NumberStyle.current()): String {
        val totalMinutes = d.inWholeMinutes
        if (totalMinutes < 1) return "< 1 min"
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes / 60) % 24
        val minutes = totalMinutes % 60
        return when {
            days > 0 -> "$days ${symbols(style).day} $hours h"
            hours > 0 -> "$hours h " + minutes.toString().padStart(2, '0') + " min"
            else -> "$minutes min"
        }
    }

    /** 16-point compass rose name for an azimuth in degrees (0 = north, clockwise). */
    fun compass(azimuth: Double, style: NumberStyle = NumberStyle.current()): String {
        val normalized = ((azimuth % 360) + 360) % 360
        return symbols(style).compassPoints[((normalized / 22.5) + 0.5).toInt() % 16]
    }

    /** Heading like "NE 47°", rounded so 359.7° shows as "N 0°". */
    fun heading(degrees: Double, style: NumberStyle = NumberStyle.current()): String {
        val rounded = ((degrees.roundToLong() % 360) + 360) % 360
        return "${compass(rounded.toDouble(), style)} $rounded°"
    }

    /** Magnetic declination like "2.1° E" (east positive). */
    fun declination(degrees: Double, style: NumberStyle = NumberStyle.current()): String =
        style.fixed(abs(degrees), 1) + "° " + (if (degrees >= 0) "E" else symbols(style).west)

    /** [value] with [decimals] digits after the mark, e.g. a magnitude "−1.5" or distance in AU. */
    fun decimal(value: Double, decimals: Int, style: NumberStyle = NumberStyle.current()): String =
        style.fixed(value, decimals)

    /** A [fraction] of 1 as a whole percentage: "42 %". */
    fun percent(fraction: Double, style: NumberStyle = NumberStyle.current()): String =
        style.fixed(fraction * 100, 0) + " %"

    /** Signed decimal degrees with six places, for links and other apps: "45.832622". */
    fun plainDegrees(value: Double): String = NumberStyle.PLAIN.fixed(value, 6)

    fun degrees(value: Double, style: NumberStyle = NumberStyle.current()): String =
        style.fixed(value, 0) + "°"
}
