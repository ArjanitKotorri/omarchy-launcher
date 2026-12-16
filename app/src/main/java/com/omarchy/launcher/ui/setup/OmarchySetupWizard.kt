package com.omarchy.launcher.ui.setup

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Home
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omarchy.launcher.theme.LocalOmarchyColors

/**
 * Plug-and-Play First-Run Setup Wizard.
 * Appears automatically when Omarchy is not yet set as Android's Default Home Launcher so new
 * users installing the APK from GitHub can activate Default Home, Waybar/Gestures, and Notifications
 * in 3 taps without hunting through HyperOS/Android Settings.
 */
@Composable
fun OmarchySetupWizard(
    isDefaultHome: Boolean,
    isGestureServiceActive: Boolean,
    isNotificationAccessActive: Boolean,
    onRequestDefaultHome: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalOmarchyColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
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
                .background(c.background.copy(alpha = 0.97f))
                .border(1.5.dp, c.accent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .padding(18.dp),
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
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "OMARCHY // QUICK SETUP",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                        ),
                        color = c.accent,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Skip",
                    tint = c.foreground.copy(alpha = 0.6f),
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onDismiss),
                )
            }

            Text(
                text = "Set Omarchy as your default Home launcher so apps, gestures, and Waybar work seamlessly.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.foreground.copy(alpha = 0.8f),
            )

            HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.14f))

            SetupStepRow(
                icon = Icons.Rounded.Home,
                title = "1. Set as Default Launcher",
                subtitle = "Required so Home & apps stay inside Omarchy",
                isDone = isDefaultHome,
                actionLabel = "SET DEFAULT ›",
                onClick = onRequestDefaultHome,
            )

            SetupStepRow(
                icon = Icons.Rounded.Gesture,
                title = "2. Waybar & Edge Gestures",
                subtitle = "Enables permanent Waybar, Hyprland borders & swipes",
                isDone = isGestureServiceActive,
                actionLabel = "ENABLE ›",
                onClick = onOpenAccessibility,
            )

            SetupStepRow(
                icon = Icons.Rounded.Notifications,
                title = "3. Notification Center (Optional)",
                subtitle = "Shows unread badges & Now Playing media controls",
                isDone = isNotificationAccessActive,
                actionLabel = "ENABLE ›",
                onClick = onOpenNotificationAccess,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isDefaultHome) c.accent.copy(alpha = 0.22f) else c.foreground.copy(alpha = 0.08f))
                    .border(1.dp, if (isDefaultHome) c.accent else c.foreground.copy(alpha = 0.25f))
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isDefaultHome) "ENTER OMARCHY ›" else "SKIP FOR NOW",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    ),
                    color = if (isDefaultHome) c.accent else c.foreground.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@Composable
private fun SetupStepRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDone: Boolean,
    actionLabel: String,
    onClick: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDone) c.green.copy(alpha = 0.10f) else c.darkerBackground.copy(alpha = 0.85f))
            .border(
                1.dp,
                if (isDone) c.green.copy(alpha = 0.55f) else c.foreground.copy(alpha = 0.16f),
                RoundedCornerShape(4.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (isDone) Icons.Rounded.CheckCircle else icon,
            contentDescription = null,
            tint = if (isDone) c.green else c.accent,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = c.brightForeground,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = c.foreground.copy(alpha = 0.62f),
            )
        }
        Text(
            text = if (isDone) "ACTIVE" else actionLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (isDone) c.green else c.accent,
        )
    }
}
