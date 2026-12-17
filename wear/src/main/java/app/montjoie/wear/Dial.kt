package app.montjoie.wear

import androidx.compose.foundation.Canvas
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
private val Ink = Color(0xFFEEEEEE)
private val Faint = Color(0xFF9E9E9E)
private val Pointer = Color(0xFFFFB86E)
val SummitColor = Color(0xFFC9A48F)
val AheadColor = Color(0xFFA1D39A)
const val SUMMIT = "▲"

/**
 * A compass card that rotates so the direction under the fixed pointer at the top is [heading]
 * (true north based, like the summits' bearings). The summits stand on the outside of the ring
 * like a horizon: the higher one looks, the bigger its triangle. [ahead], the summit in front,
 * is highlighted. Everything is sized from the screen, so it fits any round watch.
 */
@Composable
fun Dial(heading: Float, summits: List<SeenPeak>, ahead: SeenPeak?, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val cardinalStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold)
    val numberStyle = TextStyle(fontSize = 10.sp, color = Faint)

    Canvas(modifier = modifier) {
        val h = min(size.width, size.height) / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        val ring = h * RING

        val shown = (summits + listOfNotNull(ahead)).distinct()
        if (shown.isNotEmpty()) {
            val low = shown.minOf { it.elevationDeg }
            val span = (shown.maxOf { it.elevationDeg } - low).coerceAtLeast(0.1)
            for (s in shown) {
                var t = ((s.elevationDeg - low) / span).toFloat()
                if (s == ahead) t = t.coerceAtLeast(0.7f) // big enough to see the highlight
                summitMark(
                    c, ring, s.bearingDeg.toFloat() - heading,
                    height = h * (0.05f + 0.05f * t), halfBase = h * (0.025f + 0.02f * t),
                    color = if (s == ahead) AheadColor else SummitColor,
                )
            }
        }
        drawCircle(Faint, radius = ring, center = c, style = Stroke(width = 1.5.dp.toPx()))

        // Ticks every 5°, longer every 10° and 30°.
        for (deg in 0 until 360 step 5) {
            val len = h * when {
                deg % 30 == 0 -> 0.07f
                deg % 10 == 0 -> 0.045f
                else -> 0.025f
            }
            drawLine(
                color = if (deg == 0) NorthRed else if (deg % 30 == 0) Ink else Faint,
                start = polar(c, ring, deg - heading),
                end = polar(c, ring - len, deg - heading),
                strokeWidth = (if (deg % 30 == 0) 2 else 1).dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        for (deg in 0 until 360 step 90) {
            // Localized: W is "O" in French.
            centeredText(measurer, Format.compass(deg.toDouble()), polar(c, h * 0.70f, deg - heading), cardinalStyle.copy(color = if (deg == 0) NorthRed else Ink))
        }
        for (deg in 30 until 360 step 30) {
            if (deg % 90 != 0) centeredText(measurer, deg.toString(), polar(c, h * 0.72f, deg - heading), numberStyle)
        }

        // Fixed pointer (lubber line) at the top.
        drawLine(Pointer, polar(c, h * 0.78f, 0f), polar(c, ring, 0f), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
    }
}

/** Radius of the ring, as a fraction of the dial's: the summits stand outside it. */
private const val RING = 0.88f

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

/** Point at [radius] from [c], at [degrees] clockwise from screen-up. */
private fun polar(c: Offset, radius: Float, degrees: Float): Offset {
    val a = Math.toRadians(degrees.toDouble())
    return Offset(c.x + (sin(a) * radius).toFloat(), c.y - (cos(a) * radius).toFloat())
}

private fun DrawScope.centeredText(measurer: TextMeasurer, text: String, at: Offset, style: TextStyle) {
    val layout = measurer.measure(text, style)
    drawText(layout, topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f))
}
