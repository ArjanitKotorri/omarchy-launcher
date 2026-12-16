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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VisibilityOff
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
import com.omarchy.launcher.data.ShizukuStatus
import com.omarchy.launcher.theme.LocalOmarchyColors

/**
 * HyperOS-Aware Plug-and-Play Quick Setup Wizard.
 * Stays open across all steps until the user taps `ENTER OMARCHY ›` / `SKIP FOR NOW`,
 * and can be reopened anytime from `Omarchy Menu → Setup → Quick Setup Wizard`.
 */
@Composable
fun OmarchySetupWizard(
    isDefaultHome: Boolean,
    isGestureServiceActive: Boolean,
    isHyperOsNavHidden: Boolean,
    isCrispTransitions: Boolean,
    isFreeformShrink: Boolean = false,
    isNotificationAccessActive: Boolean,
    shizukuStatus: ShizukuStatus,
    onRequestDefaultHome: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOwnAppInfo: () -> Unit,
    onToggleHyperOsNavHidden: () -> Unit,
    onToggleCrispTransitions: () -> Unit,
    onToggleFreeformShrink: () -> Unit = {},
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
            .padding(horizontal = 18.dp, vertical = 44.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .background(c.background.copy(alpha = 0.97f))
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
                text = "Replace your stock launcher & navigation cleanly with Omarchy's Waybar, gestures, and workspaces.",
                style = MaterialTheme.typography.bodySmall,
                color = c.foreground.copy(alpha = 0.8f),
            )

            HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.14f))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SetupStepRow(
                    icon = Icons.Rounded.Home,
                    title = "1. Default Home Launcher",
                    subtitle = "Keeps Home & apps inside Omarchy",
                    isDone = isDefaultHome,
                    actionLabel = "SET DEFAULT ›",
                    onClick = onRequestDefaultHome,
                )

                // Step 2 includes a direct HyperOS `APP INFO` shortcut for "Allow restricted settings"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isGestureServiceActive) c.green.copy(alpha = 0.10f) else c.darkerBackground.copy(alpha = 0.85f))
                        .border(
                            1.dp,
                            if (isGestureServiceActive) c.green.copy(alpha = 0.55f) else c.foreground.copy(alpha = 0.16f),
                            RoundedCornerShape(4.dp),
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenAccessibility),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = if (isGestureServiceActive) Icons.Rounded.CheckCircle else Icons.Rounded.Gesture,
                            contentDescription = null,
                            tint = if (isGestureServiceActive) c.green else c.accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "2. Waybar & Edge Gestures",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.brightForeground,
                            )
                            Text(
                                text = "Permanent Waybar, Hyprland borders & full-screen swipes",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.foreground.copy(alpha = 0.62f),
                            )
                        }
                        Text(
                            text = if (isGestureServiceActive) "ACTIVE" else "ENABLE ›",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isGestureServiceActive) c.green else c.accent,
                        )
                    }
                    if (!isGestureServiceActive) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "HyperOS locked? Tap App Info → ⋮ → Allow restricted",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = c.yellow.copy(alpha = 0.88f),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "APP INFO",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = c.cyan,
                                modifier = Modifier
                                    .border(0.75.dp, c.cyan.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                                    .clickable(onClick = onOpenOwnAppInfo)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                SetupStepRow(
                    icon = Icons.Rounded.VisibilityOff,
                    title = "3. Hide Xiaomi 3-Button Bar",
                    subtitle = if (isHyperOsNavHidden) {
                        "Hidden globally — Omarchy gestures own the screen"
                    } else if (shizukuStatus == ShizukuStatus.READY) {
                        "1-tap HyperOS takeover via Shizuku (persists on reboot)"
                    } else {
                        "Uses Shizuku (${shizukuStatus.label}) to hide 3-button bar"
                    },
                    isDone = isHyperOsNavHidden,
                    actionLabel = "HIDE BAR ›",
                    onClick = onToggleHyperOsNavHidden,
                )

                SetupStepRow(
                    icon = Icons.Rounded.Bolt,
                    title = "4. True Hyprland Window Shrink",
                    subtitle = "Shrinks apps cleanly inside the border gap (zero clipped pixels)",
                    isDone = isFreeformShrink,
                    actionLabel = "ENABLE ›",
                    onClick = onToggleFreeformShrink,
                )

                SetupStepRow(
                    icon = Icons.Rounded.Bolt,
                    title = "5. Crisp Hyprland Transitions",
                    subtitle = "Removes Xiaomi's stock app zoom animation",
                    isDone = isCrispTransitions,
                    actionLabel = "ENABLE ›",
                    onClick = onToggleCrispTransitions,
                )

                SetupStepRow(
                    icon = Icons.Rounded.Notifications,
                    title = "6. Notification Center (Optional)",
                    subtitle = "Unread badges & Now Playing media controls",
                    isDone = isNotificationAccessActive,
                    actionLabel = "ENABLE ›",
                    onClick = onOpenNotificationAccess,
                )
            }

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
