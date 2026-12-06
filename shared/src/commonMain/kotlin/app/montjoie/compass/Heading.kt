package app.montjoie.compass

import app.montjoie.toRadians
import app.montjoie.toDegrees
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Pure heading math, kept free of Android dependencies so it can be unit tested. */
object Heading {
    // Values of android.view.Surface.ROTATION_*.
    const val ROTATION_0 = 0
    const val ROTATION_90 = 1
    const val ROTATION_180 = 2
    const val ROTATION_270 = 3

    /**
     * Heading in degrees (0 = north, clockwise) from a 3x3 row-major rotation matrix as produced by
     * SensorManager.getRotationMatrixFromVector (device frame -> world frame: X east, Y north, Z up).
     *
     * Uses the screen's "up" axis when the phone is held flat and the back-camera axis when it's held
     * upright, whichever has the larger horizontal component. Both project onto the same horizontal
     * direction at the 45° crossover, so the switch is seamless. Returns null if the phone's
     * orientation can't give a direction (shouldn't happen with a valid matrix).
     */
    fun fromRotationMatrix(r: FloatArray, screenRotation: Int): Double? {
        // Column j of R is device axis j expressed in world coordinates.
        val (upEast, upNorth) = when (screenRotation) {
            ROTATION_90 -> r[0] to r[3]     // screen top = device +X
            ROTATION_180 -> -r[1] to -r[4]  // screen top = device -Y
            ROTATION_270 -> -r[0] to -r[3]  // screen top = device -X
            else -> r[1] to r[4]            // screen top = device +Y
        }
        val backEast = -r[2]
        val backNorth = -r[5]

        val useUp = hypot(upEast, upNorth) >= hypot(backEast, backNorth)
        val east = if (useUp) upEast else backEast
        val north = if (useUp) upNorth else backNorth
        if (hypot(east, north) < 1e-6f) return null
        return normalize(toDegrees(atan2(east.toDouble(), north.toDouble())))
    }

    fun normalize(degrees: Double): Double = ((degrees % 360) + 360) % 360
}

/** Exponential smoothing on the unit circle, so 359° -> 1° doesn't swing through 180°. */
class HeadingSmoother(private val alpha: Double = 0.2) {
    private var s = 0.0
    private var c = 0.0
    private var initialized = false

    fun update(degrees: Double): Double {
        val rad = toRadians(degrees)
        if (!initialized) {
            s = sin(rad)
            c = cos(rad)
            initialized = true
        } else {
            s += alpha * (sin(rad) - s)
            c += alpha * (cos(rad) - c)
        }
        return Heading.normalize(toDegrees(atan2(s, c)))
    }
}
