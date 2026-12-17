package app.montjoie.wear

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.montjoie.compass.Heading
import app.montjoie.compass.HeadingSmoother
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.abs

data class Fix(val latitude: Double, val longitude: Double, val altitudeM: Double?)

/** Whether the watch has the rotation-vector sensor the compass needs. */
@Composable
fun rememberHasCompass(): Boolean {
    val context = LocalContext.current
    return remember { context.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null }
}

/**
 * Magnetic heading in degrees, null until the sensor reports. The sensor runs only while the
 * screen is resumed, to save the battery.
 */
@Composable
fun rememberMagneticHeading(): Double? {
    val context = LocalContext.current
    val view = LocalView.current
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
    val sensor = remember { sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }
    var heading by remember { mutableStateOf<Double?>(null) }

    LifecycleResumeEffect(sensor) {
        if (sensorManager == null || sensor == null) {
            onPauseOrDispose { }
        } else {
            val smoother = HeadingSmoother()
            val matrix = FloatArray(9)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    // Some devices choke on the optional 5th (accuracy) element.
                    val v = if (event.values.size > 4) event.values.copyOf(4) else event.values
                    SensorManager.getRotationMatrixFromVector(matrix, v)
                    val rotation = view.display?.rotation ?: Heading.ROTATION_0
                    val raw = Heading.fromRotationMatrix(matrix, rotation) ?: return
                    val smooth = smoother.update(raw)
                    // Half a degree is finer than the dial can show; skip the redraw below that.
                    val last = heading
                    if (last == null || abs(Heading.normalize(smooth - last + 180) - 180) >= 0.5) heading = smooth
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            onPauseOrDispose { sensorManager.unregisterListener(listener) }
        }
    }
    return heading
}

/** Magnetic declination at [fix], null without one. Recomputed only after moving ~10 km. */
@Composable
fun rememberDeclination(fix: Fix?): Double? {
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
 * Positions from the platform's location providers (no Google Play Services), a fix every few
 * seconds, which is plenty here and kind to the battery. Updates flow only while collected.
 */
@SuppressLint("MissingPermission") // callers only collect once permission is granted
fun locationUpdates(context: Context): Flow<Fix> = callbackFlow {
    val lm = context.getSystemService(LocationManager::class.java)
    var best: Location? = null

    fun offer(location: Location) {
        if (!isBetter(location, best)) return
        best = location
        trySend(
            Fix(
                location.latitude,
                location.longitude,
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && location.hasMslAltitude() -> location.mslAltitudeMeters
                    location.hasAltitude() -> location.altitude
                    else -> null
                },
            )
        )
    }

    val listener = LocationListener { offer(it) }
    val providers = lm.allProviders
    // Show something immediately: the most recent last-known location from any provider.
    providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
        .maxByOrNull { it.elapsedRealtimeNanos }
        ?.let(::offer)
    for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.FUSED_PROVIDER)) {
        if (provider in providers) {
            // GPS throws SecurityException with coarse-only permission; network still works.
            runCatching { lm.requestLocationUpdates(provider, UPDATE_INTERVAL_MS, 0f, listener, Looper.getMainLooper()) }
        }
    }
    awaitClose { lm.removeUpdates(listener) }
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

private const val UPDATE_INTERVAL_MS = 5_000L
private const val STALE_NANOS = 15_000_000_000L
