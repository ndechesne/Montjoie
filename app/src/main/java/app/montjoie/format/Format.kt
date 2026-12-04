package app.montjoie.format

import java.time.Duration
import java.util.Locale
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

    private fun symbols(locale: Locale) = if (locale.language == "fr") FRENCH else ENGLISH

    fun altitude(meters: Double, units: UnitSystem, locale: Locale = Locale.getDefault()): String =
        when (units) {
            UnitSystem.METRIC -> String.format(locale, "%,d m", meters.roundToLong())
            UnitSystem.IMPERIAL -> String.format(locale, "%,d ft", (meters * FEET_PER_METER).roundToLong())
        }

    /** Signed altitude difference like "+350 m" or "−120 m" (true minus sign). */
    fun altitudeDifference(meters: Double, units: UnitSystem, locale: Locale = Locale.getDefault()): String {
        val value = if (units == UnitSystem.IMPERIAL) meters * FEET_PER_METER else meters
        val sign = when {
            value.roundToLong() > 0 -> "+"
            value.roundToLong() < 0 -> "\u2212"
            else -> ""
        }
        return sign + altitude(abs(meters), units, locale)
    }

    /**
     * Distance to a place: metres then kilometres, feet then miles, or nautical miles when the
     * speed unit is knots (at sea).
     */
    fun distance(meters: Double, units: UnitSystem, speedUnit: SpeedUnit, locale: Locale = Locale.getDefault()): String =
        when {
            speedUnit == SpeedUnit.KNOTS -> scaled(meters / 1852.0, "NM", locale)
            units == UnitSystem.IMPERIAL -> {
                val feet = meters * FEET_PER_METER
                if (feet < 1000) String.format(locale, "%,d ft", feet.roundToLong())
                else scaled(meters / 1609.344, "mi", locale)
            }
            meters < 1000 -> String.format(locale, "%,d m", meters.roundToLong())
            else -> scaled(meters / 1000.0, "km", locale)
        }

    /** A range in whole units, e.g. "50 km", "31 mi", "27 NM" (same units as [distance] far away). */
    fun range(meters: Double, units: UnitSystem, speedUnit: SpeedUnit, locale: Locale = Locale.getDefault()): String =
        when {
            speedUnit == SpeedUnit.KNOTS -> String.format(locale, "%,d NM", (meters / 1852.0).roundToLong())
            units == UnitSystem.IMPERIAL -> String.format(locale, "%,d mi", (meters / 1609.344).roundToLong())
            else -> String.format(locale, "%,d km", (meters / 1000.0).roundToLong())
        }

    private fun scaled(value: Double, symbol: String, locale: Locale): String = when {
        value < 1 -> String.format(locale, "%.2f %s", value, symbol)
        value < 100 -> String.format(locale, "%.1f %s", value, symbol)
        else -> String.format(locale, "%,d %s", value.roundToLong(), symbol)
    }

    fun accuracy(meters: Double, units: UnitSystem, locale: Locale = Locale.getDefault()): String =
        "±" + altitude(meters, units, locale)

    /** Speed with one decimal, e.g. "12.3 km/h", "6.5 kn". */
    fun speed(
        metersPerSecond: Double,
        units: UnitSystem,
        speedUnit: SpeedUnit,
        locale: Locale = Locale.getDefault(),
    ): String {
        val (factor, symbol) = when {
            speedUnit == SpeedUnit.KNOTS -> KNOTS_PER_MPS to symbols(locale).knots
            units == UnitSystem.IMPERIAL -> MPH_PER_MPS to "mph"
            else -> KMH_PER_MPS to "km/h"
        }
        return String.format(locale, "%.1f %s", metersPerSecond * factor, symbol)
    }

    /**
     * A position as two lines: latitude and longitude, or for the grids
     * ("32T 334199 mE", "5077667 mN") and ("32T LR", "34198 77667"). Grids fall back to decimal
     * degrees near the poles, where UTM doesn't apply.
     */
    fun coordinates(lat: Double, lon: Double, format: CoordinateFormat, locale: Locale = Locale.getDefault()): Pair<String, String> {
        when (format) {
            CoordinateFormat.UTM -> Utm.fromLatLon(lat, lon)?.let {
                return "${it.zone}${it.band} ${it.easting.roundToLong()} mE" to "${it.northing.roundToLong()} mN"
            }
            CoordinateFormat.MGRS -> Utm.mgrs(lat, lon)?.let { return it }
            else -> {}
        }
        val degrees = if (format == CoordinateFormat.UTM || format == CoordinateFormat.MGRS) CoordinateFormat.DECIMAL else format
        return latitude(lat, degrees, locale) to longitude(lon, degrees, locale)
    }

    fun latitude(lat: Double, format: CoordinateFormat, locale: Locale = Locale.getDefault()): String =
        coordinate(lat, if (lat >= 0) "N" else "S", format, locale)

    fun longitude(lon: Double, format: CoordinateFormat, locale: Locale = Locale.getDefault()): String =
        coordinate(lon, if (lon >= 0) "E" else symbols(locale).west, format, locale)

    private fun coordinate(value: Double, hemisphere: String, format: CoordinateFormat, locale: Locale): String {
        val a = abs(value)
        return when (format) {
            CoordinateFormat.DECIMAL, CoordinateFormat.UTM, CoordinateFormat.MGRS ->
                String.format(locale, "%.5f° %s", a, hemisphere)
            CoordinateFormat.DDM -> {
                // Round once on an integer grid so 59.9996′ never shows up as 60.000′.
                val thousandthsOfMinute = (a * 60_000).roundToLong()
                val deg = thousandthsOfMinute / 60_000
                val min = (thousandthsOfMinute % 60_000) / 1000.0
                String.format(locale, "%d° %06.3f′ %s", deg, min, hemisphere)
            }
            CoordinateFormat.DMS -> {
                val tenthsOfSecond = (a * 36_000).roundToLong()
                val deg = tenthsOfSecond / 36_000
                val rem = tenthsOfSecond % 36_000
                val min = rem / 600
                val sec = (rem % 600) / 10.0
                String.format(locale, "%d° %02d′ %04.1f″ %s", deg, min, sec, hemisphere)
            }
        }
    }

    /** Signed decimal "lat, lon" that pastes cleanly into any map app or search box. */
    fun plainCoordinates(lat: Double, lon: Double): String =
        String.format(Locale.US, "%.6f, %.6f", lat, lon)

    /** Compact countdown: "42 min", "3 h 05 min", "4 d 7 h" ("4 j 7 h" in French). */
    fun duration(d: Duration, locale: Locale = Locale.getDefault()): String {
        val totalMinutes = d.toMinutes()
        if (totalMinutes < 1) return "< 1 min"
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes / 60) % 24
        val minutes = totalMinutes % 60
        return when {
            days > 0 -> "$days ${symbols(locale).day} $hours h"
            hours > 0 -> String.format(Locale.ROOT, "%d h %02d min", hours, minutes)
            else -> "$minutes min"
        }
    }

    /** 16-point compass rose name for an azimuth in degrees (0 = north, clockwise). */
    fun compass(azimuth: Double, locale: Locale = Locale.getDefault()): String {
        val normalized = ((azimuth % 360) + 360) % 360
        return symbols(locale).compassPoints[((normalized / 22.5) + 0.5).toInt() % 16]
    }

    /** Heading like "NE 47°", rounded so 359.7° shows as "N 0°". */
    fun heading(degrees: Double, locale: Locale = Locale.getDefault()): String {
        val rounded = ((Math.round(degrees) % 360) + 360) % 360
        return "${compass(rounded.toDouble(), locale)} $rounded°"
    }

    /** Magnetic declination like "2.1° E" (east positive). */
    fun declination(degrees: Double, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%.1f° %s", abs(degrees), if (degrees >= 0) "E" else symbols(locale).west)

    fun degrees(value: Double, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%.0f°", value)
}
