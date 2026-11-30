package app.montjoie.compass

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class HeadingTest {
    /** Row-major matrix from device-axis columns (each in world ENU coordinates). */
    private fun matrix(x: FloatArray, y: FloatArray, z: FloatArray) = floatArrayOf(
        x[0], y[0], z[0],
        x[1], y[1], z[1],
        x[2], y[2], z[2],
    )

    /** Phone flat, screen up, top of phone pointing at [heading] degrees. */
    private fun flat(heading: Double): FloatArray {
        val a = Math.toRadians(heading)
        val top = floatArrayOf(sin(a).toFloat(), cos(a).toFloat(), 0f)
        val right = floatArrayOf(cos(a).toFloat(), -sin(a).toFloat(), 0f)
        return matrix(right, top, floatArrayOf(0f, 0f, 1f))
    }

    /** Phone upright in portrait, back camera facing [heading] degrees. */
    private fun upright(heading: Double): FloatArray {
        val a = Math.toRadians(heading)
        val back = floatArrayOf(sin(a).toFloat(), cos(a).toFloat(), 0f)
        val screenOut = floatArrayOf(-back[0], -back[1], 0f)
        val right = floatArrayOf(cos(a).toFloat(), -sin(a).toFloat(), 0f)
        return matrix(right, floatArrayOf(0f, 0f, 1f), screenOut)
    }

    @Test
    fun flatPhone() {
        for (h in listOf(0.0, 45.0, 90.0, 180.0, 271.0, 359.0)) {
            assertEquals(h, Heading.fromRotationMatrix(flat(h), Heading.ROTATION_0)!!, 0.01)
        }
    }

    @Test
    fun uprightPhoneUsesBackCamera() {
        for (h in listOf(0.0, 90.0, 200.0)) {
            assertEquals(h, Heading.fromRotationMatrix(upright(h), Heading.ROTATION_0)!!, 0.01)
        }
    }

    @Test
    fun landscapeUsesScreenTop() {
        // Flat phone, device top facing north, but the screen is rotated 90° (device right side is "up").
        assertEquals(90.0, Heading.fromRotationMatrix(flat(0.0), Heading.ROTATION_90)!!, 0.01)
        assertEquals(270.0, Heading.fromRotationMatrix(flat(0.0), Heading.ROTATION_270)!!, 0.01)
        assertEquals(180.0, Heading.fromRotationMatrix(flat(0.0), Heading.ROTATION_180)!!, 0.01)
    }

    @Test
    fun smootherWrapsAroundNorth() {
        val s = HeadingSmoother(alpha = 0.5)
        s.update(350.0)
        val v = s.update(10.0)
        // Midway between 350 and 10 is 0, not 180.
        assertEquals(0.0, if (v > 180) v - 360 else v, 0.01)
    }
}
