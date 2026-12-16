package com.omarchy.launcher.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omarchy.launcher.theme.LocalOmarchyColors
import com.omarchy.launcher.ui.LauncherUiState

/**
 * Minimalist, hidden-by-default Omarchy Widgets Drawer:
 * - Now Playing Media Controller (Spotify / YouTube Music)
 * - Live Weather Summary Card (tap for full World Weather panel)
 * - btop System Monitor (MEM / DSK / BAT)
 * - Quick Action Pills + Reminders + Auto-Saving Scratchpad
 */
@Composable
fun WidgetsDrawer(
    state: LauncherUiState,
    onScratchpadChange: (String) -> Unit,
    onOpenNewReminder: () -> Unit,
    onRemoveReminder: (String) -> Unit,
    onOpenWeather: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaPrev: () -> Unit,
    onNextBackground: () -> Unit,
    onToggleNavBar: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenThemes: () -> Unit = {},
    onOpenCommunityThemes: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val c = LocalOmarchyColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .imePadding()
            .padding(top = 56.dp, start = 16.dp, end = 16.dp, bottom = 24.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.background.copy(alpha = 0.94f))
                .border(1.5.dp, c.accent.copy(alpha = 0.85f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "WIDGETS // ${state.activePalette.slug.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    ),
                    color = c.accent,
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = c.foreground.copy(alpha = 0.6f),
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onDismiss),
                )
            }

            // Widget 0a: Now Playing Media Controller (when media is active)
            state.nowPlaying?.let { media ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.darkerBackground.copy(alpha = 0.75f))
                        .border(1.dp, c.accent.copy(alpha = 0.45f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.MusicNote, null, tint = c.accent, modifier = Modifier.size(18.dp))
                        Column {
                            Text(
                                text = media.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.brightForeground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (media.artist.isNotBlank()) {
                                Text(
                                    text = media.artist,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.foreground.copy(alpha = 0.6f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.SkipPrevious, "Prev", tint = c.foreground, modifier = Modifier.size(20.dp).clickable(onClick = onMediaPrev))
                        Icon(
                            imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = c.accent,
                            modifier = Modifier.size(22.dp).clickable(onClick = onMediaPlayPause),
                        )
                        Icon(Icons.Rounded.SkipNext, "Next", tint = c.foreground, modifier = Modifier.size(20.dp).clickable(onClick = onMediaNext))
                    }
                }
            }

            // Widget 0b: Live Weather Card (tap -> World Weather Panel)
            state.activeCityWeather?.let { cw ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.darkerBackground.copy(alpha = 0.75f))
                        .border(1.dp, c.foreground.copy(alpha = 0.16f))
                        .clickable(onClick = onOpenWeather)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.WbSunny, null, tint = c.yellow, modifier = Modifier.size(18.dp))
                        Column {
                            Text(
                                text = "${cw.city.name}  ·  ${cw.conditionLabel}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.brightForeground,
                            )
                            Text(
                                text = "H:${cw.highC}° L:${cw.lowC}° · Wind ${cw.windKmh} km/h",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.foreground.copy(alpha = 0.6f),
                            )
                        }
                    }
                    Text(
                        text = "${cw.tempC}°",
                        style = MaterialTheme.typography.headlineMedium,
                        color = c.accent,
                    )
                }
            }

            // Widget 1: btop-style System Monitor
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "BTOP // SYSTEM",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.foreground.copy(alpha = 0.55f),
                )
                MetricBar("MEM", state.ramUsedPercent, c.cyan)
                MetricBar("DSK", state.storageUsedPercent, c.magenta)
                MetricBar(
                    label = if (state.isCharging) "BAT+" else "BAT",
                    percent = state.batteryPercent,
                    color = if (state.batteryPercent <= 20) c.red else c.green,
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.12f))

            // Widget 2: Quick Action Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickWidgetButton(
                    icon = Icons.Rounded.Image,
                    label = "BG Next",
                    modifier = Modifier.weight(1f),
                    onClick = onNextBackground,
                )
                QuickWidgetButton(
                    icon = Icons.Rounded.Wifi,
                    label = "Wi-Fi",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenWifi,
                )
                QuickWidgetButton(
                    icon = Icons.Rounded.Bluetooth,
                    label = "BT",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenBluetooth,
                )
                QuickWidgetButton(
                    icon = if (state.preferences.showSystemNavBar) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    label = "Nav",
                    active = state.preferences.showSystemNavBar,
                    modifier = Modifier.weight(1f),
                    onClick = onToggleNavBar,
                )
            }

            // Widget 2b: Quick Theme Switcher & Explore omarchy.org/themes
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .background(c.accent.copy(alpha = 0.12f))
                        .border(1.dp, c.accent.copy(alpha = 0.55f))
                        .clickable(onClick = onOpenThemes)
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(Icons.Rounded.Palette, null, tint = c.accent, modifier = Modifier.size(15.dp))
                    Text(
                        text = "Themes",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.accent,
                        maxLines = 1,
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1.35f)
                        .background(c.cyan.copy(alpha = 0.12f))
                        .border(1.dp, c.cyan.copy(alpha = 0.55f))
                        .clickable(onClick = onOpenCommunityThemes)
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(Icons.Rounded.Public, null, tint = c.cyan, modifier = Modifier.size(15.dp))
                    Text(
                        text = "omarchy.org/themes",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.cyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.12f))

            // Widget 3: Reminders
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "REMINDERS (${state.preferences.reminders.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.foreground.copy(alpha = 0.55f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add Reminder",
                        tint = c.accent,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onOpenNewReminder),
                    )
                }

                if (state.preferences.reminders.isEmpty()) {
                    Text(
                        text = "No active reminders.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.foreground.copy(alpha = 0.45f),
                    )
                } else {
                    state.preferences.reminders.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "• ${item.text}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.brightForeground,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove",
                                tint = c.red.copy(alpha = 0.8f),
                                modifier = Modifier
                                    .size(15.dp)
                                    .clickable { onRemoveReminder(item.id) },
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.12f))

            // Widget 4: Minimalist Scratchpad Note (auto-saved)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "SCRATCHPAD",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.foreground.copy(alpha = 0.55f),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.darkerBackground.copy(alpha = 0.7f))
                        .border(1.dp, c.foreground.copy(alpha = 0.14f))
                        .padding(10.dp),
                ) {
                    if (state.preferences.scratchpadNote.isEmpty()) {
                        Text(
                            text = "Type a quick note...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.foreground.copy(alpha = 0.4f),
                        )
                    }
                    BasicTextField(
                        value = state.preferences.scratchpadNote,
                        onValueChange = onScratchpadChange,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = c.brightForeground,
                            lineHeight = 18.sp,
                        ),
                        cursorBrush = SolidColor(c.accent),
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricBar(label: String, percent: Int, color: Color) {
    val c = LocalOmarchyColors.current
    val clamped = percent.coerceIn(0, 100)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label.padEnd(4),
            style = MaterialTheme.typography.labelSmall,
            color = c.foreground.copy(alpha = 0.75f),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .background(c.foreground.copy(alpha = 0.12f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped / 100f)
                    .fillMaxHeight()
                    .background(color),
            )
        }
        Text(
            text = "${clamped}%".padStart(4),
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}

@Composable
private fun QuickWidgetButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    Column(
        modifier = modifier
            .background(if (active) c.accent.copy(alpha = 0.18f) else c.foreground.copy(alpha = 0.06f))
            .border(1.dp, if (active) c.accent else c.foreground.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) c.accent else c.brightForeground,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = if (active) c.accent else c.foreground,
        )
    }
}
