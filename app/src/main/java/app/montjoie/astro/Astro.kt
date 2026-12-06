package app.montjoie.astro

import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

enum class LunarPhase {
    NEW, WAXING_CRESCENT, FIRST_QUARTER, WAXING_GIBBOUS,
    FULL, WANING_GIBBOUS, LAST_QUARTER, WANING_CRESCENT,
}

data class SunInfo(
    /** Today's events (local calendar day); null when the event doesn't happen today. */
    val civilDawn: ZonedDateTime?,
    val rise: ZonedDateTime?,
    val noon: ZonedDateTime?,
    val set: ZonedDateTime?,
    val civilDusk: ZonedDateTime?,
    val alwaysUp: Boolean,
    val alwaysDown: Boolean,
    val dayLength: Duration?,
    /** Next rise / set after "now", possibly tomorrow; used for countdowns. */
    val nextRise: ZonedDateTime?,
    val nextSet: ZonedDateTime?,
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
                rise != null && (set == null || rise.isBefore(set)) -> SunEvent(true, rise)
                set != null -> SunEvent(false, set)
                else -> null
            }
        }
}

/** A sunrise ([rise]) or sunset, at [time]. */
data class SunEvent(val rise: Boolean, val time: ZonedDateTime)

data class MoonInfo(
    val rise: ZonedDateTime?,
    val set: ZonedDateTime?,
    val alwaysUp: Boolean,
    val alwaysDown: Boolean,
    /** Illuminated fraction of the disk, 0..1. */
    val illumination: Double,
    /** -180 (new, waxing) .. 0 (full) .. 180 (new, waning). */
    val phaseAngle: Double,
    val phase: LunarPhase,
    val waxing: Boolean,
    val ageDays: Double,
    val nextNew: ZonedDateTime,
    val nextFull: ZonedDateTime,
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
data class Darkness(val darkNow: Boolean, val start: ZonedDateTime?, val end: ZonedDateTime?)

data class AstroSnapshot(val sun: SunInfo, val moon: MoonInfo, val computedAt: ZonedDateTime)

/**
 * Sun and moon computations, all offline. Times are returned in the zone of [now].
 * Rise/set use a sea-level flat horizon, matching almanacs and other apps.
 */
object Astro {
    const val SYNODIC_MONTH_DAYS = 29.530588853

    fun snapshot(lat: Double, lon: Double, now: ZonedDateTime) =
        AstroSnapshot(sun(lat, lon, now), moon(lat, lon, now), now)

    fun sun(lat: Double, lon: Double, now: ZonedDateTime): SunInfo {
        val zone = now.zone
        fun ZonedDateTime.ms() = toInstant().toEpochMilli()
        fun Long.zoned(): ZonedDateTime = ZonedDateTime.ofInstant(Instant.ofEpochMilli(this), zone)
        val midnight = now.toLocalDate().atStartOfDay(zone).ms()
        val today = SunCalc.sunTimes(midnight, lat, lon, windowMs = SunCalc.DAY_MS)
        val civil = SunCalc.sunTimes(midnight, lat, lon, SunCalc.Twilight.CIVIL, SunCalc.DAY_MS)
        val next = SunCalc.sunTimes(now.ms(), lat, lon)
        val position = SunCalc.sunPosition(now.ms(), lat, lon)

        val rise = today.rise?.zoned()
        val set = today.set?.zoned()
        val dayLength = when {
            today.alwaysUp -> Duration.ofHours(24)
            today.alwaysDown -> Duration.ZERO
            rise != null && set != null && set.isAfter(rise) -> Duration.between(rise, set)
            else -> null
        }
        return SunInfo(
            civilDawn = civil.rise?.zoned(),
            rise = rise,
            noon = today.noon?.zoned(),
            set = set,
            civilDusk = civil.set?.zoned(),
            alwaysUp = today.alwaysUp,
            alwaysDown = today.alwaysDown,
            dayLength = dayLength,
            nextRise = next.rise?.zoned(),
            nextSet = next.set?.zoned(),
            azimuth = position.azimuth,
            altitude = position.altitude,
            riseAzimuth = today.rise?.let { SunCalc.sunPosition(it, lat, lon).azimuth },
            setAzimuth = today.set?.let { SunCalc.sunPosition(it, lat, lon).azimuth },
        )
    }

    fun darkness(lat: Double, lon: Double, now: ZonedDateTime): Darkness {
        fun Long.zoned(): ZonedDateTime = ZonedDateTime.ofInstant(Instant.ofEpochMilli(this), now.zone)
        val ms = now.toInstant().toEpochMilli()
        val darkNow = SunCalc.sunPosition(ms, lat, lon).altitude < -18
        val times = SunCalc.sunTimes(ms, lat, lon, SunCalc.Twilight.ASTRONOMICAL, SunCalc.DAY_MS)
        if (darkNow) return Darkness(true, null, times.rise?.zoned())
        val start = times.set ?: return Darkness(false, null, null)
        // Dawn after that dusk, looking a day ahead from it.
        val end = SunCalc.sunTimes(start, lat, lon, SunCalc.Twilight.ASTRONOMICAL, SunCalc.DAY_MS).rise
        return Darkness(false, start.zoned(), end?.zoned())
    }

    fun moon(lat: Double, lon: Double, now: ZonedDateTime): MoonInfo {
        val zone = now.zone
        fun Long.zoned(): ZonedDateTime = ZonedDateTime.ofInstant(Instant.ofEpochMilli(this), zone)
        val ms = now.toInstant().toEpochMilli()
        val midnight = now.toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
        val times = SunCalc.moonTimes(midnight, lat, lon, SunCalc.DAY_MS)
        val illumination = SunCalc.moonIllumination(ms)
        val position = SunCalc.moonPosition(ms, lat, lon)

        val angle = illumination.phase
        return MoonInfo(
            rise = times.rise?.zoned(),
            set = times.set?.zoned(),
            alwaysUp = times.alwaysUp,
            alwaysDown = times.alwaysDown,
            illumination = illumination.fraction,
            phaseAngle = angle,
            phase = illumination.closestPhase.toLunarPhase(),
            waxing = angle < 0,
            ageDays = (angle + 180.0) / 360.0 * SYNODIC_MONTH_DAYS,
            nextNew = SunCalc.nextPhase(ms, SunCalc.Phase.NEW_MOON).zoned(),
            nextFull = SunCalc.nextPhase(ms, SunCalc.Phase.FULL_MOON).zoned(),
            azimuth = position.azimuth,
            altitude = position.altitude,
            riseAzimuth = times.rise?.let { SunCalc.moonPosition(it, lat, lon).azimuth },
            setAzimuth = times.set?.let { SunCalc.moonPosition(it, lat, lon).azimuth },
        )
    }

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
