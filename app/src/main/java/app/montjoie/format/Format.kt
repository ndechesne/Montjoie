package app.montjoie.format

import java.time.Duration
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class UnitSystem { METRIC, IMPERIAL }

enum class CoordinateFormat { DECIMAL, DDM, DMS }

/** AUTO follows [UnitSystem]: km/h for metric, mph for imperial. */
enum class SpeedUnit { AUTO, KNOTS }

/** Pure formatting helpers, kept free of Android dependencies so they can be unit tested. */
object Format {
    const val FEET_PER_METER = 3.280839895
    const val KMH_PER_MPS = 3.6
    const val MPH_PER_MPS = 2.2369362921
    const val KNOTS_PER_MPS = 1.9438444924

    private val COMPASS_POINTS = arrayOf(
        "N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE",
        "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW",
    )

    fun altitude(meters: Double, units: UnitSystem, locale: Locale = Locale.getDefault()): String =
        when (units) {
            UnitSystem.METRIC -> String.format(locale, "%,d m", meters.roundToLong())
            UnitSystem.IMPERIAL -> String.format(locale, "%,d ft", (meters * FEET_PER_METER).roundToLong())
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
            speedUnit == SpeedUnit.KNOTS -> KNOTS_PER_MPS to "kn"
            units == UnitSystem.IMPERIAL -> MPH_PER_MPS to "mph"
            else -> KMH_PER_MPS to "km/h"
        }
        return String.format(locale, "%.1f %s", metersPerSecond * factor, symbol)
    }

    fun latitude(lat: Double, format: CoordinateFormat, locale: Locale = Locale.getDefault()): String =
        coordinate(lat, if (lat >= 0) "N" else "S", format, locale)

    fun longitude(lon: Double, format: CoordinateFormat, locale: Locale = Locale.getDefault()): String =
        coordinate(lon, if (lon >= 0) "E" else "W", format, locale)

    private fun coordinate(value: Double, hemisphere: String, format: CoordinateFormat, locale: Locale): String {
        val a = abs(value)
        return when (format) {
            CoordinateFormat.DECIMAL -> String.format(locale, "%.5f° %s", a, hemisphere)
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

    /** Compact countdown: "42 min", "3 h 05 min", "4 d 7 h". */
    fun duration(d: Duration): String {
        val totalMinutes = d.toMinutes()
        if (totalMinutes < 1) return "< 1 min"
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes / 60) % 24
        val minutes = totalMinutes % 60
        return when {
            days > 0 -> "$days d $hours h"
            hours > 0 -> String.format(Locale.ROOT, "%d h %02d min", hours, minutes)
            else -> "$minutes min"
        }
    }

    /** 16-point compass rose name for an azimuth in degrees (0 = north, clockwise). */
    fun compass(azimuth: Double): String {
        val normalized = ((azimuth % 360) + 360) % 360
        return COMPASS_POINTS[((normalized / 22.5) + 0.5).toInt() % 16]
    }

    /** Heading like "NE 47°", rounded so 359.7° shows as "N 0°". */
    fun heading(degrees: Double): String {
        val rounded = ((Math.round(degrees) % 360) + 360) % 360
        return "${compass(rounded.toDouble())} $rounded°"
    }

    /** Magnetic declination like "2.1° E" (east positive). */
    fun declination(degrees: Double, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%.1f° %s", abs(degrees), if (degrees >= 0) "E" else "W")

    fun degrees(value: Double, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%.0f°", value)
}
