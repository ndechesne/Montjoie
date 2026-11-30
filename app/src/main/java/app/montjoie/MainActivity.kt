package app.montjoie

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import app.montjoie.location.DemoMode
import app.montjoie.ui.MontjoieApp
import app.montjoie.ui.theme.MontjoieTheme
import java.util.Locale

// AppCompatActivity (rather than ComponentActivity) applies the in-app language on all Android versions.
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the JVM default locale in line with the app language, so number and
        // direction formatting (Format.*) follows an in-app language override too.
        Locale.setDefault(resources.configuration.locales[0])
        // Debug builds only (see DemoMode): fake position for screenshots.
        if (intent?.getBooleanExtra("demo", false) == true) DemoMode.enabled = true
        enableEdgeToEdge()
        setContent {
            MontjoieTheme {
                MontjoieApp()
            }
        }
    }
}
