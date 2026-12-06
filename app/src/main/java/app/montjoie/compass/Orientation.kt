package app.montjoie.compass

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * The phone's full orientation, as a rotation matrix from screen axes (x right, y up, z out of
 * the screen) to east-north-up with magnetic north, smoothed a little. Read only while resumed;
 * null until the sensor reports, or without one. Read the state in a draw phase where possible:
 * it changes many times a second.
 */
@Composable
fun rememberOrientation(): State<FloatArray?> {
    val context = LocalContext.current
    val view = LocalView.current
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
    val sensor = remember { sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }
    val state = remember { mutableStateOf<FloatArray?>(null) }

    LifecycleResumeEffect(sensor) {
        val sm = sensorManager
        if (sm == null || sensor == null) {
            onPauseOrDispose { }
        } else {
            val raw = FloatArray(9)
            val remapped = FloatArray(9)
            var smooth: FloatArray? = null
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val v = if (event.values.size > 4) event.values.copyOf(4) else event.values
                    SensorManager.getRotationMatrixFromVector(raw, v)
                    val (x, y) = when (view.display?.rotation ?: Surface.ROTATION_0) {
                        Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                        Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                        Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                        else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                    }
                    SensorManager.remapCoordinateSystem(raw, x, y, remapped)
                    // Low-pass filter: steady enough to read a name, quick enough to follow.
                    val s = smooth?.let { prev -> FloatArray(9) { prev[it] + SMOOTHING * (remapped[it] - prev[it]) } }
                        ?: remapped.copyOf()
                    smooth = s
                    state.value = s
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
            onPauseOrDispose { sm.unregisterListener(listener) }
        }
    }
    return state
}

private const val SMOOTHING = 0.15f
