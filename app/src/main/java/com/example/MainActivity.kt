package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: CoreViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshAll()
        showMessage(
            if (granted) "Notifications enabled." else "Notification permission denied."
        )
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
                onOpenOverlaySettings = {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    }.onFailure {
                        showMessage("Unable to open overlay settings.")
                    }
                },
                onTurnDetectorOn = {
                    val instant = Detector.enableNowOrOpenPage(context)
                    if (instant) {
                        showMessage("Shade detector enabled.")
                        scope.launch {
                            delay(400)
                            viewModel.refreshAll()
                        }
                    }
                },
                onTurnDetectorOff = {
                    if (Detector.turnOff(context, "Paused in the app")) {
                        showMessage("Shade detector paused.")
                        scope.launch {
                            delay(400)
                            viewModel.refreshAll()
                        }
                    } else {
                        showMessage("Shade detector is already off.")
                    }
                },
                onTestBlur = {
                    val service = ShadeBlurService.instance
                    when {
                        service == null -> showMessage("Enable the shade detector first.")
                        !Settings.canDrawOverlays(context) -> showMessage("Allow display over other apps first.")
                        else -> service.preview()
                    }
                },
                onBlurChange = viewModel::setBlurRadius,
                onTintChange = viewModel::setTintOpacity,
                onDimChange = viewModel::setDimAmount,
                onResetBlur = viewModel::resetBlur,
                onSetAutoOffBanks = viewModel::setAutoOffBanks,
                onRescanBanks = {
                    viewModel.scanBanks()
                    showMessage("Re-scanned installed banking apps.")
                },
                onOpenUsageAccess = { Detector.openUsageAccessPage(context) },
                onRequestBatteryUnrestricted = {
                    val direct = runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    }
                    if (direct.isFailure) {
                        val fallback = runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            )
                        }
                        if (fallback.isFailure) {
                            showMessage("Open Settings > Apps > Translucent Notify > Battery.")
                        }
                    }
                },
                onRequestNotifications = {
                    if (Build.VERSION.SDK_INT >= 33) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        showMessage("Notifications are already allowed.")
                    }
                },
                onCopyAdbCommand = { cmd ->
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("adb_command", cmd))
                    showMessage("ADB command copied to clipboard.")
                },
                modifier = Modifier.widthIn(max = 640.dp)
            )
        }
    }
}
