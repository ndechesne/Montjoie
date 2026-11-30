package app.montjoie.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.montjoie.R
import app.montjoie.format.Format
import app.montjoie.location.GpsFix
import app.montjoie.nav.Geo
import app.montjoie.nav.SavedSpot
import app.montjoie.settings.AppSettings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.max

private enum class SpotDialog { REPLACE, CLEAR }

/** Distance and direction back to the saved spot. Saving happens from the position card. */
@Composable
fun SavedSpotCard(
    spot: SavedSpot,
    fix: GpsFix?,
    heading: Double?,
    settings: AppSettings,
    onSave: (GpsFix) -> Unit,
    onClear: () -> Unit,
) {
    val context = LocalContext.current
    var dialog by rememberSaveable { mutableStateOf<SpotDialog?>(null) }

    InfoCard(title = stringResource(R.string.saved_spot)) {
        if (fix == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.waiting_for_fix))
            }
        } else {
            val distance = Geo.distanceM(fix.latitude, fix.longitude, spot.latitude, spot.longitude)
            val bearing = Geo.bearingDeg(fix.latitude, fix.longitude, spot.latitude, spot.longitude)
            // Within GPS accuracy, the direction is meaningless.
            val arrived = distance <= max(20.0, (fix.accuracyM ?: 0f).toDouble())
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        Format.distance(distance, settings.units, settings.speedUnit),
                        style = MaterialTheme.typography.displaySmall.merge(TabularNumbers),
                    )
                    Text(
                        if (arrived) stringResource(R.string.spot_here) else Format.heading(bearing),
                        style = MaterialTheme.typography.titleMedium.merge(TabularNumbers),
                    )
                }
                if (heading != null && !arrived) {
                    val description = stringResource(R.string.spot_arrow)
                    DirectionArrow(
                        (bearing - heading).toFloat(),
                        Modifier.size(80.dp).semantics { contentDescription = description },
                    )
                }
            }
            if (spot.altitudeM != null && fix.altitudeM != null) {
                LabeledRow(
                    stringResource(R.string.spot_altitude),
                    Format.altitude(spot.altitudeM, settings.units) + " (" +
                        Format.altitudeDifference(spot.altitudeM - fix.altitudeM, settings.units) + ")",
                )
            }
        }
        LabeledRow(
            stringResource(R.string.spot_position),
            Format.latitude(spot.latitude, settings.coordinateFormat) + "  " +
                Format.longitude(spot.longitude, settings.coordinateFormat),
        )
        LabeledRow(stringResource(R.string.spot_saved_at), savedAtText(spot.savedAtMillis))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val latLon = String.format(Locale.US, "%.6f,%.6f", spot.latitude, spot.longitude)
                context.launch(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$latLon?q=$latLon")))
            }) { Text(stringResource(R.string.map)) }
            OutlinedButton(onClick = { dialog = SpotDialog.REPLACE }, enabled = fix != null) {
                Text(stringResource(R.string.spot_replace))
            }
            TextButton(onClick = { dialog = SpotDialog.CLEAR }) { Text(stringResource(R.string.spot_clear)) }
        }
    }

    dialog?.let { which ->
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = {
                Text(stringResource(if (which == SpotDialog.REPLACE) R.string.spot_replace_title else R.string.spot_clear_title))
            },
            text = { Text(stringResource(R.string.spot_lost)) },
            confirmButton = {
                TextButton(onClick = {
                    dialog = null
                    if (which == SpotDialog.CLEAR) onClear() else fix?.let(onSave)
                }) {
                    Text(stringResource(if (which == SpotDialog.REPLACE) R.string.spot_replace else R.string.spot_clear))
                }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** "15:20" today, "Mon 30 Nov 15:20" otherwise. */
@Composable
private fun savedAtText(millis: Long): String {
    val time = rememberTimeFormatter()
    val date = rememberDateFormatter()
    val at = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    return if (at.toLocalDate() == LocalDate.now()) at.format(time) else "${at.format(date)} ${at.format(time)}"
}

/** An arrow pointing [degrees] clockwise from the top of the phone. */
@Composable
private fun DirectionArrow(degrees: Float, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        rotate(degrees) {
            val w = size.width
            val h = size.height
            drawPath(
                Path().apply {
                    moveTo(w * 0.5f, h * 0.06f)
                    lineTo(w * 0.86f, h * 0.9f)
                    lineTo(w * 0.5f, h * 0.7f)
                    lineTo(w * 0.14f, h * 0.9f)
                    close()
                },
                color,
            )
        }
    }
}
