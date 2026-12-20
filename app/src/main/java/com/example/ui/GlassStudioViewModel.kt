package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppFilter
import com.example.Detector
import com.example.EventLog
import com.example.Frost
import com.example.Prefs
import com.example.ShadeBlurService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BlurSupportMode {
    SUPPORTED,
    SYSTEM_DISABLED,
    UNSUPPORTED_API
}

enum class CaptureFormat {
    TEXT,
    JSON
}

enum class AppPickerTarget {
    PROTECTED,
    EXCLUDED
}

data class ColourPreset(
    val name: String,
    val hue: Int,
    val sat: Int,
    val bright: Int
)

data class AppEntry(
    val pkg: String,
    val label: String,
    val finance: Boolean
)

data class GlassProfileState(
    val hue: Int = 0,
    val sat: Int = 0,
    val bright: Int = 50,
    val tint: Int = 35,
    val dim: Int = 0
)

data class GlassStudioUiState(
    val canDrawOverlays: Boolean = false,
    val a11yEnabled: Boolean = false,
    val serviceRunning: Boolean = false,
    val blurMode: BlurSupportMode = BlurSupportMode.UNSUPPORTED_API,
    val notificationsGranted: Boolean = true,
    val batteryOptimizationIgnored: Boolean = false,
    val editingNight: Boolean = false,
    val autoTheme: Boolean = false,
    val wallpaperTint: Boolean = false,
    val wallpaperSampleRgb: Int? = null,
    val profile: GlassProfileState = GlassProfileState(),
    val blurRadius: Int = 40,
    val dimQs: Int = 0,
    val animMs: Int = 160,
    val previewQsOpen: Boolean = false,
    val autoOff: Boolean = false,
    val protectedApps: Set<String> = emptySet(),
    val homeOnly: Boolean = false,
    val skipApps: Set<String> = emptySet(),
    val defaultLauncherLabel: String? = null,
    val installedApps: List<AppEntry> = emptyList(),
    val loadingApps: Boolean = false,
    val activePicker: AppPickerTarget? = null,
    val captureCountdown: Int = 0,
    val captureFormat: CaptureFormat = CaptureFormat.TEXT,
    val captureOutput: String = "",
    val eventLogEntries: List<Pair<Long, String>> = emptyList()
) {
    fun effectivePreviewOverlayArgb(): Int {
        val baseRgb = if (wallpaperTint && wallpaperSampleRgb != null) {
            wallpaperSampleRgb
        } else {
            Color.HSVToColor(
                floatArrayOf(
                    profile.hue.toFloat(),
                    profile.sat / 100f,
                    profile.bright / 100f
                )
            )
        }
        val rawTintAlpha = 255 * profile.tint / 100
        val effectiveTint = if (blurMode == BlurSupportMode.SUPPORTED && blurRadius > 0) {
            rawTintAlpha
        } else {
            (rawTintAlpha * 3 / 2).coerceAtMost(255)
        }
        val extraDim = if (previewQsOpen) dimQs else 0
        val dimAlpha = (255 * (profile.dim + extraDim) / 100).coerceAtMost(255 * 90 / 100)
        return Frost.color(baseRgb, effectiveTint, dimAlpha, 1f)
    }
}

class GlassStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext: Context = application.applicationContext
    private val _uiState = MutableStateFlow(GlassStudioUiState())
    val uiState: StateFlow<GlassStudioUiState> = _uiState.asStateFlow()

    private var captureJob: Job? = null

    init {
        refreshAll()
        viewModelScope.launch {
            Detector.serviceRunning.collect { running ->
                _uiState.update {
                    it.copy(
                        serviceRunning = running,
                        a11yEnabled = Detector.isEnabled(appContext)
                    )
                }
            }
        }
        viewModelScope.launch {
            EventLog.revision.collect {
                _uiState.update { it.copy(eventLogEntries = EventLog.entries()) }
            }
        }
    }

    fun refreshAll() {
        val night = _uiState.value.editingNight
        val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val blurMode = when {
            Build.VERSION.SDK_INT < 31 -> BlurSupportMode.UNSUPPORTED_API
            wm.isCrossWindowBlurEnabled -> BlurSupportMode.SUPPORTED
            else -> BlurSupportMode.SYSTEM_DISABLED
        }
        val notificationsGranted = if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val pm = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        val batteryIgnored = pm.isIgnoringBatteryOptimizations(appContext.packageName)

        val launcherPkg = AppFilter.resolveDefaultLauncher(appContext)
        val launcherLabel = launcherPkg?.let { pkg ->
            runCatching {
                val ai = appContext.packageManager.getApplicationInfo(pkg, 0)
                appContext.packageManager.getApplicationLabel(ai).toString()
            }.getOrNull() ?: pkg
        }

        val bright = Prefs.bright(appContext, night)
        val wallpaperTint = Prefs.wallpaperTint(appContext)
        val wallpaperSample = if (wallpaperTint) {
            Prefs.sampleWallpaperRgb(appContext, bright)
        } else {
            null
        }

        _uiState.update {
            it.copy(
                canDrawOverlays = Settings.canDrawOverlays(appContext),
                a11yEnabled = Detector.isEnabled(appContext),
                serviceRunning = ShadeBlurService.instance != null,
                blurMode = blurMode,
                notificationsGranted = notificationsGranted,
                batteryOptimizationIgnored = batteryIgnored,
                autoTheme = Prefs.autoTheme(appContext),
                wallpaperTint = wallpaperTint,
                wallpaperSampleRgb = wallpaperSample,
                profile = loadProfile(night),
                blurRadius = Prefs.blur(appContext),
                dimQs = Prefs.dimQs(appContext),
                animMs = Prefs.animMs(appContext),
                autoOff = Prefs.autoOff(appContext),
                protectedApps = Prefs.protectedApps(appContext),
                homeOnly = AppFilter.homeOnly(appContext),
                skipApps = AppFilter.skipApps(appContext),
                defaultLauncherLabel = launcherLabel,
                eventLogEntries = EventLog.entries()
            )
        }
    }

    private fun loadProfile(night: Boolean) = GlassProfileState(
        hue = Prefs.hue(appContext, night),
        sat = Prefs.sat(appContext, night),
        bright = Prefs.bright(appContext, night),
        tint = Prefs.tint(appContext, night),
        dim = Prefs.dim(appContext, night)
    )

    fun setEditingNight(night: Boolean) {
        val profile = loadProfile(night)
        val wallpaperSample = if (_uiState.value.wallpaperTint) {
            Prefs.sampleWallpaperRgb(appContext, profile.bright)
        } else {
            null
        }
        _uiState.update {
            it.copy(
                editingNight = night,
                profile = profile,
                wallpaperSampleRgb = wallpaperSample
            )
        }
    }

    fun togglePreviewQs() {
        _uiState.update { it.copy(previewQsOpen = !it.previewQsOpen) }
    }

    fun setAutoTheme(on: Boolean) {
        Prefs.setAutoTheme(appContext, on)
        _uiState.update { it.copy(autoTheme = on) }
    }

    fun setWallpaperTint(on: Boolean) {
        Prefs.setWallpaperTint(appContext, on)
        val sample = if (on) {
            Prefs.sampleWallpaperRgb(appContext, _uiState.value.profile.bright)
        } else {
            null
        }
        _uiState.update { it.copy(wallpaperTint = on, wallpaperSampleRgb = sample) }
    }

    fun applyPreset(preset: ColourPreset) {
        val night = _uiState.value.editingNight
        Prefs.setHue(appContext, preset.hue, night)
        Prefs.setSat(appContext, preset.sat, night)
        Prefs.setBright(appContext, preset.bright, night)
        val wallpaperSample = if (_uiState.value.wallpaperTint) {
            Prefs.sampleWallpaperRgb(appContext, preset.bright)
        } else {
            null
        }
        _uiState.update {
            it.copy(
                profile = it.profile.copy(
                    hue = preset.hue,
                    sat = preset.sat,
                    bright = preset.bright
                ),
                wallpaperSampleRgb = wallpaperSample
            )
        }
    }

    fun setHue(v: Int) {
        val night = _uiState.value.editingNight
        Prefs.setHue(appContext, v, night)
        _uiState.update { it.copy(profile = it.profile.copy(hue = v)) }
    }

    fun setSat(v: Int) {
        val night = _uiState.value.editingNight
        Prefs.setSat(appContext, v, night)
        _uiState.update { it.copy(profile = it.profile.copy(sat = v)) }
    }

    fun setBright(v: Int) {
        val night = _uiState.value.editingNight
        Prefs.setBright(appContext, v, night)
        val wallpaperSample = if (_uiState.value.wallpaperTint) {
            Prefs.sampleWallpaperRgb(appContext, v)
        } else {
            null
        }
        _uiState.update {
            it.copy(
                profile = it.profile.copy(bright = v),
                wallpaperSampleRgb = wallpaperSample
            )
        }
    }

    fun setTint(v: Int) {
        val night = _uiState.value.editingNight
        Prefs.setTint(appContext, v, night)
        _uiState.update { it.copy(profile = it.profile.copy(tint = v)) }
    }

    fun setDim(v: Int) {
        val night = _uiState.value.editingNight
        Prefs.setDim(appContext, v, night)
        _uiState.update { it.copy(profile = it.profile.copy(dim = v)) }
    }

    fun setBlurRadius(v: Int) {
        Prefs.setBlur(appContext, v)
        _uiState.update { it.copy(blurRadius = v) }
    }

    fun setDimQs(v: Int) {
        Prefs.setDimQs(appContext, v)
        _uiState.update { it.copy(dimQs = v) }
    }

    fun setAnimMs(v: Int) {
        Prefs.setAnimMs(appContext, v)
        _uiState.update { it.copy(animMs = v) }
    }

    fun resetCurrentProfile() {
        val night = _uiState.value.editingNight
        Prefs.resetProfile(appContext, night)
        Prefs.setBlur(appContext, 40)
        Prefs.setDimQs(appContext, 0)
        Prefs.setAnimMs(appContext, 160)
        val reset = loadProfile(night)
        val wallpaperSample = if (_uiState.value.wallpaperTint) {
            Prefs.sampleWallpaperRgb(appContext, reset.bright)
        } else {
            null
        }
        _uiState.update {
            it.copy(
                profile = reset,
                blurRadius = 40,
                dimQs = 0,
                animMs = 160,
                wallpaperSampleRgb = wallpaperSample
            )
        }
    }

    fun setAutoOff(on: Boolean) {
        Prefs.setAutoOff(appContext, on)
        _uiState.update { it.copy(autoOff = on) }
    }

    fun setHomeOnly(on: Boolean) {
        AppFilter.setHomeOnly(appContext, on)
        _uiState.update { it.copy(homeOnly = on) }
    }

    fun openAppPicker(target: AppPickerTarget) {
        _uiState.update { it.copy(activePicker = target) }
        if (_uiState.value.installedApps.isEmpty() && !_uiState.value.loadingApps) {
            loadInstalledApps()
        }
    }

    fun closeAppPicker() {
        _uiState.update { it.copy(activePicker = null) }
    }

    fun saveAppSelection(target: AppPickerTarget, selection: Set<String>) {
        when (target) {
            AppPickerTarget.PROTECTED -> {
                Prefs.setProtectedApps(appContext, selection)
                ShadeBlurService.instance?.refreshWatched()
                _uiState.update { it.copy(protectedApps = selection, activePicker = null) }
            }
            AppPickerTarget.EXCLUDED -> {
                AppFilter.setSkipApps(appContext, selection)
                _uiState.update { it.copy(skipApps = selection, activePicker = null) }
            }
        }
    }

    private fun loadInstalledApps() {
        _uiState.update { it.copy(loadingApps = true) }
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                val pm = appContext.packageManager
                val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                pm.queryIntentActivities(launcher, 0)
                    .map { info ->
                        val pkg = info.activityInfo.packageName
                        val label = info.loadLabel(pm).toString()
                        AppEntry(pkg, label, looksFinancial(pkg, label))
                    }
                    .filter { it.pkg != appContext.packageName }
                    .distinctBy { it.pkg }
                    .sortedWith(
                        compareByDescending<AppEntry> { it.finance }
                            .thenBy { it.label.lowercase() }
                    )
            }
            _uiState.update { it.copy(installedApps = apps, loadingApps = false) }
        }
    }

    fun startCapture(format: CaptureFormat, onCaptured: (String) -> Unit, onNoService: () -> Unit) {
        if (ShadeBlurService.instance == null) {
            onNoService()
            return
        }
        captureJob?.cancel()
        captureJob = viewModelScope.launch {
            _uiState.update { it.copy(captureFormat = format, captureCountdown = 4) }
            for (sec in 4 downTo 1) {
                _uiState.update { it.copy(captureCountdown = sec) }
                delay(1000L)
            }
            val service = ShadeBlurService.instance
            if (service == null) {
                _uiState.update { it.copy(captureCountdown = 0) }
                onNoService()
                return@launch
            }
            val result = if (format == CaptureFormat.TEXT) {
                service.dumpWindows()
            } else {
                service.captureJson()
            }
            _uiState.update { it.copy(captureCountdown = 0, captureOutput = result) }
            onCaptured(result)
        }
    }

    fun clearEventLog() {
        EventLog.clear()
    }

    private fun looksFinancial(pkg: String, label: String): Boolean {
        val text = "$pkg $label".lowercase()
        return FINANCE_WORDS.any { text.contains(it) }
    }

    companion object {
        val PRESETS = listOf(
            ColourPreset("Frost", 0, 0, 50),
            ColourPreset("Ice", 0, 0, 95),
            ColourPreset("Obsidian", 0, 0, 10),
            ColourPreset("Cobalt", 215, 48, 72),
            ColourPreset("Emerald", 152, 42, 62),
            ColourPreset("Velvet", 270, 48, 66),
            ColourPreset("Amber", 30, 48, 75),
            ColourPreset("Rose", 340, 45, 76)
        )

        private val FINANCE_WORDS = listOf(
            "bank", "wallet", "paisa", "payment", "pay", "cash", "finance", "money", "credit",
            "remit", "meezan", "hbl", "ubl", "alfalah", "allied", "faysal", "nbp", "jazz",
            "sadapay", "nayapay", "raast"
        )
    }
}
