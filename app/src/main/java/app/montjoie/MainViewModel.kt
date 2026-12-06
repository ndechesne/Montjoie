package app.montjoie

import kotlinx.datetime.TimeZone
import kotlin.time.Instant
import android.app.Application
import java.nio.ByteBuffer
import java.util.Locale
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.montjoie.astro.Astro
import app.montjoie.astro.AstroSnapshot
import app.montjoie.format.CoordinateFormat
import app.montjoie.format.SpeedUnit
import app.montjoie.format.UnitSystem
import app.montjoie.location.DemoMode
import app.montjoie.location.GpsFix
import app.montjoie.location.LocationState
import app.montjoie.location.LocationTracker
import app.montjoie.location.PermissionState
import app.montjoie.nav.PeakTiles
import app.montjoie.nav.Zlib
import app.montjoie.nav.Latin
import app.montjoie.nav.SavedSpot
import app.montjoie.nav.SavedSpotRepository
import app.montjoie.nav.SeenPeak
import app.montjoie.nav.Summits
import app.montjoie.settings.AppSettings
import app.montjoie.sky.MilkyWay
import app.montjoie.sky.SkyCatalog
import app.montjoie.sky.SkyData
import app.montjoie.sky.SkySnapshot
import app.montjoie.sky.SkyView
import app.montjoie.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.round

data class UiState(
    val permission: PermissionState,
    val location: LocationState? = null,
    val astro: AstroSnapshot? = null,
    val summits: List<SeenPeak> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val tracker = LocationTracker(app)
    private val settingsRepo = SettingsRepository(app)
    private val spotRepo = SavedSpotRepository(app)
    private val permission = MutableStateFlow(tracker.permissionState())

    val settings: StateFlow<AppSettings> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val location: StateFlow<LocationState?> = permission
        .map { it.any }
        .distinctUntilChanged()
        .flatMapLatest { granted -> if (granted) tracker.updates() else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Emits now, then at the top of every minute. */
    private val minuteTicker: Flow<Instant> = flow {
        while (true) {
            emit(AppClock.instant())
            delay(60_000 - AppClock.millis() % 60_000)
        }
    }

    // Round to ~1 km so 1 Hz GPS updates don't trigger a recompute; times barely move over 1 km.
    private val astroPosition = location
        .map { state -> state?.fix?.let { Pair(round(it.latitude * 100) / 100, round(it.longitude * 100) / 100) } }
        .distinctUntilChanged()

    private val astro: Flow<AstroSnapshot?> =
        combine(astroPosition, minuteTicker) { pos, now ->
            pos?.let { (lat, lon) -> Astro.snapshot(lat, lon, now, TimeZone.currentSystemDefault()) }
        }.flowOn(Dispatchers.Default)

    /**
     * The bundled world summit list (assets/peaks.bin, stored uncompressed in the APK so a tile
     * can be read without the rest), opened when first needed; names picked for the phone's
     * language when read.
     */
    private val peakTiles by lazy {
        PeakTiles(
            read = { offset, length ->
                app.assets.openFd(PEAKS_ASSET).use { fd ->
                    fd.createInputStream().use { input ->
                        val buf = ByteBuffer.allocate(length)
                        while (buf.hasRemaining()) {
                            if (input.channel.read(buf, fd.startOffset + offset + buf.position()) < 0) error("short summit file")
                        }
                        buf.array()
                    }
                }
            },
            inflate = Zlib::inflate,
            name = { local, english, french -> PeakTiles.pickName(local, english, french, Locale.getDefault().language, Latin::spell) },
        )
    }

    // Recompute after moving ~100 m or climbing 20 m, not on every GPS update.
    private val summitPosition = location
        .map { state ->
            state?.fix?.let { Triple(round(it.latitude * 1000) / 1000, round(it.longitude * 1000) / 1000, it.altitudeM?.let { a -> round(a / 20) * 20 }) }
        }
        .distinctUntilChanged()

    private val summits: Flow<List<SeenPeak>> =
        summitPosition.map { pos ->
            pos?.let { (lat, lon, alt) -> Summits.around(peakTiles.near(lat, lon, Summits.MAX_DISTANCE_M), lat, lon, alt) } ?: emptyList()
        }.flowOn(Dispatchers.IO)

    /** The bundled star catalogue (assets/sky), read once in the background when first needed. */
    private val skyData by lazy {
        viewModelScope.async(Dispatchers.IO) {
            fun lines(name: String) = app.assets.open("sky/$name").bufferedReader().readLines().asSequence()
            SkyData(
                SkyCatalog.stars(lines("stars.tsv")), SkyCatalog.constellations(lines("constellations.tsv")),
                SkyCatalog.lines(lines("lines.tsv")), MilkyWay.clouds(),
            )
        }
    }

    /** The night sky clock: emits now, then every 30 s (the sky turns 1° in 4 minutes). */
    private val skyTicker: Flow<Instant> = flow {
        while (true) {
            emit(AppClock.skyInstant())
            delay(30_000)
        }
    }

    /** The sky for the current position, computed only while the night sky screen is shown. */
    val sky: StateFlow<SkySnapshot?> =
        combine(astroPosition, skyTicker) { pos, now -> pos?.let { (lat, lon) -> SkyView.snapshot(skyData.await(), lat, lon, now, TimeZone.currentSystemDefault()) } }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val uiState: StateFlow<UiState> =
        combine(permission, location, astro, summits.onStart { emit(emptyList()) }) { p, l, a, s -> UiState(p, l, a, s) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState(permission.value))

    /** The saved spot; in demo mode a fixed one, so screenshots never show the user's own. */
    val savedSpot: StateFlow<SavedSpot?> =
        flow { emitAll(if (DemoMode.enabled) flowOf(DemoMode.savedSpot) else spotRepo.spot) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun saveSpot(fix: GpsFix) {
        if (DemoMode.enabled) return
        viewModelScope.launch {
            spotRepo.save(SavedSpot(fix.latitude, fix.longitude, fix.altitudeM, System.currentTimeMillis()))
        }
    }

    fun clearSpot() {
        if (DemoMode.enabled) return
        viewModelScope.launch { spotRepo.clear() }
    }

    fun refreshPermission() {
        permission.value = tracker.permissionState()
    }

    fun setUnits(units: UnitSystem) {
        viewModelScope.launch { settingsRepo.setUnits(units) }
    }

    fun setCoordinateFormat(format: CoordinateFormat) {
        viewModelScope.launch { settingsRepo.setCoordinateFormat(format) }
    }

    fun setSpeedUnit(unit: SpeedUnit) {
        viewModelScope.launch { settingsRepo.setSpeedUnit(unit) }
    }

    fun setShowSummits(show: Boolean) {
        viewModelScope.launch { settingsRepo.setShowSummits(show) }
    }

    fun setNightMode(on: Boolean) {
        viewModelScope.launch { settingsRepo.setNightMode(on) }
    }

    fun setNightRed(on: Boolean) {
        viewModelScope.launch { settingsRepo.setNightRed(on) }
    }

    fun setSkyDetails(on: Boolean) {
        viewModelScope.launch { settingsRepo.setSkyDetails(on) }
    }

    fun setKeepScreenOn(on: Boolean) {
        viewModelScope.launch { settingsRepo.setKeepScreenOn(on) }
    }

    private companion object {
        const val PEAKS_ASSET = "peaks.bin"
    }
}
