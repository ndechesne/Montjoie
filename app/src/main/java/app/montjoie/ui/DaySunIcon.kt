package app.montjoie.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** A sun, for the button that goes back to day mode. */
val DaySunIcon: ImageVector by lazy {
    ImageVector.Builder("DaySun", 24.dp, 24.dp, 24f, 24f)
        .addPath(
            pathData = addPathNodes("M7.5,12a4.5,4.5 0 1,0 9,0a4.5,4.5 0 1,0 -9,0z"),
            fill = SolidColor(Color.Black),
        )
        .addPath(
            pathData = addPathNodes(
                "M12,1.5v2.5M12,20v2.5M1.5,12h2.5M20,12h2.5" +
                    "M4.6,4.6l1.8,1.8M17.6,17.6l1.8,1.8M4.6,19.4l1.8,-1.8M17.6,6.4l1.8,-1.8"
            ),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
        )
        .build()
}
