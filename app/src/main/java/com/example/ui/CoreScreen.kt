package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusGood
import com.example.ui.theme.StatusOff
import com.example.ui.theme.StatusWarn
import kotlin.math.roundToInt

private const val PKG_ID = "com.aistudio.translucentnotify.kxmpzq"
private const val ADB_ALL_IN_ONE_CMD =
    "adb shell pm grant $PKG_ID android.permission.WRITE_SECURE_SETTINGS && " +
        "adb shell appops set $PKG_ID GET_USAGE_STATS allow && " +
        "adb shell dumpsys deviceidle whitelist +$PKG_ID"

@Composable
fun CoreScreen(
    uiState: CoreUiState,
    onOpenOverlaySettings: () -> Unit,
    onTurnDetectorOn: () -> Unit,
    onTurnDetectorOff: () -> Unit,
    onTestBlur: () -> Unit,
    onBlurChange: (Int) -> Unit,
    onTintChange: (Int) -> Unit,
    onDimChange: (Int) -> Unit,
    onResetBlur: () -> Unit,
    onSetAutoOffBanks: (Boolean) -> Unit,
    onRescanBanks: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onRequestNotifications: () -> Unit,
    onCopyAdbCommand: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SetupHeroCard(
                uiState = uiState,
                onOpenOverlaySettings = onOpenOverlaySettings,
                onTurnDetectorOn = onTurnDetectorOn,
                onTurnDetectorOff = onTurnDetectorOff,
                onTestBlur = onTestBlur
            )
        }

        item {
            AutoBankPauseCard(
                uiState = uiState,
                onSetAutoOffBanks = onSetAutoOffBanks,
                onRescanBanks = onRescanBanks,
                onRequestNotifications = onRequestNotifications
            )
        }

        item {
            AdbAutoResumeCard(
                uiState = uiState,
                onOpenUsageAccess = onOpenUsageAccess,
                onRequestBatteryUnrestricted = onRequestBatteryUnrestricted,
                onCopyAdbCommand = onCopyAdbCommand
            )
        }

        item {
            CoreBlurCard(
                uiState = uiState,
                onBlurChange = onBlurChange,
                onTintChange = onTintChange,
                onDimChange = onDimChange,
                onResetBlur = onResetBlur
            )
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SetupHeroCard(
    uiState: CoreUiState,
    onOpenOverlaySettings: () -> Unit,
    onTurnDetectorOn: () -> Unit,
    onTurnDetectorOff: () -> Unit,
    onTestBlur: () -> Unit
) {
    val allReady = uiState.canDrawOverlays && uiState.serviceRunning
    val badgeColor by animateColorAsState(
        targetValue = when {
            allReady -> StatusGood
            uiState.canDrawOverlays || uiState.serviceRunning -> StatusWarn
            else -> StatusOff
        },
        animationSpec = tween(220),
        label = "coreStatusColor"
    )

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Translucent Notify",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Non-touchable blur strictly below the notification panel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                StatusPill(
                    label = when {
                        allReady -> "ACTIVE"
                        uiState.serviceRunning || uiState.canDrawOverlays -> "SETUP"
                        else -> "OFF"
                    },
                    color = badgeColor
                )
            }

            PermissionRow(
                title = "1. Display over other apps",
                subtitle = if (uiState.canDrawOverlays) {
                    "Allowed · 1×1 invisible anchor to launch blur behind shade"
                } else {
                    "Required on Android to open the blur layer from background"
                },
                granted = uiState.canDrawOverlays,
                actionLabel = if (uiState.canDrawOverlays) "Manage" else "Allow",
                testTag = "overlay_permission_button",
                onAction = onOpenOverlaySettings
            )

            PermissionRow(
                title = "2. Shade detector (Accessibility)",
                subtitle = if (uiState.serviceRunning) {
                    "Running · Watches System UI & detected banking apps only"
                } else if (uiState.hasWriteSecureSettings) {
                    "Off · Tap Enable to switch on instantly via ADB grant"
                } else {
                    "Off · Required to detect when the real panel opens"
                },
                granted = uiState.serviceRunning,
                actionLabel = if (uiState.serviceRunning) "Turn Off" else "Enable",
                testTag = "detector_toggle_button",
                onAction = if (uiState.serviceRunning) onTurnDetectorOff else onTurnDetectorOn
            )

            if (!uiState.serviceRunning && !uiState.hasWriteSecureSettings) {
                Text(
                    text = "If Accessibility is greyed out on Android 13+, open Settings > Apps > Translucent Notify > ⋮ > Allow restricted settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onTestBlur,
                    enabled = allReady,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("test_glass_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test Blur (5s)")
                }

                if (uiState.serviceRunning) {
                    OutlinedButton(
                        onClick = onTurnDetectorOff,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("quick_pause_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pause")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdbAutoResumeCard(
    uiState: CoreUiState,
    onOpenUsageAccess: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onCopyAdbCommand: (String) -> Unit
) {
    val pillColor = if (uiState.fullAutoReady && uiState.batteryUnrestricted) {
        StatusGood
    } else if (uiState.fullAutoReady) {
        StatusWarn
    } else {
        StatusOff
    }
    val pillLabel = when {
        uiState.fullAutoReady && uiState.batteryUnrestricted -> "FULL AUTO"
        uiState.fullAutoReady -> "AUTO READY"
        else -> "ADB SETUP"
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
                        imageVector = Icons.Rounded.AutoMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Zero-Tap Auto-Resume",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(label = pillLabel, color = pillColor)
            }

            Text(
                text = "Run this one-time ADB command (no root, survives reboots) so the app turns Accessibility off in banking apps and silently turns it back on when you exit—protected against OxygenOS kills.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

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
                        text = ADB_ALL_IN_ONE_CMD,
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
                        onClick = { onCopyAdbCommand(ADB_ALL_IN_ONE_CMD) },
                        modifier = Modifier.testTag("copy_adb_command_button")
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

            StatusCheckRow(
                title = "Auto-toggle Accessibility (WRITE_SECURE_SETTINGS)",
                granted = uiState.hasWriteSecureSettings,
                grantedText = "Granted via ADB",
                missingText = "Run ADB command above"
            )

            PermissionRow(
                title = "Usage access (detect bank exit)",
                subtitle = if (uiState.hasUsageAccess) {
                    "Granted · Temporary anti-kill watcher runs only inside banks"
                } else {
                    "Grant via ADB command or toggle manually in Settings"
                },
                granted = uiState.hasUsageAccess,
                actionLabel = if (uiState.hasUsageAccess) "Done" else "Open",
                testTag = "usage_access_button",
                onAction = onOpenUsageAccess
            )

            PermissionRow(
                title = "Unrestricted battery (anti-kill)",
                subtitle = if (uiState.batteryUnrestricted) {
                    "Protected from background killing"
                } else {
                    "Recommended on OxygenOS/ColorOS to prevent stopping"
                },
                granted = uiState.batteryUnrestricted,
                actionLabel = if (uiState.batteryUnrestricted) "Done" else "Allow",
                testTag = "battery_opt_button",
                onAction = onRequestBatteryUnrestricted
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoBankPauseCard(
    uiState: CoreUiState,
    onSetAutoOffBanks: (Boolean) -> Unit,
    onRescanBanks: () -> Unit,
    onRequestNotifications: () -> Unit
) {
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
                        text = "Auto-Pause for Banks",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(
                    onClick = onRescanBanks,
                    enabled = !uiState.scanningBanks,
                    modifier = Modifier.testTag("rescan_banks_button")
                ) {
                    if (uiState.scanningBanks) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Re-scan banking apps",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSetAutoOffBanks(!uiState.autoOffBanks) }
                    .padding(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pause automatically on open",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            uiState.detectedBanks.isEmpty() -> "No banking or wallet apps detected yet"
                            uiState.fullAutoReady -> "Turns off on open, resumes automatically on exit (${uiState.detectedBanks.size} apps)"
                            else -> "Watching ${uiState.detectedBanks.size} detected banking/wallet app(s)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = uiState.autoOffBanks,
                    onCheckedChange = onSetAutoOffBanks,
                    modifier = Modifier.testTag("auto_off_banks_switch")
                )
            }

            if (uiState.detectedBanks.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    uiState.detectedBanks.forEach { bank ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            modifier = Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                RoundedCornerShape(10.dp)
                            )
                        ) {
                            Text(
                                text = bank.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            if (!uiState.notificationsGranted && uiState.autoOffBanks) {
                OutlinedButton(
                    onClick = onRequestNotifications,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("allow_pause_alert_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Allow pause/resume status notification")
                }
            }
        }
    }
}

@Composable
private fun CoreBlurCard(
    uiState: CoreUiState,
    onBlurChange: (Int) -> Unit,
    onTintChange: (Int) -> Unit,
    onDimChange: (Int) -> Unit,
    onResetBlur: () -> Unit
) {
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
                        text = "Blur Settings",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                TextButton(
                    onClick = onResetBlur,
                    modifier = Modifier
                        .height(48.dp)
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

            if (!uiState.crossWindowBlurEnabled) {
                Text(
                    text = "System cross-window blur is currently off or unsupported on this device; tint & darkness will compensate automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusWarn
                )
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
private fun StatusCheckRow(
    title: String,
    granted: Boolean,
    grantedText: String,
    missingText: String
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.BatteryChargingFull,
                contentDescription = null,
                tint = if (granted) StatusGood else StatusWarn,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (granted) grantedText else missingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (granted) StatusGood else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (granted) StatusGood else StatusWarn,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag(testTag)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium
                )
            }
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
