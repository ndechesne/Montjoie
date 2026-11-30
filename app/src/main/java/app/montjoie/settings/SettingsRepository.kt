package app.montjoie.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.montjoie.format.CoordinateFormat
import app.montjoie.format.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AppSettings(
    val units: UnitSystem = UnitSystem.METRIC,
    val coordinateFormat: CoordinateFormat = CoordinateFormat.DECIMAL,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.dataStore

    val settings: Flow<AppSettings> = store.data.map { prefs ->
        AppSettings(
            units = enumOrDefault(prefs[UNITS], UnitSystem.METRIC),
            coordinateFormat = enumOrDefault(prefs[COORDINATE_FORMAT], CoordinateFormat.DECIMAL),
        )
    }

    suspend fun setUnits(units: UnitSystem) {
        store.edit { it[UNITS] = units.name }
    }

    suspend fun setCoordinateFormat(format: CoordinateFormat) {
        store.edit { it[COORDINATE_FORMAT] = format.name }
    }

    private companion object {
        val UNITS = stringPreferencesKey("units")
        val COORDINATE_FORMAT = stringPreferencesKey("coordinate_format")

        inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
            name?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default
    }
}
