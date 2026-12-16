package com.omarchy.launcher.ui.dock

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.omarchy.launcher.data.AppInfo
import com.omarchy.launcher.theme.LocalOmarchyColors

/**
 * Clean floating Omarchy modal to Add, Remove, and Reorder apps in the infinite-paged bottom Dock.
 * Open by long-pressing any app on the Dock, or via Omarchy Menu -> Style -> Customize Dock.
 */
@Composable
fun DockEditorModal(
    dockApps: List<AppInfo>,
    allApps: List<AppInfo>,
    onToggleDockApp: (String) -> Unit,
    onRemoveDockApp: (String) -> Unit,
    onMoveDockApp: (String, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    var search by remember { mutableStateOf("") }
    val dockPkgSet = remember(dockApps) { dockApps.map { it.packageName }.toSet() }
    val filteredApps = remember(allApps, search) {
        if (search.isBlank()) allApps
        else allApps.filter { it.label.contains(search, ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 20.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .background(c.background.copy(alpha = 0.96f))
                .border(1.5.dp, c.accent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .padding(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "CUSTOMIZE DOCK (${dockApps.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.accent,
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Done",
                    tint = c.foreground.copy(alpha = 0.7f),
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(onClick = onDismiss),
                )
            }

            Spacer(Modifier.height(10.dp))

            // Section 1: Current Dock Apps (reorder / remove)
            Text(
                text = "IN DOCK (4 PER PAGE · INFINITE SWIPE)",
                style = MaterialTheme.typography.labelSmall,
                color = c.foreground.copy(alpha = 0.6f),
            )
            Spacer(Modifier.height(6.dp))

            if (dockApps.isEmpty()) {
                Text(
                    text = "Dock is empty. Tap + on any app below to add.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.foreground.copy(alpha = 0.5f),
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp),
                ) {
                    items(dockApps, key = { "dock-${it.packageName}" }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                AppIconThumb(app, c.accent)
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = c.brightForeground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Move left",
                                    tint = c.accent,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { onMoveDockApp(app.packageName, -1) },
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Move right",
                                    tint = c.accent,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { onMoveDockApp(app.packageName, 1) },
                                )
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove",
                                    tint = c.red,
                                    modifier = Modifier
                                        .size(19.dp)
                                        .clickable { onRemoveDockApp(app.packageName) },
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(thickness = 1.dp, color = c.foreground.copy(alpha = 0.14f))
            Spacer(Modifier.height(8.dp))

            // Section 2: Search & Add/Remove from All Apps
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.darkerBackground.copy(alpha = 0.8f))
                    .border(1.dp, c.foreground.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(16.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (search.isEmpty()) {
                        Text(
                            text = "Filter apps to add...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.foreground.copy(alpha = 0.45f),
                        )
                    }
                    BasicTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.brightForeground),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(filteredApps, key = { "all-${it.packageName}/${it.activityName}" }) { app ->
                    val inDock = app.packageName in dockPkgSet
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleDockApp(app.packageName) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            AppIconThumb(app, c.accent)
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (inDock) c.brightForeground else c.foreground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = if (inDock) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = if (inDock) "In Dock" else "Add to Dock",
                            tint = if (inDock) c.green else c.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.08f))
                }
            }
        }
    }
}

@Composable
private fun AppIconThumb(app: AppInfo, accent: Color) {
    if (app.icon != null) {
        Image(
            bitmap = app.icon,
            contentDescription = app.label,
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(6.dp)),
        )
    } else {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(accent.copy(alpha = 0.2f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = app.label.take(1).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
        }
    }
}
