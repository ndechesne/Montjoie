package app.montjoie.ui

import android.content.Context
import android.content.Intent
import android.hardware.GeomagneticField
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.montjoie.R
import app.montjoie.UiState
import app.montjoie.astro.AstroSnapshot
import app.montjoie.astro.LunarPhase
import app.montjoie.astro.MoonInfo
import app.montjoie.astro.SunInfo
import app.montjoie.compass.CompassState
import app.montjoie.compass.Heading
import app.montjoie.compass.rememberCompassState
import app.montjoie.format.Format
import app.montjoie.location.AltitudeSource
import app.montjoie.location.GpsFix
import app.montjoie.location.LocationState
import app.montjoie.nav.Geo
import app.montjoie.nav.SavedSpot
import app.montjoie.nav.SeenPeak
import app.montjoie.nav.Summits
import app.montjoie.settings.AppSettings
import app.montjoie.sky.SkySnapshot
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: UiState,
    settings: AppSettings,
    savedSpot: SavedSpot?,
    onSaveSpot: (GpsFix) -> Unit,
    onClearSpot: () -> Unit,
    onShowSummits: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    night: Boolean,
    sky: SkySnapshot?,
    onNightMode: (Boolean) -> Unit,
    onNightRed: (Boolean) -> Unit,
    onSkyDetails: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
) {
    val tick by rememberTick()
    // Night mode: raising the phone towards the sky turns the whole screen into the pointing view.
    if (night && sky != null && state.permission.any) {
        val fix = state.location?.fix
        val pointer = rememberSkyPointer(rememberDeclination(fix))
        if (pointer.pointing) {
            SkyPointingScreen(sky, pointer, southern = (fix?.latitude ?: 0.0) < 0, settings.skyDetails, onSkyDetails)
            return
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = { onNightMode(!night) }) {
                        if (night) {
                            Icon(DaySunIcon, contentDescription = stringResource(R.string.day_mode))
                        } else {
                            Icon(NightSkyIcon, contentDescription = stringResource(R.string.night_mode))
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!state.permission.any) {
                PermissionCard(onRequestPermission)
            } else {
                val fix = state.location?.fix
                val compass = rememberCompassState()
                val declination = rememberDeclination(fix)
                val heading = compass.reading?.let { Heading.normalize(it.magneticHeading + (declination ?: 0.0)) }
                val spotBearing = if (savedSpot != null && fix != null) {
                    Geo.bearingDeg(fix.latitude, fix.longitude, savedSpot.latitude, savedSpot.longitude)
                } else {
                    null
                }
                // Saving is offered only while no spot is saved; the saved spot card has Replace.
                val position = @Composable {
                    PositionCard(
                        state.location, settings, state.permission.fine, tick,
                        onSaveSpot = if (savedSpot == null) onSaveSpot else null,
                    )
                }
                val compassCard = @Composable {
                    CompassCard(compass, declination, heading, spotBearing, state.astro?.let(::roseSky), state.summits, settings, onShowSummits)
                }
                if (night) {
                    // Just the sky and tonight's summary.
                    SkySection(sky, heading, southern = (fix?.latitude ?: 0.0) < 0, settings.nightRed, onNightRed)
                    sky?.let { TonightCard(it) }
                } else {
                    position()
                    AltitudeCard(fix, settings)
                    compassCard()
                    if (savedSpot != null) SavedSpotCard(savedSpot, fix, heading, settings, onSaveSpot, onClearSpot)
                    SpeedCard(fix, settings, tick)
                }
            }
            if (!night) state.astro?.let { astro ->
                SunCard(astro.sun, tick)
                MoonCard(astro.moon, southernHemisphere = (state.location?.fix?.latitude ?: 0.0) < 0, tick)
                Text(
                    text = stringResource(R.string.times_local, ZoneId.systemDefault().id),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.size(8.dp))
        }
    }
}

@Composable
private fun PermissionCard(onRequestPermission: () -> Unit) {
    InfoCard(title = stringResource(R.string.permission_title)) {
        Text(stringResource(R.string.permission_body), style = MaterialTheme.typography.bodyMedium)
        Button(onClick = onRequestPermission) { Text(stringResource(R.string.permission_grant)) }
    }
}

@Composable
private fun PositionCard(
    location: LocationState?,
    settings: AppSettings,
    fine: Boolean,
    tick: Tick,
    onSaveSpot: ((GpsFix) -> Unit)?,
) {
    val context = LocalContext.current
    InfoCard(title = stringResource(R.string.position)) {
        if (location != null && !location.locationEnabled) {
            Text(
                stringResource(R.string.gps_disabled),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = { context.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }) {
                Text(stringResource(R.string.open_location_settings))
            }
        }
        if (!fine) {
            Text(
                stringResource(R.string.permission_approximate),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        val fix = location?.fix
        if (fix == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.waiting_for_fix))
            }
            return@InfoCard
        }

        val big = MaterialTheme.typography.headlineSmall.merge(TabularNumbers)
        val (line1, line2) = Format.coordinates(fix.latitude, fix.longitude, settings.coordinateFormat)
        Text(line1, style = big)
        Text(line2, style = big)

        fix.accuracyM?.let {
            LabeledRow(stringResource(R.string.accuracy), Format.accuracy(it.toDouble(), settings.units))
        }
        location.satellites?.let {
            LabeledRow(stringResource(R.string.satellites), stringResource(R.string.satellites_value, it.used, it.visible))
        }
        val ageSeconds = ((tick.elapsedRealtimeNanos - fix.elapsedRealtimeNanos) / 1_000_000_000L).coerceAtLeast(0)
        LabeledRow(
            label = stringResource(R.string.last_update),
            value = ageText(ageSeconds),
            valueColor = if (ageSeconds > 30) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { copyCoordinates(context, fix) }) { Text(stringResource(R.string.copy)) }
            OutlinedButton(onClick = { shareCoordinates(context, fix) }) { Text(stringResource(R.string.share)) }
            OutlinedButton(onClick = {
                context.launch(Intent(Intent.ACTION_VIEW, Uri.parse("geo:${fix.latLonUs()}?q=${fix.latLonUs()}")))
            }) { Text(stringResource(R.string.map)) }
        }
        if (onSaveSpot != null) {
            FilledTonalButton(onClick = { onSaveSpot(fix) }) { Text(stringResource(R.string.save_spot)) }
        }
    }
}

