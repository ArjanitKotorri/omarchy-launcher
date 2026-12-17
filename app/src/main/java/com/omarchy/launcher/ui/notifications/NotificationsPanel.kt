package com.omarchy.launcher.ui.notifications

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omarchy.launcher.media.OmarchyMediaSession
import com.omarchy.launcher.notifications.OmarchyNotification
import com.omarchy.launcher.theme.LocalOmarchyColors
import com.omarchy.launcher.ui.media.OmarchyMediaCard

/**
 * Omarchy-themed Notification & Media Control Center Overlay.
 * Displays live multi-session Media Player + Android notifications styled in your active `colors.toml` theme.
 */
@Composable
fun NotificationsPanel(
    notifications: List<OmarchyNotification>,
    isServiceConnected: Boolean,
    mediaSessions: List<OmarchyMediaSession> = emptyList(),
    activeMediaSession: OmarchyMediaSession? = null,
    onSelectMediaSession: (String) -> Unit = {},
    onMediaPlayPause: (String) -> Unit = {},
    onMediaPrev: (String) -> Unit = {},
    onMediaNext: (String) -> Unit = {},
    onMediaSeekTo: (String, Long) -> Unit = { _, _ -> },
    onOpenMediaApp: (String) -> Unit = {},
    onOpenNotification: (OmarchyNotification) -> Unit,
    onDismissNotification: (String) -> Unit,
    onClearAll: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalOmarchyColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(top = 56.dp, start = 18.dp, end = 18.dp, bottom = 24.dp),
        contentAlignment = Alignment.TopCenter,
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "NOTIFICATIONS (${notifications.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                        ),
                        color = c.accent,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (notifications.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = "Clear All",
                            tint = c.green,
                            modifier = Modifier
                                .size(19.dp)
                                .clickable(onClick = onClearAll),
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

            if (mediaSessions.isNotEmpty() || activeMediaSession != null) {
                OmarchyMediaCard(
                    sessions = mediaSessions,
                    activeSession = activeMediaSession,
                    onSelectSession = onSelectMediaSession,
                    onPlayPause = onMediaPlayPause,
                    onPrev = onMediaPrev,
                    onNext = onMediaNext,
                    onSeekTo = onMediaSeekTo,
                    onOpenSourceApp = { key ->
                        onOpenMediaApp(key)
                        onDismiss()
                    },
                    compact = true,
                )
            }

            if (!isServiceConnected) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.accent.copy(alpha = 0.16f))
                        .border(1.dp, c.accent)
                        .clickable(onClick = onRequestNotificationAccess)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.LockOpen, null, tint = c.accent, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Enable Omarchy Notification Access (also unlocks Now Playing) ›",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.brightForeground,
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.14f))

            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "All clear — zero unread notifications.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.foreground.copy(alpha = 0.55f),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(notifications, key = { it.key }) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(c.darkerBackground.copy(alpha = 0.75f))
                                .border(1.dp, c.foreground.copy(alpha = 0.14f))
                                .clickable { onOpenNotification(item) }
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${item.appLabel.uppercase()}  ·  ${item.timeLabel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = c.accent,
                                )
                                if (item.isClearable) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss",
                                        tint = c.foreground.copy(alpha = 0.5f),
                                        modifier = Modifier
                                            .size(15.dp)
                                            .clickable { onDismissNotification(item.key) },
                                    )
                                }
                            }
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = c.brightForeground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.text.isNotBlank()) {
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.foreground.copy(alpha = 0.85f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}
