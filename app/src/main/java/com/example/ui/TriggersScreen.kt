package com.example.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AppShortcut
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SwipeDown
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.EdgeZone
import com.example.ui.theme.StatusGood
import com.example.ui.theme.StatusWarn

@Composable
fun TriggersTab(
    uiState: GlassStudioUiState,
    onToggleEdgeHandle: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onSetEdgeZone: (EdgeZone) -> Unit,
    onSetEdgeWidthPct: (Int) -> Unit,
    onSetEdgeHeightDp: (Int) -> Unit,
    onTogglePersistentTriggerNotif: (Boolean) -> Unit,
    onRequestNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Zero-Overlay Triggers (Safe for every app)
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        MaterialTheme.shapes.large
                    )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = StatusGood
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Zero-Overlay Triggers (Always Safe)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Text(
                        text = "These entry points require zero AccessibilityService and zero screen overlays, so banking, wallet, and system apps never flag anything.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    TriggerTipRow(
                        icon = Icons.Rounded.TouchApp,
                        title = "Quick Settings Tile",
                        detail = "Edit your Quick Settings panel and add \"Frosted Shade\" for instant one-tap launch."
                    )
                    TriggerTipRow(
                        icon = Icons.Rounded.Widgets,
                        title = "Home-Screen Widget",
                        detail = "Long-press your home screen > Widgets > \"Frosted Shade\"."
                    )
                    TriggerTipRow(
                        icon = Icons.Rounded.AppShortcut,
                        title = "App Icon Shortcut",
                        detail = "Long-press the Translucent Notify icon > \"Open Frosted Shade\"."
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onTogglePersistentTriggerNotif(!uiState.persistentTriggerNotif) }
                            .padding(vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Quick-open notification",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Places a silent ongoing shortcut in your shade to jump into Frosted Shade",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.persistentTriggerNotif,
                            onCheckedChange = onTogglePersistentTriggerNotif,
                            modifier = Modifier.testTag("persistent_trigger_switch")
                        )
                    }

                    if (!uiState.notificationsGranted) {
                        FilledTonalButton(
                            onClick = onRequestNotifications,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("notifications_perm_button")
                        ) {
                            Text("Allow Notification Permission")
                        }
                    }
                }
            }
        }

        // 2. Optional Top-Edge Swipe Handle
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        MaterialTheme.shapes.large
                    )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.SwipeDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Optional Top-Edge Pull Handle",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Text(
                        text = "Swipe down from the top status-bar edge to open Frosted Shade without AccessibilityService. Leave OFF for strict zero-overlay compatibility with sensitive apps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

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
                                imageVector = if (uiState.canDrawOverlays) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.WarningAmber
                                },
                                contentDescription = null,
                                tint = if (uiState.canDrawOverlays) StatusGood else StatusWarn,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Display over other apps",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (uiState.canDrawOverlays) {
                                        "Granted (only used when edge handle is ON)"
                                    } else {
                                        "Only needed if you turn on the edge handle"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = onOpenOverlaySettings,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("overlay_permission_button")
                            ) {
                                Text(if (uiState.canDrawOverlays) "Manage" else "Allow")
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleEdgeHandle(!uiState.edgeHandleEnabled) }
                            .padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable top-edge swipe handle",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (uiState.edgeServiceRunning) {
                                    "Active on ${uiState.edgeZone.label} (${uiState.edgeWidthPct}% width)"
                                } else {
                                    "Off · Zero overlay windows running"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (uiState.edgeServiceRunning) StatusGood else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.edgeHandleEnabled,
                            onCheckedChange = onToggleEdgeHandle,
                            modifier = Modifier.testTag("edge_handle_switch")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = "Handle position (keeps other edges free for stock OS shade)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EdgeZone.entries.forEach { zone ->
                            FilterChip(
                                selected = uiState.edgeZone == zone,
                                onClick = { onSetEdgeZone(zone) },
                                label = { Text(zone.label) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edge_zone_${zone.name.lowercase()}")
                            )
                        }
                    }

                    GlassSlider(
                        label = "Handle width",
                        value = uiState.edgeWidthPct,
                        valueRange = 20f..100f,
                        unit = "%",
                        testTag = "slider_edge_width",
                        onValueChange = onSetEdgeWidthPct
                    )

                    GlassSlider(
                        label = "Handle height",
                        value = uiState.edgeHeightDp,
                        valueRange = 14f..44f,
                        unit = " dp",
                        testTag = "slider_edge_height",
                        onValueChange = onSetEdgeHeightDp
                    )
                }
            }
        }
    }
}

@Composable
private fun TriggerTipRow(
    icon: ImageVector,
    title: String,
    detail: String
) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