@Composable
private fun ageText(seconds: Long): String = when {
    seconds < 2 -> stringResource(R.string.just_now)
    seconds < 60 -> stringResource(R.string.seconds_ago, seconds.toInt())
    seconds < 3600 -> stringResource(R.string.minutes_ago, (seconds / 60).toInt())
    else -> stringResource(R.string.hours_ago, (seconds / 3600).toInt())
}

@Composable
private fun AltitudeCard(fix: GpsFix?, settings: AppSettings) {
    InfoCard(title = stringResource(R.string.altitude)) {
        val altitude = fix?.altitudeM
        if (altitude == null) {
            Text(stringResource(R.string.altitude_unavailable), style = MaterialTheme.typography.bodyMedium)
            return@InfoCard
        }
        Text(
            Format.altitude(altitude, settings.units),
            style = MaterialTheme.typography.displaySmall.merge(TabularNumbers),
        )
        Text(
            stringResource(
                if (fix.altitudeSource == AltitudeSource.MSL) R.string.altitude_msl else R.string.altitude_ellipsoid
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        fix.verticalAccuracyM?.let {
            LabeledRow(stringResource(R.string.accuracy), Format.accuracy(it.toDouble(), settings.units))
        }
    }
}

/** Where the sun and moon are now (when above the horizon) and where they rise and set today. */
private fun roseSky(astro: AstroSnapshot): RoseSky {
    val sun = astro.sun
    val moon = astro.moon
    return RoseSky(
        sunNow = sun.azimuth.takeIf { sun.altitude > 0 }?.toFloat(),
        sunRise = sun.riseAzimuth?.toFloat(),
        sunSet = sun.setAzimuth?.toFloat(),
        moonNow = moon.azimuth.takeIf { moon.altitude > 0 }?.toFloat(),
        moonRise = moon.riseAzimuth?.toFloat(),
        moonSet = moon.setAzimuth?.toFloat(),
    )
}

/** Magnetic declination at [fix], or null without a fix. Recomputed only when we move ~10 km. */
@Composable
internal fun rememberDeclination(fix: GpsFix?): Double? {
    val latKey = fix?.let { Math.round(it.latitude * 10) }
    val lonKey = fix?.let { Math.round(it.longitude * 10) }
    return remember(latKey, lonKey) {
        fix?.let {
            GeomagneticField(
                it.latitude.toFloat(), it.longitude.toFloat(),
                (it.altitudeM ?: 0.0).toFloat(), System.currentTimeMillis(),
            ).declination.toDouble()
        }
    }
}

/**
 * @param heading true heading (magnetic when [declination] is unknown), null until the sensor reports.
 * @param spotBearing direction of the saved spot, shown as a marker on the rose.
 * @param summits notable summits around, shown on the rose when enabled; the one ahead is named.
 */
@Composable
private fun CompassCard(
    compass: CompassState,
    declination: Double?,
    heading: Double?,
    spotBearing: Double?,
    sky: RoseSky?,
    allSummits: List<SeenPeak>,
    settings: AppSettings,
    onShowSummits: (Boolean) -> Unit,
) {
    InfoCard(title = stringResource(R.string.compass)) {
        if (!compass.available) {
            Text(stringResource(R.string.compass_unavailable), style = MaterialTheme.typography.bodyMedium)
            return@InfoCard
        }
        val reading = compass.reading
        if (reading == null || heading == null) {
            Text(stringResource(R.string.compass_starting), style = MaterialTheme.typography.bodyMedium)
            return@InfoCard
        }

        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                Format.heading(heading),
                style = MaterialTheme.typography.displaySmall.merge(TabularNumbers),
            )
        }
        // The layout depends only on the setting, not on what's ahead, so the card keeps its size
        // while turning: room for the summit band around the rose and for the name below.
        val summitsOn = settings.showSummits && allSummits.isNotEmpty()
        val summits = if (summitsOn) allSummits else emptyList()
        var zoom by rememberSaveable { mutableIntStateOf(Summits.DEFAULT_ZOOM) }
        val shown = remember(summits, zoom) { Summits.thin(summits, Summits.ZOOM_SECTORS_DEG[zoom]) }
        val ahead = Summits.facing(summits, heading)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CompassRose(
                heading.toFloat(),
                Modifier
                    .size(if (summitsOn) 284.dp else 260.dp)
                    .pinchSteps { step -> zoom = (zoom + step).coerceIn(Summits.ZOOM_SECTORS_DEG.indices) },
                spotBearing?.toFloat(), sky, shown, ahead, summitBand = summitsOn,
            )
        }
        // Only offered where there are summits around (the bundled list covers the Alps).
        if (allSummits.isNotEmpty()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                FilterChip(
                    selected = settings.showSummits,
                    onClick = { onShowSummits(!settings.showSummits) },
                    label = { Text(stringResource(R.string.show_summits)) },
                    leadingIcon = if (settings.showSummits) {
                        { Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                    } else {
                        null
                    },
                )
            }
        }
        if (summitsOn) {
            // Two single lines, blank when no summit is ahead.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    buildAnnotatedString {
                        if (ahead != null) {
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) { append("$SUMMIT ") }
                            append(ahead.peak.name)
                        }
                    },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    ahead?.let {
                        stringResource(
                            R.string.summit_details,
                            Format.altitude(it.peak.elevationM.toDouble(), settings.units),
                            Format.distance(it.distanceM, settings.units, settings.speedUnit),
                        )
                    } ?: "",
                    style = MaterialTheme.typography.bodyMedium.merge(TabularNumbers),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        if (sky != null && !sky.isEmpty) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = SunColor)) { append("● ") }
                    append(stringResource(R.string.sun))
                    withStyle(SpanStyle(color = MoonColor)) { append("   ● ") }
                    append(stringResource(R.string.moon))
                    append("   $RISE ")
                    append(stringResource(R.string.compass_rise))
                    append("   $SET ")
                    append(stringResource(R.string.compass_set))
                    append("\n")
                    append(stringResource(R.string.compass_sky_legend))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (summits.isNotEmpty()) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = SummitColor)) { append("$SUMMIT ") }
                    append(stringResource(R.string.compass_summits_legend, Format.range(Summits.MAX_DISTANCE_M, settings.units, settings.speedUnit)))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (spotBearing != null) {
            Text(
                stringResource(R.string.compass_spot_marker),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        LabeledRow(
            stringResource(R.string.north_reference),
            stringResource(if (declination != null) R.string.true_north else R.string.magnetic_north),
        )
        declination?.let { LabeledRow(stringResource(R.string.declination), Format.declination(it)) }
        reading.accuracyDeg?.let {
            LabeledRow(stringResource(R.string.accuracy), String.format(Locale.getDefault(), "±%.0f°", it))
        }
        if (compass.needsCalibration) {
            Text(
                stringResource(R.string.compass_calibrate),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/**
 * Two-finger pinch as discrete steps: spreading the fingers calls [onStep] with +1, pinching
 * with -1. One-finger drags are left alone, so the screen still scrolls over it.
 */
private fun Modifier.pinchSteps(onStep: (Int) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var scale = 1f
        do {
            val event = awaitPointerEvent()
            if (event.changes.count { it.pressed } >= 2) {
                scale *= event.calculateZoom()
                if (scale > PINCH_STEP) {
                    onStep(1)
                    scale = 1f
                } else if (scale < 1 / PINCH_STEP) {
                    onStep(-1)
                    scale = 1f
                }
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
    }
}

private const val PINCH_STEP = 1.3f

@Composable
private fun SpeedCard(fix: GpsFix?, settings: AppSettings, tick: Tick) {
    InfoCard(title = stringResource(R.string.speed)) {
        val ageSeconds = fix?.let { (tick.elapsedRealtimeNanos - it.elapsedRealtimeNanos) / 1_000_000_000L }
        val speed = fix?.speedMps
        if (speed == null || ageSeconds == null || ageSeconds > SPEED_MAX_AGE_S) {
            Text(stringResource(R.string.speed_unavailable), style = MaterialTheme.typography.bodyMedium)
            return@InfoCard
        }
        // GPS reports a few tenths of m/s of jitter when standing still.
        val shown = if (speed < STATIONARY_MPS) 0.0 else speed.toDouble()
        Text(
            Format.speed(shown, settings.units, settings.speedUnit),
            style = MaterialTheme.typography.displaySmall.merge(TabularNumbers),
        )
        val bearing = fix.bearingDeg
        LabeledRow(
            stringResource(R.string.course),
            if (bearing != null && speed >= COURSE_MIN_MPS) {
                "${Format.compass(bearing.toDouble())} ${Format.degrees(bearing.toDouble())}"
            } else {
                "—"
            },
        )
        fix.speedAccuracyMps?.let {
            LabeledRow(stringResource(R.string.accuracy), "±" + Format.speed(it.toDouble(), settings.units, settings.speedUnit))
        }
    }
}

private const val SPEED_MAX_AGE_S = 10
private const val STATIONARY_MPS = 0.3f
private const val COURSE_MIN_MPS = 1.0f

@Composable
private fun SunCard(sun: SunInfo, tick: Tick) {
    val time = rememberTimeFormatter()
    fun ZonedDateTime?.fmt() = this?.format(time) ?: "—"

    InfoCard(title = stringResource(R.string.sun)) {
        when {
            sun.alwaysUp -> Text(stringResource(R.string.sun_always_up), style = MaterialTheme.typography.titleMedium)
            sun.alwaysDown -> Text(stringResource(R.string.sun_always_down), style = MaterialTheme.typography.titleMedium)
            else -> Row(Modifier.fillMaxWidth()) {
                BigStat(stringResource(R.string.sunrise), sun.rise.fmt(), Modifier.weight(1f))
                BigStat(stringResource(R.string.sunset), sun.set.fmt(), Modifier.weight(1f))
            }
        }

        nextSunEvent(sun, tick)?.let {
            Text(it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
        }
        HorizontalDivider()
        LabeledRow(stringResource(R.string.civil_dawn), sun.civilDawn.fmt())
        LabeledRow(stringResource(R.string.solar_noon), sun.noon.fmt())
        LabeledRow(stringResource(R.string.civil_dusk), sun.civilDusk.fmt())
        sun.dayLength?.let { LabeledRow(stringResource(R.string.day_length), Format.duration(it)) }
        LabeledRow(stringResource(R.string.position_now), skyPosition(sun.azimuth, sun.altitude))
    }
}

@Composable
private fun nextSunEvent(sun: SunInfo, tick: Tick): String? {
    val rise = sun.nextRise?.toInstant()
    val set = sun.nextSet?.toInstant()
    return when {
        rise != null && (set == null || rise.isBefore(set)) ->
            stringResource(R.string.sunrise_in, Format.duration(Duration.between(tick.now, rise)))
        set != null ->
            stringResource(R.string.sunset_in, Format.duration(Duration.between(tick.now, set)))
        else -> null
    }
}

@Composable
private fun MoonCard(moon: MoonInfo, southernHemisphere: Boolean, tick: Tick) {
    val time = rememberTimeFormatter()
    val date = rememberDateFormatter()
    val noneToday = stringResource(R.string.none_today)
    fun ZonedDateTime?.fmt() = this?.format(time) ?: noneToday

    InfoCard(title = stringResource(R.string.moon)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MoonPhaseIcon(
                illumination = moon.illumination,
                waxing = moon.waxing,
                southernHemisphere = southernHemisphere,
                modifier = Modifier.size(72.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column {
                Text(stringResource(moon.phase.label()), style = MaterialTheme.typography.titleLarge)
                Text(
                    "${stringResource(R.string.illumination)} " +
                        String.format(Locale.getDefault(), "%.0f %%", moon.illumination * 100),
                    style = MaterialTheme.typography.bodyMedium.merge(TabularNumbers),
                )
                Text(
                    "${stringResource(R.string.moon_age)} ${stringResource(R.string.moon_age_value, moon.ageDays)}",
                    style = MaterialTheme.typography.bodyMedium.merge(TabularNumbers),
                )
            }
        }
        HorizontalDivider()
        when {
            moon.alwaysUp -> Text(stringResource(R.string.moon_always_up))
            moon.alwaysDown -> Text(stringResource(R.string.moon_always_down))
            else -> {
                LabeledRow(stringResource(R.string.moonrise), moon.rise.fmt())
                LabeledRow(stringResource(R.string.moonset), moon.set.fmt())
            }
        }
        LabeledRow(stringResource(R.string.position_now), skyPosition(moon.azimuth, moon.altitude))
        LabeledRow(
            stringResource(R.string.next_full_moon),
            stringResource(R.string.date_in, moon.nextFull.format(date), Format.duration(Duration.between(tick.now, moon.nextFull.toInstant()))),
        )
        LabeledRow(
            stringResource(R.string.next_new_moon),
            stringResource(R.string.date_in, moon.nextNew.format(date), Format.duration(Duration.between(tick.now, moon.nextNew.toInstant()))),
        )
    }
}

@Composable
internal fun skyPosition(azimuth: Double, altitude: Double): String {
    val base = stringResource(
        R.string.sky_position,
        Format.compass(azimuth),
        Format.degrees(azimuth),
        Format.degrees(altitude),
    )
    return if (altitude < 0) "$base (${stringResource(R.string.below_horizon)})" else base
}

internal fun LunarPhase.label(): Int = when (this) {
    LunarPhase.NEW -> R.string.phase_new
    LunarPhase.WAXING_CRESCENT -> R.string.phase_waxing_crescent
    LunarPhase.FIRST_QUARTER -> R.string.phase_first_quarter
    LunarPhase.WAXING_GIBBOUS -> R.string.phase_waxing_gibbous
    LunarPhase.FULL -> R.string.phase_full
    LunarPhase.WANING_GIBBOUS -> R.string.phase_waning_gibbous
    LunarPhase.LAST_QUARTER -> R.string.phase_last_quarter
    LunarPhase.WANING_CRESCENT -> R.string.phase_waning_crescent
}

private fun GpsFix.latLonUs() = String.format(Locale.US, "%.6f,%.6f", latitude, longitude)

private fun copyCoordinates(context: Context, fix: GpsFix) {
    context.copyToClipboard("coordinates", Format.plainCoordinates(fix.latitude, fix.longitude), R.string.copied)
}

private fun shareCoordinates(context: Context, fix: GpsFix) {
    val lat = String.format(Locale.US, "%.6f", fix.latitude)
    val lon = String.format(Locale.US, "%.6f", fix.longitude)
    val text = "${Format.plainCoordinates(fix.latitude, fix.longitude)}\n" +
        "https://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=15/$lat/$lon"
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.launch(Intent.createChooser(send, null))
}
