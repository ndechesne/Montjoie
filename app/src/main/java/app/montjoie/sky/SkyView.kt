package app.montjoie.sky

import app.montjoie.astro.Astro
import app.montjoie.astro.Darkness
import app.montjoie.astro.MoonInfo
import app.montjoie.astro.SunCalc
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** The bundled sky data, loaded once. */
class SkyData(
    val stars: List<Star>,
    val constellations: List<Constellation>,
    val lines: List<ConstellationLine>,
    /** See [MilkyWay.clouds]; empty to leave it out. */
    val milkyWay: List<MilkyWayCloud<Equatorial>> = emptyList(),
)

/** What can be shown and identified on the sky map. */
sealed interface SkyObject {
    val position: Horizontal
    val magnitude: Double

    data class StarObject(val star: Star, val constellation: Constellation?, override val position: Horizontal) : SkyObject {
        override val magnitude get() = star.magnitude
    }

    data class PlanetObject(val planet: PlanetPosition, override val position: Horizontal) : SkyObject {
        override val magnitude get() = planet.magnitude
    }

    data class MoonObject(
        override val position: Horizontal,
        val illumination: Double,
        val waxing: Boolean,
    ) : SkyObject {
        override val magnitude get() = -12.7
    }

    data class SunObject(override val position: Horizontal) : SkyObject {
        override val magnitude get() = -26.7
    }
}

/** Identifies an object across sky refreshes, so a selection survives them. */
val SkyObject.key: String
    get() = when (this) {
        is SkyObject.StarObject -> "star:${star.hr}"
        is SkyObject.PlanetObject -> "planet:${planet.planet}"
        is SkyObject.MoonObject -> "moon"
        is SkyObject.SunObject -> "sun"
    }

data class SkyLabel(val constellation: Constellation, val position: Horizontal)

/** Everything on the sky map for one place and time; directions don't depend on the heading. */
class SkySnapshot(
    val instant: Instant,
    val stars: List<SkyObject.StarObject>,
    /** Constellation lines as polylines, including points below the horizon (the map clips them). */
    val lines: List<List<Horizontal>>,
    val constellationLabels: List<SkyLabel>,
    /** The Milky Way's clouds above, or just below, the horizon. */
    val milkyWay: List<MilkyWayCloud<Horizontal>>,
    val planets: List<SkyObject.PlanetObject>,
    val moon: SkyObject.MoonObject,
    val sun: SkyObject.SunObject,
    /** For the "tonight" summary, at the sky's time. */
    val darkness: Darkness,
    val moonInfo: MoonInfo,
    /** The next moonrise and moonset within a day, null when there's none. */
    val nextMoonrise: ZonedDateTime?,
    val nextMoonset: ZonedDateTime?,
    /** Where the Moon will rise next (degrees from north), shown while it's down. */
    val nextMoonriseAzimuth: Double?,
) {
    /** Objects that can be tapped: those above the horizon. */
    val tappable: List<SkyObject>
        get() = (listOf(sun, moon) + planets + stars).filter { it.position.altitude > 0 }
}

/**
 * The sky dome: an azimuthal equidistant map seen like the compass rose, with the zenith at the
 * centre, the horizon on the edge and the direction faced at the top. As on the rose, east is to
 * the right of north, so what's in front of you keeps its left and right.
 */
object SkyView {
    /** Stars further below the horizon than this are dropped. */
    private const val BELOW_HORIZON_DEG = -3.0

    fun snapshot(data: SkyData, latitude: Double, longitude: Double, instant: Instant): SkySnapshot {
        val jd = SkyMath.julianDay(instant)
        val byAbbreviation = data.constellations.associateBy { it.abbreviation }
        val stars = data.stars.mapNotNull { star ->
            val h = SkyMath.see(star.j2000, latitude, longitude, jd)
            if (h.altitude < BELOW_HORIZON_DEG) return@mapNotNull null
            val constellation = byAbbreviation[star.constellation]
            SkyObject.StarObject(star, constellation, h)
        }
        val lines = data.lines.map { line -> line.points.map { SkyMath.see(it, latitude, longitude, jd) } }
        val labels = data.constellations.map { SkyLabel(it, SkyMath.see(it.label, latitude, longitude, jd)) }
        val milkyWay = data.milkyWay.mapNotNull { cloud ->
            val h = SkyMath.see(cloud.position, latitude, longitude, jd)
            if (h.altitude < -cloud.radius) null else MilkyWayCloud(h, cloud.radius, cloud.alpha)
        }
        val planets = Planet.entries.map { p ->
            val pos = Planets.position(p, jd)
            SkyObject.PlanetObject(pos, SkyMath.see(pos.j2000, latitude, longitude, jd))
        }
        val zoned = ZonedDateTime.ofInstant(instant, ZoneId.systemDefault())
        val moon = Astro.moon(latitude, longitude, zoned)
        val sun = Astro.sun(latitude, longitude, zoned)
        val nextMoon = SunCalc.moonTimes(instant.toEpochMilli(), latitude, longitude, SunCalc.DAY_MS)
        return SkySnapshot(
            instant, stars, lines, labels, milkyWay, planets,
            SkyObject.MoonObject(Horizontal(moon.azimuth, moon.altitude), moon.illumination, moon.waxing),
            SkyObject.SunObject(Horizontal(sun.azimuth, sun.altitude)),
            Astro.darkness(latitude, longitude, zoned),
            moon,
            nextMoon.rise?.let { ZonedDateTime.ofInstant(Instant.ofEpochMilli(it), zoned.zone) },
            nextMoon.set?.let { ZonedDateTime.ofInstant(Instant.ofEpochMilli(it), zoned.zone) },
            nextMoon.rise?.let { SunCalc.moonPosition(it, latitude, longitude).azimuth },
        )
    }

    /**
     * Where [h] falls on a dome of [radius] centred on (0, 0), screen y pointing down, with
     * [heading] at the top. Points below the horizon land outside the radius.
     */
    fun project(h: Horizontal, heading: Double, radius: Float): Pair<Float, Float> {
        val r = radius * ((90 - h.altitude) / 90).toFloat()
        val a = Math.toRadians(h.azimuth - heading)
        return Pair((r * sin(a)).toFloat(), (-r * cos(a)).toFloat())
    }

    /** The inverse of [project]: the direction under a point of the dome, null outside it. */
    fun unproject(x: Float, y: Float, heading: Double, radius: Float): Horizontal? {
        val r = hypot(x, y)
        if (r > radius) return null
        val az = SkyMath.norm(Math.toDegrees(atan2(x.toDouble(), -y.toDouble())) + heading)
        return Horizontal(az, 90 - 90.0 * r / radius)
    }

    /**
     * The object nearest to ([x], [y]) on the dome within [reach] pixels, favouring bright ones so
     * a tap near Sirius doesn't pick a faint neighbour.
     */
    fun objectAt(snapshot: SkySnapshot, x: Float, y: Float, heading: Double, radius: Float, reach: Float): SkyObject? =
        snapshot.tappable
            .mapNotNull { o ->
                val (ox, oy) = project(o.position, heading, radius)
                val d = hypot(ox - x, oy - y)
                // Each magnitude brighter counts as 15% of the reach closer.
                if (d > reach) null else o to d - reach * 0.15f * (6 - o.magnitude.coerceIn(-2.0, 6.0)).toFloat()
            }
            .minByOrNull { it.second }
            ?.first
}
