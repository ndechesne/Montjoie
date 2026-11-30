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
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val NorthRed = Color(0xFFE53935)

/**
 * A compass card that rotates so the direction under the fixed top pointer is [heading].
 * Labels stay upright for readability. [marker], when set, is a direction (same reference as
 * [heading]) drawn as a line from the centre ending in a dot, e.g. towards a saved spot.
 */
@Composable
fun CompassRose(heading: Float, modifier: Modifier = Modifier, marker: Float? = null) {
    val markerColor = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val faint = MaterialTheme.colorScheme.onSurfaceVariant
    val pointer = MaterialTheme.colorScheme.tertiary
    val face = MaterialTheme.colorScheme.surface
    val measurer = rememberTextMeasurer()
    val cardinalStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
    val numberStyle = TextStyle(fontSize = 11.sp)

    Canvas(modifier = modifier) {
        val margin = 14.dp.toPx()
        val r = min(size.width, size.height) / 2f - margin
        val c = Offset(size.width / 2f, size.height / 2f)

        drawCircle(face, radius = r, center = c)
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
        val tip = c.y - r + 2.dp.toPx()
        val half = 9.dp.toPx()
        drawPath(
            Path().apply {
                moveTo(c.x, tip)
                lineTo(c.x - half, tip - margin)
                lineTo(c.x + half, tip - margin)
                close()
            },
            pointer,
        )
        drawLine(faint, Offset(c.x - 8.dp.toPx(), c.y), Offset(c.x + 8.dp.toPx(), c.y), 1.dp.toPx())
        drawLine(faint, Offset(c.x, c.y - 8.dp.toPx()), Offset(c.x, c.y + 8.dp.toPx()), 1.dp.toPx())
    }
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
