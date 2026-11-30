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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import app.montjoie.settings.AppSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUnitsChange: (UnitSystem) -> Unit,
    onCoordinateFormatChange: (CoordinateFormat) -> Unit,
    onSpeedUnitChange: (SpeedUnit) -> Unit,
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
                        supporting = "${Format.latitude(EXAMPLE_LAT, format)}  ${Format.longitude(EXAMPLE_LON, format)}",
                        onClick = { onCoordinateFormatChange(format) },
                    )
                }
            }

            SectionTitle(stringResource(R.string.about))
            Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyLarge)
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

// Mont Blanc summit, used to preview coordinate formats.
private const val EXAMPLE_LAT = 45.832622
private const val EXAMPLE_LON = 6.865175

private fun CoordinateFormat.label(): Int = when (this) {
    CoordinateFormat.DECIMAL -> R.string.coord_decimal
    CoordinateFormat.DDM -> R.string.coord_ddm
    CoordinateFormat.DMS -> R.string.coord_dms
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
