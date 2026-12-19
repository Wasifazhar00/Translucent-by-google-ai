package com.example.ui

import android.graphics.Color as AndroidColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusGood
import com.example.ui.theme.StatusWarn
import kotlin.math.roundToInt

@Composable
fun GlassStudioTab(
    uiState: GlassStudioUiState,
    onOpenNotificationAccess: () -> Unit,
    onOpenFrostedShade: () -> Unit,
    onTestGlass: () -> Unit,
    onSetEditingNight: (Boolean) -> Unit,
    onTogglePreviewQs: () -> Unit,
    onSetAutoTheme: (Boolean) -> Unit,
    onSetWallpaperTint: (Boolean) -> Unit,
    onSelectPreset: (ColourPreset) -> Unit,
    onHueChange: (Int) -> Unit,
    onSatChange: (Int) -> Unit,
    onBrightChange: (Int) -> Unit,
    onTintChange: (Int) -> Unit,
    onDimChange: (Int) -> Unit,
    onBlurChange: (Int) -> Unit,
    onDimQsChange: (Int) -> Unit,
    onAnimMsChange: (Int) -> Unit,
    onResetProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            StudioStatusHeroCard(
                uiState = uiState,
                onOpenNotificationAccess = onOpenNotificationAccess,
                onOpenFrostedShade = onOpenFrostedShade,
                onTestGlass = onTestGlass
            )
        }

        item {
            LiveShadePreviewCard(
                uiState = uiState,
                onSetEditingNight = onSetEditingNight,
                onTogglePreviewQs = onTogglePreviewQs
            )
        }

        item {
            GlassTuningCard(
                uiState = uiState,
                onSetAutoTheme = onSetAutoTheme,
                onSetWallpaperTint = onSetWallpaperTint,
                onSelectPreset = onSelectPreset,
                onHueChange = onHueChange,
                onSatChange = onSatChange,
                onBrightChange = onBrightChange,
                onTintChange = onTintChange,
                onDimChange = onDimChange,
                onBlurChange = onBlurChange,
                onDimQsChange = onDimQsChange,
                onAnimMsChange = onAnimMsChange,
                onResetProfile = onResetProfile
            )
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun StudioStatusHeroCard(
    uiState: GlassStudioUiState,
    onOpenNotificationAccess: () -> Unit,
    onOpenFrostedShade: () -> Unit,
    onTestGlass: () -> Unit
) {
    val badgeColor by animateColorAsState(
        targetValue = if (uiState.notificationAccessGranted) StatusGood else StatusWarn,
        animationSpec = tween(250),
        label = "statusColor"
    )

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.large
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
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
                        text = "Frosted glass shade · Zero AccessibilityService",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    color = badgeColor.copy(alpha = 0.16f),
                    shape = CircleShape,
                    modifier = Modifier.border(1.dp, badgeColor.copy(alpha = 0.5f), CircleShape)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(badgeColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.listenerConnected) "READY" else "SETUP",
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor
                        )
                    }
                }
            }

            // Banking & System Safety pill
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = StatusGood.copy(alpha = 0.11f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StatusGood.copy(alpha = 0.35f), MaterialTheme.shapes.medium)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = StatusGood,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "No AccessibilityService is declared or used—banking, wallet, and system apps will never flag this app as dangerous.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Notification Access Row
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
                        imageVector = if (uiState.notificationAccessGranted) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.WarningAmber
                        },
                        contentDescription = null,
                        tint = if (uiState.notificationAccessGranted) StatusGood else StatusWarn,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Notification Access",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                uiState.listenerConnected ->
                                    "Connected · ${uiState.activeNotificationCount} active notification(s)"
                                uiState.notificationAccessGranted ->
                                    "Granted · Waiting for listener bind"
                                else ->
                                    "Needed so your live notifications appear in the frosted shade"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onOpenNotificationAccess,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("notification_access_button")
                    ) {
                        Text(
                            text = if (uiState.notificationAccessGranted) "Manage" else "Allow",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onOpenFrostedShade,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_frosted_shade_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Shade")
                }

                OutlinedButton(
                    onClick = onTestGlass,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("test_glass_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test (5s)")
                }
            }
        }
    }
}

