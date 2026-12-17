package com.omarchy.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Unified Omarchy Motion System (see `DESIGN_RULES.md`).
 * Guarantees identical, snappy Hyprland-style enter/exit animations AND universal
 * swipe-to-dismiss (swipe left/right anywhere on any menu, pull down at the top of
 * any list, or swipe down on any header/card/scrim).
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
    onDismiss: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = OmarchyMotion.overlayEnter,
        exit = OmarchyMotion.overlayExit,
    ) {
        if (onDismiss == null) {
            content()
        } else {
            val density = LocalDensity.current
            val dismissDownPx = with(density) { 74.dp.toPx() }
            val dismissHorizPx = with(density) { 56.dp.toPx() }
            var pullDownPx by remember { mutableFloatStateOf(0f) }
            var childScrolledVertically by remember { mutableStateOf(false) }

            val nestedScrollConnection = remember(onDismiss, dismissDownPx) {
                object : NestedScrollConnection {
                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource,
                    ): Offset {
                        if (abs(consumed.y) > 2f) {
                            childScrolledVertically = true
                        }
                        if (source == NestedScrollSource.UserInput && available.y > 0f) {
                            pullDownPx = (pullDownPx + available.y).coerceAtMost(dismissDownPx * 1.6f)
                            if (pullDownPx >= dismissDownPx) {
                                pullDownPx = 0f
                                onDismiss()
                            }
                            return Offset(0f, available.y)
                        } else if (pullDownPx > 0f && available.y < 0f) {
                            pullDownPx = (pullDownPx + available.y).coerceAtLeast(0f)
                        }
                        return Offset.Zero
                    }

                    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                        if (pullDownPx >= dismissDownPx * 0.5f || (pullDownPx > 12f && available.y > 500f)) {
                            pullDownPx = 0f
                            onDismiss()
                        } else {
                            pullDownPx = 0f
                        }
                        childScrolledVertically = false
                        return Velocity.Zero
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(nestedScrollConnection)
                    .pointerInput(onDismiss, dismissDownPx, dismissHorizPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            childScrolledVertically = false
                            var fired = false
                            var lastPos = down.position
                            var totalDx = 0f
                            var totalDy = 0f
                            while (true) {
                                // Observe on Initial pass so `.clickable` on menu cards/scrims cannot swallow the swipe!
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (!fired) {
                                        if (pullDownPx >= dismissDownPx * 0.55f) {
                                            onDismiss()
                                        }
                                        pullDownPx = 0f
                                    }
                                    childScrolledVertically = false
                                    break
                                }
                                val delta = change.position - lastPos
                                lastPos = change.position
                                totalDx += delta.x
                                totalDy += delta.y

                                if (!fired) {
                                    // 1. Horizontal swipe left OR right anywhere -> instant close!
                                    if (abs(totalDx) >= dismissHorizPx && abs(totalDx) > abs(totalDy) * 1.25f) {
                                        fired = true
                                        pullDownPx = 0f
                                        change.consume()
                                        onDismiss()
                                    } else if (!childScrolledVertically && totalDy > 18f && totalDy > abs(totalDx) * 1.3f) {
                                        // 2. Downward swipe on non-scrollable headers, cards, or dimmed scrim
                                        pullDownPx = totalDy.coerceAtMost(dismissDownPx * 1.6f)
                                        if (totalDy >= dismissDownPx) {
                                            fired = true
                                            pullDownPx = 0f
                                            change.consume()
                                            onDismiss()
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .graphicsLayer {
                        if (pullDownPx > 0f) {
                            translationY = pullDownPx * 0.4f
                            alpha = (1f - (pullDownPx / (dismissDownPx * 2.2f))).coerceIn(0.68f, 1f)
                        }
                    },
            ) {
                content()
            }
        }
    }
}
