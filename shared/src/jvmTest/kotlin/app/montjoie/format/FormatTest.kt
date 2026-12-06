package app.montjoie.format

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class FormatTest {
    private val us = NumberStyle("en", '.', ",")
    private val fr = NumberStyle("fr", ',', "\u202F")

    @Test
    fun gridCoordinates() {
        assertEquals("32T 334199 mE" to "5077667 mN", Format.coordinates(45.832622, 6.865175, CoordinateFormat.UTM, us))
        assertEquals("32T LR" to "34198 77667", Format.coordinates(45.832622, 6.865175, CoordinateFormat.MGRS, us))
        // No digit grouping or locale separators in grid references.
        assertEquals("32T 334199 mE" to "5077667 mN", Format.coordinates(45.832622, 6.865175, CoordinateFormat.UTM, fr))
        // Beyond 84° N, UTM doesn't apply: fall back to degrees.
        assertEquals("85.00000° N" to "10.00000° E", Format.coordinates(85.0, 10.0, CoordinateFormat.UTM, us))
        assertEquals("45.83262° N" to "6.86518° E", Format.coordinates(45.832622, 6.865175, CoordinateFormat.DECIMAL, us))
    }

    @Test
    fun ranges() {
        assertEquals("50 km", Format.range(50_000.0, UnitSystem.METRIC, SpeedUnit.AUTO, us))
        assertEquals("31 mi", Format.range(50_000.0, UnitSystem.IMPERIAL, SpeedUnit.AUTO, us))
        assertEquals("27 NM", Format.range(50_000.0, UnitSystem.METRIC, SpeedUnit.KNOTS, us))
    }

    @Test
    fun distances() {
        assertEquals("350 m", Format.distance(350.4, UnitSystem.METRIC, SpeedUnit.AUTO, us))
        assertEquals("1.3 km", Format.distance(1_250.0, UnitSystem.METRIC, SpeedUnit.AUTO, us))
        assertEquals("1,250 km", Format.distance(1_250_000.0, UnitSystem.METRIC, SpeedUnit.AUTO, us))
        assertEquals("820 ft", Format.distance(250.0, UnitSystem.IMPERIAL, SpeedUnit.AUTO, us))
        assertEquals("0.31 mi", Format.distance(500.0, UnitSystem.IMPERIAL, SpeedUnit.AUTO, us))
        assertEquals("0.27 NM", Format.distance(500.0, UnitSystem.METRIC, SpeedUnit.KNOTS, us))
        assertEquals("12.0 NM", Format.distance(22_224.0, UnitSystem.METRIC, SpeedUnit.KNOTS, us))
        assertEquals("1,3 km", Format.distance(1_250.0, UnitSystem.METRIC, SpeedUnit.AUTO, fr))
    }

    @Test
    fun altitudeDifferences() {
        assertEquals("+350 m", Format.altitudeDifference(350.0, UnitSystem.METRIC, us))
        assertEquals("\u2212971 m", Format.altitudeDifference(-971.0, UnitSystem.METRIC, us))
        assertEquals("0 m", Format.altitudeDifference(-0.3, UnitSystem.METRIC, us))
        assertEquals("+1,148 ft", Format.altitudeDifference(350.0, UnitSystem.IMPERIAL, us))
    }

    @Test
    fun decimalCoordinates() {
        assertEquals("45.83262° N", Format.latitude(45.832622, CoordinateFormat.DECIMAL, us))
        assertEquals("6.86518° E", Format.longitude(6.865175, CoordinateFormat.DECIMAL, us))
        assertEquals("33.86882° S", Format.latitude(-33.868820, CoordinateFormat.DECIMAL, us))
        assertEquals("122.41942° W", Format.longitude(-122.419416, CoordinateFormat.DECIMAL, us))
    }

    @Test
    fun dmsCoordinates() {
        assertEquals("45° 49′ 57.4″ N", Format.latitude(45.8326, CoordinateFormat.DMS, us))
        assertEquals("0° 30′ 00.0″ W", Format.longitude(-0.5, CoordinateFormat.DMS, us))
        // Must carry into the next degree rather than print 60″.
        assertEquals("46° 00′ 00.0″ N", Format.latitude(45.999999, CoordinateFormat.DMS, us))
    }

    @Test
    fun ddmCoordinates() {
        assertEquals("6° 30.000′ W", Format.longitude(-6.5, CoordinateFormat.DDM, us))
        assertEquals("45° 49.956′ N", Format.latitude(45.8326, CoordinateFormat.DDM, us))
        assertEquals("46° 00.000′ N", Format.latitude(45.9999999, CoordinateFormat.DDM, us))
    }

    @Test
    fun localeAffectsDecimalSeparator() {
        assertEquals("45,83262° N", Format.latitude(45.832622, CoordinateFormat.DECIMAL, fr))
        // Plain coordinates are for pasting elsewhere and always use a dot.
        assertEquals("45.832622, -6.500000", Format.plainCoordinates(45.832622, -6.5))
    }

    @Test
    fun altitudeUnits() {
        assertEquals("4,809 m", Format.altitude(4808.7, UnitSystem.METRIC, us))
        assertEquals("3,281 ft", Format.altitude(1000.0, UnitSystem.IMPERIAL, us))
        assertEquals("-12 m", Format.altitude(-12.3, UnitSystem.METRIC, us))
        assertEquals("±16 ft", Format.accuracy(5.0, UnitSystem.IMPERIAL, us))
    }

    @Test
    fun speedUnits() {
        // 10 m/s = 36 km/h = 22.37 mph = 19.44 kn
        assertEquals("36.0 km/h", Format.speed(10.0, UnitSystem.METRIC, SpeedUnit.AUTO, us))
        assertEquals("22.4 mph", Format.speed(10.0, UnitSystem.IMPERIAL, SpeedUnit.AUTO, us))
        assertEquals("19.4 kn", Format.speed(10.0, UnitSystem.METRIC, SpeedUnit.KNOTS, us))
        assertEquals("19.4 kn", Format.speed(10.0, UnitSystem.IMPERIAL, SpeedUnit.KNOTS, us))
        // 1 knot is exactly 1852 m/h.
        assertEquals("1.0 kn", Format.speed(1852.0 / 3600.0, UnitSystem.METRIC, SpeedUnit.KNOTS, us))
        assertEquals("0,0 km/h", Format.speed(0.0, UnitSystem.METRIC, SpeedUnit.AUTO, fr))
    }

    @Test
    fun durations() {
        assertEquals("< 1 min", Format.duration(30.seconds, us))
        assertEquals("42 min", Format.duration(42.minutes, us))
        assertEquals("3 h 05 min", Format.duration(185.minutes, us))
        assertEquals("4 d 7 h", Format.duration(103.hours + 20.minutes, us))
    }

    @Test
    fun headingAndDeclination() {
        assertEquals("NE 47°", Format.heading(47.2, us))
        assertEquals("N 0°", Format.heading(359.7, us))
        assertEquals("W 270°", Format.heading(270.0, us))
        assertEquals("2.1° E", Format.declination(2.08, us))
        assertEquals("13.5° W", Format.declination(-13.5, us))
    }

    @Test
    fun frenchSymbols() {
        assertEquals("SO", Format.compass(225.0, fr))
        assertEquals("ONO", Format.compass(292.5, fr))
        assertEquals("O 270°", Format.heading(270.0, fr))
        assertEquals("6° 30,000′ O", Format.longitude(-6.5, CoordinateFormat.DDM, fr))
        assertEquals("13,5° O", Format.declination(-13.5, fr))
        assertEquals("19,4 nd", Format.speed(10.0, UnitSystem.METRIC, SpeedUnit.KNOTS, fr))
        assertEquals("4 j 7 h", Format.duration(103.hours, fr))
        assertEquals("3 h 05 min", Format.duration(185.minutes, fr))
        // French groups thousands with a narrow no-break space.
        assertEquals("4\u202F809 m", Format.altitude(4808.7, UnitSystem.METRIC, fr))
    }

    @Test
    fun compassPoints() {
        assertEquals("N", Format.compass(0.0, us))
        assertEquals("N", Format.compass(359.0, us))
        assertEquals("N", Format.compass(11.2, us))
        assertEquals("NNE", Format.compass(11.3, us))
        assertEquals("SW", Format.compass(225.0, us))
        assertEquals("W", Format.compass(-90.0, us))
    }
}
