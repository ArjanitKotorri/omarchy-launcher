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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.omarchy.launcher.notifications.NowPlayingState
import com.omarchy.launcher.theme.LocalOmarchyColors

/**
 * Compact Omarchy Home Desktop Media Pill — appears cleanly below the clock on Workspace 1
 * ONLY when media is active, and vanishes automatically when stopped so the wallpaper stays clean.
 */
@Composable
fun HomeMediaPill(
    nowPlaying: NowPlayingState?,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenOverlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalOmarchyColors.current
    val shape = RoundedCornerShape(12.dp)
    AnimatedVisibility(
        visible = nowPlaying != null,
        enter = fadeIn() + slideInVertically(initialOffsetY = { -it / 4 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { -it / 4 }),
        modifier = modifier,
    ) {
        val media = nowPlaying ?: return@AnimatedVisibility
        val artBmp = remember(media.albumArt) { media.albumArt?.asImageBitmap() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .clip(shape)
                .background(c.background.copy(alpha = 0.72f))
                .border(1.dp, c.accent.copy(alpha = 0.55f), shape)
                .clickable(onClick = onOpenOverlay)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Mini album art or accent music badge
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

            // Track + source app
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
                    append(media.appLabel.ifBlank { media.packageName.substringAfterLast('.') })
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.accent.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // 1-tap Play/Pause + Next
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(c.accent.copy(alpha = 0.18f))
                    .clickable(onClick = onPlayPause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (media.isPlaying) "Pause" else "Play",
                    tint = c.brightForeground,
                    modifier = Modifier.size(18.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onNext),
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

/**
 * Full Omarchy MPRIS Media Player Overlay — opened from the permanent Waybar `♫` icon
 * (works on BOTH Home Desktop and over any open app) or by tapping `HomeMediaPill`.
 */
@Composable
fun MediaPlayerOverlay(
    nowPlaying: NowPlayingState?,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onOpenSourceApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    val cardShape = RoundedCornerShape(12.dp)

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
        Column(
            modifier = Modifier
                .padding(top = 54.dp, start = 16.dp, end = 16.dp)
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(cardShape)
                .background(c.background.copy(alpha = 0.96f))
                .border(1.5.dp, c.accent, cardShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header row: NOW PLAYING // SOURCE APP + audio output + close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = if (nowPlaying != null) {
                            "MEDIA // ${nowPlaying.appLabel.ifBlank { nowPlaying.packageName.substringAfterLast('.') }.uppercase()}"
                        } else {
                            "MEDIA // IDLE"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = c.accent,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (nowPlaying != null) {
                        val isBt = nowPlaying.audioOutputLabel != "Speaker"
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
                                imageVector = if (isBt) Icons.Rounded.Headphones else Icons.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = c.cyan,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = nowPlaying.audioOutputLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = c.foreground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = c.foreground.copy(alpha = 0.7f),
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onDismiss),
                    )
                }
            }

            if (nowPlaying == null) {
                Text(
                    text = "Nothing is playing right now. Start Spotify, YouTube, Brave, or any audio app to control it here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.foreground.copy(alpha = 0.7f),
                )
            } else {
                val artBmp = remember(nowPlaying.albumArt) { nowPlaying.albumArt?.asImageBitmap() }

                // Album Art + Track Metadata + Open App button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.accent.copy(alpha = 0.16f))
                            .border(1.dp, c.accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .clickable {
                                onOpenSourceApp()
                                onDismiss()
                            },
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
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = nowPlaying.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = c.brightForeground,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (nowPlaying.artist.isNotBlank()) {
                            Text(
                                text = nowPlaying.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.foreground.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(c.accent.copy(alpha = 0.15f))
                                .clickable {
                                    onOpenSourceApp()
                                    onDismiss()
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = c.accent,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = "OPEN ${nowPlaying.appLabel.ifBlank { "APP" }.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.accent,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Interactive Seek Bar (when duration is reported by the player)
                if (nowPlaying.durationMs > 0L) {
                    val progress = (nowPlaying.positionMs.toFloat() / nowPlaying.durationMs.toFloat())
                        .coerceIn(0f, 1f)
                    Column {
                        Slider(
                            value = progress,
                            onValueChange = { frac ->
                                onSeekTo((frac * nowPlaying.durationMs).toLong())
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = c.accent,
                                activeTrackColor = c.accent,
                                inactiveTrackColor = c.foreground.copy(alpha = 0.2f),
                            ),
                            modifier = Modifier.height(24.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatMs(nowPlaying.positionMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.foreground.copy(alpha = 0.65f),
                            )
                            Text(
                                text = formatMs(nowPlaying.durationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.foreground.copy(alpha = 0.65f),
                            )
                        }
                    }
                }

                // Transport Controls: Prev · Play/Pause · Next
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.foreground.copy(alpha = 0.08f))
                            .border(1.dp, c.foreground.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onPrev),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            tint = c.brightForeground,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.accent)
                            .clickable(onClick = onPlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (nowPlaying.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (nowPlaying.isPlaying) "Pause" else "Play",
                            tint = c.background,
                            modifier = Modifier.size(26.dp),
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.foreground.copy(alpha = 0.08f))
                            .border(1.dp, c.foreground.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onNext),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = c.brightForeground,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format("%d:%02d", min, sec)
}
