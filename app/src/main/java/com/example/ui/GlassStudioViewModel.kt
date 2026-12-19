package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.EdgeHandleService
import com.example.EdgeZone
import com.example.EventLog
import com.example.Frost
import com.example.NotificationStore
import com.example.Prefs
import com.example.ShadeTriggerController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class BlurSupportMode {
    SUPPORTED,
    SYSTEM_DISABLED,
    UNSUPPORTED_API
}

data class ColourPreset(
    val name: String,
    val hue: Int,
    val sat: Int,
    val bright: Int
)

data class GlassProfileState(
    val hue: Int = 0,
    val sat: Int = 0,
    val bright: Int = 50,
    val tint: Int = 35,
    val dim: Int = 0
)

data class GlassStudioUiState(
    val notificationAccessGranted: Boolean = false,
    val listenerConnected: Boolean = false,
    val activeNotificationCount: Int = 0,
    val canDrawOverlays: Boolean = false,
    val notificationsGranted: Boolean = true,
    val blurMode: BlurSupportMode = BlurSupportMode.UNSUPPORTED_API,
    val editingNight: Boolean = false,
    val autoTheme: Boolean = false,
    val wallpaperTint: Boolean = false,
    val wallpaperSampleRgb: Int? = null,
    val profile: GlassProfileState = GlassProfileState(),
    val blurRadius: Int = 40,
    val dimQs: Int = 0,
    val animMs: Int = 160,
    val previewQsOpen: Boolean = false,
    val edgeHandleEnabled: Boolean = false,
    val edgeServiceRunning: Boolean = false,
    val edgeZone: EdgeZone = EdgeZone.CENTER,
    val edgeWidthPct: Int = 40,
    val edgeHeightDp: Int = 24,
    val persistentTriggerNotif: Boolean = false,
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

    init {
        refreshAll()
        viewModelScope.launch {
            NotificationStore.connected.collect { connected ->
                _uiState.update {
                    it.copy(
                        listenerConnected = connected,
                        notificationAccessGranted = NotificationStore.isAccessEnabled(appContext)
                    )
                }
            }
        }
        viewModelScope.launch {
            NotificationStore.notifications.collect { list ->
                _uiState.update { it.copy(activeNotificationCount = list.size) }
            }
        }
        viewModelScope.launch {
            ShadeTriggerController.edgeRunning.collect { running ->
                _uiState.update { it.copy(edgeServiceRunning = running) }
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

        val bright = Prefs.bright(appContext, night)
        val wallpaperTint = Prefs.wallpaperTint(appContext)
        val wallpaperSample = if (wallpaperTint) {
            Prefs.sampleWallpaperRgb(appContext, bright)
        } else {
            null
        }

        _uiState.update {
            it.copy(
                notificationAccessGranted = NotificationStore.isAccessEnabled(appContext),
                listenerConnected = NotificationStore.connected.value,
                activeNotificationCount = NotificationStore.notifications.value.size,
                canDrawOverlays = Settings.canDrawOverlays(appContext),
                notificationsGranted = notificationsGranted,
                blurMode = blurMode,
                autoTheme = Prefs.autoTheme(appContext),
                wallpaperTint = wallpaperTint,
                wallpaperSampleRgb = wallpaperSample,
                profile = loadProfile(night),
                blurRadius = Prefs.blur(appContext),
                dimQs = Prefs.dimQs(appContext),
                animMs = Prefs.animMs(appContext),
                edgeHandleEnabled = Prefs.edgeHandleEnabled(appContext),
                edgeServiceRunning = EdgeHandleService.instance != null,
                edgeZone = Prefs.edgeZone(appContext),
                edgeWidthPct = Prefs.edgeWidthPct(appContext),
                edgeHeightDp = Prefs.edgeHeightDp(appContext),
                persistentTriggerNotif = Prefs.persistentTriggerNotif(appContext),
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
        Prefs.setHue(appContext, v, _uiState.value.editingNight)
        _uiState.update { it.copy(profile = it.profile.copy(hue = v)) }
    }

    fun setSat(v: Int) {
        Prefs.setSat(appContext, v, _uiState.value.editingNight)
        _uiState.update { it.copy(profile = it.profile.copy(sat = v)) }
    }

    fun setBright(v: Int) {
        Prefs.setBright(appContext, v, _uiState.value.editingNight)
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
        Prefs.setTint(appContext, v, _uiState.value.editingNight)
        _uiState.update { it.copy(profile = it.profile.copy(tint = v)) }
    }

    fun setDim(v: Int) {
        Prefs.setDim(appContext, v, _uiState.value.editingNight)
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

    fun setEdgeHandleEnabled(on: Boolean): Boolean {
        return if (on) {
            val started = ShadeTriggerController.startEdgeHandle(appContext)
            if (started) {
                _uiState.update { it.copy(edgeHandleEnabled = true) }
            }
            started
        } else {
            ShadeTriggerController.stopEdgeHandle(appContext)
            _uiState.update { it.copy(edgeHandleEnabled = false, edgeServiceRunning = false) }
            true
        }
    }

    fun setEdgeZone(zone: EdgeZone) {
        Prefs.setEdgeZone(appContext, zone)
        ShadeTriggerController.refreshEdgeHandleLayout(appContext)
        _uiState.update { it.copy(edgeZone = zone) }
    }

    fun setEdgeWidthPct(pct: Int) {
        Prefs.setEdgeWidthPct(appContext, pct)
        ShadeTriggerController.refreshEdgeHandleLayout(appContext)
        _uiState.update { it.copy(edgeWidthPct = pct) }
    }

    fun setEdgeHeightDp(dp: Int) {
        Prefs.setEdgeHeightDp(appContext, dp)
        ShadeTriggerController.refreshEdgeHandleLayout(appContext)
        _uiState.update { it.copy(edgeHeightDp = dp) }
    }

    fun setPersistentTriggerNotif(on: Boolean) {
        ShadeTriggerController.syncPersistentTriggerNotification(appContext, on)
        _uiState.update { it.copy(persistentTriggerNotif = on) }
    }

    fun buildDiagnosticReport(): String {
        val state = _uiState.value
        val sb = StringBuilder()
        sb.append("Translucent Notify Diagnostic Report\n")
        sb.append("sdk=${Build.VERSION.SDK_INT} model=${Build.MANUFACTURER} ${Build.MODEL}\n")
        sb.append("accessibilityService=NONE (removed)\n")
        sb.append("notificationAccess=${state.notificationAccessGranted} listenerConnected=${state.listenerConnected} activeNotifs=${state.activeNotificationCount}\n")
        sb.append("blurMode=${state.blurMode} blurRadius=${state.blurRadius}dp animMs=${state.animMs}ms\n")
        sb.append("edgeHandleEnabled=${state.edgeHandleEnabled} edgeRunning=${state.edgeServiceRunning} overlayGranted=${state.canDrawOverlays} zone=${state.edgeZone}\n")
        sb.append("persistentTriggerNotif=${state.persistentTriggerNotif}\n\n")
        sb.append("--- flight recorder (newest last) ---\n")
        sb.append(EventLog.dump().ifBlank { "(empty)\n" })
        return sb.toString()
    }

    fun clearEventLog() {
        EventLog.clear()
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
    }
}
