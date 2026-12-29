package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.Frost
import com.example.FrostTone
import com.example.NativeBlurMode
import com.example.PanelMode
import com.example.ProtectedApps
import com.example.ShizukuEngine
import com.example.ShizukuStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusGood
import com.example.ui.theme.StatusOff
import com.example.ui.theme.StatusWarn
import kotlin.math.roundToInt

@Composable
fun CoreScreen(
    uiState: CoreUiState,
    onSelectNativeMode: (NativeBlurMode) -> Unit,
    onApplyNativeBlur: () -> Unit,
    onRequestShizuku: () -> Unit,
    onCopyAdbCommand: (String) -> Unit,
    onEnableAutoDetector: () -> Unit,
    onDisableAutoDetector: () -> Unit,
    onSetAutoPause: (Boolean) -> Unit,
    onSetShizukuAutoResume: (Boolean) -> Unit,
    onToggleProtectedPackage: (String) -> Unit,
    onAddCustomPackage: (String) -> Boolean,
    onOpenBlurSheet: () -> Unit,
    onPreviewSheet: () -> Unit,
    onBlurChange: (Int) -> Unit,
    onTintChange: (Int) -> Unit,
    onDimChange: (Int) -> Unit,
    onToneChange: (FrostTone) -> Unit,
    onPanelModeChange: (PanelMode) -> Unit,
    onResetBlur: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            NativeSystemBlurCard(
                uiState = uiState,
                onSelectNativeMode = onSelectNativeMode,
                onApplyNativeBlur = onApplyNativeBlur,
                onRequestShizuku = onRequestShizuku,
                onCopyAdbCommand = onCopyAdbCommand
            )
        }

        item {
            AutoSheetEngineCard(
                uiState = uiState,
                onEnableAutoDetector = onEnableAutoDetector,
                onDisableAutoDetector = onDisableAutoDetector,
                onSetAutoPause = onSetAutoPause,
                onSetShizukuAutoResume = onSetShizukuAutoResume,
                onToggleProtectedPackage = onToggleProtectedPackage,
                onAddCustomPackage = onAddCustomPackage,
                onPanelModeChange = onPanelModeChange
            )
        }

        item {
            SheetAppearanceCard(
                uiState = uiState,
                onOpenBlurSheet = onOpenBlurSheet,
                onPreviewSheet = onPreviewSheet,
                onToneChange = onToneChange,
                onBlurChange = onBlurChange,
                onTintChange = onTintChange,
                onDimChange = onDimChange,
                onResetBlur = onResetBlur
            )
        }

        item {
            PermissionFootprintCard()
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NativeSystemBlurCard(
    uiState: CoreUiState,
    onSelectNativeMode: (NativeBlurMode) -> Unit,
    onApplyNativeBlur: () -> Unit,
    onRequestShizuku: () -> Unit,
    onCopyAdbCommand: (String) -> Unit
) {
    val adbCmd = ShizukuEngine.adbCommandFor(uiState.nativeBlurMode)
    val pillLabel = when (uiState.shizukuStatus) {
        ShizukuStatus.READY -> "SHIZUKU READY"
        ShizukuStatus.NEEDS_PERMISSION -> "ALLOW SHIZUKU"
        ShizukuStatus.NOT_RUNNING -> "ADB / SHIZUKU"
    }
    val pillColor = when (uiState.shizukuStatus) {
        ShizukuStatus.READY -> StatusGood
        ShizukuStatus.NEEDS_PERMISSION -> StatusWarn
        ShizukuStatus.NOT_RUNNING -> Color(0xFF84C5FF)
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                            Color.Transparent
                        )
                    )
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Native System Blur",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Best fix for OxygenOS / ColorOS / Realme UI · 100% automatic, zero Accessibility",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(label = pillLabel, color = pillColor)
            }

            if (!uiState.activeGaussLevel.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusGood.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Current device level: debug.systemui.gaussblur_level = ${uiState.activeGaussLevel}",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusGood,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                NativeBlurMode.entries.forEach { mode ->
                    FilterChip(
                        selected = uiState.nativeBlurMode == mode,
                        onClick = { onSelectNativeMode(mode) },
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("native_mode_${mode.level}")
                    )
                }
            }

            Text(
                text = uiState.nativeBlurMode.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when (uiState.shizukuStatus) {
                ShizukuStatus.READY -> {
                    Button(
                        onClick = onApplyNativeBlur,
                        enabled = !uiState.applyingNative,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("apply_native_blur_button")
                    ) {
                        if (uiState.applyingNative) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Applying...")
                        } else {
                            Text("Apply ${uiState.nativeBlurMode.label} Now")
                        }
                    }
                }
                ShizukuStatus.NEEDS_PERMISSION -> {
                    Button(
                        onClick = onRequestShizuku,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("grant_shizuku_button")
                    ) {
                        Text("Authorize Shizuku")
                    }
                }
                ShizukuStatus.NOT_RUNNING -> {
                    Text(
                        text = "Tip: Start Shizuku for 1-tap apply, OR run the command below once from a PC (then turn Wireless/USB Debugging OFF — blur stays on until reboot, safe for banking apps).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                ) {
                    Text(
                        text = adbCmd,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                    )
                    IconButton(
                        onClick = { onCopyAdbCommand(adbCmd) },
                        modifier = Modifier.testTag("copy_adb_cmd_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy ADB command",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoSheetEngineCard(
    uiState: CoreUiState,
    onEnableAutoDetector: () -> Unit,
    onDisableAutoDetector: () -> Unit,
    onSetAutoPause: (Boolean) -> Unit,
    onSetShizukuAutoResume: (Boolean) -> Unit,
    onToggleProtectedPackage: (String) -> Unit,
    onAddCustomPackage: (String) -> Boolean,
    onPanelModeChange: (PanelMode) -> Unit
) {
    var customPkg by remember { mutableStateOf("") }
    var customError by remember { mutableStateOf<String?>(null) }

    val statusColor = when {
        uiState.autoServiceRunning -> StatusGood
        !uiState.pausedAppPkg.isNullOrBlank() -> StatusWarn
        else -> StatusOff
    }
    val statusLabel = when {
        uiState.autoServiceRunning -> "AUTO ON"
        !uiState.pausedAppPkg.isNullOrBlank() -> "PAUSED"
        else -> "OFF"
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Auto-Sheet + Bank Engine",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(label = statusLabel, color = statusColor)
            }

            Text(
                text = "Universal fallback using ONLY Accessibility (no Overlay, no Usage Access, canRetrieveWindowContent=false). Automatically pauses itself when any selected banking app opens.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!uiState.autoServiceRunning && !uiState.pausedAppPkg.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusWarn.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Paused for ${uiState.pausedAppLabel ?: uiState.pausedAppPkg}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusWarn,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = onEnableAutoDetector,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("Resume", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = if (uiState.autoServiceRunning) onDisableAutoDetector else onEnableAutoDetector,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("toggle_auto_detector_button")
                ) {
                    Icon(
                        imageVector = if (uiState.autoServiceRunning) Icons.Rounded.PowerSettingsNew else Icons.Rounded.Layers,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (uiState.autoServiceRunning) "Pause Auto-Sheet" else "Enable Auto-Sheet")
                }
            }

            Text(
                text = "Re-open target if Android briefly collapses the panel:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PanelMode.entries.forEach { mode ->
                    FilterChip(
                        selected = uiState.panelMode == mode,
                        onClick = { onPanelModeChange(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }

            SwitchRow(
                title = "Auto-pause in protected apps",
                subtitle = "Calls disableSelf() immediately when a bank/wallet opens",
                checked = uiState.autoPauseEnabled,
                onCheckedChange = onSetAutoPause
            )

            SwitchRow(
                title = "Auto-resume on exit (Shizuku)",
                subtitle = if (uiState.shizukuStatus == ShizukuStatus.READY) {
                    "Ready · Watches exit via shell daemon (no extra Android permission)"
                } else {
                    "Optional · Turns auto-sheet back on when you leave the bank app"
                },
                checked = uiState.shizukuAutoResume,
                onCheckedChange = onSetShizukuAutoResume
            )

            Text(
                text = "Protected apps (${uiState.protectedPackages.size}):",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ProtectedApps.PRESETS.forEach { preset ->
                    FilterChip(
                        selected = preset.pkg in uiState.protectedPackages,
                        onClick = { onToggleProtectedPackage(preset.pkg) },
                        label = { Text(preset.label) }
                    )
                }
                uiState.protectedPackages
                    .filter { pkg -> ProtectedApps.PRESETS.none { it.pkg == pkg } }
                    .forEach { pkg ->
                        FilterChip(
                            selected = true,
                            onClick = { onToggleProtectedPackage(pkg) },
                            label = { Text(ProtectedApps.labelFor(pkg)) }
                        )
                    }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = customPkg,
                    onValueChange = {
                        customPkg = it
                        customError = null
                    },
                    placeholder = { Text("com.example.bank") },
                    singleLine = true,
                    isError = customError != null,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = {
                        if (onAddCustomPackage(customPkg)) {
                            customPkg = ""
                            customError = null
                        } else {
                            customError = "Invalid package name"
                        }
                    },
                    modifier = Modifier.height(52.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add app", modifier = Modifier.size(18.dp))
                }
            }
            if (customError != null) {
                Text(
                    text = customError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusOff
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SheetAppearanceCard(
    uiState: CoreUiState,
    onOpenBlurSheet: () -> Unit,
    onPreviewSheet: () -> Unit,
    onToneChange: (FrostTone) -> Unit,
    onBlurChange: (Int) -> Unit,
    onTintChange: (Int) -> Unit,
    onDimChange: (Int) -> Unit,
    onResetBlur: () -> Unit
) {
    var showTransparent by remember { mutableStateOf(false) }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.BlurOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Fallback Sheet Appearance",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                TextButton(
                    onClick = onResetBlur,
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("reset_glass_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset")
                }
            }

            LiveSheetPreview(
                uiState = uiState,
                showTransparent = showTransparent,
                onToggleCompare = { showTransparent = !showTransparent }
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onOpenBlurSheet,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("open_sheet_button")
                ) {
                    Text("Open Sheet")
                }
                OutlinedButton(
                    onClick = onPreviewSheet,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("preview_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("5s Test")
                }
            }

            if (!uiState.crossWindowBlurEnabled) {
                Text(
                    text = "System cross-window blur is currently off on this device. Tint & darkness automatically boost so panel icons stay readable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusWarn
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FrostTone.entries.forEach { tone ->
                    FilterChip(
                        selected = uiState.tone == tone,
                        onClick = { onToneChange(tone) },
                        label = { Text(tone.label) }
                    )
                }
            }

            CoreSlider(
                label = "Blur radius",
                value = uiState.blurRadius,
                valueRange = 0f..100f,
                unit = " dp",
                testTag = "slider_blur",
                onValueChange = onBlurChange
            )
            CoreSlider(
                label = "Tint opacity",
                value = uiState.tintOpacity,
                valueRange = 0f..80f,
                unit = "%",
                testTag = "slider_tint",
                onValueChange = onTintChange
            )
            CoreSlider(
                label = "Darkness",
                value = uiState.dimAmount,
                valueRange = 0f..70f,
                unit = "%",
                testTag = "slider_dim",
                onValueChange = onDimChange
            )
        }
    }
}

@Composable
private fun LiveSheetPreview(
    uiState: CoreUiState,
    showTransparent: Boolean,
    onToggleCompare: () -> Unit
) {
    val blurActive = uiState.crossWindowBlurEnabled && uiState.blurRadius > 0
    val previewBlurDp = if (!showTransparent && uiState.blurRadius > 0) {
        (uiState.blurRadius * 0.24f).dp
    } else {
        0.dp
    }
    val overlayColor = if (showTransparent) {
        Color.Transparent
    } else {
        val tintA = Frost.effectiveTintAlpha(uiState.tintOpacity, blurActive)
        val dimA = Frost.effectiveDimAlpha(uiState.dimAmount, blurActive)
        Color(Frost.color(uiState.tone.rgb, tintA, dimA, 1f))
    }
    val iconTint = if (!showTransparent && uiState.tone == FrostTone.LIGHT) {
        Color(0xFF0F172A)
    } else {
        Color.White
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(156.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clickable { onToggleCompare() }
            .testTag("live_preview_box")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .blur(previewBlurDp)
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF1E3A5F),
                            Color(0xFF4C7EA8),
                            Color(0xFFE7A27A),
                            Color(0xFFC86B4A)
                        )
                    )
                )
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp, start = 16.dp, end = 16.dp)
            ) {
                FakeAppIcon(color = Color(0xFF111827), label = "Bank")
                FakeAppIcon(color = Color(0xFFDC2626), label = "Docs")
                FakeAppIcon(color = Color(0xFF16A34A), label = "Wallet")
                FakeAppIcon(color = Color(0xFF2563EB), label = "Mail")
            }
            Text(
                text = "Home Wallpaper",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xDDFFFFFF),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 18.dp, bottom = 28.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(overlayColor)
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "10:43  •  90%",
                    style = MaterialTheme.typography.labelMedium,
                    color = iconTint
                )
                Surface(shape = CircleShape, color = Color(0xAA0E1626)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = Color(0xFF84C5FF),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (showTransparent) "Without sheet (tap)" else "With sheet (tap)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                MockPanelTile(icon = Icons.Rounded.Wifi, label = "Wi-Fi", tint = iconTint, active = true)
                MockPanelTile(icon = Icons.Rounded.Bluetooth, label = "Bluetooth", tint = iconTint, active = false)
                MockPanelTile(icon = Icons.Rounded.FlashlightOn, label = "Torch", tint = iconTint, active = false)
                MockPanelTile(icon = Icons.Rounded.LocationOn, label = "Location", tint = iconTint, active = true)
            }
        }
    }
}

