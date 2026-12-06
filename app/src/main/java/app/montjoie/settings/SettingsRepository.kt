package app.montjoie.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.montjoie.format.CoordinateFormat
import app.montjoie.format.SpeedUnit
import app.montjoie.format.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AppSettings(
    val units: UnitSystem = UnitSystem.METRIC,
    val coordinateFormat: CoordinateFormat = CoordinateFormat.DECIMAL,
    val speedUnit: SpeedUnit = SpeedUnit.AUTO,
    /** Keep the screen on while the app is in the foreground (e.g. following the saved-spot arrow). */
    val keepScreenOn: Boolean = false,
    /** Show the summits around on the compass. */
    val showSummits: Boolean = true,
    /** Night mode: the sky map first, everything in dim red to keep night vision. */
    val nightMode: Boolean = false,
    /** Night mode in dim red (the default), or in natural colours. */
    val nightRed: Boolean = true,
    /** In the night sky's pointing view, aim at objects and describe them. */
    val skyDetails: Boolean = false,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.dataStore

    val settings: Flow<AppSettings> = store.data.map { prefs ->
        AppSettings(
            units = enumOrDefault(prefs[UNITS], UnitSystem.METRIC),
            coordinateFormat = enumOrDefault(prefs[COORDINATE_FORMAT], CoordinateFormat.DECIMAL),
            speedUnit = enumOrDefault(prefs[SPEED_UNIT], SpeedUnit.AUTO),
            keepScreenOn = prefs[KEEP_SCREEN_ON] ?: false,
            showSummits = prefs[SHOW_SUMMITS] ?: true,
            nightMode = prefs[NIGHT_MODE] ?: false,
            nightRed = prefs[NIGHT_RED] ?: true,
            skyDetails = prefs[SKY_DETAILS] ?: false,
        )
    }

    suspend fun setUnits(units: UnitSystem) {
        store.edit { it[UNITS] = units.name }
    }

    suspend fun setCoordinateFormat(format: CoordinateFormat) {
        store.edit { it[COORDINATE_FORMAT] = format.name }
    }

    suspend fun setSpeedUnit(unit: SpeedUnit) {
        store.edit { it[SPEED_UNIT] = unit.name }
    }

    suspend fun setKeepScreenOn(on: Boolean) {
        store.edit { it[KEEP_SCREEN_ON] = on }
    }

    suspend fun setShowSummits(show: Boolean) {
        store.edit { it[SHOW_SUMMITS] = show }
    }

    suspend fun setNightMode(on: Boolean) {
        store.edit { it[NIGHT_MODE] = on }
    }

    suspend fun setNightRed(on: Boolean) {
        store.edit { it[NIGHT_RED] = on }
    }

    suspend fun setSkyDetails(on: Boolean) {
        store.edit { it[SKY_DETAILS] = on }
    }

    private companion object {
        val UNITS = stringPreferencesKey("units")
        val COORDINATE_FORMAT = stringPreferencesKey("coordinate_format")
        val SPEED_UNIT = stringPreferencesKey("speed_unit")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val SHOW_SUMMITS = booleanPreferencesKey("show_summits")
        val NIGHT_MODE = booleanPreferencesKey("night_mode")
        val NIGHT_RED = booleanPreferencesKey("night_red")
        val SKY_DETAILS = booleanPreferencesKey("sky_details")

        inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
            name?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default
    }
}
