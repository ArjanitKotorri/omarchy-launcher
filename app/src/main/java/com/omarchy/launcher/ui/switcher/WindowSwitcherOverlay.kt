package com.omarchy.launcher.ui.switcher

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omarchy.launcher.data.AppInfo
import com.omarchy.launcher.theme.LocalOmarchyColors

/**
 * Sleek Horizontal Card-Style Omarchy Tabs / Window Switcher (`Super+Tab`).
 * Tap the workspace indicator (`1`) on the persistent Waybar from inside any app, or swipe up & hold.
 */
@Composable
fun WindowSwitcherOverlay(
    recentApps: List<AppInfo>,
    fallbackApps: List<AppInfo>,
    hasUsagePermission: Boolean,
    onLaunchApp: (AppInfo) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onRequestUsageAccess: () -> Unit,
    onOpenSystemRecents: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    val displayApps = if (recentApps.isNotEmpty()) recentApps else fallbackApps

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.60f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.background.copy(alpha = 0.95f))
                .border(1.5.dp, c.accent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "TABS // ACTIVE WINDOWS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                        ),
                        color = c.accent,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = c.foreground.copy(alpha = 0.65f),
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onDismiss),
                )
            }

            if (!hasUsagePermission) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.accent.copy(alpha = 0.14f))
                        .border(1.dp, c.accent.copy(alpha = 0.6f))
                        .clickable(onClick = onRequestUsageAccess)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Grant Usage Access for live recent tabs ›",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.brightForeground,
                    )
                }
            }

            // Horizontal Omarchy App Tab Cards
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                itemsIndexed(displayApps, key = { _, app -> app.packageName }) { index, app ->
                    val isTop = index == 0
                    Column(
                        modifier = Modifier
                            .width(126.dp)
                            .height(168.dp)
                            .background(c.darkerBackground.copy(alpha = 0.9f))
                            .border(
                                width = if (isTop) 1.5.dp else 1.dp,
                                color = if (isTop) c.accent else c.foreground.copy(alpha = 0.2f),
                            )
                            .clickable { onLaunchApp(app) }
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "0${index + 1}".takeLast(2),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isTop) c.accent else c.foreground.copy(alpha = 0.5f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "App Info / Force Stop",
                                tint = c.red.copy(alpha = 0.8f),
                                modifier = Modifier
                                    .size(15.dp)
                                    .clickable { onOpenAppInfo(app.packageName) },
                            )
                        }

                        if (app.icon != null) {
                            Image(
                                bitmap = app.icon,
                                contentDescription = app.label,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .background(c.accent.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = app.label.take(1).uppercase(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = c.accent,
                                )
                            }
                        }

                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isTop) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = c.brightForeground,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Bottom escape hatch to Android System Recents
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.darkerBackground.copy(alpha = 0.7f))
                    .border(1.dp, c.foreground.copy(alpha = 0.16f))
                    .clickable(onClick = onOpenSystemRecents)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "System Recents (Force Close)",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.foreground.copy(alpha = 0.75f),
                )
                Text(
                    text = "OPEN ›",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.accent,
                )
            }
        }
    }
}
