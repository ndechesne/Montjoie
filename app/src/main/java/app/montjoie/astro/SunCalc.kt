/*
 * A Kotlin port of the parts of commons-suncalc 3.11 that Montjoie uses: sun and moon
 * positions, rise and set times, twilight, moon illumination and phases.
 *
 * Shredzone Commons - suncalc
 * Copyright (C) 2018 Richard "Shred" Körber
 *   http://commons.shredzone.org
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file
 * except in compliance with the License. You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Changes from the original: plain Kotlin without java.time, so it can run on any platform.
 * Instants are epoch milliseconds, and the builders are replaced by functions with the
 * options Montjoie needs. The orbit-distance term uses the day of the year in UTC rather than
 * in the caller's time zone (a difference of under 0.1″ in the sun's apparent radius).
 */
package app.montjoie.astro

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Sun and moon astronomy, offline. Instants are epoch milliseconds; angles are in degrees. */
object SunCalc {
    /** The sun's altitude that counts as rise and set. */
    enum class Twilight(internal val angle: Double, internal val position: Double?) {
        /** The sun's upper edge on the horizon, with refraction: sunrise and sunset. */
        VISUAL(0.0, 1.0),
        CIVIL(-6.0, null),
        NAUTICAL(-12.0, null),
        ASTRONOMICAL(-18.0, null),
    }

    /** A moon phase, by the angle between the moon and the sun seen from the earth. */
    enum class Phase(val angle: Double) {
        NEW_MOON(0.0),
        WAXING_CRESCENT(45.0),
        FIRST_QUARTER(90.0),
        WAXING_GIBBOUS(135.0),
        FULL_MOON(180.0),
        WANING_GIBBOUS(225.0),
        LAST_QUARTER(270.0),
        WANING_CRESCENT(315.0);

        companion object {
            /** The phase closest to [angle]. */
            fun of(angle: Double): Phase {
                var a = angle % 360.0
                if (a < 0.0) a += 360.0
                return entries[((a + 22.5) / 45.0).toInt() % 8]
            }
        }
    }

    /** Rise and set within the window searched; noon and nadir for the sun. */
    class Times(
        val rise: Long?,
        val set: Long?,
        val noon: Long?,
        val nadir: Long?,
        val alwaysUp: Boolean,
        val alwaysDown: Boolean,
    )

    /**
     * [azimuth] from north, clockwise; [altitude] with refraction, [trueAltitude] without;
     * [distance] in km.
     */
    class Position(val azimuth: Double, val altitude: Double, val trueAltitude: Double, val distance: Double)

    /**
     * The lit [fraction] of the moon's disc, and its [phase] angle: −180° (new) through −90°
     * (first quarter), 0° (full), 90° (last quarter) to 180°.
     */
    class Illumination(val fraction: Double, val phase: Double) {
        val closestPhase: Phase get() = Phase.of(phase + 180.0)
    }

    const val DAY_MS = 86_400_000L
    private const val DEFAULT_WINDOW_MS = 365 * DAY_MS

    /** Sunrise, sunset, noon and nadir in the [windowMs] after [start] (or before, if negative). */
    fun sunTimes(
        start: Long,
        latitude: Double,
        longitude: Double,
        twilight: Twilight = Twilight.VISUAL,
        windowMs: Long = DEFAULT_WINDOW_MS,
    ): Times {
        val lat = rad(latitude)
        val lng = rad(longitude)
        val angle = rad(twilight.angle)
        val position = twilight.position
        return riseSet(JulianDate(start), windowMs, withNoon = true) { jd ->
            val pos = Sun.positionHorizontal(jd, lat, lng)
            var hc = angle
            if (position != null) {
                hc -= apparentRefraction(hc)
                hc += parallax(0.0, pos.r)
                hc -= position * Sun.angularRadius(pos.r)
            }
            pos.theta - hc
        }
    }