@Composable
private fun LiveShadePreviewCard(
    uiState: GlassStudioUiState,
    onSetEditingNight: (Boolean) -> Unit,
    onTogglePreviewQs: () -> Unit
) {
    val overlayColor = Color(uiState.effectivePreviewOverlayArgb())
    val previewBlurDp = if (uiState.blurMode == BlurSupportMode.SUPPORTED) {
        (uiState.blurRadius * 0.35f).dp
    } else {
        0.dp
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.large
            )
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.BlurOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Live Shade Preview",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = when (uiState.blurMode) {
                        BlurSupportMode.SUPPORTED -> "Blur ${uiState.blurRadius}dp"
                        BlurSupportMode.SYSTEM_DISABLED -> "Tint fallback (1.5×)"
                        BlurSupportMode.UNSUPPORTED_API -> "Tint only (<Android 12)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = !uiState.editingNight,
                    onClick = { onSetEditingNight(false) },
                    label = { Text("Day Glass") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.LightMode,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("day_profile_chip")
                )
                FilterChip(
                    selected = uiState.editingNight,
                    onClick = { onSetEditingNight(true) },
                    label = { Text("Night Glass") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.DarkMode,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("night_profile_chip")
                )
                FilterChip(
                    selected = uiState.previewQsOpen,
                    onClick = onTogglePreviewQs,
                    label = { Text("Controls") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("preview_qs_chip")
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(
                        1.dp,
                        Color.White.copy(alpha = 0.14f),
                        RoundedCornerShape(18.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_preview_wallpaper_1797052471743),
                    contentDescription = "Sample wallpaper behind shade preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(previewBlurDp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(overlayColor)
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "9:41",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                        Text(
                            text = if (uiState.previewQsOpen) {
                                "Expanded (+${uiState.dimQs}% dim)"
                            } else {
                                "Frosted Shade"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MockQuickTile(
                            icon = Icons.Rounded.Wifi,
                            label = "Internet",
                            active = true,
                            modifier = Modifier.weight(1f)
                        )
                        MockQuickTile(
                            icon = Icons.Rounded.Bluetooth,
                            label = "Bluetooth",
                            active = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (uiState.previewQsOpen) {
                            MockQuickTile(
                                icon = Icons.Rounded.FlashlightOn,
                                label = "Display",
                                active = false,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xCC161E2E),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                Color.White.copy(alpha = 0.12f),
                                RoundedCornerShape(16.dp)
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Notifications,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Translucent Notify · Now",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = if (uiState.wallpaperTint) {
                                        "Wallpaper-tinted frosted glass active"
                                    } else {
                                        "Custom ${if (uiState.editingNight) "Night" else "Day"} profile preview"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MockQuickTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) Color(0xD94F8CFF) else Color(0x99192234),
        modifier = modifier.height(44.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GlassTuningCard(
    uiState: GlassStudioUiState,
    onSetAutoTheme: (Boolean) -> Unit,
    onSetWallpaperTint: (Boolean) -> Unit,
    onSelectPreset: (ColourPreset) -> Unit,
    onHueChange: (Int) -> Unit,
    onSatChange: (Int) -> Unit,
    onBrightChange: (Int) -> Unit,
    onTintChange: (Int) -> Unit,
    onDimChange: (Int) -> Unit,
    onBlurChange: (Int) -> Unit,
    onDimQsChange: (Int) -> Unit,
    onAnimMsChange: (Int) -> Unit,
    onResetProfile: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.large
            )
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.editingNight) "Night Glass Tuning" else "Day Glass Tuning",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                TextButton(
                    onClick = onResetProfile,
                    modifier = Modifier.testTag("reset_glass_button")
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

            StudioToggleRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "Auto day / night glass",
                subtitle = "Switch between Day & Night profiles with system dark mode",
                checked = uiState.autoTheme,
                testTag = "auto_theme_switch",
                onCheckedChange = onSetAutoTheme
            )

            StudioToggleRow(
                icon = Icons.Rounded.Wallpaper,
                title = "Tint from wallpaper colours",
                subtitle = "Uses wallpaper primary hue & saturation; slider controls lightness",
                checked = uiState.wallpaperTint,
                testTag = "wallpaper_tint_switch",
                onCheckedChange = onSetWallpaperTint
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Colour presets",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                GlassStudioViewModel.PRESETS.forEach { preset ->
                    val swatchColor = Color(
                        AndroidColor.HSVToColor(
                            floatArrayOf(
                                preset.hue.toFloat(),
                                preset.sat / 100f,
                                preset.bright / 100f
                            )
                        )
                    )
                    val selected = uiState.profile.hue == preset.hue &&
                        uiState.profile.sat == preset.sat &&
                        uiState.profile.bright == preset.bright
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectPreset(preset) }
                            .padding(4.dp)
                            .testTag("preset_${preset.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            if (!uiState.wallpaperTint) {
                GlassSlider(
                    label = "Hue",
                    value = uiState.profile.hue,
                    valueRange = 0f..360f,
                    unit = "°",
                    testTag = "slider_hue",
                    onValueChange = onHueChange
                )
                GlassSlider(
                    label = "Colour strength (saturation)",
                    value = uiState.profile.sat,
                    valueRange = 0f..100f,
                    unit = "%",
                    testTag = "slider_sat",
                    onValueChange = onSatChange
                )
            }

            GlassSlider(
                label = "Colour lightness",
                value = uiState.profile.bright,
                valueRange = 0f..100f,
                unit = "%",
                testTag = "slider_bright",
                onValueChange = onBrightChange
            )
            GlassSlider(
                label = "Tint amount",
                value = uiState.profile.tint,
                valueRange = 0f..80f,
                unit = "%",
                testTag = "slider_tint",
                onValueChange = onTintChange
            )
            GlassSlider(
                label = "Darkness (black layer)",
                value = uiState.profile.dim,
                valueRange = 0f..70f,
                unit = "%",
                testTag = "slider_dim",
                onValueChange = onDimChange
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            GlassSlider(
                label = "Blur radius",
                value = uiState.blurRadius,
                valueRange = 0f..100f,
                unit = " dp",
                testTag = "slider_blur",
                onValueChange = onBlurChange
            )
            GlassSlider(
                label = "Extra darkness when controls expanded",
                value = uiState.dimQs,
                valueRange = 0f..50f,
                unit = "%",
                testTag = "slider_dim_qs",
                onValueChange = onDimQsChange
            )
            GlassSlider(
                label = "Animation duration",
                value = uiState.animMs,
                valueRange = 0f..600f,
                unit = " ms",
                testTag = "slider_anim_ms",
                onValueChange = onAnimMsChange
            )
        }
    }
}

@Composable
private fun StudioToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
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
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
fun GlassSlider(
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
