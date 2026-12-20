package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BankDetector
import com.example.DetectedBank
import com.example.Detector
import com.example.Prefs
import com.example.ShadeBlurService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CoreUiState(
    val canDrawOverlays: Boolean = false,
    val serviceRunning: Boolean = false,
    val notificationsGranted: Boolean = true,
    val crossWindowBlurEnabled: Boolean = true,
    val hasWriteSecureSettings: Boolean = false,
    val hasUsageAccess: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val blurRadius: Int = Prefs.DEFAULT_BLUR,
    val tintOpacity: Int = Prefs.DEFAULT_TINT,
    val dimAmount: Int = Prefs.DEFAULT_DIM,
    val autoOffBanks: Boolean = true,
    val detectedBanks: List<DetectedBank> = emptyList(),
    val scanningBanks: Boolean = false
) {
    val fullAutoReady: Boolean
        get() = hasWriteSecureSettings && hasUsageAccess
}

class CoreViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext: Context = application.applicationContext
    private val _uiState = MutableStateFlow(CoreUiState())
    val uiState: StateFlow<CoreUiState> = _uiState.asStateFlow()

    init {
        refreshAll()
        scanBanks()
        viewModelScope.launch {
            Detector.serviceRunning.collect { running ->
                _uiState.update { it.copy(serviceRunning = running) }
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
        val notificationsGranted = if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val pm = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        val batteryUnrestricted = pm.isIgnoringBatteryOptimizations(appContext.packageName)

        _uiState.update {
            it.copy(
                canDrawOverlays = Settings.canDrawOverlays(appContext),
                serviceRunning = ShadeBlurService.instance != null,
                notificationsGranted = notificationsGranted,
                crossWindowBlurEnabled = blurEnabled,
                hasWriteSecureSettings = Detector.canAutoToggle(appContext),
                hasUsageAccess = Detector.hasUsageAccess(appContext),
                batteryUnrestricted = batteryUnrestricted,
                blurRadius = Prefs.blur(appContext),
                tintOpacity = Prefs.tint(appContext),
                dimAmount = Prefs.dim(appContext),
                autoOffBanks = Prefs.autoOffBanks(appContext)
            )
        }
    }

    fun scanBanks() {
        _uiState.update { it.copy(scanningBanks = true) }
        viewModelScope.launch {
            val found = withContext(Dispatchers.IO) { BankDetector.scan(appContext) }
            _uiState.update { it.copy(detectedBanks = found, scanningBanks = false) }
            ShadeBlurService.instance?.refreshWatched()
        }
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

    fun resetBlur() {
        Prefs.reset(appContext)
        _uiState.update {
            it.copy(
                blurRadius = Prefs.DEFAULT_BLUR,
                tintOpacity = Prefs.DEFAULT_TINT,
                dimAmount = Prefs.DEFAULT_DIM
            )
        }
    }

    fun setAutoOffBanks(on: Boolean) {
        Prefs.setAutoOffBanks(appContext, on)
        _uiState.update { it.copy(autoOffBanks = on) }
        ShadeBlurService.instance?.refreshWatched()
    }
}
