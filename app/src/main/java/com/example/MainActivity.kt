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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppPickerTarget
import com.example.ui.CaptureFormat
import com.example.ui.DiagnosticsTab
import com.example.ui.GlassStudioTab
import com.example.ui.GlassStudioViewModel
import com.example.ui.ProtectionAndFiltersTab
import com.example.ui.SearchableAppPickerSheet
import com.example.ui.theme.TranslucentNotifyTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class StudioTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    STUDIO("Glass", Icons.Rounded.Layers, Icons.Outlined.Layers, "nav_studio"),
    PROTECTION("Protection", Icons.Rounded.Shield, Icons.Outlined.Shield, "nav_protection"),
    DIAGNOSTICS("Diagnostics", Icons.Rounded.BugReport, Icons.Outlined.BugReport, "nav_diagnostics")
}

class MainActivity : ComponentActivity() {
    private val viewModel: GlassStudioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TranslucentNotifyTheme {
                GlassStudioApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun GlassStudioApp(viewModel: GlassStudioViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var currentTab by rememberSaveable { mutableStateOf(StudioTab.STUDIO) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshAll()
        scope.launch {
            snackbarHostState.showSnackbar(
                if (granted) "Notifications enabled." else "Notification permission denied."
            )
        }
    }

    BackHandler(enabled = currentTab != StudioTab.STUDIO && uiState.activePicker == null) {
        currentTab = StudioTab.STUDIO
    }

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun copyToClipboard(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("capture", text))
        showMessage("Copied to clipboard.")
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        StudioTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        StudioTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                ) {
                    val contentModifier = Modifier.widthIn(max = 720.dp)
                    when (currentTab) {
                        StudioTab.STUDIO -> GlassStudioTab(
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
                            onTurnDetectorOn = { Detector.openEnablePage(context) },
                            onTurnDetectorOff = {
                                if (Detector.turnOff(context, "Turned off in the app")) {
                                    showMessage("Detector switched off.")
                                    scope.launch {
                                        delay(400)
                                        viewModel.refreshAll()
                                    }
                                } else {
                                    showMessage("The detector is already off.")
                                }
                            },
                            onTestGlass = {
                                val service = ShadeBlurService.instance
                                when {
                                    service == null -> showMessage("Turn on the shade detector first.")
                                    !Settings.canDrawOverlays(context) -> showMessage("Allow display over other apps first.")
                                    else -> service.preview(qs = uiState.previewQsOpen)
                                }
                            },
                            onSetEditingNight = viewModel::setEditingNight,
                            onTogglePreviewQs = viewModel::togglePreviewQs,
                            onSetAutoTheme = viewModel::setAutoTheme,
                            onSetWallpaperTint = viewModel::setWallpaperTint,
                            onSelectPreset = viewModel::applyPreset,
                            onHueChange = viewModel::setHue,
                            onSatChange = viewModel::setSat,
                            onBrightChange = viewModel::setBright,
                            onTintChange = viewModel::setTint,
                            onDimChange = viewModel::setDim,
                            onBlurChange = viewModel::setBlurRadius,
                            onDimQsChange = viewModel::setDimQs,
                            onAnimMsChange = viewModel::setAnimMs,
                            onResetProfile = viewModel::resetCurrentProfile,
                            modifier = contentModifier
                        )

                        StudioTab.PROTECTION -> ProtectionAndFiltersTab(
                            uiState = uiState,
                            onSetAutoOff = viewModel::setAutoOff,
                            onSetHomeOnly = viewModel::setHomeOnly,
                            onOpenPicker = viewModel::openAppPicker,
                            onRequestBatteryOptimization = {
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
                                        showMessage("Open Settings > Apps > Translucent Notify > Battery to allow background use.")
                                    }
                                }
                            },
                            onRequestNotifications = {
                                if (Build.VERSION.SDK_INT >= 33) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    showMessage("Notifications are already allowed on this Android version.")
                                }
                            },
                            modifier = contentModifier
                        )

                        StudioTab.DIAGNOSTICS -> DiagnosticsTab(
                            uiState = uiState,
                            onCaptureText = {
                                viewModel.startCapture(
                                    format = CaptureFormat.TEXT,
                                    onCaptured = { copyToClipboard(it) },
                                    onNoService = { showMessage("Turn on the shade detector first.") }
                                )
                            },
                            onCaptureJson = {
                                viewModel.startCapture(
                                    format = CaptureFormat.JSON,
                                    onCaptured = { copyToClipboard(it) },
                                    onNoService = { showMessage("Turn on the shade detector first.") }
                                )
                            },
                            onCopyText = ::copyToClipboard,
                            onClearLog = viewModel::clearEventLog,
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }

    val activePicker = uiState.activePicker
    if (activePicker != null) {
        val initialSelection = if (activePicker == AppPickerTarget.PROTECTED) {
            uiState.protectedApps
        } else {
            uiState.skipApps
        }
        SearchableAppPickerSheet(
            target = activePicker,
            apps = uiState.installedApps,
            loading = uiState.loadingApps,
            initialSelection = initialSelection,
            onDismiss = viewModel::closeAppPicker,
            onSave = { selected ->
                viewModel.saveAppSelection(activePicker, selected)
                showMessage("Saved ${selected.size} app(s).")
            }
        )
    }
}