    /** Moonrise and moonset in the [windowMs] after [start] (or before, if negative). */
    fun moonTimes(start: Long, latitude: Double, longitude: Double, windowMs: Long = DEFAULT_WINDOW_MS): Times {
        val lat = rad(latitude)
        val lng = rad(longitude)
        val refraction = apparentRefraction(0.0)
        return riseSet(JulianDate(start), windowMs, withNoon = false) { jd ->
            val pos = Moon.positionHorizontal(jd, lat, lng)
            pos.theta - (parallax(0.0, pos.r) - refraction - Moon.angularRadius(pos.r))
        }
    }

    fun sunPosition(time: Long, latitude: Double, longitude: Double): Position {
        val horizontal = Sun.positionHorizontal(JulianDate(time), rad(latitude), rad(longitude))
        return position(horizontal.phi, horizontal.theta, horizontal.r)
    }

    fun moonPosition(time: Long, latitude: Double, longitude: Double): Position {
        val t = JulianDate(time)
        val mc = Moon.position(t)
        val h = t.greenwichMeanSiderealTime + rad(longitude) - mc.phi
        val horizontal = equatorialToHorizontal(h, mc.theta, mc.r, rad(latitude))
        return position(horizontal.phi, horizontal.theta, mc.r)
    }

    /** The moon's illumination seen from the centre of the earth. */
    fun moonIllumination(time: Long): Illumination {
        val t = JulianDate(time)
        val s = Sun.position(t)
        val m = Moon.position(t)
        val phi = PI - acos(m.dot(s) / (m.r * s.r))
        val sunMoon = m.cross(s)
        return Illumination((1 + cos(phi)) / 2, deg(phi * sign(sunMoon.theta)))
    }

    /** The next time after [start] that the moon reaches [phase]. */
    fun nextPhase(start: Long, phase: Phase): Long {
        val jd = JulianDate(start)
        val target = rad(phase.angle)
        fun moonPhase(t: Double): Double {
            val sun = Sun.positionEquatorial(jd.atJulianCentury(t - SUN_LIGHT_TIME_TAU))
            val moon = Moon.positionEquatorial(jd.atJulianCentury(t))
            var diff = moon.phi - sun.phi - target
            while (diff < 0.0) diff += PI2
            return ((diff + PI) % PI2) - PI
        }
        val dT = 7.0 / 36525.0 // one week
        val accuracy = (0.5 / 1440.0) / 36525.0 // 30 seconds
        var t0 = jd.julianCentury
        var t1 = t0 + dT
        var d0 = moonPhase(t0)
        var d1 = moonPhase(t1)
        while (d0 * d1 > 0.0 || d1 < d0) {
            t0 = t1
            d0 = d1
            t1 += dT
            d1 = moonPhase(t1)
        }
        return jd.atJulianCentury(pegasus(t0, t1, accuracy, ::moonPhase)).time
    }

    private const val SUN_LIGHT_TIME_TAU = 8.32 / (1440.0 * 36525.0)

    private fun position(azimuth: Double, trueAltitude: Double, distance: Double) = Position(
        azimuth = (deg(azimuth) + 180.0) % 360.0,
        altitude = deg(trueAltitude + refraction(trueAltitude)),
        trueAltitude = deg(trueAltitude),
        distance = distance,
    )

