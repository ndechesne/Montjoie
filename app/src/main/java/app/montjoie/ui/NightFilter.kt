package app.montjoie.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas

/**
 * Night mode's red filter: everything drawn inside becomes dim red, from its brightness, so
 * every colour (sun icons, summit marks, blue stars) keeps its contrast without hurting night
 * vision.
 */
private val RedPaint = Paint().apply {
    colorFilter = ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0.24f, 0.47f, 0.09f, 0f, 0f,
                0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        )
    )
}

fun Modifier.nightFilter(enabled: Boolean): Modifier =
    if (!enabled) this else drawWithContent {
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, size.width, size.height), RedPaint)
            drawContent()
            canvas.restore()
        }
    }
