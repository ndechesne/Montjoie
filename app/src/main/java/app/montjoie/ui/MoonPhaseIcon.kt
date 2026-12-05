package app.montjoie.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min

/**
 * Draws the moon as currently lit.
 * In the northern hemisphere a waxing moon is lit on the right; it's mirrored in the southern one.
 */
@Composable
fun MoonPhaseIcon(
    illumination: Double,
    waxing: Boolean,
    southernHemisphere: Boolean,
    modifier: Modifier = Modifier,
) {
    val darkColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val outline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    val litColor = Color(0xFFF4EBC8)
    val litOnRight = waxing != southernHemisphere

    Canvas(modifier = modifier) {
        val r = min(size.width, size.height) / 2f
        drawMoonPhase(Offset(size.width / 2f, size.height / 2f), r, illumination, litOnRight, darkColor, litColor, outline)
    }
}

/** The moon at [c], radius [r], lit as [illumination] says, on the right side or the left. */
fun DrawScope.drawMoonPhase(
    c: Offset,
    r: Float,
    illumination: Double,
    litOnRight: Boolean,
    darkColor: Color,
    litColor: Color,
    outline: Color,
) {
    drawCircle(darkColor, radius = r, center = c)
    val k = illumination.coerceIn(0.0, 1.0).toFloat()
    // Terminator is a half-ellipse; e > 0 bulges toward the lit side (crescent), e < 0 away (gibbous).
    val e = r * (1f - 2f * k)
    val lit = Path().apply {
        moveTo(c.x, c.y - r)
        arcTo(Rect(c, r), startAngleDegrees = -90f, sweepAngleDegrees = 180f, forceMoveTo = false)
        if (abs(e) < 0.5f) {
            lineTo(c.x, c.y - r)
        } else {
            val oval = Rect(c.x - abs(e), c.y - r, c.x + abs(e), c.y + r)
            arcTo(oval, startAngleDegrees = 90f, sweepAngleDegrees = if (e > 0) -180f else 180f, forceMoveTo = false)
        }
        close()
    }
    scale(scaleX = if (litOnRight) 1f else -1f, scaleY = 1f, pivot = c) {
        drawPath(lit, litColor)
    }
    drawCircle(outline, radius = r, center = c, style = Stroke(width = 1.dp.toPx()))
}
