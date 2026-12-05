package app.montjoie.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.montjoie.format.Format
import app.montjoie.nav.SeenPeak
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val NorthRed = Color(0xFFE53935)
val SunColor = Color(0xFFFFB300)
const val RISE = "↑"
const val SET = "↓"
val MoonColor = Color(0xFF90A4AE)
val SummitColor = Color(0xFF8D6E63)
const val SUMMIT = "▲"

/**
 * Sun and moon on the rose, as north-based directions (same reference as the heading):
 * a disc where each one is now (null when below the horizon), and ↑ / ↓ arrows where it rises
 * and sets today (null when it doesn't).
 */
data class RoseSky(
    val sunNow: Float?,
    val sunRise: Float?,
    val sunSet: Float?,
    val moonNow: Float?,
    val moonRise: Float?,
    val moonSet: Float?,
) {
    val isEmpty get() = listOf(sunNow, sunRise, sunSet, moonNow, moonRise, moonSet).all { it == null }
}

/**
 * A compass card that rotates so the direction under the fixed top pointer is [heading].
 * Labels stay upright for readability. [marker], when set, is a direction (same reference as
 * [heading]) drawn as a line from the centre ending in a dot, e.g. towards a saved spot.
 * [summits] stand on the outside of the ring like a horizon; the higher a summit looks, the
 * bigger its triangle. [facing], the summit ahead, is highlighted. [summitBand] keeps room for
 * them outside the ring (with the pointer above), whether or not there are any to draw.
 */
@Composable
fun CompassRose(
    heading: Float,
    modifier: Modifier = Modifier,
    marker: Float? = null,
    sky: RoseSky? = null,
    summits: List<SeenPeak> = emptyList(),
    facing: SeenPeak? = null,
    summitBand: Boolean = summits.isNotEmpty(),
) {
    val markerColor = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val faint = MaterialTheme.colorScheme.onSurfaceVariant
    val pointer = MaterialTheme.colorScheme.tertiary
    val face = MaterialTheme.colorScheme.surface
    val measurer = rememberTextMeasurer()
    val cardinalStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
    val numberStyle = TextStyle(fontSize = 11.sp)

    Canvas(modifier = modifier) {
        // Room outside the ring for the summits, and above them for the pointer.
        val margin = (if (summitBand) 28 else 14).dp.toPx()
        val r = min(size.width, size.height) / 2f - margin
        val c = Offset(size.width / 2f, size.height / 2f)

        drawCircle(face, radius = r, center = c)
        val shown = (summits + listOfNotNull(facing)).distinct()
        if (shown.isNotEmpty()) {
            val low = shown.minOf { it.elevationDeg }
            val span = (shown.maxOf { it.elevationDeg } - low).coerceAtLeast(0.1)
            for (s in shown) {
                var t = ((s.elevationDeg - low) / span).toFloat()
                if (s == facing) t = t.coerceAtLeast(0.7f) // big enough to see the highlight
                val color = if (s == facing) markerColor else SummitColor
                summitMark(c, r, s.bearingDeg.toFloat() - heading, (6 + 7 * t).dp.toPx(), (3.5f + 3 * t).dp.toPx(), color)
            }
        }
        drawCircle(faint, radius = r, center = c, style = Stroke(width = 1.5.dp.toPx()))

        // Ticks every 5°, longer every 10° and 30°.
        for (deg in 0 until 360 step 5) {
            val len = when {
                deg % 30 == 0 -> 14.dp.toPx()
                deg % 10 == 0 -> 9.dp.toPx()
                else -> 5.dp.toPx()
            }
            val color = if (deg == 0) NorthRed else if (deg % 30 == 0) ink else faint
            val width = if (deg % 30 == 0) 2.dp.toPx() else 1.dp.toPx()
            drawLine(
                color = color,
                start = polar(c, r, deg - heading),
                end = polar(c, r - len, deg - heading),
                strokeWidth = width,
                cap = StrokeCap.Round,
            )
        }

        for (deg in 0 until 360 step 90) {
            val label = Format.compass(deg.toDouble()) // localized: W is "O" in French
            centeredText(
                measurer, label, polar(c, r - 32.dp.toPx(), deg - heading),
                cardinalStyle.copy(color = if (deg == 0) NorthRed else ink),
            )
        }
        for (deg in 30 until 360 step 30) {
            if (deg % 90 == 0) continue
            centeredText(measurer, deg.toString(), polar(c, r - 28.dp.toPx(), deg - heading), numberStyle.copy(color = faint))
        }

        // Sun and moon live in the inner band, inside the numbers, clear of the ring.
        if (sky != null) {
            val arrows = r - 56.dp.toPx()
            val disc = r - 74.dp.toPx()
            fun event(deg: Float?, up: Boolean, color: Color) {
                if (deg != null) uprightArrow(polar(c, arrows, deg - heading), up, color)
            }
            event(sky.moonRise, true, MoonColor)
            event(sky.moonSet, false, MoonColor)
            event(sky.sunRise, true, SunColor)
            event(sky.sunSet, false, SunColor)
            sky.moonNow?.let {
                val at = polar(c, disc, it - heading)
                drawCircle(face, radius = 9.dp.toPx(), center = at)
                drawCircle(MoonColor, radius = 7.dp.toPx(), center = at)
            }
            sky.sunNow?.let {
                val at = polar(c, disc, it - heading)
                for (ray in 0 until 360 step 45) {
                    drawLine(
                        SunColor, polar(at, 9.dp.toPx(), ray.toFloat()), polar(at, 12.dp.toPx(), ray.toFloat()),
                        strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round,
                    )
                }
                drawCircle(face, radius = 8.dp.toPx(), center = at)
                drawCircle(SunColor, radius = 6.5.dp.toPx(), center = at)
            }
        }

        if (marker != null) {
            drawLine(
                markerColor.copy(alpha = 0.7f), c, polar(c, r - 6.dp.toPx(), marker - heading),
                strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round,
            )
            val dot = polar(c, r, marker - heading)
            drawCircle(face, radius = 8.dp.toPx(), center = dot)
            drawCircle(markerColor, radius = 6.dp.toPx(), center = dot)
        }

        // Fixed pointer (lubber line) above the card, and a small centre mark.
        // With summits, it sits above the summit ahead instead of covering it.
        val tip = c.y - r + (if (margin > 20.dp.toPx()) -14 else 2).dp.toPx()
        val half = 9.dp.toPx()
        drawPath(
            Path().apply {
                moveTo(c.x, tip)
                lineTo(c.x - half, tip - 14.dp.toPx())
                lineTo(c.x + half, tip - 14.dp.toPx())
                close()
            },
            pointer,
        )
        drawLine(faint, Offset(c.x - 8.dp.toPx(), c.y), Offset(c.x + 8.dp.toPx(), c.y), 1.dp.toPx())
        drawLine(faint, Offset(c.x, c.y - 8.dp.toPx()), Offset(c.x, c.y + 8.dp.toPx()), 1.dp.toPx())
    }
}

