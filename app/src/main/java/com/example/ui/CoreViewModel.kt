package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FrostTone
import com.example.NativeBlurMode
import com.example.PanelMode
import com.example.Prefs
import com.example.ProtectedApps
import com.example.ShadeAutoService
import com.example.ShizukuEngine
import com.example.ShizukuStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CoreUiState(
    val crossWindowBlurEnabled: Boolean = true,
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
    val nativeBlurMode: NativeBlurMode = NativeBlurMode.LIVE_GLASS,
    val activeGaussLevel: String? = null,
    val applyingNative: Boolean = false,
    val autoServiceRunning: Boolean = false,
    val pausedAppPkg: String? = null,
    val pausedAppLabel: String? = null,
    val autoPauseEnabled: Boolean = true,
    val shizukuAutoResume: Boolean = true,
    val protectedPackages: Set<String> = ProtectedApps.DEFAULT_PACKAGES,
    val blurRadius: Int = Prefs.DEFAULT_BLUR,
    val tintOpacity: Int = Prefs.DEFAULT_TINT,
    val dimAmount: Int = Prefs.DEFAULT_DIM,
    val tone: FrostTone = FrostTone.DARK,
    val panelMode: PanelMode = PanelMode.NOTIFICATIONS
)

class CoreViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext: Context = application.applicationContext
    private val _uiState = MutableStateFlow(CoreUiState())
    val uiState: StateFlow<CoreUiState> = _uiState.asStateFlow()

    init {
        ShizukuEngine.init()
        refreshAll()
        viewModelScope.launch {
            ShizukuEngine.status.collect { status ->
                _uiState.update { it.copy(shizukuStatus = status) }
                if (status == ShizukuStatus.READY) {
                    readCurrentGaussLevel()
                }
            }
        }
        viewModelScope.launch {
            ShadeAutoService.running.collect { running ->
                _uiState.update {
                    it.copy(
                        autoServiceRunning = running,
                        pausedAppPkg = Prefs.pausedAppPkg(appContext),
                        pausedAppLabel = Prefs.pausedAppLabel(appContext)
                    )
                }
            }
        }
    }

    fun refreshAll() {
        val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val blurEnabled = if (Build.VERSION.SDK_INT >= 31) {
            wm.isCrossWindowBlurEnabled
        } else {
            false
        }
        val shizukuStatus = ShizukuEngine.refreshStatus()
        _uiState.update {
            it.copy(
                crossWindowBlurEnabled = blurEnabled,
                shizukuStatus = shizukuStatus,
                nativeBlurMode = Prefs.nativeBlurMode(appContext),
                autoServiceRunning = ShadeAutoService.instance != null,
                pausedAppPkg = Prefs.pausedAppPkg(appContext),
                pausedAppLabel = Prefs.pausedAppLabel(appContext),
                autoPauseEnabled = Prefs.autoPauseEnabled(appContext),
                shizukuAutoResume = Prefs.shizukuAutoResume(appContext),
                protectedPackages = Prefs.protectedPackages(appContext),
                blurRadius = Prefs.blur(appContext),
                tintOpacity = Prefs.tint(appContext),
                dimAmount = Prefs.dim(appContext),
                tone = Prefs.tone(appContext),
                panelMode = Prefs.panelMode(appContext)
            )
        }
        if (shizukuStatus == ShizukuStatus.READY) {
            readCurrentGaussLevel()
        }
    }

    private fun readCurrentGaussLevel() {
        viewModelScope.launch {
            val level = ShizukuEngine.readGaussBlurLevel(appContext)
            if (!level.isNullOrBlank()) {
                _uiState.update { it.copy(activeGaussLevel = level) }
            }
        }
    }

    fun setNativeBlurMode(mode: NativeBlurMode) {
        Prefs.setNativeBlurMode(appContext, mode)
        _uiState.update { it.copy(nativeBlurMode = mode) }
    }

    fun applyNativeBlur(onResult: (String) -> Unit) {
        val mode = _uiState.value.nativeBlurMode
        _uiState.update { it.copy(applyingNative = true) }
        viewModelScope.launch {
            val result = ShizukuEngine.applyNativeBlur(appContext, mode)
            result.onSuccess { readBack ->
                _uiState.update { it.copy(applyingNative = false, activeGaussLevel = readBack) }
                onResult("Applied ${mode.label} (gaussblur_level=$readBack). SystemUI restarted.")
            }.onFailure { err ->
                _uiState.update { it.copy(applyingNative = false) }
                onResult(err.message ?: "Could not apply native blur via Shizuku.")
            }
        }
    }

    fun toggleShadeAutoViaShizuku(enable: Boolean, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = ShizukuEngine.setShadeAutoEnabled(appContext, enable)
            if (!enable && !ok) {
                ShadeAutoService.instance?.disableSelf()
            }
            refreshAll()
            onDone(ok)
        }
    }

    fun setAutoPauseEnabled(enabled: Boolean) {
        Prefs.setAutoPauseEnabled(appContext, enabled)
        _uiState.update { it.copy(autoPauseEnabled = enabled) }
        ShadeAutoService.instance?.refreshWatchedPackages()
    }

    fun setShizukuAutoResume(enabled: Boolean) {
        Prefs.setShizukuAutoResume(appContext, enabled)
        _uiState.update { it.copy(shizukuAutoResume = enabled) }
    }

    fun toggleProtectedPackage(pkg: String) {
        val updated = _uiState.value.protectedPackages.toMutableSet()
        if (pkg in updated) updated.remove(pkg) else updated.add(pkg)
        Prefs.setProtectedPackages(appContext, updated)
        _uiState.update { it.copy(protectedPackages = updated) }
        ShadeAutoService.instance?.refreshWatchedPackages()
    }

    fun addCustomProtectedPackage(rawPkg: String): Boolean {
        val pkg = rawPkg.trim()
        if (!ProtectedApps.isValidPackageName(pkg)) return false
        val updated = _uiState.value.protectedPackages + pkg
        Prefs.setProtectedPackages(appContext, updated)
        _uiState.update { it.copy(protectedPackages = updated) }
        ShadeAutoService.instance?.refreshWatchedPackages()
        return true
    }

    fun setBlurRadius(v: Int) {
        Prefs.setBlur(appContext, v)
        _uiState.update { it.copy(blurRadius = v) }
    }

    fun setTintOpacity(v: Int) {
        Prefs.setTint(appContext, v)
        _uiState.update { it.copy(tintOpacity = v) }
    }

    fun setDimAmount(v: Int) {
        Prefs.setDim(appContext, v)
        _uiState.update { it.copy(dimAmount = v) }
    }

    fun setTone(tone: FrostTone) {
        Prefs.setTone(appContext, tone)
        _uiState.update { it.copy(tone = tone) }
    }

    fun setPanelMode(mode: PanelMode) {
        Prefs.setPanelMode(appContext, mode)
        _uiState.update { it.copy(panelMode = mode) }
    }

    fun resetBlur() {
        Prefs.reset(appContext)
        _uiState.update {
            it.copy(
                blurRadius = Prefs.DEFAULT_BLUR,
                tintOpacity = Prefs.DEFAULT_TINT,
                dimAmount = Prefs.DEFAULT_DIM,
                tone = FrostTone.DARK
            )
        }
    }
}
