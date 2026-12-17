package com.omarchy.launcher.ui.workspace

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omarchy.launcher.data.AppInfo
import com.omarchy.launcher.data.WallpaperFitMode
import com.omarchy.launcher.theme.LocalOmarchyColors
import com.omarchy.launcher.ui.LauncherUiState

@Composable
fun WorkspacePager(
    state: LauncherUiState,
    pagerState: PagerState,
    wallpaper: ImageBitmap?,
    onWorkspaceChanged: (Int) -> Unit,
    onSwitchToDynamicWorkspace: (Int) -> Unit,
    onCloseDynamicWorkspace: (String) -> Unit,
    onPopToNativeFullscreen: (String) -> Unit = {},
    onSwapSplitWorkspace: (Int) -> Unit = {},
    onCloseSplitBottom: (Int) -> Unit = {},
    onLaunchApp: (AppInfo) -> Unit,
    onTogglePin: (String) -> Unit,
    onOpenCalendar: () -> Unit,
    onToggleWidgets: () -> Unit,
    onMediaPlayPause: (String) -> Unit = {},
    onMediaNext: (String) -> Unit = {},
    onOpenMedia: () -> Unit = {},
    onAddFeedUrl: (String) -> Unit,
    onRemoveFeedSource: (String) -> Unit,
    onRefreshFeeds: () -> Unit,
    onLoadMoreFeeds: () -> Unit = {},
    onOpenFeedPost: (String) -> Unit,
    onSelectTheme: (String) -> Unit,
    onNextBackground: () -> Unit,
    onToggleNavBar: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenDefaultHome: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(state.activeWorkspace, pagerState.pageCount) {
        if (!pagerState.isScrollInProgress && pagerState.settledPage != state.activeWorkspace) {
            val target = state.activeWorkspace.coerceIn(0, (pagerState.pageCount - 1).coerceAtLeast(0))
            pagerState.animateScrollToPage(target)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (page != state.activeWorkspace) {
                onWorkspaceChanged(page)
            }
            // Only auto-jump to Display 0 for non-tiled workspaces (web apps, banking/camera bypass, or Shizuku offline)
            if (page >= 2) {
                val dyn = state.dynamicWorkspaces.getOrNull(page - 2)
                val isLiveTile = dyn != null &&
                    dyn.webUrl == null &&
                    com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(dyn.packageName)
                if (!isLiveTile) {
                    onSwitchToDynamicWorkspace(page)
                }
            }
        }
    }

    val bypassEpoch by com.omarchy.launcher.compositor.HyprlandCompositorManager.bypassEpoch.collectAsState()

    HorizontalPager(
        state = pagerState,
        modifier = modifier.fillMaxSize(),
    ) { page ->
        when (page) {
            0 -> FeedsWorkspace(
                state = state,
                onAddFeedUrl = onAddFeedUrl,
                onRemoveFeedSource = onRemoveFeedSource,
                onRefreshFeeds = onRefreshFeeds,
                onLoadMoreFeeds = onLoadMoreFeeds,
                onOpenFeedPost = onOpenFeedPost,
            )
            1 -> CleanDesktopWorkspace(
                state = state,
                wallpaper = wallpaper,
                onOpenCalendar = onOpenCalendar,
                onToggleWidgets = onToggleWidgets,
                onMediaPlayPause = onMediaPlayPause,
                onMediaNext = onMediaNext,
                onOpenMedia = onOpenMedia,
            )
            else -> {
                val dynWs = state.dynamicWorkspaces.getOrNull(page - 2)
                if (dynWs != null) {
                    val appInfo = state.apps.find { it.packageName == dynWs.packageName }
                    // Read bypassEpoch so Compose always recomposes when toggling [⛶] <-> [⊡]
                    val isLiveTile = bypassEpoch >= 0 &&
                        dynWs.webUrl == null &&
                        com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(dynWs.packageName)
                    if (isLiveTile) {
                        val splitPkg = dynWs.splitPackageName
                        if (splitPkg != null &&
                            com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(splitPkg)
                        ) {
                            val splitAppInfo = state.apps.find { it.packageName == splitPkg }
                            HyprlandSplitWorkspaceSurface(
                                workspaceNumber = dynWs.number,
                                topPackageName = dynWs.packageName,
                                topLabel = dynWs.label,
                                topAppInfo = appInfo,
                                bottomPackageName = splitPkg,
                                bottomLabel = dynWs.splitLabel ?: splitAppInfo?.label ?: splitPkg,
                                bottomAppInfo = splitAppInfo,
                                onPopToNativeFullscreen = onPopToNativeFullscreen,
                                onSwapSplit = { onSwapSplitWorkspace(dynWs.number) },
                                onCloseSplitBottom = { onCloseSplitBottom(dynWs.number) },
                                onCloseWorkspace = onCloseDynamicWorkspace,
                            )
                        } else {
                            HyprlandTiledAppSurface(
                                workspaceNumber = dynWs.number,
                                packageName = dynWs.packageName,
                                label = dynWs.label,
                                appInfo = appInfo,
                                onPopToNativeFullscreen = { onPopToNativeFullscreen(dynWs.packageName) },
                                onCloseWorkspace = { onCloseDynamicWorkspace(dynWs.packageName) },
                            )
                        }
                    } else {
                        DynamicAppWorkspacePortal(
                            number = dynWs.number,
                            label = dynWs.label,
                            appInfo = appInfo,
                            onOpen = { onSwitchToDynamicWorkspace(dynWs.number) },
                            onClose = { onCloseDynamicWorkspace(dynWs.packageName) },
                        )
                    }
                } else {
                    CleanDesktopWorkspace(
                        state = state,
                        wallpaper = wallpaper,
                        onOpenCalendar = onOpenCalendar,
                        onToggleWidgets = onToggleWidgets,
                    )
                }
            }
        }
    }
}

