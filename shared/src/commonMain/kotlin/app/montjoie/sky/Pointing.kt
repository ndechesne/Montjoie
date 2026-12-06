package app.montjoie.sky

import kotlin.math.roundToLong
import app.montjoie.toRadians
import app.montjoie.toDegrees
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** A direction or axis in east-north-up coordinates (true north). */
data class Vec3(val e: Double, val n: Double, val u: Double) {
    operator fun plus(o: Vec3) = Vec3(e + o.e, n + o.n, u + o.u)
    operator fun minus(o: Vec3) = Vec3(e - o.e, n - o.n, u - o.u)
    operator fun times(k: Double) = Vec3(e * k, n * k, u * k)
    infix fun dot(o: Vec3) = e * o.e + n * o.n + u * o.u
    fun normalized(): Vec3 = sqrt(this dot this).let { if (it == 0.0) this else this * (1 / it) }
}

/**
 * Where the phone's back camera looks, and how the screen is turned around that axis: [right] and
 * [up] are the screen's x and y axes, [forward] points out of the back of the phone.
 */
data class Camera(val forward: Vec3, val right: Vec3, val up: Vec3) {
    /** The direction the camera points at. */
    val aim: Horizontal
        get() = Horizontal(SkyMath.norm(toDegrees(atan2(forward.e, forward.n))), toDegrees(asin(forward.u.coerceIn(-1.0, 1.0))))

    /**
     * How far to turn text clockwise on screen, in degrees, to keep it level with the horizon:
     * 0 with the phone upright, 90 when it's turned on its side with its top to the left (and the
     * screen doesn't rotate). Null when aiming within ~80° of the zenith, where it means little.
     */
    val roll: Double?
        get() = if (hypot(right.u, up.u) < 0.17) null else toDegrees(atan2(right.u, up.u))
}

/** The pointing view: a perspective (gnomonic) projection of the sky behind the phone. */
object Pointing {
    /** Field of view across the screen's width, in degrees: default and pinch limits. */
    const val DEFAULT_FOV = 60f
    const val MIN_FOV = 15f
    const val MAX_FOV = 100f

    /** Raised to upright (the camera at the horizon or above), the night sky becomes the pointing view. */
    private const val ENTER_DEG = 0.0

    /** It goes back to the map only once nearly flat, so looking just under the horizon keeps it. */
    private const val LEAVE_DEG = -60.0

    /** Within this angle of the aim, an object is named (scaled with the field of view). */
    fun targetReach(fov: Float) = fov / 15.0

    /** Whether to show the pointing view with the camera at [altitude], [wasPointing] before. */
    fun pointing(altitude: Double, wasPointing: Boolean): Boolean = when {
        altitude > ENTER_DEG -> true
        altitude < LEAVE_DEG -> false
        else -> wasPointing
    }

    /**
     * Quarter turns clockwise (0..3) that keep the controls upright for a camera [roll], from the
     * [current] ones: they turn only once well past half-way, so they don't flicker around 45°.
     */
    fun quarterTurns(roll: Double, current: Int): Int {
        val off = SkyMath.norm(roll - current * 90.0).let { if (it > 180) it - 360 else it }
        return if (kotlin.math.abs(off) > 60) (roll / 90).roundToLong().toInt().mod(4) else current
    }

    /**
     * The camera from Android's rotation matrix [r] (device to east-north-up, already remapped to
     * the screen's rotation), turned from magnetic to true north by [declination] degrees east.
     */
    fun camera(r: FloatArray, declination: Double): Camera {
        val d = toRadians(declination)
        fun toTrue(v: Vec3) = Vec3(v.e * cos(d) + v.n * sin(d), v.n * cos(d) - v.e * sin(d), v.u)
        // Columns of r are the device axes in world coordinates; straighten them up, as smoothing
        // the matrix bends them a little.
        val x = Vec3(r[0].toDouble(), r[3].toDouble(), r[6].toDouble())
        val y = Vec3(r[1].toDouble(), r[4].toDouble(), r[7].toDouble())
        val up = y.normalized()
        val right = (x - up * (x dot up)).normalized()
        val forward = Vec3(
            up.n * right.u - up.u * right.n,
            up.u * right.e - up.e * right.u,
            up.e * right.n - up.n * right.e,
        ) // up × right = −z, out of the back of the phone
        return Camera(toTrue(forward), toTrue(right), toTrue(up))
    }

    fun direction(h: Horizontal): Vec3 {
        val alt = toRadians(h.altitude)
        val az = toRadians(h.azimuth)
        return Vec3(cos(alt) * sin(az), cos(alt) * cos(az), sin(alt))
    }

    /**
     * Where [h] appears on screen, relative to its centre with y pointing down, for a [focal]
     * length in pixels; null when it's behind or too far to the side of the camera.
     */
    fun project(h: Horizontal, camera: Camera, focal: Float): Pair<Float, Float>? {
        val v = direction(h)
        val depth = v dot camera.forward
        if (depth < 0.2) return null
        return Pair((focal * (v dot camera.right) / depth).toFloat(), (-focal * (v dot camera.up) / depth).toFloat())
    }

    /** Angle in degrees between [h] and the camera's aim. */
    fun offAxis(h: Horizontal, camera: Camera): Double =
        toDegrees(kotlin.math.acos((direction(h) dot camera.forward).coerceIn(-1.0, 1.0)))

    /**
     * What the camera points at: the object nearest the aim within [reachDeg], favouring bright
     * ones as for taps on the dome.
     */
    fun target(snapshot: SkySnapshot, camera: Camera, reachDeg: Double): SkyObject? =
        snapshot.tappable
            .mapNotNull { o ->
                val off = offAxis(o.position, camera)
                if (off > reachDeg) null else o to off - reachDeg * 0.15 * (6 - o.magnitude.coerceIn(-2.0, 6.0))
            }
            .minByOrNull { it.second }
            ?.first
}
