package app.montjoie.sky

import app.montjoie.toRadians
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log2
import kotlin.math.sin

/**
 * How the sky map and the pointing view are laid out, free of any UI toolkit so each platform
 * only has to draw: the dome's zoom and turn, how much detail each zoom shows, which labels fit,
 * and how stars look.
 */

/** A point or offset, on screen (pixels, y down) or on the unit dome. */
data class Vec2(val x: Float, val y: Float) {
    operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
    operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
    operator fun times(k: Float) = Vec2(x * k, y * k)
    operator fun div(k: Float) = Vec2(x / k, y / k)
    val length: Float get() = hypot(x, y)

    companion object {
        val ZERO = Vec2(0f, 0f)
    }
}

/**
 * The dome map's view: [zoom] (1 shows the whole sky) and the point of the north-up unit dome
 * shown in the middle, [centre]. Keeping the centre in sky coordinates means the patch you
 * zoomed on stays put as you turn. Screen positions are offsets from the middle of the view, for
 * a dome of [radius] pixels with [heading] at the top.
 */
data class DomeView(val zoom: Float = 1f, val centre: Vec2 = Vec2.ZERO) {
    /** Where the unit-dome point [u] appears on screen. */
    fun toScreen(u: Vec2, heading: Double, radius: Float): Vec2 = turn(u - centre, heading) * (zoom * radius)

    /** The unit-dome point under the screen offset [offset]. */
    fun toDome(offset: Vec2, heading: Double, radius: Float): Vec2 = centre + turnBack(offset, heading) / (zoom * radius)

    /**
     * The view after a pinch around [centroid] that moved by [pan] and zoomed by [factor]: the
     * point of the sky under the fingers stays under them.
     */
    fun pinched(centroid: Vec2, pan: Vec2, factor: Float, heading: Double, radius: Float): DomeView {
        val under = toDome(centroid, heading, radius)
        val newZoom = (zoom * factor).coerceIn(1f, MAX_ZOOM)
        val centre = under - turnBack(centroid + pan, heading) / (newZoom * radius)
        return DomeView(newZoom, clamp(centre, newZoom))
    }

    /** Of [radius] pixels, how far a tap may land from an object and still pick it, in dome units. */
    fun reach(pixels: Float, radius: Float): Float = pixels / (zoom * radius)

    companion object {
        const val MAX_ZOOM = 6f

        /** [h] on the north-up unit dome: zenith in the middle, horizon on the unit circle. */
        fun unit(h: Horizontal): Vec2 = SkyView.project(h, 0.0, 1f).let { (x, y) -> Vec2(x, y) }

        /** Turns the north-up dome so [heading] is at the top. */
        fun turn(v: Vec2, heading: Double): Vec2 {
            val c = cos(toRadians(heading)).toFloat()
            val s = sin(toRadians(heading)).toFloat()
            return Vec2(v.x * c + v.y * s, v.y * c - v.x * s)
        }

        /** The inverse of [turn]. */
        fun turnBack(v: Vec2, heading: Double): Vec2 {
            val c = cos(toRadians(heading)).toFloat()
            val s = sin(toRadians(heading)).toFloat()
            return Vec2(v.x * c - v.y * s, v.y * c + v.x * s)
        }

        /** Keeps the view on the dome: the further in, the further the centre may move from the zenith. */
        fun clamp(centre: Vec2, zoom: Float): Vec2 {
            val limit = 1f - 1f / zoom
            val d = centre.length
            return if (d <= limit) centre else centre * (limit / d)
        }
    }
}

/**
 * How much to show at a zoom level: stars down to [faintest], names for stars down to
 * [namedUpTo], constellations of [maxRank] and below (1 the major ones), and dots [sizeBoost]
 * times their base size.
 */
data class SkyDetail(val faintest: Double, val namedUpTo: Double, val maxRank: Int, val sizeBoost: Float) {
    companion object {
        /** Stars fainter than this are left out at first: a typical rural sky, and a readable map. */
        const val FAINTEST_MAGNITUDE = 5.0

        /** Each doubling of the zoom shows half a magnitude fainter, down to 6, and more names. */
        private fun at(steps: Float, maxRank: Int, sizeBoost: Float) = SkyDetail(
            faintest = (FAINTEST_MAGNITUDE + 0.5 * steps).coerceAtMost(6.0),
            namedUpTo = 1.6 + 1.3 * steps,
            maxRank = maxRank,
            sizeBoost = sizeBoost,
        )

        /** On the dome map, at [zoom]. */
        fun forDome(zoom: Float): SkyDetail {
            val steps = log2(zoom)
            return at(steps, if (zoom < 1.8f) 1 else if (zoom < 3f) 2 else 3, 1f + 0.2f * steps)
        }

        /** In the pointing view, for a field of view of [fov] degrees across. */
        fun forPointing(fov: Float): SkyDetail {
            val steps = log2(Pointing.DEFAULT_FOV / fov).coerceAtLeast(0f)
            return at(steps, if (fov > 70f) 1 else if (fov > 35f) 2 else 3, 1.3f + 0.2f * steps)
        }
    }
}

/**
 * Labels placed by priority: each one claims its box, and one that would overlap a box already
 * claimed is left out.
 */
class LabelSpace {
    private val taken = mutableListOf<FloatArray>()

    /**
     * Claims the box at [left], [top] of [width] × [height], with [margin] around it; false, and
     * nothing claimed, when it overlaps a box claimed before.
     */
    fun claim(left: Float, top: Float, width: Float, height: Float, margin: Float = 2f): Boolean {
        val box = floatArrayOf(left - margin, top - margin, left + width + margin, top + height + margin)
        if (taken.any { it[2] > box[0] && box[2] > it[0] && it[3] > box[1] && box[3] > it[1] }) return false
        taken += box
        return true
    }
}

/** How objects look on the map, as 0xAARRGGBB colours and sizes in dp. */
object SkyStyle {
    /** Dot radius in dp for a [magnitude]: Sirius about 4.5 dp, the faintest stars shown 0.7 dp. */
    fun starRadius(magnitude: Double): Float = (0.6 * (6.2 - magnitude)).coerceIn(0.7, 4.5).toFloat()

    /** Star colour from its B–V index: blue-white for hot stars, orange to red for cool ones. */
    fun starColor(bv: Double?): Long = when {
        bv == null -> 0xFFFFFFFF
        bv < 0.0 -> 0xFFCCDAFF
        bv < 0.3 -> 0xFFF4F6FF
        bv < 0.8 -> 0xFFFFF8EC
        bv < 1.3 -> 0xFFFFE8C8
        else -> 0xFFFFD2A8
    }

    fun planetColor(planet: Planet): Long = when (planet) {
        Planet.MERCURY -> 0xFFD8D0C0
        Planet.VENUS -> 0xFFFFF6D8
        Planet.MARS -> 0xFFFF8A65
        Planet.JUPITER -> 0xFFFFE0B2
        Planet.SATURN -> 0xFFFFE082
    }
}