/** A triangle standing on the outside of the ring at [degrees]. */
private fun DrawScope.summitMark(c: Offset, r: Float, degrees: Float, height: Float, halfBase: Float, color: Color) {
    val a = Math.toRadians(degrees.toDouble())
    // Unit vectors pointing outward and along the ring.
    val out = Offset(sin(a).toFloat(), -cos(a).toFloat())
    val along = Offset(-out.y, out.x)
    val base = c + out * r
    drawPath(
        Path().apply {
            moveTo((base + along * halfBase).x, (base + along * halfBase).y)
            lineTo((base + out * height).x, (base + out * height).y)
            lineTo((base - along * halfBase).x, (base - along * halfBase).y)
            close()
        },
        color,
    )
}

/** A bold vertical arrow centred on [at], pointing up (rise) or down (set) on screen. */
private fun DrawScope.uprightArrow(at: Offset, up: Boolean, color: Color) {
    val half = 9.dp.toPx()
    val dir = if (up) -1f else 1f
    val tip = Offset(at.x, at.y + dir * half)
    val headBase = at.y + dir * (half - 8.dp.toPx())
    drawLine(color, Offset(at.x, at.y - dir * half), Offset(at.x, headBase), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
    drawPath(
        Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(at.x - 6.dp.toPx(), headBase)
            lineTo(at.x + 6.dp.toPx(), headBase)
            close()
        },
        color,
    )
}

/** Point at [radius] from [c], at [degrees] clockwise from screen-up. */
private fun polar(c: Offset, radius: Float, degrees: Float): Offset {
    val a = Math.toRadians(degrees.toDouble())
    return Offset(c.x + (sin(a) * radius).toFloat(), c.y - (cos(a) * radius).toFloat())
}

private fun DrawScope.centeredText(measurer: TextMeasurer, text: String, at: Offset, style: TextStyle) {
    val layout = measurer.measure(text, style)
    drawText(layout, topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f))
}
