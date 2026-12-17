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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omarchy.launcher.compositor.WorkspaceSnapshotCache
import com.omarchy.launcher.data.AppInfo
import com.omarchy.launcher.data.DynamicAppWorkspace
import com.omarchy.launcher.data.ShizukuStatus
import com.omarchy.launcher.data.WebAppItem
import com.omarchy.launcher.data.WorkspaceSessionManager
import com.omarchy.launcher.data.rememberWebAppIcon
import com.omarchy.launcher.theme.LocalOmarchyColors

/**
 * Live 1-to-1 Hyprland Workspace Overview (`Super+Tab`).
 * Mirrors the exact workspaces currently open on the Waybar (`N`, `1`, `2`, `3`, `4`...),
 * showing each workspace's exact number, real app/web-app icon, and name so you can jump
 * directly to any workspace or close it in one tap.
 */
@Composable
fun WindowSwitcherOverlay(
    activeWorkspaceNumber: Int,
    dynamicWorkspaces: List<DynamicAppWorkspace>,
    allApps: List<AppInfo>,
    shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_INSTALLED,
    onSelectBaseWorkspace: (Int) -> Unit,
    onSwitchToDynamicWorkspace: (DynamicAppWorkspace) -> Unit,
    onCloseDynamicWorkspace: (String) -> Unit,
    onReTileWorkspace: (String) -> Unit = {},
    onClearAllWorkspaces: () -> Unit,
    onShizukuAction: () -> Unit = {},
    onOpenSystemRecents: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    val appsByPkg = remember(allApps) { allApps.associateBy { it.packageName } }
    val snapshots by WorkspaceSnapshotCache.snapshots.collectAsState()

    LaunchedEffect(Unit) {
        WorkspaceSnapshotCache.captureAllActive()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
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
                .background(c.background.copy(alpha = 0.96f))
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
                        text = "WORKSPACES // ${dynamicWorkspaces.size} OPEN",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                        ),
                        color = c.accent,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (dynamicWorkspaces.isNotEmpty()) {
                        Text(
                            text = "CLEAR ALL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = c.red.copy(alpha = 0.9f),
                            modifier = Modifier
                                .border(0.75.dp, c.red.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                                .clickable(onClick = onClearAllWorkspaces)
                                .padding(horizontal = 7.dp, vertical = 3.dp),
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
            }

            // Static Base Workspaces Quick-Jump Strip (`[ N ] Feeds` & `[ 1 ] Home`)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BaseWorkspacePill(
                    badge = "N",
                    label = "Feeds",
                    icon = Icons.Rounded.RssFeed,
                    isActive = activeWorkspaceNumber == 0,
                    onClick = { onSelectBaseWorkspace(0) },
                    modifier = Modifier.weight(1f),
                )
                BaseWorkspacePill(
                    badge = "1",
                    label = "Home",
                    icon = Icons.Rounded.Home,
                    isActive = activeWorkspaceNumber == 1,
                    onClick = { onSelectBaseWorkspace(1) },
                    modifier = Modifier.weight(1f),
                )
            }

            // Live Open App & Web-App Workspace Cards (`2`, `3`, `4`... exact 1-to-1 match with Waybar)
            if (dynamicWorkspaces.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .background(c.darkerBackground.copy(alpha = 0.7f))
                        .border(1.dp, c.foreground.copy(alpha = 0.14f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No active app workspaces.\nLaunch any app or web app to create workspace 2.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.foreground.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(dynamicWorkspaces, key = { it.packageName }) { ws ->
                        val isActive = ws.number == activeWorkspaceNumber
                        val appInfo = appsByPkg[ws.packageName]
                        val splitPkg = ws.splitPackageName
                        val splitAppInfo = splitPkg?.let { appsByPkg[it] }
                        val webIcon = if (ws.webUrl != null) {
                            rememberWebAppIcon(
                                WebAppItem(
                                    id = ws.packageName,
                                    name = ws.label,
                                    url = ws.webUrl,
                                ),
                            )
                        } else {
                            null
                        }
                        val topSnapshot = snapshots[ws.packageName]
                        val bottomSnapshot = splitPkg?.let { snapshots[it] }

                        Column(
                            modifier = Modifier
                                .width(152.dp)
                                .height(248.dp)
                                .background(
                                    if (isActive) c.accent.copy(alpha = 0.12f) else c.darkerBackground.copy(alpha = 0.94f),
                                )
                                .border(
                                    width = if (isActive) 1.5.dp else 1.dp,
                                    color = if (isActive) c.accent else c.foreground.copy(alpha = 0.22f),
                                )
                                .clickable { onSwitchToDynamicWorkspace(ws) }
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            // Top row: Exact Waybar Workspace Number Badge + SPLIT/WEB tag + Close `×`
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                if (isActive) c.accent else c.foreground.copy(alpha = 0.14f),
                                                RoundedCornerShape(4.dp),
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "${ws.number}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                            ),
                                            color = if (isActive) c.background else c.brightForeground,
                                        )
                                    }
                                    if (splitPkg != null) {
                                        Text(
                                            text = "SPLIT",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.6.sp,
                                            ),
                                            color = c.accent,
                                        )
                                    } else if (ws.webUrl != null) {
                                        Text(
                                            text = "WEB",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = c.cyan,
                                        )
                                    }
                                }

                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close workspace",
                                    tint = c.red.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onCloseDynamicWorkspace(ws.packageName) },
                                )
                            }

                            // Main Live Visual Preview Body (Single Snapshot OR Stacked 2-Window Split Snapshots!)
                            if (splitPkg != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    WorkspaceSnapshotPane(
                                        snapshot = topSnapshot,
                                        iconBitmap = appInfo?.icon,
                                        label = ws.label,
                                        isWeb = false,
                                        isCompact = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                    )
                                    WorkspaceSnapshotPane(
                                        snapshot = bottomSnapshot,
                                        iconBitmap = splitAppInfo?.icon,
                                        label = ws.splitLabel ?: splitAppInfo?.label ?: splitPkg.substringAfterLast('.'),
                                        isWeb = false,
                                        isCompact = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                    )
                                }
                            } else {
                                WorkspaceSnapshotPane(
                                    snapshot = topSnapshot,
                                    iconBitmap = appInfo?.icon ?: webIcon,
                                    label = ws.label,
                                    isWeb = ws.webUrl != null,
                                    isCompact = false,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                )
                            }

                            // Optional 1-tap `⊞ TILE GAPS` button for Display-0 fullscreen apps
                            if (splitPkg == null &&
                                ws.webUrl == null &&
                                com.omarchy.launcher.compositor.HyprlandCompositorManager.isSessionBypassed(ws.packageName)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(c.accent.copy(alpha = 0.20f), RoundedCornerShape(4.dp))
                                        .border(1.dp, c.accent, RoundedCornerShape(4.dp))
                                        .clickable { onReTileWorkspace(ws.packageName) }
                                        .padding(vertical = 3.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "⊞ TILE GAPS",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = c.accent,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Shizuku Silent OS Task Engine status strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (shizukuStatus == ShizukuStatus.READY) c.green.copy(alpha = 0.10f) else c.yellow.copy(alpha = 0.10f),
                    )
                    .border(
                        0.75.dp,
                        if (shizukuStatus == ShizukuStatus.READY) c.green.copy(alpha = 0.45f) else c.yellow.copy(alpha = 0.45f),
                    )
                    .clickable(onClick = onShizukuAction)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (shizukuStatus == ShizukuStatus.READY) {
                        "Shizuku: Silent OS Close Active"
                    } else {
                        "Shizuku: Silent OS Close"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (shizukuStatus == ShizukuStatus.READY) c.green else c.yellow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (shizukuStatus == ShizukuStatus.READY) "SYNC" else "${shizukuStatus.label.uppercase()} ›",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (shizukuStatus == ShizukuStatus.READY) c.green else c.yellow,
                    maxLines = 1,
                    softWrap = false,
                )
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

@Composable
private fun BaseWorkspacePill(
    badge: String,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalOmarchyColors.current
    Row(
        modifier = modifier
            .background(
                if (isActive) c.accent.copy(alpha = 0.16f) else c.darkerBackground.copy(alpha = 0.85f),
                RoundedCornerShape(4.dp),
            )
            .border(
                width = if (isActive) 1.25.dp else 0.75.dp,
                color = if (isActive) c.accent else c.foreground.copy(alpha = 0.18f),
                shape = RoundedCornerShape(4.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .background(
                    if (isActive) c.accent else c.foreground.copy(alpha = 0.14f),
                    RoundedCornerShape(3.dp),
                )
                .padding(horizontal = 5.dp, vertical = 1.dp),
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                color = if (isActive) c.background else c.brightForeground,
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isActive) c.accent else c.foreground.copy(alpha = 0.75f),
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (isActive) c.accent else c.brightForeground,
            maxLines = 1,
        )
    }
}

@Composable
private fun WorkspaceSnapshotPane(
    snapshot: ImageBitmap?,
    iconBitmap: ImageBitmap?,
    label: String,
    isWeb: Boolean,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = LocalOmarchyColors.current
    val paneShape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .clip(paneShape)
            .background(c.background.copy(alpha = 0.9f))
            .border(0.75.dp, c.foreground.copy(alpha = 0.18f), paneShape),
    ) {
        if (snapshot != null) {
            Image(
                bitmap = snapshot,
                contentDescription = label,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                val iconSize = if (isCompact) 30.dp else 44.dp
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(iconSize)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                } else if (isWeb) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = label,
                        tint = c.cyan,
                        modifier = Modifier.size(iconSize * 0.7f),
                    )
                } else {
                    Text(
                        text = label.take(1).uppercase(),
                        style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineMedium,
                        color = c.accent,
                    )
                }
            }
        }

        // Sleek bottom app identity bar over the snapshot
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(horizontal = 6.dp, vertical = if (isCompact) 3.dp else 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(if (isCompact) 13.dp else 15.dp)
                        .clip(RoundedCornerShape(3.dp)),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (isCompact) 9.5.sp else 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = Color.White.copy(alpha = 0.94f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
