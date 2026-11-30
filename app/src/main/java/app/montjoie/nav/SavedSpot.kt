package app.montjoie.nav

import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** A place the user saved to find their way back to (car, tent, mooring). Stays on the phone. */
data class SavedSpot(
    val latitude: Double,
    val longitude: Double,
    val altitudeM: Double?,
    val savedAtMillis: Long,
)

private val Context.spotStore by preferencesDataStore(name = "saved_spot")

class SavedSpotRepository(context: Context) {
    private val store = context.applicationContext.spotStore

    val spot: Flow<SavedSpot?> = store.data.map { prefs ->
        val lat = prefs[LATITUDE]
        val lon = prefs[LONGITUDE]
        val at = prefs[SAVED_AT]
        if (lat == null || lon == null || at == null) null else SavedSpot(lat, lon, prefs[ALTITUDE], at)
    }

    suspend fun save(spot: SavedSpot) {
        store.edit {
            it[LATITUDE] = spot.latitude
            it[LONGITUDE] = spot.longitude
            if (spot.altitudeM != null) it[ALTITUDE] = spot.altitudeM else it.remove(ALTITUDE)
            it[SAVED_AT] = spot.savedAtMillis
        }
    }

    suspend fun clear() {
        store.edit { it.clear() }
    }

    private companion object {
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val ALTITUDE = doublePreferencesKey("altitude")
        val SAVED_AT = longPreferencesKey("saved_at")
    }
}
