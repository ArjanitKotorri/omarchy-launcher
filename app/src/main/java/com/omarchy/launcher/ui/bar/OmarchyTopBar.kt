package com.omarchy.launcher.ui.bar

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omarchy.launcher.data.DynamicAppWorkspace
import com.omarchy.launcher.theme.LocalOmarchyColors

/**
 * Uncluttered, Notch-Safe Omarchy Quattro Top Bar with Dynamic Hyprland App Workspaces!
 * Base workspaces: `N` (Feeds) · `1` (Home Desktop) · `2` (Clean Canvas)
 * Dynamic app workspaces: `3`, `4`, `5`... appear automatically when you open apps!
 * - Tap any dynamic workspace number -> jumps straight back into that app.
 * - Long-press any dynamic workspace number -> closes it and removes it from the Waybar.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OmarchyTopBar(
    activeWorkspace: Int,
    dynamicWorkspaces: List<DynamicAppWorkspace>,
    timeText: String,
    weatherTempLabel: String?,
    unreadNotificationsCount: Int,
    batteryPercent: Int,
    isCharging: Boolean,
    waybarTransparent: Boolean = true,
    onSelectWorkspace: (Int) -> Unit,
    onSwitchToDynamicWorkspace: (Int) -> Unit,
    onCloseDynamicWorkspace: (String) -> Unit,
    onOpenMenu: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenWeather: () -> Unit,
    onOpenCalendar: () -> Unit,
    onPullDownShade: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    val labels = listOf("N", "1")
    val batteryColor = when {
        isCharging -> c.cyan
        batteryPercent <= 20 -> c.red
        batteryPercent <= 45 -> c.yellow
        else -> c.green
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (waybarTransparent) Color.Transparent else c.background.copy(alpha = 0.92f))
            .pointerInput(Unit) {
                var accum = 0f
                detectVerticalDragGestures(
                    onDragStart = { accum = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        accum += dragAmount
                        if (accum > 40f) {
                            accum = 0f
                            onPullDownShade()
                        }
                    },
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Left Zone (42% width, stays completely clear of center camera punch-hole):
            // [>_] + Horizontally Scrollable Workspaces + Sticky Notification Bell right beside the notch!
            Row(
                modifier = Modifier.weight(0.44f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Terminal,
                    contentDescription = "Omarchy Menu",
                    tint = c.accent,
                    modifier = Modifier
                        .size(17.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onOpenMenu,
                        ),
                )

                // Horizontally scrollable workspace strip (`N`, `1`, `2`, `3`, `4`...)
                LazyRow(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(labels.indices.toList()) { idx ->
                        val label = labels[idx]
                        val isSelected = idx == activeWorkspace
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { onSelectWorkspace(idx) }
                                .padding(horizontal = 3.dp, vertical = 4.dp),
                        ) {
                            if (isSelected) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.sp,
                                    ),
                                    color = c.accent,
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(c.foreground.copy(alpha = 0.35f)),
                                )
                            }
                        }
                    }

                    items(dynamicWorkspaces, key = { it.packageName }) { ws ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .combinedClickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onSwitchToDynamicWorkspace(ws.number) },
                                    onLongClick = { onCloseDynamicWorkspace(ws.packageName) },
                                )
                                .padding(horizontal = 3.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "${ws.number}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                ),
                                color = c.foreground.copy(alpha = 0.7f),
                            )
                        }
                    }
                }

                // Sticky Notification Bell pinned right beside the center camera notch!
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenNotifications,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = "Notifications",
                        tint = if (unreadNotificationsCount > 0) c.accent else c.foreground.copy(alpha = 0.55f),
                        modifier = Modifier.size(14.dp),
                    )
                    if (unreadNotificationsCount > 0) {
                        Text(
                            text = "$unreadNotificationsCount",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                            ),
                            color = c.accent,
                        )
                    }
                }
            }

            // Center Camera Punch-Hole Breathing Space
            Spacer(modifier = Modifier.width(34.dp))

            // Right Zone: Live Weather + Clock + Battery %
            Row(
                modifier = Modifier.weight(0.44f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.End),
            ) {
                Text(
                    text = weatherTempLabel ?: "--°",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                    ),
                    color = c.yellow,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenWeather,
                    ),
                )

                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    ),
                    color = c.brightForeground,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenCalendar,
                    ),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = if (isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        contentDescription = "Battery",
                        tint = batteryColor,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "$batteryPercent%",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = batteryColor,
                    )
                }
            }
        }
        if (!waybarTransparent) {
            HorizontalDivider(thickness = 1.dp, color = c.accent.copy(alpha = 0.35f))
        }
    }
}
