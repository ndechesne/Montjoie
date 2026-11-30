package app.montjoie.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.location.OnNmeaMessageListener
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.GnssStatusCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class AltitudeSource { MSL, ELLIPSOID }

data class GpsFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyM: Float?,
    val altitudeM: Double?,
    val altitudeSource: AltitudeSource?,
    val verticalAccuracyM: Float?,
    /** Ground speed in m/s, null when the provider doesn't report it (e.g. network). */
    val speedMps: Float?,
    val speedAccuracyMps: Float?,
    /** Course over ground, degrees clockwise from true north. */
    val bearingDeg: Float?,
    /** [SystemClock.elapsedRealtimeNanos] timebase, for computing the fix age. */
    val elapsedRealtimeNanos: Long,
    val provider: String?,
)

data class Satellites(val used: Int, val visible: Int)

data class LocationState(
    val fix: GpsFix?,
    val satellites: Satellites?,
    val locationEnabled: Boolean,
)

data class PermissionState(val fine: Boolean, val coarse: Boolean) {
    val any get() = fine || coarse
}

/**
 * Wraps the platform LocationManager (no Google Play Services needed).
 * Updates only flow while collected, so GPS stops when the app is in the background.
 */
class LocationTracker(context: Context) {
    private val appContext = context.applicationContext
    private val lm = appContext.getSystemService(LocationManager::class.java)

    fun permissionState() = PermissionState(
        fine = granted(Manifest.permission.ACCESS_FINE_LOCATION),
        coarse = granted(Manifest.permission.ACCESS_COARSE_LOCATION),
    )

    private fun granted(p: String) =
        ContextCompat.checkSelfPermission(appContext, p) == PackageManager.PERMISSION_GRANTED

    fun updates(): Flow<LocationState> = if (DemoMode.enabled) DemoMode.updates() else gpsUpdates()

    @SuppressLint("MissingPermission") // callers only collect once permission is granted
    private fun gpsUpdates(): Flow<LocationState> = callbackFlow {
        val executor = ContextCompat.getMainExecutor(appContext)
        var best: Location? = null
        var nmeaAltitude: Double? = null
        var nmeaAtNanos = 0L
        var satellites: Satellites? = null

        fun publish() {
            trySend(
                LocationState(
                    fix = best?.toFix(nmeaAltitude.takeIf {
                        SystemClock.elapsedRealtimeNanos() - nmeaAtNanos < NMEA_MAX_AGE_NANOS
                    }),
                    satellites = satellites,
                    locationEnabled = LocationManagerCompat.isLocationEnabled(lm),
                )
            )
        }

        val listener = object : LocationListenerCompat {
            override fun onLocationChanged(location: Location) {
                if (isBetter(location, best)) {
                    best = location
                    publish()
                }
            }

            override fun onProviderEnabled(provider: String) = publish()
            override fun onProviderDisabled(provider: String) = publish()
        }

        val nmeaListener = OnNmeaMessageListener { message, _ ->
            Nmea.parseGgaAltitude(message)?.let {
                nmeaAltitude = it
                nmeaAtNanos = SystemClock.elapsedRealtimeNanos()
            }
        }

        val gnssCallback = object : GnssStatusCompat.Callback() {
            override fun onSatelliteStatusChanged(status: GnssStatusCompat) {
                val used = (0 until status.satelliteCount).count { status.usedInFix(it) }
                satellites = Satellites(used = used, visible = status.satelliteCount)
                publish()
            }
        }

        // Show something immediately: most recent last-known location from any provider.
        best = lm.allProviders
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.elapsedRealtimeNanos }
        publish()

        val request = LocationRequestCompat.Builder(UPDATE_INTERVAL_MS)
            .setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY)
            .setMinUpdateIntervalMillis(UPDATE_INTERVAL_MS)
            .build()
        for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            if (provider in lm.allProviders) {
                // GPS throws SecurityException with coarse-only permission; network still works.
                runCatching {
                    LocationManagerCompat.requestLocationUpdates(lm, provider, request, executor, listener)
                }
            }
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                lm.addNmeaListener(executor, nmeaListener)
            } else {
                @Suppress("DEPRECATION")
                lm.addNmeaListener(nmeaListener, Handler(Looper.getMainLooper()))
            }
        }
        runCatching { LocationManagerCompat.registerGnssStatusCallback(lm, executor, gnssCallback) }

        awaitClose {
            LocationManagerCompat.removeUpdates(lm, listener)
            runCatching { lm.removeNmeaListener(nmeaListener) }
            runCatching { LocationManagerCompat.unregisterGnssStatusCallback(lm, gnssCallback) }
        }
    }

    private fun Location.toFix(nmeaMslAltitude: Double?): GpsFix {
        var altitude: Double? = null
        var source: AltitudeSource? = null
        var vAcc: Float? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && hasMslAltitude()) {
            altitude = mslAltitudeMeters
            source = AltitudeSource.MSL
            if (hasMslAltitudeAccuracy()) vAcc = mslAltitudeAccuracyMeters
        } else if (nmeaMslAltitude != null && provider == LocationManager.GPS_PROVIDER) {
            altitude = nmeaMslAltitude
            source = AltitudeSource.MSL
        } else if (hasAltitude()) {
            altitude = this.altitude
            source = AltitudeSource.ELLIPSOID
        }
        if (vAcc == null && source != null && hasVerticalAccuracy()) vAcc = verticalAccuracyMeters
        return GpsFix(
            latitude = latitude,
            longitude = longitude,
            accuracyM = if (hasAccuracy()) accuracy else null,
            altitudeM = altitude,
            altitudeSource = source,
            verticalAccuracyM = vAcc,
            speedMps = if (hasSpeed()) speed else null,
            speedAccuracyMps = if (hasSpeedAccuracy()) speedAccuracyMetersPerSecond else null,
            bearingDeg = if (hasBearing()) bearing else null,
            elapsedRealtimeNanos = elapsedRealtimeNanos,
            provider = provider,
        )
    }

    private fun isBetter(new: Location, old: Location?): Boolean {
        if (old == null) return true
        val dt = new.elapsedRealtimeNanos - old.elapsedRealtimeNanos
        if (dt > STALE_NANOS) return true
        if (dt < -STALE_NANOS) return false
        if (new.provider == old.provider) return dt >= 0
        // Different providers within the freshness window: keep the more accurate one.
        val newAcc = if (new.hasAccuracy()) new.accuracy else Float.MAX_VALUE
        val oldAcc = if (old.hasAccuracy()) old.accuracy else Float.MAX_VALUE
        return newAcc <= oldAcc
    }

    private companion object {
        const val UPDATE_INTERVAL_MS = 1_000L
        const val STALE_NANOS = 15_000_000_000L
        const val NMEA_MAX_AGE_NANOS = 5_000_000_000L
    }
}