/**
 * Dynamic App Workspace Page (`2`, `3`, `4`...):
 * Shown smoothly while swiping from Home (`1`) into an open app; settling on it launches the app directly!
 */
@Composable
private fun DynamicAppWorkspacePortal(
    number: Int,
    label: String,
    appInfo: AppInfo?,
    onOpen: () -> Unit,
    onClose: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.background.copy(alpha = 0.90f))
                .border(1.5.dp, c.accent)
                .clickable(onClick = onOpen)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "WORKSPACE $number",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                ),
                color = c.accent,
            )
            if (appInfo?.icon != null) {
                Image(
                    bitmap = appInfo.icon,
                    contentDescription = label,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.headlineMedium,
                color = c.brightForeground,
            )
            Text(
                text = "OPENING...",
                style = MaterialTheme.typography.labelSmall,
                color = c.foreground.copy(alpha = 0.6f),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "[CLOSE WORKSPACE]",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = c.red,
                modifier = Modifier.clickable(onClick = onClose),
            )
        }
    }
}

/**
 * Workspace 1: Clean Omarchy Desktop — full-bleed wallpaper breathing cleanly,
 * crisp theme-colored floating clock (tap for Quattro Calendar), and subtle `widgets ›` trigger.
 */
@Composable
private fun CleanDesktopWorkspace(
    state: LauncherUiState,
    wallpaper: ImageBitmap?,
    onOpenCalendar: () -> Unit,
    onToggleWidgets: () -> Unit,
    onMediaPlayPause: (String) -> Unit = {},
    onMediaNext: (String) -> Unit = {},
    onOpenMedia: () -> Unit = {},
) {
    val c = LocalOmarchyColors.current
    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.7f),
        offset = Offset(0f, 3f),
        blurRadius = 14f,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Theme-reactive Clock & Date + Floating Media Pill (kept outside Clock's clickable!)
        Column(modifier = Modifier.padding(top = 12.dp)) {
            Column(
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onOpenCalendar,
                ),
            ) {
                Text(
                    text = state.timeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 64.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-2).sp,
                        shadow = textShadow,
                    ),
                    color = c.brightForeground,
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 18.dp, height = 2.dp)
                            .background(c.accent),
                    )
                    Text(
                        text = state.dateText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.4.sp,
                            shadow = textShadow,
                        ),
                        color = c.accent,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            com.omarchy.launcher.ui.media.HomeMediaPill(
                session = state.activeMediaSession,
                sessionCount = state.mediaSessions.size,
                onPlayPause = onMediaPlayPause,
                onNext = onMediaNext,
                onOpenOverlay = onOpenMedia,
            )
        }

        // Clean breathing wallpaper — Widgets trigger is now integrated cleanly into the Omarchy Command Dock!
        Spacer(Modifier.height(1.dp))
    }
}

/**
 * Workspace 2: Omarchy Feeds — Add any website or RSS/Atom link and read its posts right here.
 */
