package app.montjoie.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.montjoie.AppClock
import app.montjoie.R
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.time.Instant

/** Tabular (fixed-width) digits so live-updating numbers don't jitter. */
val TabularNumbers = TextStyle(fontFeatureSettings = "tnum")

data class Tick(val now: Instant, val elapsedRealtimeNanos: Long) {
    companion object {
        fun current() = Tick(AppClock.instant(), SystemClock.elapsedRealtimeNanos())
    }
}

/** Re-composes once per second; used for "x s ago" and countdowns. */
@Composable
fun rememberTick(): State<Tick> = produceState(Tick.current()) {
    while (true) {
        delay(1_000)
        value = Tick.current()
    }
}

/** [this] in the phone's time zone, for display. */
fun Instant.local(): ZonedDateTime = java.time.Instant.ofEpochMilli(toEpochMilliseconds()).atZone(ZoneId.systemDefault())

/** [instant] in the phone's time zone, formatted. */
fun DateTimeFormatter.format(instant: Instant): String = format(instant.local())

@Composable
fun rememberTimeFormatter(): DateTimeFormatter {
    val context = LocalContext.current
    val is24h = android.text.format.DateFormat.is24HourFormat(context)
    return remember(is24h) { DateTimeFormatter.ofPattern(if (is24h) "HH:mm" else "h:mm a") }
}

@Composable
fun rememberDateFormatter(): DateTimeFormatter = remember { DateTimeFormatter.ofPattern("EEE d MMM") }

@Composable
fun InfoCard(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            content()
        }
    }
}

@Composable
fun LabeledRow(label: String, value: String, valueColor: Color = Color.Unspecified) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.merge(TabularNumbers),
            color = valueColor,
            textAlign = TextAlign.End,
        )
    }
}

/** A big time value with a caption above, e.g. "Sunrise / 07:42". */
@Composable
fun BigStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.merge(TabularNumbers),
        )
    }
}

/** Starts an activity, or tells the user no app can handle it. */
fun Context.launch(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.no_app_found, Toast.LENGTH_SHORT).show()
    }
}

/** Copies text to the clipboard, confirming with a toast where Android doesn't (before 13). */
fun Context.copyToClipboard(label: String, text: String, confirmation: Int) {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, text))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(this, confirmation, Toast.LENGTH_SHORT).show()
    }
}
