package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.CoreScreen
import com.example.ui.CoreViewModel
import com.example.ui.theme.TranslucentNotifyTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: CoreViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ShizukuEngine.init()
        enableEdgeToEdge()
        setContent {
            TranslucentNotifyTheme {
                TranslucentNotifyApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun TranslucentNotifyApp(viewModel: CoreViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            CoreScreen(
                uiState = uiState,
                onSelectNativeMode = viewModel::setNativeBlurMode,
                onApplyNativeBlur = {
                    viewModel.applyNativeBlur(::showMessage)
                },
                onRequestShizuku = {
                    if (!ShizukuEngine.requestPermission()) {
                        showMessage("Start Shizuku first, or use the ADB command below.")
                    }
                },
                onCopyAdbCommand = { cmd ->
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("adb_command", cmd))
                    showMessage("ADB command copied to clipboard.")
                },
                onEnableAutoDetector = {
                    if (ShizukuEngine.isReady()) {
                        viewModel.toggleShadeAutoViaShizuku(true) { ok ->
                            if (ok) {
                                showMessage("Auto-sheet enabled via Shizuku.")
                            } else {
                                ShadeAutoService.openAccessibilitySettings(context)
                            }
                        }
                    } else {
                        ShadeAutoService.openAccessibilitySettings(context)
                    }
                },
                onDisableAutoDetector = {
                    if (ShizukuEngine.isReady()) {
                        viewModel.toggleShadeAutoViaShizuku(false) {
                            showMessage("Auto-sheet paused.")
                        }
                    } else {
                        ShadeAutoService.instance?.disableSelf()
                        viewModel.refreshAll()
                        showMessage("Auto-sheet paused.")
                    }
                },
                onSetAutoPause = viewModel::setAutoPauseEnabled,
                onSetShizukuAutoResume = viewModel::setShizukuAutoResume,
                onToggleProtectedPackage = viewModel::toggleProtectedPackage,
                onAddCustomPackage = { raw ->
                    val ok = viewModel.addCustomProtectedPackage(raw)
                    if (ok) showMessage("Added protected app.")
                    ok
                },
                onOpenBlurSheet = {
                    val intent = BackdropActivity.createIntent(
                        context = context,
                        mode = uiState.panelMode
                    )
                    runCatching { context.startActivity(intent) }.onFailure {
                        showMessage("Unable to open blur sheet.")
                    }
                },
                onPreviewSheet = {
                    val intent = BackdropActivity.createIntent(
                        context = context,
                        preview = true
                    )
                    runCatching { context.startActivity(intent) }.onFailure {
                        showMessage("Unable to open preview.")
                    }
                },
                onBlurChange = viewModel::setBlurRadius,
                onTintChange = viewModel::setTintOpacity,
                onDimChange = viewModel::setDimAmount,
                onToneChange = viewModel::setTone,
                onPanelModeChange = viewModel::setPanelMode,
                onResetBlur = {
                    viewModel.resetBlur()
                    showMessage("Reset fallback sheet defaults.")
                },
                modifier = Modifier.widthIn(max = 640.dp)
            )
        }
    }
}
