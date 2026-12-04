package app.montjoie.support

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import app.montjoie.BuildConfig
import app.montjoie.settings.AppLanguage
import app.montjoie.settings.AppSettings
import java.net.URLEncoder
import java.time.ZoneId

/**
 * Technical details to paste into a bug report. Deliberately contains no location:
 * reports end up public on GitHub. Always in English, for whoever triages the issue.
 */
object DeviceInfo {
    const val ISSUES_URL = "https://github.com/ndechesne/Montjoie/issues/new"

    fun collect(context: Context, settings: AppSettings): String {
        val pm = context.packageManager
        val sensors = context.getSystemService(SensorManager::class.java)
        val lm = context.getSystemService(LocationManager::class.java)
        val metrics = context.resources.displayMetrics
        fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
        fun hasSensor(type: Int) = sensors?.getDefaultSensor(type) != null
        fun yesNo(b: Boolean) = if (b) "yes" else "no"

        val permission = when {
            granted(Manifest.permission.ACCESS_FINE_LOCATION) -> "precise"
            granted(Manifest.permission.ACCESS_COARSE_LOCATION) -> "approximate"
            else -> "not granted"
        }
        return report(
            "App" to "Montjoie ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}, ${BuildConfig.BUILD_TYPE})",
            "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "Device" to "${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})",
            "Build" to Build.DISPLAY,
            "Screen" to "${metrics.widthPixels}x${metrics.heightPixels}, ${metrics.densityDpi} dpi",
            "Language" to "app ${AppLanguage.current() ?: "follows phone"}, phone ${AppLanguage.systemLocale(context).toLanguageTag()}",
            "Time zone" to ZoneId.systemDefault().id,
            "Location permission" to permission,
            "Location enabled" to yesNo(lm != null && LocationManagerCompat.isLocationEnabled(lm)),
            "GPS hardware" to yesNo(pm.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS)),
            "Compass sensors" to "rotation vector ${yesNo(hasSensor(Sensor.TYPE_ROTATION_VECTOR))}, " +
                "magnetometer ${yesNo(hasSensor(Sensor.TYPE_MAGNETIC_FIELD))}",
            "Settings" to "units ${settings.units}, speed ${settings.speedUnit}, coordinates ${settings.coordinateFormat}" +
                (if (settings.keepScreenOn) ", keep screen on" else "") +
                (if (settings.showSummits) "" else ", summits hidden"),
        )
    }

    /** "Key: value" lines. */
    fun report(vararg entries: Pair<String, String>): String =
        entries.joinToString("\n") { (k, v) -> "$k: $v" }

    /** GitHub "new issue" URL with a bug template and the device information pre-filled. */
    fun issueUrl(info: String): String {
        val body = """
            |**What happened?**
            |
            |
            |**What did you expect?**
            |
            |
            |**Steps to reproduce**
            |
            |
            |**Device information**
            |```
            |$info
            |```
        """.trimMargin()
        return "$ISSUES_URL?body=" + URLEncoder.encode(body, "UTF-8").replace("+", "%20")
    }
}
