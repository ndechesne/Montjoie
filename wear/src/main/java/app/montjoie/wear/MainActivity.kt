package app.montjoie.wear

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import app.montjoie.compass.Heading
import app.montjoie.format.Format
import app.montjoie.format.SpeedUnit
import app.montjoie.format.UnitSystem
import app.montjoie.nav.SeenPeak
import app.montjoie.nav.Summits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.round

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    Montjoie()
                }
            }
        }
    }
}

@Composable
private fun Montjoie() {
    val context = LocalContext.current
    fun hasLocation() = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    var granted by remember { mutableStateOf(hasLocation()) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted = hasLocation() }
    if (granted) {
        CompassScreen()
    } else {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.permission_body), textAlign = TextAlign.Center, fontSize = 13.sp)
            Button(
                onClick = { request.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) },
                label = { Text(stringResource(R.string.permission_grant)) },
            )
        }
    }
}

/** The compass with the summits around; a tap shows more or fewer of them. */
@Composable
private fun CompassScreen() {
    val context = LocalContext.current
    if (!rememberHasCompass()) {
        Centered { Text(stringResource(R.string.compass_unavailable), textAlign = TextAlign.Center, fontSize = 14.sp) }
        return
    }

    var fix by remember { mutableStateOf<Fix?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(Unit) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { locationUpdates(context).collect { fix = it } }
    }

    // Recompute after moving ~100 m or climbing 20 m, not on every fix.
    val position = fix?.let { Triple(round(it.latitude * 1000) / 1000, round(it.longitude * 1000) / 1000, it.altitudeM?.let { a -> round(a / 20) * 20 }) }
    val peakTiles = remember { openPeakTiles(context) }
    var around by remember { mutableStateOf<List<SeenPeak>?>(null) }
    LaunchedEffect(position) {
        around = position?.let { (lat, lon, alt) ->
            withContext(Dispatchers.IO) { Summits.around(peakTiles.near(lat, lon, Summits.MAX_DISTANCE_M), lat, lon, alt) }
        }
    }

    val magnetic = rememberMagneticHeading()
    val declination = rememberDeclination(fix)
    if (magnetic == null) {
        Centered { Text(stringResource(R.string.compass_starting), fontSize = 14.sp) }
        return
    }
    val heading = Heading.normalize(magnetic + (declination ?: 0.0))

    var zoom by rememberSaveable { mutableIntStateOf(Summits.DEFAULT_ZOOM) }
    val all = around.orEmpty()
    val shown = remember(all, zoom) { Summits.thin(all, Summits.ZOOM_SECTORS_DEG[zoom]) }
    val ahead = Summits.facing(all, heading)

    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                zoom = (zoom + 1) % Summits.ZOOM_SECTORS_DEG.size
            },
        contentAlignment = Alignment.Center,
    ) {
        Dial(heading.toFloat(), shown, ahead, Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxWidth(0.56f),
            verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(Format.heading(heading), fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            when {
                ahead != null -> {
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = AheadColor)) { append("$SUMMIT ") }
                            append(ahead.peak.name)
                        },
                        fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(
                            R.string.summit_details,
                            Format.altitude(ahead.peak.elevationM.toDouble(), UnitSystem.METRIC),
                            Format.distance(ahead.distanceM, UnitSystem.METRIC, SpeedUnit.AUTO),
                        ),
                        fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                around == null -> Hint(stringResource(R.string.waiting_for_fix))
                all.isEmpty() -> Hint(stringResource(R.string.no_summits))
                else -> Unit
            }
            Text(stringResource(R.string.credit), fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun Hint(text: String) =
    Text(text, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(horizontal = 28.dp), contentAlignment = Alignment.Center) { content() }
}
