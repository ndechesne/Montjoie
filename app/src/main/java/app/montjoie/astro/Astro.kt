package app.montjoie.astro

import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

enum class LunarPhase {
    NEW, WAXING_CRESCENT, FIRST_QUARTER, WAXING_GIBBOUS,
    FULL, WANING_GIBBOUS, LAST_QUARTER, WANING_CRESCENT,
}

data class SunInfo(
    /** Today's events (local calendar day); null when the event doesn't happen today. */
    val civilDawn: Instant?,
    val rise: Instant?,
    val noon: Instant?,
    val set: Instant?,
    val civilDusk: Instant?,
    val alwaysUp: Boolean,
    val alwaysDown: Boolean,
    val dayLength: Duration?,
    /** Next rise / set after "now", possibly tomorrow; used for countdowns. */
    val nextRise: Instant?,
    val nextSet: Instant?,
    /** Degrees, north-based clockwise. */
    val azimuth: Double,
    /** Degrees above the horizon (negative = below). */
    val altitude: Double,
    /** Directions (north-based degrees) of today's rise and set, when they happen. */
    val riseAzimuth: Double?,
    val setAzimuth: Double?,
) {
    /** The next sunrise or sunset, whichever comes first, for a countdown; null in polar day or night. */
    val nextEvent: SunEvent?
        get() {
            val rise = nextRise
            val set = nextSet
            return when {
                rise != null && (set == null || rise < set) -> SunEvent(true, rise)
                set != null -> SunEvent(false, set)
                else -> null
            }
        }
}

/** A sunrise ([rise]) or sunset, at [time]. */
data class SunEvent(val rise: Boolean, val time: Instant)

data class MoonInfo(
    val rise: Instant?,
    val set: Instant?,
    val alwaysUp: Boolean,
    val alwaysDown: Boolean,
    /** Illuminated fraction of the disk, 0..1. */
    val illumination: Double,
    /** -180 (new, waxing) .. 0 (full) .. 180 (new, waning). */
    val phaseAngle: Double,
    val phase: LunarPhase,
    val waxing: Boolean,
    val ageDays: Double,
    val nextNew: Instant,
    val nextFull: Instant,
    val azimuth: Double,
    val altitude: Double,
    /** Directions (north-based degrees) of today's rise and set, when they happen. */
    val riseAzimuth: Double?,
    val setAzimuth: Double?,
)

/**
 * Astronomical night, when the sun is more than 18° below the horizon and the sky fully dark.
 * Either [darkNow] with [end] its end, or the next night from [start] to [end]; both null when
 * there's no full darkness within a day (summer nights at high latitudes).
 */
data class Darkness(val darkNow: Boolean, val start: Instant?, val end: Instant?)

data class AstroSnapshot(val sun: SunInfo, val moon: MoonInfo, val computedAt: Instant)

/**
 * Sun and moon computations, all offline. "Today" is the calendar day of [now] in [zone].
 * Rise/set use a sea-level flat horizon, matching almanacs and other apps.
 */
object Astro {
    const val SYNODIC_MONTH_DAYS = 29.530588853

    fun snapshot(lat: Double, lon: Double, now: Instant, zone: TimeZone) =
        AstroSnapshot(sun(lat, lon, now, zone), moon(lat, lon, now, zone), now)

    fun sun(lat: Double, lon: Double, now: Instant, zone: TimeZone): SunInfo {
        val midnight = startOfDay(now, zone)
        val today = SunCalc.sunTimes(midnight, lat, lon, windowMs = SunCalc.DAY_MS)
        val civil = SunCalc.sunTimes(midnight, lat, lon, SunCalc.Twilight.CIVIL, SunCalc.DAY_MS)
        val next = SunCalc.sunTimes(now.toEpochMilliseconds(), lat, lon)
        val position = SunCalc.sunPosition(now.toEpochMilliseconds(), lat, lon)

        val rise = today.rise?.instant()
        val set = today.set?.instant()
        val dayLength = when {
            today.alwaysUp -> 24.hours
            today.alwaysDown -> Duration.ZERO
            rise != null && set != null && set > rise -> set - rise
            else -> null
        }
        return SunInfo(
            civilDawn = civil.rise?.instant(),
            rise = rise,
            noon = today.noon?.instant(),
            set = set,
            civilDusk = civil.set?.instant(),
            alwaysUp = today.alwaysUp,
            alwaysDown = today.alwaysDown,
            dayLength = dayLength,
            nextRise = next.rise?.instant(),
            nextSet = next.set?.instant(),
            azimuth = position.azimuth,
            altitude = position.altitude,
            riseAzimuth = today.rise?.let { SunCalc.sunPosition(it, lat, lon).azimuth },
            setAzimuth = today.set?.let { SunCalc.sunPosition(it, lat, lon).azimuth },
        )
    }

