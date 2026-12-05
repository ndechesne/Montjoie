package app.montjoie.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * A crescent moon with a twinkling star, for the night sky button. The crescent is Material's
 * "bedtime" icon (Apache 2.0); the star is ours.
 */
val NightSkyIcon: ImageVector by lazy {
    ImageVector.Builder("NightSky", 24.dp, 24.dp, 24f, 24f)
        .addPath(
            pathData = addPathNodes(
                "M12.34,2.02C6.59,1.82 2,6.42 2,12c0,5.52 4.48,10 10,10 3.71,0 6.93,-2.02 8.66,-5.02 " +
                    "-7.51,-0.25 -12.09,-8.43 -8.32,-14.96z"
            ),
            fill = SolidColor(Color.Black),
        )
        .addPath(
            // Four-point star centred on (19, 6).
            pathData = addPathNodes("M19,2.5 L20,5 L22.5,6 L20,7 L19,9.5 L18,7 L15.5,6 L18,5z"),
            fill = SolidColor(Color.Black),
        )
        .build()
}
