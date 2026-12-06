package app.montjoie.sky

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * One brightness level of the Milky Way: [points] on the sky, and [quads], four indices into
 * [points] per piece, in the same turning order so that filling them all at once gives their union.
 */
class MilkyWayLevel<P>(val points: List<P>, val quads: IntArray)

/**
 * A drawn model of the Milky Way, not a survey: a band along the galactic equator, wider and
 * brighter towards the centre in Sagittarius, with the bright clouds of Scutum, Cygnus and Carina,
 * and darkened by the Great Rift and the Coalsack. Its brightness is cut into [LEVELS] contours,
 * each drawn as a faint layer, so the layers add up where the band is bright.
 */
object MilkyWay {
    /** Brightness thresholds of the levels, faintest first. */
    val LEVELS = doubleArrayOf(0.07, 0.11, 0.16, 0.22, 0.3, 0.4, 0.52, 0.66, 0.82)
    private const val STEP_L = 2.0
    private const val STEP_B = 0.25
    private const val MAX_B = 40.0

    /** J2000 equatorial to galactic rotation (Hipparcos, ESA 1997, vol. 1 §1.5.3). */
    private val T = arrayOf(
        doubleArrayOf(-0.0548755604, -0.8734370902, -0.4838350155),
        doubleArrayOf(0.4941094279, -0.4448296300, 0.7469822445),
        doubleArrayOf(-0.8676661490, -0.1980763734, 0.4559837762),
    )

    /** J2000 position of galactic longitude [l] and latitude [b], in degrees. */
    fun equatorial(l: Double, b: Double): Equatorial {
        val lr = Math.toRadians(l)
        val br = Math.toRadians(b)
        val g = doubleArrayOf(cos(br) * cos(lr), cos(br) * sin(lr), sin(br))
        // The transpose takes galactic back to equatorial.
        val x = T[0][0] * g[0] + T[1][0] * g[1] + T[2][0] * g[2]
        val y = T[0][1] * g[0] + T[1][1] * g[1] + T[2][1] * g[2]
        val z = T[0][2] * g[0] + T[1][2] * g[1] + T[2][2] * g[2]
        return Equatorial(SkyMath.norm(Math.toDegrees(atan2(y, x))), Math.toDegrees(asin(z.coerceIn(-1.0, 1.0))))
    }

    /** Model brightness at galactic [l], [b] (degrees): about 1 in the brightest clouds. */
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

    /** The levels, computed once: columns of galactic longitude, joined where they overlap. */
    fun levels(): List<MilkyWayLevel<Equatorial>> {
        val columns = (0 until (360 / STEP_L).toInt()).map { it * STEP_L }
        val bs = generateSequence(-MAX_B) { it + STEP_B }.takeWhile { it <= MAX_B }.toList()
        val profiles = columns.map { l -> bs.map { b -> brightness(l, b) } }
        return LEVELS.map { threshold ->
            val points = mutableListOf<Equatorial>()
            // Per column, the latitude ranges above the threshold, as indices of their two ends.
            val ranges = columns.mapIndexed { i, l ->
                spans(bs, profiles[i], threshold).map { (lo, hi) ->
                    points += equatorial(l, lo)
                    points += equatorial(l, hi)
                    Triple(lo, hi, points.size - 2)
                }
            }
            val quads = mutableListOf<Int>()
            for (i in columns.indices) {
                val next = ranges[(i + 1) % columns.size]
                for ((alo, ahi, a) in ranges[i]) for ((blo, bhi, b) in next) {
                    if (alo < bhi && blo < ahi) quads += listOf(a, a + 1, b + 1, b)
                }
            }
            MilkyWayLevel(points, quads.toIntArray())
        }
    }

    /** Latitude ranges where [values] (sampled at [bs]) exceed [threshold], ends interpolated. */
    private fun spans(bs: List<Double>, values: List<Double>, threshold: Double): List<Pair<Double, Double>> {
        val out = mutableListOf<Pair<Double, Double>>()
        var start: Double? = null
        for (i in bs.indices) {
            val above = values[i] > threshold
            val wasAbove = i > 0 && values[i - 1] > threshold
            if (above && !wasAbove) start = if (i == 0) bs[0] else cross(bs, values, i - 1, threshold)
            if (!above && wasAbove) out += start!! to cross(bs, values, i - 1, threshold)
        }
        if (values.last() > threshold) out += start!! to bs.last()
        return out
    }

    private fun cross(bs: List<Double>, v: List<Double>, i: Int, t: Double) =
        bs[i] + (bs[i + 1] - bs[i]) * (t - v[i]) / (v[i + 1] - v[i])

    /** Signed difference [l] − [centre] in degrees, in −180..180. */
    private fun delta(l: Double, centre: Double) = ((l - centre) % 360 + 540) % 360 - 180

    private fun gauss(x: Double, sigma: Double) = exp(-0.5 * (x / sigma) * (x / sigma))
    private fun bump(l: Double, centre: Double, sigma: Double) = gauss(delta(l, centre), sigma)
    private fun smooth(x: Double, from: Double, to: Double) = ((x - from) / (to - from)).coerceIn(0.0, 1.0)
}
