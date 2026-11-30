package app.montjoie.compass

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.montjoie.location.DemoMode
import kotlinx.coroutines.delay
import kotlin.math.sin

data class CompassReading(
    /** Degrees clockwise from magnetic north. */
    val magneticHeading: Double,
    /** Sensor's own heading-accuracy estimate, when it reports one. */
    val accuracyDeg: Double?,
)

data class CompassState(
    val available: Boolean,
    val reading: CompassReading?,
    /** Magnetometer reports low/unreliable accuracy: the user should calibrate. */
    val needsCalibration: Boolean,
)

/**
 * Live compass heading from the fused rotation-vector sensor.
 * Sensors are registered only while the screen is resumed, to save battery.
 */
@Composable
fun rememberCompassState(): CompassState {
    val context = LocalContext.current
    val view = LocalView.current
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
    val rotationSensor = remember { sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }
    val magnetometer = remember { sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) }

    var reading by remember { mutableStateOf<CompassReading?>(null) }
    var needsCalibration by remember { mutableStateOf(false) }

    LifecycleResumeEffect(rotationSensor) {
        val sm = sensorManager
        if (sm == null || rotationSensor == null) {
            onPauseOrDispose { }
        } else {
            val smoother = HeadingSmoother()
            val matrix = FloatArray(9)
            val rotationListener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    // Some devices choke on the optional 5th (accuracy) element.
                    val v = if (event.values.size > 4) event.values.copyOf(4) else event.values
                    SensorManager.getRotationMatrixFromVector(matrix, v)
                    val rotation = view.display?.rotation ?: Heading.ROTATION_0
                    val heading = Heading.fromRotationMatrix(matrix, rotation) ?: return
                    val acc = event.values.getOrNull(4)
                        ?.takeIf { it > 0f }
                        ?.let { Math.toDegrees(it.toDouble()) }
                    reading = CompassReading(smoother.update(heading), acc)
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            val magListener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    needsCalibration = event.accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
                    needsCalibration = accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW
                }
            }
            sm.registerListener(rotationListener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            magnetometer?.let { sm.registerListener(magListener, it, SensorManager.SENSOR_DELAY_NORMAL) }
            onPauseOrDispose {
                sm.unregisterListener(rotationListener)
                sm.unregisterListener(magListener)
            }
        }
    }
    if (DemoMode.enabled) {
        // Sway gently around the demo heading, like a phone held in the hand.
        val heading by produceState(DemoMode.COMPASS_MAGNETIC_HEADING) {
            val start = System.nanoTime()
            while (true) {
                val t = (System.nanoTime() - start) / 1e9
                value = DemoMode.COMPASS_MAGNETIC_HEADING + 6 * sin(t * 1.3) + 3 * sin(t * 2.9)
                delay(33)
            }
        }
        return CompassState(true, CompassReading(heading, null), needsCalibration = false)
    }
    return CompassState(available = rotationSensor != null, reading = reading, needsCalibration = needsCalibration)
}
