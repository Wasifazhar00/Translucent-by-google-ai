package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.lifecycle.AndroidViewModel
import com.example.FrostTone
import com.example.PanelMode
import com.example.Prefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CoreUiState(
    val crossWindowBlurEnabled: Boolean = true,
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
        refreshAll()
    }

    fun refreshAll() {
        val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val blurEnabled = if (Build.VERSION.SDK_INT >= 31) {
            wm.isCrossWindowBlurEnabled
        } else {
            false
        }
        _uiState.update {
            it.copy(
                crossWindowBlurEnabled = blurEnabled,
                blurRadius = Prefs.blur(appContext),
                tintOpacity = Prefs.tint(appContext),
                dimAmount = Prefs.dim(appContext),
                tone = Prefs.tone(appContext),
                panelMode = Prefs.panelMode(appContext)
            )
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
