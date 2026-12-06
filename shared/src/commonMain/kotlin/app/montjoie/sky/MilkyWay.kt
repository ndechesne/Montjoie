package app.montjoie.sky

import app.montjoie.toRadians
import app.montjoie.toDegrees
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin

/** A soft cloud of the Milky Way at [position], [radius] degrees across its glow, of strength [alpha]. */
class MilkyWayCloud<P>(val position: P, val radius: Double, val alpha: Float)

/**
 * A drawn model of the Milky Way, not a survey: a band along the galactic equator, wider and
 * brighter towards the centre in Sagittarius, with the bright clouds of Scutum, Cygnus and Carina,
 * darkened by the Great Rift and the Coalsack, and broken up by a fixed noise into clumps and
 * gaps. It's drawn as many overlapping soft clouds, so it has no hard edges.
 */
object MilkyWay {
    /** Spacing of the clouds, and their radius, in degrees: they overlap into a smooth glow. */
    private const val STEP = 1.25
    private const val CLOUD_RADIUS = 1.9
    private const val MAX_B = 35.0
    /** Below this, no cloud. */
    private const val FAINTEST = 0.035

    /** J2000 equatorial to galactic rotation (Hipparcos, ESA 1997, vol. 1 §1.5.3). */
    private val T = arrayOf(
        doubleArrayOf(-0.0548755604, -0.8734370902, -0.4838350155),
        doubleArrayOf(0.4941094279, -0.4448296300, 0.7469822445),
        doubleArrayOf(-0.8676661490, -0.1980763734, 0.4559837762),
    )

    /** J2000 position of galactic longitude [l] and latitude [b], in degrees. */
    fun equatorial(l: Double, b: Double): Equatorial {
        val g = galactic(l, b)
        // The transpose takes galactic back to equatorial.
        val x = T[0][0] * g.e + T[1][0] * g.n + T[2][0] * g.u
        val y = T[0][1] * g.e + T[1][1] * g.n + T[2][1] * g.u
        val z = T[0][2] * g.e + T[1][2] * g.n + T[2][2] * g.u
        return Equatorial(SkyMath.norm(toDegrees(atan2(y, x))), toDegrees(asin(z.coerceIn(-1.0, 1.0))))
    }

    /** Unit vector of galactic [l], [b] (x to the centre, z to the north galactic pole). */
    private fun galactic(l: Double, b: Double): Vec3 {
        val lr = toRadians(l)
        val br = toRadians(b)
        return Vec3(cos(br) * cos(lr), cos(br) * sin(lr), sin(br))
    }

    /** Smooth model brightness at galactic [l], [b] (degrees): about 1 in the brightest clouds. */
    fun brightness(l: Double, b: Double): Double {
        // Along the plane: faint all round, brighter towards the centre and in the star clouds.
        val along = 0.33 + 0.45 * bump(l, 0.0, 35.0) + 0.3 * bump(l, 75.0, 12.0) +
            0.3 * bump(l, 287.0, 18.0) + 0.25 * bump(l, 27.0, 6.0) - 0.1 * bump(l, 180.0, 40.0)
        val width = 4.5 + 3.5 * bump(l, 0.0, 30.0)
        var v = along * gauss(b, width)
        // The bulge: the Sagittarius star clouds, just south of the plane.
        v += 0.7 * bump(l, 2.0, 9.0) * gauss(b + 4, 6.0)
        // Dust: the Great Rift, from Cygnus down to Ophiuchus where it bends north, and the Coalsack.
        val d = delta(l, 0.0)
        val riftCentre = if (d < 60) 1 + (60 - d) * 0.07 else 1.0
        val inRift = smooth(d, -18.0, -8.0) * (1 - smooth(d, 80.0, 90.0))
        val rift = 0.75 * inRift * gauss(b - riftCentre, 2.2)
        val coalsack = 0.7 * bump(l, 301.5, 2.5) * gauss(b + 1, 2.5)
        return v * (1 - rift - coalsack).coerceAtLeast(0.0)
    }

    /** [brightness] broken up by a fixed noise: between about a third and one and a half of it. */
    fun texturedBrightness(l: Double, b: Double): Double =
        brightness(l, b) * (0.3 + 1.3 * fbm(galactic(l, b) * 9.0))

    /** The clouds, computed once: a jittered grid over the band, fainter where it's faint. */
    fun clouds(): List<MilkyWayCloud<Equatorial>> {
        val out = mutableListOf<MilkyWayCloud<Equatorial>>()
        var i = 0
        var b = -MAX_B
        while (b <= MAX_B) {
            // Fewer columns away from the plane's equator, so the clouds stay evenly spread.
            val step = STEP / cos(toRadians(b))
            var l = 0.0
            while (l < 360) {
                val jl = l + (hash(i, 1, 7) - 0.5) * step
                val jb = b + (hash(i, 2, 7) - 0.5) * STEP
                i++
                val v = texturedBrightness(jl, jb)
                if (v > FAINTEST) {
                    out += MilkyWayCloud(equatorial(jl, jb), CLOUD_RADIUS, (0.32 * v).coerceAtMost(0.5).toFloat())
                }
                l += step
            }
            b += STEP
        }
        return out
    }

    /** Fractal value noise in 0..1 (four octaves), seamless on the sphere. */
    private fun fbm(p: Vec3): Double {
        var sum = 0.0
        var amp = 0.5
        var f = 1.0
        repeat(4) {
            sum += amp * noise(p.e * f, p.n * f, p.u * f)
            amp *= 0.5
            f *= 2.0
        }
        return sum / 0.9375
    }

    private fun noise(x: Double, y: Double, z: Double): Double {
        val xi = floor(x).toInt()
        val yi = floor(y).toInt()
        val zi = floor(z).toInt()
        val fx = fade(x - xi)
        val fy = fade(y - yi)
        val fz = fade(z - zi)
        fun h(dx: Int, dy: Int, dz: Int) = hash(xi + dx, yi + dy, zi + dz)
        fun lerp(a: Double, b: Double, t: Double) = a + (b - a) * t
        return lerp(
            lerp(lerp(h(0, 0, 0), h(1, 0, 0), fx), lerp(h(0, 1, 0), h(1, 1, 0), fx), fy),
            lerp(lerp(h(0, 0, 1), h(1, 0, 1), fx), lerp(h(0, 1, 1), h(1, 1, 1), fx), fy),
            fz,
        )
    }

    private fun fade(t: Double) = t * t * (3 - 2 * t)

    /** A fixed pseudo-random value in 0..1 for an integer point. */
    private fun hash(x: Int, y: Int, z: Int): Double {
        var h = x * 374761393 + y * 668265263 + z * 1274126177
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xffff) / 65535.0
    }

    /** Signed difference [l] − [centre] in degrees, in −180..180. */
    private fun delta(l: Double, centre: Double) = ((l - centre) % 360 + 540) % 360 - 180

    private fun gauss(x: Double, sigma: Double) = exp(-0.5 * (x / sigma) * (x / sigma))
    private fun bump(l: Double, centre: Double, sigma: Double) = gauss(delta(l, centre), sigma)
    private fun smooth(x: Double, from: Double, to: Double) = ((x - from) / (to - from)).coerceIn(0.0, 1.0)
}