    /**
     * Searches hour by hour for where [height] (radians above the rise/set altitude) crosses zero,
     * fitting a parabola through each three hours.
     */
    private fun riseSet(jd: JulianDate, windowMs: Long, withNoon: Boolean, height: (JulianDate) -> Double): Times {
        var rise: Double? = null
        var set: Double? = null
        var noon: Double? = null
        var nadir: Double? = null
        var alwaysUp = false
        var alwaysDown = false
        val hourStep: Int
        val lowerLimitHours: Double
        val upperLimitHours: Double
        if (windowMs < 0) {
            hourStep = -1
            lowerLimitHours = windowMs / (60 * 60 * 1000.0)
            upperLimitHours = 0.0
        } else {
            hourStep = 1
            lowerLimitHours = 0.0
            upperLimitHours = windowMs / (60 * 60 * 1000.0)
        }
        var hour = 0
        val minHours = floor(lowerLimitHours).toInt()
        val maxHours = ceil(upperLimitHours).toInt()
        var yMinus = height(jd.atHour(hour - 1.0))
        var y0 = height(jd.atHour(hour.toDouble()))
        var yPlus = height(jd.atHour(hour + 1.0))
        if (y0 > 0.0) alwaysUp = true else alwaysDown = true

        fun inWindow(t: Double) = t >= lowerLimitHours && t < upperLimitHours

        while (hour in minHours..maxHours) {
            val qi = QuadraticInterpolation(yMinus, y0, yPlus)
            if (qi.roots == 1) {
                val rt = qi.root1 + hour
                if (yMinus < 0.0) {
                    if (rise == null && inWindow(rt)) {
                        rise = rt
                        alwaysDown = false
                    }
                } else if (set == null && inWindow(rt)) {
                    set = rt
                    alwaysUp = false
                }
            } else if (qi.roots == 2) {
                if (rise == null) {
                    val rt = hour + if (qi.ye < 0.0) qi.root2 else qi.root1
                    if (inWindow(rt)) {
                        rise = rt
                        alwaysDown = false
                    }
                }
                if (set == null) {
                    val rt = hour + if (qi.ye < 0.0) qi.root1 else qi.root2
                    if (inWindow(rt)) {
                        set = rt
                        alwaysUp = false
                    }
                }
            }
            if (withNoon && abs(qi.xe) <= 1.0) {
                val xeHour = qi.xe + hour
                if (if (hourStep > 0) xeHour >= 0.0 else xeHour <= 0.0) {
                    if (qi.maximum) {
                        if (noon == null) noon = xeHour
                    } else if (nadir == null) {
                        nadir = xeHour
                    }
                }
            }
            if (rise != null && set != null && (!withNoon || (noon != null && nadir != null))) break
            hour += hourStep
            if (hourStep > 0) {
                yMinus = y0
                y0 = yPlus
                yPlus = height(jd.atHour(hour + 1.0))
            } else {
                yPlus = y0
                y0 = yMinus
                yMinus = height(jd.atHour(hour - 1.0))
            }
        }
        val h: (Double) -> Double = { t -> height(jd.atHour(t)) }
        noon = noon?.let { readjust(it, 2.0, 14, h, max = true) }?.takeIf(::inWindow)
        nadir = nadir?.let { readjust(it, 2.0, 14, h, max = false) }?.takeIf(::inWindow)
        return Times(
            rise?.let { jd.atHour(it).time },
            set?.let { jd.atHour(it).time },
            noon?.let { jd.atHour(it).time },
            nadir?.let { jd.atHour(it).time },
            alwaysUp,
            alwaysDown,
        )
    }

    /** Narrows down the maximum (or minimum) of [f] within [frame] of [time], by halving [depth] times. */
    private fun readjust(time: Double, frame: Double, depth: Int, f: (Double) -> Double, max: Boolean): Double {
        var left = time - frame
        var right = time + frame
        var yl = f(left)
        var yr = f(right)
        fun rightHigher() = if (max) yl.compareTo(yr) < 0 else yr.compareTo(yl) < 0
        repeat(depth) {
            val middle = (left + right) / 2.0
            val ym = f(middle)
            if (rightHigher()) {
                left = middle
                yl = ym
            } else {
                right = middle
                yr = ym
            }
        }
        return if (rightHigher()) right else left
    }

    /** A root of [f] between [lower] and [upper], by the Pegasus method. */
    private fun pegasus(lower: Double, upper: Double, accuracy: Double, f: (Double) -> Double): Double {
        var x1 = lower
        var x2 = upper
        var f1 = f(x1)
        var f2 = f(x2)
        if (f1 * f2 >= 0.0) throw ArithmeticException("No root within the given boundaries")
        repeat(30) {
            val x3 = x2 - f2 / ((f2 - f1) / (x2 - x1))
            val f3 = f(x3)
            if (f3 * f2 <= 0.0) {
                x1 = x2
                f1 = f2
            } else {
                f1 = f1 * f2 / (f2 + f3)
            }
            x2 = x3
            f2 = f3
            if (abs(x2 - x1) <= accuracy) return if (abs(f1) < abs(f2)) x1 else x2
        }
        throw ArithmeticException("Maximum number of iterations exceeded")
    }
}