@Composable
private fun FakeAppIcon(color: Color, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

@Composable
private fun MockPanelTile(icon: ImageVector, label: String, tint: Color, active: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                    if (active) Color(0xFF2563EB).copy(alpha = 0.9f)
                    else tint.copy(alpha = 0.2f)
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) Color.White else tint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionFootprintCard() {
    val guarantees = listOf(
        "No Overlay",
        "No Usage Access",
        "No WRITE_SECURE_SETTINGS",
        "No Foreground Service",
        "No App Scanning",
        "No Internet",
        "canRetrieveWindowContent=false"
    )

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = StatusGood
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Minimal Permission Footprint",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                guarantees.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StatusGood.copy(alpha = 0.12f),
                        modifier = Modifier.border(
                            1.dp,
                            StatusGood.copy(alpha = 0.35f),
                            RoundedCornerShape(10.dp)
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = StatusGood,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = item,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Text(
                text = "Native System Blur needs zero Accessibility at all. If you use the fallback Auto-Sheet, only Accessibility is requested — no screen content is ever read, and it pauses automatically for your banking apps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatusPill(label: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = CircleShape,
        modifier = Modifier.border(1.dp, color.copy(alpha = 0.5f), CircleShape)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
        }
    }
}

@Composable
private fun CoreSlider(
    label: String,
    value: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    unit: String,
    testTag: String,
    onValueChange: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            ) {
                Text(
                    text = "$value$unit",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
