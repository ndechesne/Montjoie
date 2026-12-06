package app.montjoie.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.montjoie.BuildConfig
import app.montjoie.R
import app.montjoie.format.CoordinateFormat
import app.montjoie.format.Format
import app.montjoie.format.SpeedUnit
import app.montjoie.format.UnitSystem
import app.montjoie.settings.AppLanguage
import app.montjoie.location.DemoMode
import app.montjoie.settings.AppSettings
import app.montjoie.support.DeviceInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUnitsChange: (UnitSystem) -> Unit,
    onCoordinateFormatChange: (CoordinateFormat) -> Unit,
    onSpeedUnitChange: (SpeedUnit) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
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
                .padding(16.dp),
        ) {
            SectionTitle(stringResource(R.string.language))
            LanguageOptions()

            SectionTitle(stringResource(R.string.units))
            Column(Modifier.selectableGroup()) {
                RadioOption(
                    selected = settings.units == UnitSystem.METRIC,
                    label = stringResource(R.string.units_metric),
                    supporting = stringResource(R.string.units_metric_desc),
                    onClick = { onUnitsChange(UnitSystem.METRIC) },
                )
                RadioOption(
                    selected = settings.units == UnitSystem.IMPERIAL,
                    label = stringResource(R.string.units_imperial),
                    supporting = stringResource(R.string.units_imperial_desc),
                    onClick = { onUnitsChange(UnitSystem.IMPERIAL) },
                )
            }

            SectionTitle(stringResource(R.string.speed_unit))
            Column(Modifier.selectableGroup()) {
                RadioOption(
                    selected = settings.speedUnit == SpeedUnit.AUTO,
                    label = stringResource(R.string.speed_unit_auto),
                    supporting = stringResource(
                        if (settings.units == UnitSystem.IMPERIAL) R.string.speed_unit_auto_mph else R.string.speed_unit_auto_kmh
                    ),
                    onClick = { onSpeedUnitChange(SpeedUnit.AUTO) },
                )
                RadioOption(
                    selected = settings.speedUnit == SpeedUnit.KNOTS,
                    label = stringResource(R.string.speed_unit_knots),
                    supporting = stringResource(R.string.speed_unit_knots_desc),
                    onClick = { onSpeedUnitChange(SpeedUnit.KNOTS) },
                )
            }

            SectionTitle(stringResource(R.string.coordinate_format))
            Column(Modifier.selectableGroup()) {
                CoordinateFormat.entries.forEach { format ->
                    RadioOption(
                        selected = settings.coordinateFormat == format,
                        label = stringResource(format.label()),
                        supporting = Format.coordinates(EXAMPLE_LAT, EXAMPLE_LON, format).toList().joinToString("  "),
                        onClick = { onCoordinateFormatChange(format) },
                    )
                }
            }

            SectionTitle(stringResource(R.string.display))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = settings.keepScreenOn,
                        onValueChange = onKeepScreenOnChange,
                        role = Role.Switch,
                    )
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.keep_screen_on), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.keep_screen_on_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = settings.keepScreenOn, onCheckedChange = null)
            }

            SectionTitle(stringResource(R.string.about))
            Text(stringResource(
                    R.string.about_version,
                    // Store screenshots are taken from a debug build in demo mode: hide the suffix.
                    if (DemoMode.enabled) BuildConfig.VERSION_NAME.removeSuffix("-debug") else BuildConfig.VERSION_NAME,
                ), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.about_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.about_name_title),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                stringResource(R.string.about_name_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.about_credits_title),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                stringResource(R.string.about_credits_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LicenseButton(R.string.about_d3_license, "licenses/d3-celestial.txt")
            DeviceInfoButton(settings)
        }
    }
}

@Composable
private fun LanguageOptions() {
    val context = LocalContext.current
    val current = remember { AppLanguage.current() }
    Column(Modifier.selectableGroup()) {
        RadioOption(
            selected = current == null,
            label = stringResource(R.string.language_system),
            supporting = AppLanguage.nativeName(AppLanguage.systemLocale(context)),
            onClick = { if (current != null) AppLanguage.set(null) },
        )
        AppLanguage.SUPPORTED.forEach { tag ->
            RadioOption(
                selected = current == tag,
                label = AppLanguage.nativeName(tag),
                supporting = null,
                onClick = { if (current != tag) AppLanguage.set(tag) },
            )
        }
    }
}

@Composable
private fun DeviceInfoButton(settings: AppSettings) {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.padding(top = 12.dp)) {
        Text(stringResource(R.string.device_info))
    }
    if (!open) return

    val info = remember(settings) { DeviceInfo.collect(context, settings) }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.device_info)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
            ) {
                Text(stringResource(R.string.device_info_desc), style = MaterialTheme.typography.bodyMedium)
                Text(info, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                context.launch(Intent(Intent.ACTION_VIEW, Uri.parse(DeviceInfo.issueUrl(info))))
            }) { Text(stringResource(R.string.report_issue)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    context.copyToClipboard("Montjoie device information", info, R.string.device_info_copied)
                }) { Text(stringResource(R.string.copy)) }
                TextButton(onClick = { open = false }) { Text(stringResource(R.string.close)) }
            }
        },
    )
}

// Mont Blanc summit, used to preview coordinate formats.
private const val EXAMPLE_LAT = 45.832622
private const val EXAMPLE_LON = 6.865175

private fun CoordinateFormat.label(): Int = when (this) {
    CoordinateFormat.DECIMAL -> R.string.coord_decimal
    CoordinateFormat.DDM -> R.string.coord_ddm
    CoordinateFormat.DMS -> R.string.coord_dms
    CoordinateFormat.UTM -> R.string.coord_utm
    CoordinateFormat.MGRS -> R.string.coord_mgrs
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun RadioOption(selected: Boolean, label: String, supporting: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (supporting != null) {
                Text(
                    supporting,
                    style = MaterialTheme.typography.bodySmall.merge(TabularNumbers),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Shows a bundled licence text (assets/[asset]), as some of the data's licences require. */
@Composable
private fun LicenseButton(label: Int, asset: String) {
    val context = LocalContext.current
    var text by remember { mutableStateOf<String?>(null) }
    TextButton(onClick = { text = context.assets.open(asset).bufferedReader().use { it.readText() } }) {
        Text(stringResource(label))
    }
    text?.let {
        AlertDialog(
            onDismissRequest = { text = null },
            confirmButton = { TextButton(onClick = { text = null }) { Text(stringResource(R.string.close)) } },
            title = { Text(stringResource(label)) },
            text = { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.verticalScroll(rememberScrollState())) },
        )
    }
}