// ---- Shared maths (ExtendedMath, Vector, Matrix, QuadraticInterpolation) ----

private const val PI2 = PI * 2.0
private const val DEG_TO_RAD = 0.017453292519943295
private const val RAD_TO_DEG = 57.29577951308232
private const val ARCS = 3600.0 * RAD_TO_DEG
private const val EARTH_MEAN_RADIUS = 6371.0
private val REFRACTION_AT_HORIZON = PI / (tan(rad(7.31 / 4.4)) * 10800.0)

private fun rad(deg: Double) = deg * DEG_TO_RAD
private fun deg(rad: Double) = rad * RAD_TO_DEG
private fun frac(a: Double) = a % 1.0
private fun isZero(d: Double) = !d.isNaN() && sign(d) == 0.0

/** Rounds half up, like Java's Math.round (Kotlin's round goes to even). */
private fun javaRound(x: Double): Long = floor(x + 0.5).toLong()

private fun equatorialToHorizontal(tau: Double, dec: Double, dist: Double, lat: Double): Vector =
    Matrix.rotateY(PI / 2.0 - lat) * Vector.ofPolar(tau, dec, dist)

private fun equatorialToEcliptical(t: JulianDate): Matrix {
    val jc = t.julianCentury
    val eps = rad(23.43929111 - (46.8150 + (0.00059 - 0.001813 * jc) * jc) * jc / 3600.0)
    return Matrix.rotateX(eps)
}

private fun parallax(elevation: Double, distance: Double): Double =
    asin(EARTH_MEAN_RADIUS / distance) - acos(EARTH_MEAN_RADIUS / (EARTH_MEAN_RADIUS + (elevation / 1000.0)))

private fun apparentRefraction(ha: Double): Double = when {
    ha < 0.0 -> 0.0
    isZero(ha) -> REFRACTION_AT_HORIZON
    else -> PI / (tan(rad(ha + (7.31 / (ha + 4.4)))) * 10800.0)
}

private fun refraction(h: Double): Double = if (h < 0.0) 0.0 else 0.000296706 / tan(h + 0.00312537 / (h + 0.0890118))

/** An instant, as a modified Julian date. */
private class JulianDate(val time: Long) {
    val mjd: Double = time / 86_400_000.0 + 40587.0
    val julianCentury: Double get() = (mjd - 51544.5) / 36525.0

    fun atHour(hour: Double) = JulianDate(time + javaRound(hour * 60.0 * 60.0) * 1000L)
    fun atModifiedJulianDate(mjd: Double) = JulianDate(javaRound((mjd - 40587.0) * 86_400_000.0))
    fun atJulianCentury(jc: Double) = atModifiedJulianDate(jc * 36525.0 + 51544.5)

    val greenwichMeanSiderealTime: Double
        get() {
            val secs = 86400.0
            val mjd0 = floor(mjd)
            val ut = (mjd - mjd0) * secs
            val t0 = (mjd0 - 51544.5) / 36525.0
            val t = (mjd - 51544.5) / 36525.0
            val gmst = 24110.54841 + 8640184.812866 * t0 + 1.0027379093 * ut + (0.093104 - 6.2e-6 * t) * t * t
            return (PI2 / secs) * (gmst % secs)
        }

    val trueAnomaly: Double get() = PI2 * frac((dayOfYear() - 5.0) / 365.256363)

