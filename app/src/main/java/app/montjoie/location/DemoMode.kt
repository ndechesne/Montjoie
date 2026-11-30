package app.montjoie.location

import android.location.LocationManager
import android.os.SystemClock
import app.montjoie.BuildConfig
import app.montjoie.nav.SavedSpot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Debug-only fake position, for store screenshots that don't reveal where the developer is.
 * Enabled by launching a debug build with `--ez demo true`; release builds never enable it.
 * Sun and moon data are computed for real for this place and time.
 */
object DemoMode {
    @Volatile
    var enabled = false
        set(value) {
            field = value && BuildConfig.DEBUG
        }

    // Mont Blanc summit, a hiker walking south-east.
    private const val LATITUDE = 45.832622
    private const val LONGITUDE = 6.865175
    private const val ALTITUDE_M = 4806.0

    /** Magnetic heading shown by the compass in demo mode (about SE once declination is added). */
    const val COMPASS_MAGNETIC_HEADING = 131.0

    /** Saved spot shown in demo mode instead of the user's own: the Goûter hut, below the summit. */
    val savedSpot: SavedSpot
        get() = SavedSpot(45.8507, 6.8329, 3835.0, System.currentTimeMillis() - 3 * 3600_000L)

    fun updates(): Flow<LocationState> = flow {
        while (true) {
            emit(
                LocationState(
                    fix = GpsFix(
                        latitude = LATITUDE,
                        longitude = LONGITUDE,
                        accuracyM = 3f,
                        altitudeM = ALTITUDE_M,
                        altitudeSource = AltitudeSource.MSL,
                        verticalAccuracyM = 4f,
                        speedMps = 1.2f,
                        speedAccuracyMps = 0.2f,
                        bearingDeg = 135f,
                        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos(),
                        provider = LocationManager.GPS_PROVIDER,
                    ),
                    satellites = Satellites(used = 31, visible = 38),
                    locationEnabled = true,
                )
            )
            delay(1_000)
        }
    }
}
