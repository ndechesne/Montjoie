package app.montjoie.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.montjoie.ui.theme.MontjoieTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.montjoie.MainViewModel

private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

@Composable
fun MontjoieApp(vm: MainViewModel = viewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val savedSpot by vm.savedSpot.collectAsStateWithLifecycle()
    var showSettings by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { vm.refreshPermission() }

    LaunchedEffect(Unit) {
        if (!state.permission.any) permissionLauncher.launch(LOCATION_PERMISSIONS)
    }
    // The user may grant or revoke permission from system settings while we're paused.
    LifecycleResumeEffect(Unit) {
        vm.refreshPermission()
        onPauseOrDispose { }
    }

    // Applies to every screen of the app, only while it's visible: the flag goes with the window.
    val view = LocalView.current
    DisposableEffect(view, settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    NightTheme(settings.nightMode, settings.nightRed) {
        if (showSettings) {
            BackHandler { showSettings = false }
            SettingsScreen(
                settings = settings,
                onUnitsChange = vm::setUnits,
                onCoordinateFormatChange = vm::setCoordinateFormat,
                onSpeedUnitChange = vm::setSpeedUnit,
                onKeepScreenOnChange = vm::setKeepScreenOn,
                onBack = { showSettings = false },
            )
        } else {
            // The sky is computed only while it's shown, in night mode.
            val sky = if (settings.nightMode) vm.sky.collectAsStateWithLifecycle().value else null
            DashboardScreen(
                state = state,
                settings = settings,
                savedSpot = savedSpot,
                onSaveSpot = vm::saveSpot,
                onClearSpot = vm::clearSpot,
                onShowSummits = vm::setShowSummits,
                onOpenSettings = { showSettings = true },
                night = settings.nightMode,
                sky = sky,
                onNightMode = vm::setNightMode,
                onNightRed = vm::setNightRed,
                onSkyDetails = vm::setSkyDetails,
                onRequestPermission = { permissionLauncher.launch(LOCATION_PERMISSIONS) },
            )
        }
    }
}

/** Night mode: black and grey colours, turned dim red by the night filter when [red]. */
@Composable
private fun NightTheme(night: Boolean, red: Boolean, content: @Composable () -> Unit) {
    if (!night) {
        content()
        return
    }
    MontjoieTheme(darkTheme = true, night = true) {
        Box(Modifier.fillMaxSize().background(Color.Black).nightFilter(red)) { content() }
    }
}