    /** Day of the year in UTC, 1 to 366. */
    private fun dayOfYear(): Int {
        val days = floor(time / 86_400_000.0).toLong()
        // Civil date from days since 1970-01-01 (H. Hinnant's algorithm).
        val z = days + 719468
        val era = (if (z >= 0) z else z - 146096) / 146097
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100) // from March 1st
        val mp = (5 * doy + 2) / 153
        val month = if (mp < 10) mp + 3 else mp - 9
        val year = yoe + era * 400 + if (month <= 2) 1 else 0
        val leap = (year % 4 == 0L && year % 100 != 0L) || year % 400 == 0L
        val beforeMarch = if (leap) 60 else 59
        return (if (month <= 2) doy - 306 else doy + beforeMarch).toInt() + 1
    }
}

private object Sun {
    private const val SUN_DISTANCE = 149598000.0
    private const val SUN_MEAN_RADIUS = 695700.0

    fun positionEquatorial(date: JulianDate): Vector {
        val t = date.julianCentury
        val m = PI2 * frac(0.993133 + 99.997361 * t)
        val l = PI2 * frac(0.7859453 + m / PI2 + (6893.0 * sin(m) + 72.0 * sin(2.0 * m) + 6191.2 * t) / 1296.0e3)
        val d = SUN_DISTANCE * (1 - 0.016718 * cos(date.trueAnomaly))
        return Vector.ofPolar(l, 0.0, d)
    }

    fun position(date: JulianDate): Vector = equatorialToEcliptical(date).transpose() * positionEquatorial(date)

    fun positionHorizontal(date: JulianDate, lat: Double, lng: Double): Vector {
        val mc = position(date)
        val h = date.greenwichMeanSiderealTime + lng - mc.phi
        return equatorialToHorizontal(h, mc.theta, mc.r, lat)
    }

    fun angularRadius(distance: Double) = asin(SUN_MEAN_RADIUS / distance)
}

private object Moon {
    private const val MOON_MEAN_RADIUS = 1737.1

    fun positionEquatorial(date: JulianDate): Vector {
        val t = date.julianCentury
        val l0 = frac(0.606433 + 1336.855225 * t)
        val l = PI2 * frac(0.374897 + 1325.552410 * t)
        val ls = PI2 * frac(0.993133 + 99.997361 * t)
        val d = PI2 * frac(0.827361 + 1236.853086 * t)
        val f = PI2 * frac(0.259086 + 1342.227825 * t)
        val d2 = 2.0 * d
        val l2 = 2.0 * l
        val f2 = 2.0 * f
        val dL = 22640.0 * sin(l) -
            4586.0 * sin(l - d2) +
            2370.0 * sin(d2) +
            769.0 * sin(l2) -
            668.0 * sin(ls) -
            412.0 * sin(f2) -
            212.0 * sin(l2 - d2) -
            206.0 * sin(l + ls - d2) +
            192.0 * sin(l + d2) -
            165.0 * sin(ls - d2) -
            125.0 * sin(d) -
            110.0 * sin(l + ls) +
            148.0 * sin(l - ls) -
            55.0 * sin(f2 - d2)
        val s = f + (dL + 412.0 * sin(f2) + 541.0 * sin(ls)) / ARCS
        val h = f - d2
        val n = -526.0 * sin(h) +
            44.0 * sin(l + h) -
            31.0 * sin(-l + h) -
            23.0 * sin(ls + h) +
            11.0 * sin(-ls + h) -
            25.0 * sin(-l2 + f) +
            21.0 * sin(-l + f)
        val lMoon = PI2 * frac(l0 + dL / 1296.0e3)
        val bMoon = (18520.0 * sin(s) + n) / ARCS
        val dt = 385000.5584 -
            20905.3550 * cos(l) -
            3699.1109 * cos(d2 - l) -
            2955.9676 * cos(d2) -
            569.9251 * cos(l2)
        return Vector.ofPolar(lMoon, bMoon, dt)
    }

    fun position(date: JulianDate): Vector = equatorialToEcliptical(date).transpose() * positionEquatorial(date)

