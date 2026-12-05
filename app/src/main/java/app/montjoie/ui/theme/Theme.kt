package app.montjoie.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Color(0xFF3B6939),
    secondary = Color(0xFF53634F),
    tertiary = Color(0xFF8A5100),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA1D39A),
    secondary = Color(0xFFBACCB3),
    tertiary = Color(0xFFFFB86E),
)

/**
 * Night mode's colours, before the red filter (see NightFilter): black backgrounds and light
 * greys, which the filter turns into dim reds.
 */
private val NightColors = darkColorScheme(
    primary = Color(0xFFE0E0E0),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF303030),
    onPrimaryContainer = Color(0xFFE0E0E0),
    secondary = Color(0xFFBDBDBD),
    secondaryContainer = Color(0xFF2A2A2A),
    onSecondaryContainer = Color(0xFFE0E0E0),
    tertiary = Color(0xFFBDBDBD),
    background = Color.Black,
    onBackground = Color(0xFFD0D0D0),
    surface = Color.Black,
    onSurface = Color(0xFFD0D0D0),
    surfaceVariant = Color(0xFF1A1A1A),
    onSurfaceVariant = Color(0xFFA0A0A0),
    surfaceContainer = Color(0xFF121212),
    surfaceContainerLow = Color(0xFF101010),
    surfaceContainerHigh = Color(0xFF181818),
    surfaceContainerHighest = Color(0xFF1E1E1E),
    outline = Color(0xFF707070),
    outlineVariant = Color(0xFF404040),
)

@Composable
fun MontjoieTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    night: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = when {
        night -> NightColors
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}
