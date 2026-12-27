package com.example

import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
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
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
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
                    showMessage("Reset sheet appearance to defaults.")
                },
                onAddShortcut = {
                    pinHomeShortcut(context, uiState.panelMode, ::showMessage)
                },
                onAddWidget = {
                    pinHomeWidget(context, ::showMessage)
                },
                onAddQuickSettingsTile = {
                    requestQuickSettingsTile(context, ::showMessage)
                },
                modifier = Modifier.widthIn(max = 640.dp)
            )
        }
    }
}

private fun pinHomeShortcut(
    context: Context,
    mode: PanelMode,
    onResult: (String) -> Unit
) {
    if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
        onResult("Long-press the app icon to drag a shortcut to your home screen.")
        return
    }
    val shortcut = ShortcutInfoCompat.Builder(context, "blur_sheet_${mode.key}")
        .setShortLabel(context.getString(R.string.shortcut_sheet_short))
        .setLongLabel(context.getString(R.string.shortcut_sheet_long))
        .setIcon(IconCompat.createWithResource(context, R.drawable.ic_tile))
        .setIntent(BackdropActivity.createIntent(context, mode = mode))
        .build()

    val requested = runCatching {
        ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }.getOrDefault(false)

    onResult(
        if (requested) "Confirm on your home screen to add the shortcut."
        else "Long-press the app icon to drag a shortcut to your home screen."
    )
}

private fun pinHomeWidget(
    context: Context,
    onResult: (String) -> Unit
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
        onResult("Add the Blur Sheet widget from your launcher's widget picker.")
        return
    }
    val manager = AppWidgetManager.getInstance(context)
    if (!manager.isRequestPinAppWidgetSupported) {
        onResult("Add the Blur Sheet widget from your launcher's widget picker.")
        return
    }
    val provider = ComponentName(context, BlurSheetWidget::class.java)
    val requested = runCatching {
        manager.requestPinAppWidget(provider, null, null)
    }.getOrDefault(false)
    onResult(
        if (requested) "Confirm on your home screen to add the Blur Sheet widget."
        else "Add the Blur Sheet widget from your launcher's widget picker."
    )
}

private fun requestQuickSettingsTile(
    context: Context,
    onResult: (String) -> Unit
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val statusBar = context.getSystemService(StatusBarManager::class.java)
        if (statusBar != null) {
            statusBar.requestAddTileService(
                ComponentName(context, BlurSheetTile::class.java),
                context.getString(R.string.tile_label),
                Icon.createWithResource(context, R.drawable.ic_tile),
                context.mainExecutor
            ) { code ->
                when (code) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                        onResult("Blur sheet tile added to Quick Settings.")
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                        onResult("Blur sheet tile is already in Quick Settings.")
                    else ->
                        onResult("Edit Quick Settings to add the \"Blur sheet\" tile.")
                }
            }
            return
        }
    }
    onResult("Pull down Quick Settings, tap Edit, and add the \"Blur sheet\" tile.")
}