@Composable
private fun FeedsWorkspace(
    state: LauncherUiState,
    onAddFeedUrl: (String) -> Unit,
    onRemoveFeedSource: (String) -> Unit,
    onRefreshFeeds: () -> Unit,
    onLoadMoreFeeds: () -> Unit = {},
    onOpenFeedPost: (String) -> Unit,
) {
    val c = LocalOmarchyColors.current
    var showAddInput by remember { mutableStateOf(false) }
    var isCollapsed by remember { mutableStateOf(false) }
    var urlInput by remember { mutableStateOf("") }
    var selectedSourceName by remember { mutableStateOf<String?>(null) }

    val filteredPosts = remember(state.feedPosts, selectedSourceName) {
        if (selectedSourceName == null) {
            state.feedPosts
        } else {
            state.feedPosts.filter { it.sourceName == selectedSourceName }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (isCollapsed) {
            // Sleek collapsed single-line floating bar so the full wallpaper breathes cleanly!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.background.copy(alpha = 0.72f))
                    .border(1.dp, c.accent.copy(alpha = 0.55f))
                    .clickable { isCollapsed = false }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "FEEDS // ${filteredPosts.size} POSTS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                    ),
                    color = c.accent,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh Feeds",
                        tint = c.foreground.copy(alpha = 0.8f),
                        modifier = Modifier
                            .size(17.dp)
                            .clickable(onClick = onRefreshFeeds),
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Expand Feeds",
                        tint = c.accent,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { isCollapsed = false },
                    )
                }
            }
        } else {
            FrostedPanel(
                title = "FEEDS // ${filteredPosts.size} POSTS",
                accent = c.accent,
                modifier = Modifier.fillMaxSize(),
                headerActions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add Feed URL",
                            tint = c.accent,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { showAddInput = !showAddInput },
                        )
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Feeds",
                            tint = c.foreground.copy(alpha = 0.8f),
                            modifier = Modifier
                                .size(17.dp)
                                .clickable(onClick = onRefreshFeeds),
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Collapse Feeds",
                            tint = c.foreground.copy(alpha = 0.85f),
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { isCollapsed = true },
                        )
                    }
                },
            ) {
            // Optional inline Add Feed URL bar
            if (showAddInput) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.darkerBackground.copy(alpha = 0.8f))
                        .border(1.dp, c.accent.copy(alpha = 0.7f))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (urlInput.isEmpty()) {
                            Text(
                                text = "Paste site or RSS URL (e.g. lobste.rs)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.foreground.copy(alpha = 0.45f),
                            )
                        }
                        BasicTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.brightForeground),
                            cursorBrush = SolidColor(c.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (urlInput.isNotBlank()) {
                                        onAddFeedUrl(urlInput)
                                        urlInput = ""
                                        showAddInput = false
                                    }
                                },
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text(
                        text = "ADD",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.accent,
                        modifier = Modifier.clickable {
                            if (urlInput.isNotBlank()) {
                                onAddFeedUrl(urlInput)
                                urlInput = ""
                                showAddInput = false
                            }
                        },
                    )
                }
                Spacer(Modifier.height(10.dp))
            }

            // Source Filter Chips (tap to filter, tap × to remove)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                item {
                    val allActive = selectedSourceName == null
                    Box(
                        modifier = Modifier
                            .background(if (allActive) c.accent.copy(alpha = 0.22f) else c.foreground.copy(alpha = 0.06f))
                            .border(1.dp, if (allActive) c.accent else c.foreground.copy(alpha = 0.14f))
                            .clickable { selectedSourceName = null }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "All",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (allActive) c.accent else c.foreground,
                        )
                    }
                }
                items(state.preferences.feedSources, key = { it.id }) { source ->
                    val active = selectedSourceName == source.name
                    Row(
                        modifier = Modifier
                            .background(if (active) c.accent.copy(alpha = 0.22f) else c.foreground.copy(alpha = 0.06f))
                            .border(1.dp, if (active) c.accent else c.foreground.copy(alpha = 0.14f))
                            .clickable {
                                selectedSourceName = if (active) null else source.name
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = source.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) c.accent else c.foreground,
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove ${source.name}",
                            tint = c.foreground.copy(alpha = 0.45f),
                            modifier = Modifier
                                .size(12.dp)
                                .clickable {
                                    if (selectedSourceName == source.name) selectedSourceName = null
                                    onRemoveFeedSource(source.id)
                                },
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.12f))

            // Feed Posts list
            when {
                state.isLoadingFeeds && filteredPosts.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Fetching feeds...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.accent,
                        )
                    }
                }
                state.feedError != null && filteredPosts.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = state.feedError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.yellow,
                        )
                    }
                }
                filteredPosts.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Tap + above to add any news site, blog, or RSS feed.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.foreground.copy(alpha = 0.55f),
                        )
                    }
                }
                else -> {
                    val listState = rememberLazyListState()
                    LaunchedEffect(listState, filteredPosts.size, state.hasMoreFeeds, state.isLoadingMoreFeeds) {
                        snapshotFlow {
                            val layout = listState.layoutInfo
                            val lastIdx = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
                            val total = layout.totalItemsCount
                            total > 0 && lastIdx >= total - 4
                        }.collect { nearBottom ->
                            if (nearBottom && state.hasMoreFeeds && !state.isLoadingMoreFeeds) {
                                onLoadMoreFeeds()
                            }
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(filteredPosts) { post ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenFeedPost(post.link) }
                                    .padding(vertical = 11.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = post.sourceName.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = c.accent,
                                    )
                                    if (post.publishedLabel.isNotBlank()) {
                                        Text(
                                            text = post.publishedLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = c.foreground.copy(alpha = 0.45f),
                                        )
                                    }
                                }
                                Text(
                                    text = post.title,
                                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 19.sp),
                                    color = c.brightForeground,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = c.foreground.copy(alpha = 0.08f),
                            )
                        }

                        // Infinite scroll status footer
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (state.hasMoreFeeds) onLoadMoreFeeds() else onRefreshFeeds()
                                    }
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = when {
                                        state.isLoadingMoreFeeds -> "LOADING MORE POSTS..."
                                        state.hasMoreFeeds -> "LOAD MORE ›"
                                        else -> "END OF FEED · TAP TO REFRESH"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                    ),
                                    color = if (state.hasMoreFeeds) c.accent else c.foreground.copy(alpha = 0.5f),
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

