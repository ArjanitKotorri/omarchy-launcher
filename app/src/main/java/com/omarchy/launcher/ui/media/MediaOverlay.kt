package com.omarchy.launcher.ui.media

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omarchy.launcher.media.OmarchyMediaSession
import com.omarchy.launcher.theme.LocalOmarchyColors
import kotlinx.coroutines.delay

/**
 * Compact Omarchy Home Desktop Media Pill — appears cleanly below the clock on Workspace 1
 * ONLY when real media is active, and vanishes automatically when stopped so the wallpaper stays clean.
 */
@Composable
fun HomeMediaPill(
    session: OmarchyMediaSession?,
    sessionCount: Int = 1,
    onPlayPause: (String) -> Unit,
    onNext: (String) -> Unit,
    onOpenOverlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalOmarchyColors.current
    val shape = RoundedCornerShape(12.dp)
    AnimatedVisibility(
        visible = session != null,
        enter = fadeIn() + slideInVertically(initialOffsetY = { -it / 4 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { -it / 4 }),
        modifier = modifier,
    ) {
        val media = session ?: return@AnimatedVisibility
        val artBmp = remember(media.albumArt) { media.albumArt?.asImageBitmap() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .clip(shape)
                .background(c.background.copy(alpha = 0.76f))
                .border(1.dp, c.accent.copy(alpha = 0.55f), shape)
                .clickable(onClick = onOpenOverlay)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(c.accent.copy(alpha = 0.18f))
                    .border(1.dp, c.accent.copy(alpha = 0.35f), RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (artBmp != null) {
                    Image(
                        bitmap = artBmp,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.brightForeground,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = buildString {
                    if (media.artist.isNotBlank()) {
                        append(media.artist)
                        append(" · ")
                    }
                    append(media.appLabel)
                    if (sessionCount > 1) append(" (+${sessionCount - 1})")
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.accent.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (media.canPlayPause) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.accent.copy(alpha = 0.22f))
                        .clickable { onPlayPause(media.key) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (media.isPlaying) "Pause" else "Play",
                        tint = c.brightForeground,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (media.canSkipNext) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onNext(media.key) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = c.foreground,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/**
 * Reusable, multi-session, capability-aware Omarchy Media Player Card.
 * Used inside BOTH the pull-down Notifications Center AND the standalone Media Overlay.
 * Live seekbar ticks ONLY while visible on screen (0% idle CPU/battery).
 */
@Composable
fun OmarchyMediaCard(
    sessions: List<OmarchyMediaSession>,
    activeSession: OmarchyMediaSession?,
    onSelectSession: (String) -> Unit,
    onPlayPause: (String) -> Unit,
    onPrev: (String) -> Unit,
    onNext: (String) -> Unit,
    onSeekTo: (String, Long) -> Unit,
    onOpenSourceApp: (String) -> Unit,
    compact: Boolean = false,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val c = LocalOmarchyColors.current
    val media = activeSession ?: sessions.firstOrNull()
    val cardShape = RoundedCornerShape(10.dp)

    // Live extrapolated position — ticks ONLY while this card is composed AND actively playing!
    var livePosMs by remember(media?.key, media?.positionMs, media?.lastPositionUpdateTimeMs) {
        mutableLongStateOf(media?.livePositionMs() ?: 0L)
    }
    LaunchedEffect(media?.key, media?.isPlaying, media?.positionMs, media?.lastPositionUpdateTimeMs) {
        val m = media ?: return@LaunchedEffect
        livePosMs = m.livePositionMs()
        if (m.isPlaying && m.durationMs > 0L) {
            while (true) {
                delay(500L)
                livePosMs = m.livePositionMs()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(if (compact) c.darkerBackground.copy(alpha = 0.92f) else c.background.copy(alpha = 0.96f))
            .border(if (compact) 1.dp else 1.5.dp, c.accent.copy(alpha = if (compact) 0.6f else 1f), cardShape)
            .padding(if (compact) 12.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Multi-session source switcher chips when 2+ apps have active media (e.g. SPOTIFY · YOUTUBE · BRAVE)
        if (sessions.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                sessions.forEach { s ->
                    val selected = s.key == media?.key
                    val chipShape = RoundedCornerShape(6.dp)
                    Row(
                        modifier = Modifier
                            .clip(chipShape)
                            .background(if (selected) c.accent.copy(alpha = 0.22f) else c.foreground.copy(alpha = 0.06f))
                            .border(
                                1.dp,
                                if (selected) c.accent else c.foreground.copy(alpha = 0.16f),
                                chipShape,
                            )
                            .clickable { onSelectSession(s.key) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (s.isPlaying) {
                            Icon(Icons.Rounded.MusicNote, null, tint = c.accent, modifier = Modifier.size(11.dp))
                        }
                        Text(
                            text = s.appLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                letterSpacing = 0.5.sp,
                            ),
                            color = if (selected) c.accent else c.foreground.copy(alpha = 0.72f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Header: Source App (tap to open) + Audio Output pill (Speaker / Bluetooth) + optional Close
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = if (media != null) {
                    Modifier.clickable { onOpenSourceApp(media.key) }
                } else {
                    Modifier
                },
            ) {
                Icon(Icons.Rounded.MusicNote, null, tint = c.accent, modifier = Modifier.size(14.dp))
                Text(
                    text = if (media != null) {
                        "MEDIA // ${media.appLabel.uppercase()}"
                    } else {
                        "MEDIA // IDLE"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                    ),
                    color = c.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (media != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "Open App",
                        tint = c.accent.copy(alpha = 0.8f),
                        modifier = Modifier.size(12.dp),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (media != null) {
                    val isBt = media.audioOutputLabel != "Speaker"
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.foreground.copy(alpha = 0.08f))
                            .border(1.dp, c.foreground.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = if (isBt) Icons.Rounded.Headphones else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = c.cyan,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = media.audioOutputLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.foreground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (onClose != null) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = c.foreground.copy(alpha = 0.7f),
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onClose),
                    )
                }
            }
        }

        if (media == null) {
            Text(
                text = "Nothing is playing right now. Start Spotify, YouTube, Brave, or any audio/video app to control it here.",
                style = MaterialTheme.typography.bodySmall,
                color = c.foreground.copy(alpha = 0.7f),
            )
        } else {
            val artBmp = remember(media.albumArt) { media.albumArt?.asImageBitmap() }
            val artSize = if (compact) 48.dp else 60.dp

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(artSize)
                        .clip(RoundedCornerShape(9.dp))
                        .background(c.accent.copy(alpha = 0.16f))
                        .border(1.dp, c.accent.copy(alpha = 0.38f), RoundedCornerShape(9.dp))
                        .clickable { onOpenSourceApp(media.key) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (artBmp != null) {
                        Image(
                            bitmap = artBmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(if (compact) 22.dp else 28.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = media.title,
                        style = if (compact) {
                            MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        } else {
                            MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        },
                        color = c.brightForeground,
                        maxLines = if (compact) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (media.artist.isNotBlank()) {
                        Text(
                            text = media.artist,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.foreground.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (compact) {
                    // Compact inline transport buttons (Prev / Play-Pause / Next)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(c.foreground.copy(alpha = if (media.canSkipPrev) 0.10f else 0.04f))
                                .alpha(if (media.canSkipPrev) 1f else 0.35f)
                                .then(
                                    if (media.canSkipPrev) Modifier.clickable { onPrev(media.key) } else Modifier,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, "Previous", tint = c.brightForeground, modifier = Modifier.size(18.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(c.accent)
                                .clickable { onPlayPause(media.key) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (media.isPlaying) "Pause" else "Play",
                                tint = c.background,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(c.foreground.copy(alpha = if (media.canSkipNext) 0.10f else 0.04f))
                                .alpha(if (media.canSkipNext) 1f else 0.35f)
                                .then(
                                    if (media.canSkipNext) Modifier.clickable { onNext(media.key) } else Modifier,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.SkipNext, "Next", tint = c.brightForeground, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Live Seekbar (shown whenever the player reports duration > 0)
            if (media.durationMs > 0L) {
                val frac = (livePosMs.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f)
                Column {
                    Slider(
                        value = frac,
                        enabled = media.canSeek,
                        onValueChange = { f ->
                            val target = (f * media.durationMs).toLong()
                            livePosMs = target
                            onSeekTo(media.key, target)
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = c.accent,
                            activeTrackColor = c.accent,
                            inactiveTrackColor = c.foreground.copy(alpha = 0.2f),
                        ),
                        modifier = Modifier.height(22.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatMs(livePosMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.foreground.copy(alpha = 0.65f),
                        )
                        Text(
                            text = formatMs(media.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.foreground.copy(alpha = 0.65f),
                        )
                    }
                }
            }

            if (!compact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.foreground.copy(alpha = if (media.canSkipPrev) 0.10f else 0.04f))
                            .border(1.dp, c.foreground.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                            .alpha(if (media.canSkipPrev) 1f else 0.35f)
                            .then(
                                if (media.canSkipPrev) Modifier.clickable { onPrev(media.key) } else Modifier,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.SkipPrevious, "Previous", tint = c.brightForeground, modifier = Modifier.size(22.dp))
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.accent)
                            .clickable { onPlayPause(media.key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (media.isPlaying) "Pause" else "Play",
                            tint = c.background,
                            modifier = Modifier.size(26.dp),
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.foreground.copy(alpha = if (media.canSkipNext) 0.10f else 0.04f))
                            .border(1.dp, c.foreground.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                            .alpha(if (media.canSkipNext) 1f else 0.35f)
                            .then(
                                if (media.canSkipNext) Modifier.clickable { onNext(media.key) } else Modifier,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.SkipNext, "Next", tint = c.brightForeground, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

/** Standalone Media Player Overlay (opened when tapping HomeMediaPill). */
@Composable
fun MediaPlayerOverlay(
    sessions: List<OmarchyMediaSession>,
    activeSession: OmarchyMediaSession?,
    onSelectSession: (String) -> Unit,
    onPlayPause: (String) -> Unit,
    onPrev: (String) -> Unit,
    onNext: (String) -> Unit,
    onSeekTo: (String, Long) -> Unit,
    onOpenSourceApp: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        OmarchyMediaCard(
            sessions = sessions,
            activeSession = activeSession,
            onSelectSession = onSelectSession,
            onPlayPause = onPlayPause,
            onPrev = onPrev,
            onNext = onNext,
            onSeekTo = onSeekTo,
            onOpenSourceApp = { key ->
                onOpenSourceApp(key)
                onDismiss()
            },
            compact = false,
            onClose = onDismiss,
            modifier = Modifier
                .padding(top = 54.dp, start = 16.dp, end = 16.dp)
                .widthIn(max = 420.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        )
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format("%d:%02d", min, sec)
}
