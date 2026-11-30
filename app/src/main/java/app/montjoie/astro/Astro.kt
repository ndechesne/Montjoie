package app.montjoie.astro

import org.shredzone.commons.suncalc.MoonIllumination
import org.shredzone.commons.suncalc.MoonPhase
import org.shredzone.commons.suncalc.MoonPosition
import org.shredzone.commons.suncalc.MoonTimes
import org.shredzone.commons.suncalc.SunPosition
import org.shredzone.commons.suncalc.SunTimes
import java.time.Duration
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
)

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
        val midnight = now.toLocalDate().atStartOfDay(now.zone)
        val today = SunTimes.compute().on(midnight).at(lat, lon).oneDay().execute()
        val civil = SunTimes.compute().on(midnight).at(lat, lon)
            .twilight(SunTimes.Twilight.CIVIL).oneDay().execute()
        val next = SunTimes.compute().on(now).at(lat, lon).execute()
        val position = SunPosition.compute().on(now).at(lat, lon).execute()

        val rise = today.rise
        val set = today.set
        val dayLength = when {
            today.isAlwaysUp -> Duration.ofHours(24)
            today.isAlwaysDown -> Duration.ZERO
            rise != null && set != null && set.isAfter(rise) -> Duration.between(rise, set)
            else -> null
        }
        return SunInfo(
            civilDawn = civil.rise,
            rise = rise,
            noon = today.noon,
            set = set,
            civilDusk = civil.set,
            alwaysUp = today.isAlwaysUp,
            alwaysDown = today.isAlwaysDown,
            dayLength = dayLength,
            nextRise = next.rise,
            nextSet = next.set,
            azimuth = position.azimuth,
            altitude = position.altitude,
            riseAzimuth = rise?.let { SunPosition.compute().on(it).at(lat, lon).execute().azimuth },
            setAzimuth = set?.let { SunPosition.compute().on(it).at(lat, lon).execute().azimuth },
        )
    }

    fun moon(lat: Double, lon: Double, now: ZonedDateTime): MoonInfo {
        val midnight = now.toLocalDate().atStartOfDay(now.zone)
        val times = MoonTimes.compute().on(midnight).at(lat, lon).oneDay().execute()
        val illumination = MoonIllumination.compute().on(now).execute()
        val position = MoonPosition.compute().on(now).at(lat, lon).execute()
        val nextNew = MoonPhase.compute().on(now).phase(MoonPhase.Phase.NEW_MOON).execute().time
        val nextFull = MoonPhase.compute().on(now).phase(MoonPhase.Phase.FULL_MOON).execute().time

        val angle = illumination.phase
        return MoonInfo(
            rise = times.rise,
            set = times.set,
            alwaysUp = times.isAlwaysUp,
            alwaysDown = times.isAlwaysDown,
            illumination = illumination.fraction,
            phaseAngle = angle,
            phase = illumination.closestPhase.toLunarPhase(),
            waxing = angle < 0,
            ageDays = (angle + 180.0) / 360.0 * SYNODIC_MONTH_DAYS,
            nextNew = nextNew,
            nextFull = nextFull,
            azimuth = position.azimuth,
            altitude = position.altitude,
            riseAzimuth = times.rise?.let { MoonPosition.compute().on(it).at(lat, lon).execute().azimuth },
            setAzimuth = times.set?.let { MoonPosition.compute().on(it).at(lat, lon).execute().azimuth },
        )
    }

    private fun MoonPhase.Phase.toLunarPhase(): LunarPhase = when (this) {
        MoonPhase.Phase.NEW_MOON -> LunarPhase.NEW
        MoonPhase.Phase.WAXING_CRESCENT -> LunarPhase.WAXING_CRESCENT
        MoonPhase.Phase.FIRST_QUARTER -> LunarPhase.FIRST_QUARTER
        MoonPhase.Phase.WAXING_GIBBOUS -> LunarPhase.WAXING_GIBBOUS
        MoonPhase.Phase.FULL_MOON -> LunarPhase.FULL
        MoonPhase.Phase.WANING_GIBBOUS -> LunarPhase.WANING_GIBBOUS
        MoonPhase.Phase.LAST_QUARTER -> LunarPhase.LAST_QUARTER
        MoonPhase.Phase.WANING_CRESCENT -> LunarPhase.WANING_CRESCENT
    }
}