/** Workspace 3: Applications list with real icons (long-press to pin/unpin to Dock). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppsWorkspace(
    apps: List<AppInfo>,
    dockPackages: Set<String>,
    onLaunchApp: (AppInfo) -> Unit,
    onTogglePin: (String) -> Unit,
) {
    val c = LocalOmarchyColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        FrostedPanel(
            title = "APPLICATIONS (${apps.size})",
            subtitle = "Long-press to pin to dock",
            accent = c.accent,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(apps, key = { "${it.packageName}/${it.activityName}" }) { app ->
                    val pinned = app.packageName in dockPackages
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onLaunchApp(app) },
                                onLongClick = { onTogglePin(app.packageName) },
                            )
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (app.icon != null) {
                            Image(
                                bitmap = app.icon,
                                contentDescription = app.label,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(7.dp)),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .background(c.accent.copy(alpha = 0.2f), RoundedCornerShape(7.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = app.label.take(1).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.accent,
                                )
                            }
                        }

                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.brightForeground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )

                        if (pinned) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Pinned to dock",
                                tint = c.accent,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = c.foreground.copy(alpha = 0.08f),
                    )
                }
            }
        }
    }
}

/** Workspace 4: Combined Omarchy Themes + Gestures + HyperOS Control Center. */
@Composable
private fun ControlCenterWorkspace(
    state: LauncherUiState,
    onSelectTheme: (String) -> Unit,
    onNextBackground: () -> Unit,
    onToggleNavBar: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenDefaultHome: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            FrostedPanel(
                title = "STYLE // THEMES (${state.themes.size})",
                accent = c.accent,
                headerActions = {
                    Text(
                        text = "BG NEXT ›",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.cyan,
                        modifier = Modifier.clickable(onClick = onNextBackground),
                    )
                },
            ) {
                Column {
                    state.themes.forEach { palette ->
                        val selected = palette.slug == state.activePalette.slug
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (selected) c.foreground.copy(alpha = 0.10f) else Color.Transparent)
                                .clickable { onSelectTheme(palette.slug) }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent),
                                )
                                Text(
                                    text = palette.displayName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (selected) c.brightForeground else c.foreground,
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Active",
                                    tint = c.accent,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            FrostedPanel(
                title = "GESTURES & HYPEROS",
                subtitle = if (state.isGestureServiceActive) "Active" else "Setup",
                accent = if (state.isGestureServiceActive) c.green else c.yellow,
            ) {
                SleekActionRow(
                    label = "Omarchy Edge Gestures",
                    badge = if (state.isGestureServiceActive) "ON" else "ENABLE",
                    badgeColor = if (state.isGestureServiceActive) c.green else c.yellow,
                    onClick = onOpenAccessibility,
                )
                HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.1f))
                SleekActionRow(
                    label = "3-Button Nav Bar",
                    badge = if (state.preferences.showSystemNavBar) "SHOWN" else "HIDDEN",
                    badgeColor = c.accent,
                    onClick = onToggleNavBar,
                )
                HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.1f))
                SleekActionRow("Default Home Launcher", "SET", c.cyan, onOpenDefaultHome)
                HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.1f))
                SleekActionRow("Wi-Fi", "OPEN", c.foreground, onOpenWifi)
                HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.1f))
                SleekActionRow("Bluetooth", "OPEN", c.foreground, onOpenBluetooth)
            }
        }
    }
}

@Composable
private fun FrostedPanel(
    title: String,
    accent: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    headerActions: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalOmarchyColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(c.background.copy(alpha = 0.88f))
            .border(1.dp, accent.copy(alpha = 0.55f))
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                ),
                color = accent,
            )
            if (headerActions != null) {
                headerActions()
            } else if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.foreground.copy(alpha = 0.55f),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun SleekActionRow(
    label: String,
    badge: String,
    badgeColor: Color,
    onClick: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = c.brightForeground,
        )
        Text(
            text = badge,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = badgeColor,
        )
    }
}
