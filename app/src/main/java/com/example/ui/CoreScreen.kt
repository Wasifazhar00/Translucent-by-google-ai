package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import com.example.Frost
import com.example.FrostTone
import com.example.PanelMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusGood
import com.example.ui.theme.StatusWarn
import kotlin.math.roundToInt

@Composable
fun CoreScreen(
    uiState: CoreUiState,
    onOpenBlurSheet: () -> Unit,
    onPreviewSheet: () -> Unit,
    onBlurChange: (Int) -> Unit,
    onTintChange: (Int) -> Unit,
    onDimChange: (Int) -> Unit,
    onToneChange: (FrostTone) -> Unit,
    onPanelModeChange: (PanelMode) -> Unit,
    onResetBlur: () -> Unit,
    onAddShortcut: () -> Unit,
    onAddWidget: () -> Unit,
    onAddQuickSettingsTile: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            HeroBlurCard(
                uiState = uiState,
                onOpenBlurSheet = onOpenBlurSheet,
                onPreviewSheet = onPreviewSheet
            )
        }

        item {
            LaunchersCard(
                uiState = uiState,
                onPanelModeChange = onPanelModeChange,
                onAddShortcut = onAddShortcut,
                onAddWidget = onAddWidget,
                onAddQuickSettingsTile = onAddQuickSettingsTile
            )
        }

        item {
            SheetAppearanceCard(
                uiState = uiState,
                onToneChange = onToneChange,
                onBlurChange = onBlurChange,
                onTintChange = onTintChange,
                onDimChange = onDimChange,
                onResetBlur = onResetBlur
            )
        }

        item {
            SafetyCard()
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun HeroBlurCard(
    uiState: CoreUiState,
    onOpenBlurSheet: () -> Unit,
    onPreviewSheet: () -> Unit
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
                        text = "Frosted sheet behind your notification panel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                StatusPill(label = "SAFE", color = StatusGood)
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
                Button(
                    onClick = onOpenBlurSheet,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Blur Sheet")
                }

                OutlinedButton(
                    onClick = onPreviewSheet,
                    modifier = Modifier
                        .height(48.dp)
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
            .height(172.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clickable { onToggleCompare() }
            .testTag("live_preview_box")
    ) {
        // Busy home-screen backdrop simulation (bright peaks + app icons) so readability is obvious.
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
                    .padding(top = 26.dp, start = 16.dp, end = 16.dp)
            ) {
                FakeAppIcon(color = Color(0xFF111827), label = "Bank")
                FakeAppIcon(color = Color(0xFFDC2626), label = "Docs")
                FakeAppIcon(color = Color(0xFF16A34A), label = "Wallet")
                FakeAppIcon(color = Color(0xFF2563EB), label = "Mail")
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(66.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x66FBBF24), Color(0xBB7C2D12))
                        )
                    )
            )
            Text(
                text = "Home Wallpaper",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xDDFFFFFF),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 18.dp, bottom = 36.dp)
            )
        }

        // Translucent frosted sheet layer using the exact BackdropActivity math.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(overlayColor)
        )

        // Mock transparent notification panel icons sitting over the sheet.
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp)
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
                Surface(
                    shape = CircleShape,
                    color = Color(0xAA0E1626)
                ) {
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            ) {
                MockPanelTile(icon = Icons.Rounded.Wifi, label = "Wi-Fi", tint = iconTint, active = true)
                MockPanelTile(icon = Icons.Rounded.Bluetooth, label = "Bluetooth", tint = iconTint, active = false)
                MockPanelTile(icon = Icons.Rounded.FlashlightOn, label = "Torch", tint = iconTint, active = false)
                MockPanelTile(icon = Icons.Rounded.LocationOn, label = "Location", tint = iconTint, active = true)
            }

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.28f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(iconTint.copy(alpha = 0.9f))
                )
            }
        }
    }
}

@Composable
private fun FakeAppIcon(color: Color, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White
        )
    }
}

@Composable
private fun MockPanelTile(icon: ImageVector, label: String, tint: Color, active: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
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
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LaunchersCard(
    uiState: CoreUiState,
    onPanelModeChange: (PanelMode) -> Unit,
    onAddShortcut: () -> Unit,
    onAddWidget: () -> Unit,
    onAddQuickSettingsTile: () -> Unit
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.DashboardCustomize,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "One-Tap Launchers",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = "Default panel when the blur sheet opens:",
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
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("panel_mode_${mode.key}")
                    )
                }
            }

            LauncherActionRow(
                icon = Icons.AutoMirrored.Rounded.AddToHomeScreen,
                title = "Home-screen shortcut",
                subtitle = "1-tap icon that places the blur sheet behind your panel",
                actionLabel = "Add",
                testTag = "add_shortcut_button",
                onAction = onAddShortcut
            )

            LauncherActionRow(
                icon = Icons.Rounded.Widgets,
                title = "Glass home widget",
                subtitle = "Compact button you can place anywhere on your home screen",
                actionLabel = "Add",
                testTag = "add_widget_button",
                onAction = onAddWidget
            )

            LauncherActionRow(
                icon = Icons.Rounded.Layers,
                title = "Quick Settings tile",
                subtitle = "Adds a \"Blur sheet\" tile to your Control Center",
                actionLabel = "Add",
                testTag = "add_tile_button",
                onAction = onAddQuickSettingsTile
            )
        }
    }
}

@Composable
private fun LauncherActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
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
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .height(44.dp)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SheetAppearanceCard(
    uiState: CoreUiState,
    onToneChange: (FrostTone) -> Unit,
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
                        text = "Sheet Appearance",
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

            if (!uiState.crossWindowBlurEnabled) {
                Text(
                    text = "System cross-window blur is currently off on this device. Tint & darkness automatically boost so notification icons stay legible.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusWarn
                )
            }

            Text(
                text = "Sheet tone (match your panel icons)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FrostTone.entries.forEach { tone ->
                    FilterChip(
                        selected = uiState.tone == tone,
                        onClick = { onToneChange(tone) },
                        label = { Text(tone.label) },
                        modifier = Modifier.testTag("tone_${tone.key}")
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SafetyCard() {
    val guarantees = listOf(
        "No Accessibility",
        "No Overlay",
        "No Usage Access",
        "No App Scanning",
        "No Internet",
        "No Background Service"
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
                    text = "Safe for Banking Apps",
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
                text = "Uses only Android's normal EXPAND_STATUS_BAR install-time permission (no prompts). Because Android blocks automatic swipe-down detection without Accessibility, launch the frosted sheet anytime from the shortcut, widget, or Quick Settings tile.",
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
