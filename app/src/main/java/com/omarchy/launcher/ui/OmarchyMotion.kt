package com.omarchy.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable

/**
 * Unified Omarchy Motion System (see `DESIGN_RULES.md`).
 * Guarantees identical, snappy Hyprland-style enter/exit animations for EVERY overlay
 * whether opened on the Home Desktop or floating over an open third-party app.
 */
object OmarchyMotion {
    const val ENTER_DURATION_MS = 180
    const val EXIT_DURATION_MS = 140

    val overlayEnter = fadeIn(
        animationSpec = tween(durationMillis = ENTER_DURATION_MS, easing = FastOutSlowInEasing),
    ) + slideInVertically(
        animationSpec = tween(durationMillis = ENTER_DURATION_MS, easing = FastOutSlowInEasing),
        initialOffsetY = { -it / 16 },
    )

    val overlayExit = fadeOut(
        animationSpec = tween(durationMillis = EXIT_DURATION_MS, easing = FastOutLinearInEasing),
    ) + slideOutVertically(
        animationSpec = tween(durationMillis = EXIT_DURATION_MS, easing = FastOutLinearInEasing),
        targetOffsetY = { -it / 18 },
    )
}

@Composable
fun OmarchyOverlayMotion(
    visible: Boolean,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = OmarchyMotion.overlayEnter,
        exit = OmarchyMotion.overlayExit,
    ) {
        content()
    }
}