    fun positionHorizontal(date: JulianDate, lat: Double, lng: Double): Vector {
        val mc = position(date)
        val h = date.greenwichMeanSiderealTime + lng - mc.phi
        return equatorialToHorizontal(h, mc.theta, mc.r, lat)
    }

    fun angularRadius(distance: Double) = asin(MOON_MEAN_RADIUS / distance)
}

/**
 * A 3D vector. One made from polar coordinates keeps them as given (as the original does), so
 * [phi] may lie outside 0..2π; otherwise they're computed with [phi] in 0..2π.
 */
private class Vector(val x: Double, val y: Double, val z: Double, polar: DoubleArray? = null) {
    val phi: Double = polar?.get(0) ?: run {
        val p = if (isZero(x) && isZero(y)) 0.0 else atan2(y, x)
        if (p < 0.0) p + PI2 else p
    }
    val theta: Double = polar?.get(1) ?: run {
        val rhoSqr = x * x + y * y
        if (isZero(z) && isZero(rhoSqr)) 0.0 else atan2(z, sqrt(rhoSqr))
    }
    val r: Double = polar?.get(2) ?: sqrt(x * x + y * y + z * z)

    operator fun minus(v: Vector) = Vector(x - v.x, y - v.y, z - v.z)
    fun cross(v: Vector) = Vector(y * v.z - z * v.y, z * v.x - x * v.z, x * v.y - y * v.x)
    fun dot(v: Vector) = x * v.x + y * v.y + z * v.z

    companion object {
        fun ofPolar(phi: Double, theta: Double, r: Double): Vector {
            val cosTheta = cos(theta)
            return Vector(r * cos(phi) * cosTheta, r * sin(phi) * cosTheta, r * sin(theta), doubleArrayOf(phi, theta, r))
        }
    }
}

/** A 3×3 matrix, row by row. */
private class Matrix(private val m: DoubleArray) {
    operator fun get(r: Int, c: Int) = m[r * 3 + c]

    fun transpose() = Matrix(DoubleArray(9) { this[it % 3, it / 3] })

    operator fun times(v: Vector): Vector {
        val vec = doubleArrayOf(v.x, v.y, v.z)
        val out = DoubleArray(3) { i ->
            var sum = 0.0
            for (j in 0..2) sum += this[i, j] * vec[j]
            sum
        }
        return Vector(out[0], out[1], out[2])
    }

    companion object {
        fun rotateX(angle: Double): Matrix {
            val s = sin(angle)
            val c = cos(angle)
            return Matrix(doubleArrayOf(1.0, 0.0, 0.0, 0.0, c, s, 0.0, -s, c))
        }

        fun rotateY(angle: Double): Matrix {
            val s = sin(angle)
            val c = cos(angle)
            return Matrix(doubleArrayOf(c, 0.0, -s, 0.0, 1.0, 0.0, s, 0.0, c))
        }
    }
}

/** The parabola through (−1, [yMinus]), (0, [y0]) and (1, [yPlus]): its extreme and roots in −1..1. */
private class QuadraticInterpolation(yMinus: Double, y0: Double, yPlus: Double) {
    val xe: Double
    val ye: Double
    private val r1: Double
    val root2: Double
    val roots: Int
    val maximum: Boolean

    /** The first root in −1..1, if any. */
    val root1: Double get() = if (r1 < -1.0) root2 else r1

    init {
        val a = 0.5 * (yPlus + yMinus) - y0
        val b = 0.5 * (yPlus - yMinus)
        xe = -b / (2.0 * a)
        ye = (a * xe + b) * xe + y0
        maximum = a < 0.0
        val dis = b * b - 4.0 * a * y0
        var count = 0
        if (dis >= 0.0) {
            val dx = 0.5 * sqrt(dis) / abs(a)
            r1 = xe - dx
            root2 = xe + dx
            if (abs(r1) <= 1.0) count++
            if (abs(root2) <= 1.0) count++
        } else {
            r1 = Double.NaN
            root2 = Double.NaN
        }
        roots = count
    }
}