    fun darkness(lat: Double, lon: Double, now: Instant): Darkness {
        val ms = now.toEpochMilliseconds()
        val darkNow = SunCalc.sunPosition(ms, lat, lon).altitude < -18
        val times = SunCalc.sunTimes(ms, lat, lon, SunCalc.Twilight.ASTRONOMICAL, SunCalc.DAY_MS)
        if (darkNow) return Darkness(true, null, times.rise?.instant())
        val start = times.set ?: return Darkness(false, null, null)
        // Dawn after that dusk, looking a day ahead from it.
        val end = SunCalc.sunTimes(start, lat, lon, SunCalc.Twilight.ASTRONOMICAL, SunCalc.DAY_MS).rise
        return Darkness(false, start.instant(), end?.instant())
    }

    fun moon(lat: Double, lon: Double, now: Instant, zone: TimeZone): MoonInfo {
        val ms = now.toEpochMilliseconds()
        val midnight = startOfDay(now, zone)
        val times = SunCalc.moonTimes(midnight, lat, lon, SunCalc.DAY_MS)
        val illumination = SunCalc.moonIllumination(ms)
        val position = SunCalc.moonPosition(ms, lat, lon)

        val angle = illumination.phase
        return MoonInfo(
            rise = times.rise?.instant(),
            set = times.set?.instant(),
            alwaysUp = times.alwaysUp,
            alwaysDown = times.alwaysDown,
            illumination = illumination.fraction,
            phaseAngle = angle,
            phase = illumination.closestPhase.toLunarPhase(),
            waxing = angle < 0,
            ageDays = (angle + 180.0) / 360.0 * SYNODIC_MONTH_DAYS,
            nextNew = SunCalc.nextPhase(ms, SunCalc.Phase.NEW_MOON).instant(),
            nextFull = SunCalc.nextPhase(ms, SunCalc.Phase.FULL_MOON).instant(),
            azimuth = position.azimuth,
            altitude = position.altitude,
            riseAzimuth = times.rise?.let { SunCalc.moonPosition(it, lat, lon).azimuth },
            setAzimuth = times.set?.let { SunCalc.moonPosition(it, lat, lon).azimuth },
        )
    }

    /** Midnight at the start of [now]'s day in [zone], in epoch milliseconds. */
    private fun startOfDay(now: Instant, zone: TimeZone): Long =
        now.toLocalDateTime(zone).date.atStartOfDayIn(zone).toEpochMilliseconds()

    private fun Long.instant(): Instant = Instant.fromEpochMilliseconds(this)

    private fun SunCalc.Phase.toLunarPhase(): LunarPhase = when (this) {
        SunCalc.Phase.NEW_MOON -> LunarPhase.NEW
        SunCalc.Phase.WAXING_CRESCENT -> LunarPhase.WAXING_CRESCENT
        SunCalc.Phase.FIRST_QUARTER -> LunarPhase.FIRST_QUARTER
        SunCalc.Phase.WAXING_GIBBOUS -> LunarPhase.WAXING_GIBBOUS
        SunCalc.Phase.FULL_MOON -> LunarPhase.FULL
        SunCalc.Phase.WANING_GIBBOUS -> LunarPhase.WANING_GIBBOUS
        SunCalc.Phase.LAST_QUARTER -> LunarPhase.LAST_QUARTER
        SunCalc.Phase.WANING_CRESCENT -> LunarPhase.WANING_CRESCENT
    }
}
