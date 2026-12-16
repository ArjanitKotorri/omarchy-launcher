package com.omarchy.launcher.ui.theme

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omarchy.launcher.data.CommunityThemeEntry
import com.omarchy.launcher.data.CommunityThemeRepository
import com.omarchy.launcher.theme.LocalOmarchyColors

@Composable
fun CommunityThemesModal(
    themes: List<CommunityThemeEntry>,
    isLoading: Boolean,
    installingSlug: String?,
    installedSlugs: Set<String>,
    onInstallTheme: (CommunityThemeEntry) -> Unit,
    onViewUrl: (String, String) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    var query by remember { mutableStateOf("") }
    var previewingEntry by remember { mutableStateOf<CommunityThemeEntry?>(null) }

    val filtered = remember(themes, query) {
        val q = query.trim()
        if (q.isEmpty()) themes
        else themes.filter { it.name.contains(q, ignoreCase = true) || it.repoUrl.contains(q, ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 16.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 650.dp)
                .background(c.background.copy(alpha = 0.97f))
                .border(1.5.dp, c.accent.copy(alpha = 0.9f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .padding(14.dp),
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
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "OMARCHY.ORG // THEMES",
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
                    Text(
                        text = "WEB ↗",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.cyan,
                        modifier = Modifier.clickable {
                            onViewUrl("Omarchy Themes", "https://omarchy.org/themes/")
                        },
                    )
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

            // Search bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.darkerBackground)
                    .border(1.dp, c.foreground.copy(alpha = 0.2f))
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
                    if (query.isEmpty()) {
                        Text(
                            text = if (themes.isEmpty()) "Loading themes..." else "Search ${themes.size} community themes...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.foreground.copy(alpha = 0.45f),
                            maxLines = 1,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.brightForeground),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.14f))

            when {
                isLoading && themes.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                color = c.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = "Fetching omarchy.org/themes...",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.foreground.copy(alpha = 0.65f),
                            )
                        }
                    }
                }
                filtered.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = if (themes.isEmpty()) "Could not load catalog (check internet)" else "No themes match \"$query\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.foreground.copy(alpha = 0.65f),
                            )
                            if (themes.isEmpty()) {
                                Text(
                                    text = "[ RETRY ]",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = c.accent,
                                    modifier = Modifier.clickable(onClick = onRefresh),
                                )
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(filtered, key = { it.repoUrl }) { entry ->
                            CommunityThemeCard(
                                entry = entry,
                                isInstalled = entry.slug in installedSlugs,
                                isInstalling = installingSlug == entry.slug,
                                onView = { previewingEntry = entry },
                                onInstall = { onInstallTheme(entry) },
                            )
                        }
                    }
                }
            }
        }

        // In-App Live Theme Preview Dialog (tap VIEW or thumbnail to inspect before installing!)
        previewingEntry?.let { entry ->
            val isInstalled = entry.slug in installedSlugs
            val isInstalling = installingSlug == entry.slug
            var fullPreview by remember(entry.previewUrl) { mutableStateOf<ImageBitmap?>(null) }
            LaunchedEffect(entry.previewUrl) {
                fullPreview = CommunityThemeRepository.loadPreviewBitmap(entry.previewUrl)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { previewingEntry = null },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.background.copy(alpha = 0.98f))
                        .border(1.5.dp, c.accent)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {}
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "THEME PREVIEW",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                                color = c.cyan,
                            )
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = c.brightForeground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close preview",
                            tint = c.foreground,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { previewingEntry = null },
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.darkerBackground)
                            .border(1.dp, c.foreground.copy(alpha = 0.16f), RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (fullPreview != null) {
                            Image(
                                bitmap = fullPreview!!,
                                contentDescription = entry.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            CircularProgressIndicator(
                                color = c.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    Text(
                        text = entry.repoUrl.removePrefix("https://"),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.foreground.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(c.foreground.copy(alpha = 0.08f))
                                .border(1.dp, c.foreground.copy(alpha = 0.28f))
                                .clickable {
                                    previewingEntry = null
                                    onViewUrl(entry.name, entry.repoUrl)
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "GITHUB ↗",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.brightForeground,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.4f)
                                .background(if (isInstalled) c.green.copy(alpha = 0.2f) else c.accent.copy(alpha = 0.22f))
                                .border(1.dp, if (isInstalled) c.green else c.accent)
                                .clickable(enabled = !isInstalling) {
                                    previewingEntry = null
                                    onInstallTheme(entry)
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = when {
                                    isInstalling -> "INSTALLING..."
                                    isInstalled -> "USE THEME"
                                    else -> "INSTALL & APPLY"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isInstalled) c.green else c.accent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityThemeCard(
    entry: CommunityThemeEntry,
    isInstalled: Boolean,
    isInstalling: Boolean,
    onView: () -> Unit,
    onInstall: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    var preview by remember(entry.previewUrl) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(entry.previewUrl) {
        preview = CommunityThemeRepository.loadPreviewBitmap(entry.previewUrl)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.darkerBackground)
            .border(1.dp, if (isInstalled) c.accent.copy(alpha = 0.65f) else c.foreground.copy(alpha = 0.16f))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Real preview image from omarchy.org/assets/themes/<slug>.webp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(c.background)
                .clickable(onClick = onView),
            contentAlignment = Alignment.Center,
        ) {
            if (preview != null) {
                Image(
                    bitmap = preview!!,
                    contentDescription = entry.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = entry.name.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.foreground.copy(alpha = 0.4f),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = c.brightForeground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            Spacer(Modifier.width(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // Quick View button
                Row(
                    modifier = Modifier
                        .background(c.foreground.copy(alpha = 0.08f))
                        .border(0.75.dp, c.foreground.copy(alpha = 0.25f))
                        .clickable(onClick = onView)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = "View",
                        tint = c.foreground,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "VIEW",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = c.foreground,
                    )
                }

                // 1-Tap Install & Apply button
                Row(
                    modifier = Modifier
                        .background(
                            if (isInstalled) c.green.copy(alpha = 0.16f) else c.accent.copy(alpha = 0.18f),
                        )
                        .border(
                            0.75.dp,
                            if (isInstalled) c.green else c.accent,
                        )
                        .clickable(enabled = !isInstalling, onClick = onInstall)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    when {
                        isInstalling -> {
                            CircularProgressIndicator(
                                color = c.accent,
                                strokeWidth = 1.5.dp,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "INSTALLING",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = c.accent,
                            )
                        }
                        isInstalled -> {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = c.green,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "USE",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = c.green,
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Install",
                                tint = c.accent,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "INSTALL",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = c.accent,
                            )
                        }
                    }
                }
            }
        }
    }
}
