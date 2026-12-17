package com.omarchy.launcher.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omarchy.launcher.data.AppInfo
import com.omarchy.launcher.data.WallpaperFitMode
import com.omarchy.launcher.gesture.OmarchyGestureService
import com.omarchy.launcher.theme.LocalOmarchyColors
import com.omarchy.launcher.theme.rememberOmarchyWallpaper
import com.omarchy.launcher.theme.syncSystemAndLockWallpaper
import com.omarchy.launcher.ui.bar.OmarchyTopBar
import com.omarchy.launcher.ui.clock.ClockCalendarPopup
import com.omarchy.launcher.ui.dock.DockEditorModal
import com.omarchy.launcher.ui.menu.OmarchyMenu
import com.omarchy.launcher.ui.theme.CommunityThemesModal
import com.omarchy.launcher.ui.theme.CustomThemeCreatorModal
import com.omarchy.launcher.ui.notifications.NotificationsPanel
import com.omarchy.launcher.ui.search.FocusSearchModal
import com.omarchy.launcher.ui.setup.OmarchySetupWizard
import com.omarchy.launcher.ui.switcher.WindowSwitcherOverlay
import com.omarchy.launcher.ui.walker.WalkerOverlay
import com.omarchy.launcher.ui.weather.WeatherPanel
import com.omarchy.launcher.ui.widgets.WidgetsDrawer
import com.omarchy.launcher.ui.workspace.WorkspacePager

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
) {
    val c = LocalOmarchyColors.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val wallpaper = rememberOmarchyWallpaper(
        themeSlug = state.activePalette.slug,
        bgIndex = state.preferences.bgIndex,
    )
    LaunchedEffect(wallpaper) {
        OmarchyGestureService.updateWallpaperBitmap(wallpaper?.asAndroidBitmap())
    }
    var dragAccum by remember { mutableFloatStateOf(0f) }

    val totalWorkspacePages = 2 + state.dynamicWorkspaces.size
    val workspacePagerState = rememberPagerState(
        initialPage = state.activeWorkspace.coerceIn(0, totalWorkspacePages - 1),
        pageCount = { totalWorkspacePages },
    )

    // Keep the single permanent Waybar's active workspace indicator (`N`, `1`, `2`, `3`...) locked to the live pager!
    LaunchedEffect(workspacePagerState.currentPage) {
        OmarchyGestureService.updateHomePage(workspacePagerState.currentPage)
    }

    val isViewingTiledApp = workspacePagerState.currentPage >= 2 &&
        state.dynamicWorkspaces.getOrNull(workspacePagerState.currentPage - 2)?.let { dyn ->
            dyn.webUrl == null &&
                com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(dyn.packageName)
        } == true

    // Center Home Desktop (page 1) DEAD-CENTER (0.0f) on the main subject of every wallpaper!
    // Swiping left to Feeds (N, page 0) glides smoothly left (-0.55f); swiping right to apps glides right.
    val continuousPage = (workspacePagerState.currentPage + workspacePagerState.currentPageOffsetFraction)
    val parallaxBias = ((continuousPage - 1f) * 0.55f).coerceIn(-0.85f, 0.85f)

    val dockApps = state.effectiveDockApps
    val dockPages: List<List<AppInfo>> = remember(dockApps) {
        if (dockApps.isEmpty()) listOf(emptyList()) else dockApps.chunked(4)
    }
    val fitMode = state.preferences.wallpaperFitMode

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.darkerBackground)
            .pointerInput(
                workspacePagerState.currentPage,
                state.isWalkerOpen,
                state.isMenuOpen,
                state.isWidgetsOpen,
                state.isCalendarOpen,
                state.isWeatherOpen,
                state.isNotificationsOpen,
                state.isSwitcherOpen,
                state.isDockEditorOpen,
                state.isThemeCreatorOpen,
                state.isCommunityThemesOpen,
                state.isFocusSearchOpen,
            ) {
                var startX = 0f
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        dragAccum = 0f
                        startX = offset.x
                    },
                    onVerticalDrag = { _, dragAmount ->
                        dragAccum += dragAmount
                        val noOverlay = !state.isWalkerOpen &&
                            !state.isMenuOpen &&
                            !state.isWidgetsOpen &&
                            !state.isCalendarOpen &&
                            !state.isWeatherOpen &&
                            !state.isNotificationsOpen &&
                            !state.isSwitcherOpen &&
                            !state.isDockEditorOpen &&
                            !state.isThemeCreatorOpen &&
                            !state.isCommunityThemesOpen &&
                            !state.isFocusSearchOpen &&
                            !state.isMediaOpen
                        // Only handle desktop vertical gestures on Home Desktop (page 1),
                        // so vertical scrolling on Feeds (N) never triggers Walker or Notifications!
                        if (noOverlay && workspacePagerState.currentPage == 1) {
                            if (dragAccum < -95f) {
                                dragAccum = 0f
                                viewModel.openWalker()
                            } else if (dragAccum > 95f) {
                                dragAccum = 0f
                                if (startX > size.width * 0.66f) {
                                    viewModel.expandNotificationShade()
                                } else {
                                    viewModel.openNotifications()
                                }
                            }
                        }
                    },
                )
            },
    ) {
        // 1. Clean Full-Bleed Edge-to-Edge Wallpaper (or Ambient Blur)
        Crossfade(targetState = wallpaper, label = "omarchy-wallpaper") { bmp ->
            if (bmp != null) {
                when (fitMode) {
                    WallpaperFitMode.FULL_FILL -> {
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = BiasAlignment(horizontalBias = parallaxBias, verticalBias = 0f),
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    WallpaperFitMode.AMBIENT -> {
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .blur(20.dp)
                                .alpha(0.55f),
                        )
                    }
                }
            }
        }

        // Subtle top & bottom contrast scrim for crystal-clear transparent Waybar & Clock legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.56f),
                        0.18f to Color.Black.copy(alpha = 0.24f),
                        0.32f to Color.Transparent,
                        0.76f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.52f),
                    ),
                ),
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // 2. Single Permanent Waybar! When OmarchyGestureService is active, it owns the ONE
            //    rock-solid Waybar across BOTH Home AND open apps (zero swap, zero flicker!).
            if (state.isGestureServiceActive) {
                Spacer(modifier = Modifier.height(38.dp))
            } else {
                OmarchyTopBar(
                    activeWorkspace = workspacePagerState.currentPage,
                    dynamicWorkspaces = state.dynamicWorkspaces,
                    timeText = state.timeText,
                    weatherTempLabel = state.activeCityWeather?.let { "${it.tempC}°" },
                    unreadNotificationsCount = state.notifications.size,
                    batteryPercent = state.batteryPercent,
                    isCharging = state.isCharging,
                    waybarTransparent = state.preferences.waybarTransparent,
                    onSelectWorkspace = { idx ->
                        viewModel.setWorkspace(idx)
                        coroutineScope.launch { workspacePagerState.animateScrollToPage(idx) }
                    },
                    onSwitchToDynamicWorkspace = viewModel::switchToDynamicWorkspace,
                    onCloseDynamicWorkspace = viewModel::closeDynamicWorkspace,
                    onOpenMenu = viewModel::openMenu,
                    onOpenNotifications = viewModel::openNotifications,
                    onOpenWeather = viewModel::openWeather,
                    onOpenCalendar = viewModel::toggleCalendar,
                    onPullDownShade = viewModel::expandNotificationShade,
                )
            }

            // 3. Swipeable Workspaces (N: Feeds on Left, 1: Home Desktop, 2+: Dynamic Open Apps!)
            WorkspacePager(
                state = state,
                pagerState = workspacePagerState,
                wallpaper = wallpaper,
                onWorkspaceChanged = viewModel::setWorkspace,
                onSwitchToDynamicWorkspace = viewModel::switchToDynamicWorkspace,
                onCloseDynamicWorkspace = viewModel::closeDynamicWorkspace,
                onPopToNativeFullscreen = viewModel::popWorkspaceToNativeFullscreen,
                onSwapSplitWorkspace = viewModel::swapSplitWorkspace,
                onCloseSplitBottom = viewModel::closeSplitBottom,
                onLaunchApp = viewModel::launchApp,
                onTogglePin = viewModel::togglePin,
                onOpenCalendar = viewModel::toggleCalendar,
                onToggleWidgets = viewModel::toggleWidgets,
                onMediaPlayPause = { key -> viewModel.mediaPlayPause(key) },
                onMediaNext = { key -> viewModel.mediaNext(key) },
                onOpenMedia = viewModel::openMedia,
                onAddFeedUrl = viewModel::addFeedByUrl,
                onRemoveFeedSource = viewModel::removeFeedSource,
                onRefreshFeeds = viewModel::refreshFeeds,
                onLoadMoreFeeds = viewModel::loadMoreFeeds,
                onOpenFeedPost = viewModel::openFeedPost,
                onSelectTheme = viewModel::setTheme,
                onNextBackground = viewModel::nextBackground,
                onToggleNavBar = viewModel::toggleSystemNavBar,
                onOpenAccessibility = viewModel::openAccessibilitySettings,
                onOpenDefaultHome = viewModel::openDefaultHomeSettings,
                onOpenWifi = viewModel::openWifiSettings,
                onOpenBluetooth = viewModel::openBluetoothSettings,
                modifier = Modifier.weight(1f),
            )

            // 4. Redesigned Omarchy Quattro Command Dock — cleanly hidden on live Hyprland tiled workspaces
            //    so the tiled Android app gets full screen height inside its rounded border!
            if (!isViewingTiledApp) {
                val dockContainerMod = if (state.preferences.showSystemNavBar) {
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                }

                Column(
                    modifier = dockContainerMod,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                // Sleek integrated Omarchy micro-strip (Brave Focus Search on left, Widgets pill on right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(c.background.copy(alpha = 0.56f))
                                .border(0.75.dp, c.foreground.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                                .clickable(onClick = viewModel::openFocusSearch)
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Brave Focus Search",
                                tint = c.accent,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "brave",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    letterSpacing = 0.6.sp,
                                ),
                                color = c.brightForeground.copy(alpha = 0.82f),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.background.copy(alpha = 0.56f))
                            .border(0.75.dp, c.foreground.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                            .clickable(onClick = viewModel::toggleWidgets)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = "Widgets",
                            tint = c.accent,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "widgets",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                letterSpacing = 0.6.sp,
                            ),
                            color = c.brightForeground.copy(alpha = 0.82f),
                        )
                    }
                }

                val pageCount = dockPages.size
                val virtualPages = if (pageCount > 1) 10_000 else 1
                val infiniteStart = if (pageCount > 1) 5_000 - (5_000 % pageCount) else 0
                val dockPagerState = rememberPagerState(
                    initialPage = infiniteStart,
                    pageCount = { virtualPages },
                )
                // Apps load asynchronously after first composition (pageCount 1 -> N), so re-center
                // at `infiniteStart` once multiple dock pages exist so swiping left/right ALWAYS wraps!
                LaunchedEffect(pageCount) {
                    if (pageCount > 1 && dockPagerState.currentPage < 100) {
                        dockPagerState.scrollToPage(infiniteStart)
                    }
                }
                val activeDockPage = if (pageCount > 1) Math.floorMod(dockPagerState.currentPage, pageCount) else 0

                val dockShape = RoundedCornerShape(10.dp)
                val keycapShape = RoundedCornerShape(8.dp)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(dockShape)
                        .background(c.background.copy(alpha = 0.78f))
                        .border(1.dp, c.accent.copy(alpha = 0.32f), dockShape)
                        .padding(start = 10.dp, end = 10.dp, top = 9.dp, bottom = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Symmetrical Left Keycap: Workspace Overview (Tabs)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(keycapShape)
                                .background(c.accent.copy(alpha = 0.14f))
                                .border(1.dp, c.accent.copy(alpha = 0.50f), keycapShape)
                                .clickable { viewModel.openSwitcher() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = "Workspaces / Tabs",
                                tint = c.accent,
                                modifier = Modifier.size(19.dp),
                            )
                        }

                        // Fixed-Width Infinite-Scroll Paged Slots (4 uniform Omarchy keycaps per page)
                        HorizontalPager(
                            state = dockPagerState,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                        ) { virtualPage ->
                            val pageIdx = Math.floorMod(virtualPage, pageCount)
                            val pageApps = dockPages[pageIdx]
                            if (pageApps.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable { viewModel.openDockEditor() },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Add apps",
                                            tint = c.accent,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Tap to customize dock",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.foreground.copy(alpha = 0.7f),
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    pageApps.forEach { app ->
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .combinedClickable(
                                                    onClick = { viewModel.launchApp(app) },
                                                    onLongClick = { viewModel.openDockEditor() },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (app.icon != null) {
                                                Image(
                                                    bitmap = app.icon,
                                                    contentDescription = app.label,
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(RoundedCornerShape(8.dp)),
                                                )
                                            } else {
                                                Text(
                                                    text = app.label.take(1).uppercase(),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = c.brightForeground,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Symmetrical Right Keycap: Omarchy Menu (long-press opens Dock Editor)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(keycapShape)
                                .background(c.foreground.copy(alpha = 0.08f))
                                .border(1.dp, c.foreground.copy(alpha = 0.22f), keycapShape)
                                .combinedClickable(
                                    onClick = viewModel::openMenu,
                                    onLongClick = viewModel::openDockEditor,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = "Omarchy Menu",
                                tint = c.brightForeground,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }

                    // Sleek integrated Omarchy dash pager indicator (`━ · ·`)
                    if (pageCount > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            repeat(pageCount) { idx ->
                                val isActive = idx == activeDockPage
                                Box(
                                    modifier = Modifier
                                        .width(if (isActive) 14.dp else 4.dp)
                                        .height(2.5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isActive) c.accent else c.foreground.copy(alpha = 0.28f),
                                        ),
                                )
                            }
                        }
                    }
                }
            }
            }
        }

        // Omarchy OSD Toast
        state.statusToast?.let { toast ->
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 48.dp)
                    .background(c.background.copy(alpha = 0.96f))
                    .border(1.dp, c.accent)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text = toast,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.brightForeground,
                )
            }
        }

        // Omarchy Super+Tab Live Workspace Overview (1-to-1 with Waybar)
        OmarchyOverlayMotion(visible = state.isSwitcherOpen, onDismiss = viewModel::closeOverlays) {
            WindowSwitcherOverlay(
                activeWorkspaceNumber = workspacePagerState.currentPage,
                dynamicWorkspaces = state.dynamicWorkspaces,
                allApps = state.apps,
                shizukuStatus = state.shizukuStatus,
                onSelectBaseWorkspace = { idx ->
                    viewModel.closeOverlays()
                    viewModel.setWorkspace(idx)
                    coroutineScope.launch { workspacePagerState.animateScrollToPage(idx) }
                },
                onSwitchToDynamicWorkspace = { ws ->
                    viewModel.closeOverlays()
                    viewModel.switchToDynamicWorkspace(ws.number)
                },
                onCloseDynamicWorkspace = viewModel::closeDynamicWorkspace,
                onReTileWorkspace = viewModel::reTileWorkspace,
                onClearAllWorkspaces = viewModel::clearAllWorkspaces,
                onShizukuAction = viewModel::handleShizukuAction,
                onOpenSystemRecents = viewModel::openSystemRecents,
                onDismiss = viewModel::closeOverlays,
            )
        }

        // Customize Dock Modal (Unified Motion)
        OmarchyOverlayMotion(visible = state.isDockEditorOpen, onDismiss = viewModel::closeOverlays) {
            DockEditorModal(
                dockApps = dockApps,
                allApps = state.apps.filterNot { it.packageName in state.preferences.hiddenPackages },
                onToggleDockApp = viewModel::togglePin,
                onRemoveDockApp = viewModel::removeFromDock,
                onMoveDockApp = viewModel::moveDockApp,
                onDismiss = viewModel::closeOverlays,
            )
        }

        // Omarchy Quattro Interactive Clock & Calendar Popup (Unified Motion)
        OmarchyOverlayMotion(visible = state.isCalendarOpen, onDismiss = viewModel::closeOverlays) {
            ClockCalendarPopup(
                onOpenWidgets = { viewModel.toggleWidgets() },
                onOpenAlarms = viewModel::openAlarms,
                onOpenTimers = viewModel::openTimers,
                onDismiss = viewModel::closeOverlays,
            )
        }

        // Omarchy World Weather Panel (Unified Motion)
        OmarchyOverlayMotion(visible = state.isWeatherOpen, onDismiss = viewModel::closeOverlays) {
            WeatherPanel(
                weatherList = state.weatherList,
                activeCityId = state.preferences.activeWeatherCityId,
                isLoading = state.isLoadingWeather,
                searchResults = state.weatherSearchResults,
                onSearchCity = viewModel::searchWeatherCities,
                onAddCity = viewModel::addWeatherCity,
                onRemoveCity = viewModel::removeWeatherCity,
                onSelectActiveCity = viewModel::selectActiveWeatherCity,
                onDetectCurrentLocation = viewModel::detectCurrentLocationWeather,
                onRefresh = viewModel::refreshWeather,
                onDismiss = viewModel::closeOverlays,
            )
        }

        // Omarchy Notification Center Panel (Unified Motion)
        OmarchyOverlayMotion(visible = state.isNotificationsOpen, onDismiss = viewModel::closeOverlays) {
            NotificationsPanel(
                notifications = state.notifications,
                isServiceConnected = state.isNotificationServiceConnected,
                mediaSessions = state.mediaSessions,
                activeMediaSession = state.activeMediaSession,
                onSelectMediaSession = viewModel::selectMediaSession,
                onMediaPlayPause = { key -> viewModel.mediaPlayPause(key) },
                onMediaPrev = { key -> viewModel.mediaPrev(key) },
                onMediaNext = { key -> viewModel.mediaNext(key) },
                onMediaSeekTo = { key, pos -> viewModel.mediaSeekTo(key, pos) },
                onOpenMediaApp = { key -> viewModel.openMediaSourceApp(key) },
                onOpenNotification = viewModel::openNotification,
                onDismissNotification = viewModel::dismissNotification,
                onClearAll = viewModel::clearAllNotifications,
                onRequestNotificationAccess = viewModel::openNotificationAccessSettings,
                onDismiss = viewModel::closeOverlays,
            )
        }

        // Omarchy MPRIS Media Player Overlay (Unified Motion)
        OmarchyOverlayMotion(visible = state.isMediaOpen, onDismiss = viewModel::closeOverlays) {
            com.omarchy.launcher.ui.media.MediaPlayerOverlay(
                sessions = state.mediaSessions,
                activeSession = state.activeMediaSession,
                onSelectSession = viewModel::selectMediaSession,
                onPlayPause = { key -> viewModel.mediaPlayPause(key) },
                onPrev = { key -> viewModel.mediaPrev(key) },
                onNext = { key -> viewModel.mediaNext(key) },
                onSeekTo = { key, pos -> viewModel.mediaSeekTo(key, pos) },
                onOpenSourceApp = { key -> viewModel.openMediaSourceApp(key) },
                onDismiss = viewModel::closeOverlays,
            )
        }

        // Minimalist Hidden Widgets Drawer (Unified Motion)
        OmarchyOverlayMotion(visible = state.isWidgetsOpen, onDismiss = viewModel::closeOverlays) {
            WidgetsDrawer(
                state = state,
                onScratchpadChange = viewModel::updateScratchpad,
                onOpenNewReminder = { viewModel.openWalker(">remind ") },
                onRemoveReminder = viewModel::removeReminder,
                onOpenWeather = viewModel::openWeather,
                onMediaPlayPause = { viewModel.mediaPlayPause() },
                onMediaNext = { viewModel.mediaNext() },
                onMediaPrev = { viewModel.mediaPrev() },
                onNextBackground = viewModel::nextBackground,
                onToggleNavBar = viewModel::toggleSystemNavBar,
                onOpenWifi = viewModel::openWifiSettings,
                onOpenBluetooth = viewModel::openBluetoothSettings,
                onOpenThemes = viewModel::openThemesMenu,
                onOpenCommunityThemes = viewModel::openCommunityThemes,
                onDismiss = viewModel::closeOverlays,
            )
        }

        // Walker Universal Search Palette (Unified Motion)
        OmarchyOverlayMotion(visible = state.isWalkerOpen, onDismiss = viewModel::closeOverlays) {
            val canSplit = state.dynamicWorkspaces.any {
                it.webUrl == null &&
                    com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(it.packageName)
            }
            WalkerOverlay(
                query = state.searchQuery,
                results = state.walkerResults,
                recentApps = state.recentApps,
                appLaunchCounts = state.preferences.appLaunchCounts,
                appLastUsed = state.preferences.appLastUsed,
                splitTargetWorkspace = state.splitTargetWorkspace,
                canSplit = canSplit,
                onQueryChange = viewModel::onSearchQueryChange,
                onExecuteResult = viewModel::executeWalkerResult,
                onPinApp = viewModel::togglePin,
                onFloatApp = viewModel::launchAppFloating,
                onSplitApp = viewModel::splitWorkspaceWithApp,
                onDismiss = viewModel::closeOverlays,
            )
        }

        // Hierarchical Sleek Omarchy Menu (Unified Motion)
        OmarchyOverlayMotion(visible = state.isMenuOpen, onDismiss = viewModel::closeOverlays) {
            OmarchyMenu(
                state = state,
                onOpenWalker = { q -> viewModel.openWalker(q) },
                onLaunchApp = viewModel::launchApp,
                onSelectTheme = viewModel::setTheme,
                onNextBackground = viewModel::nextBackground,
                onSyncLockWallpaper = {
                    wallpaper?.asAndroidBitmap()?.let { bmp ->
                        coroutineScope.launch {
                            syncSystemAndLockWallpaper(context, bmp)
                        }
                    }
                },
                onCycleWallpaperFit = viewModel::cycleWallpaperFitMode,
                onLaunchWebApp = viewModel::launchWebApp,
                onAddWebApp = viewModel::addWebApp,
                onRemoveWebApp = viewModel::removeWebApp,
                onOpenDockEditor = viewModel::openDockEditor,
                onToggleAppBorder = viewModel::toggleAppWindowBorder,
                onToggleWaybarTransparent = viewModel::toggleWaybarTransparent,
                onOpenThemeCreator = viewModel::openThemeCreator,
                onOpenCommunityThemes = viewModel::openCommunityThemes,
                onDeleteCustomTheme = viewModel::deleteCustomTheme,
                onUninstallApp = viewModel::uninstallApp,
                onToggleHideApp = viewModel::toggleHideApp,
                onRemoveFeedSource = viewModel::removeFeedSource,
                onShizukuAction = viewModel::handleShizukuAction,
                onOpenWidgets = viewModel::toggleWidgets,
                onOpenCalendar = viewModel::toggleCalendar,
                onOpenWeather = viewModel::openWeather,
                onOpenNotifications = viewModel::openNotifications,
                onOpenSwitcher = viewModel::openSwitcher,
                onOpenFeeds = {
                    viewModel.closeOverlays()
                    viewModel.setWorkspace(0)
                    coroutineScope.launch { workspacePagerState.animateScrollToPage(0) }
                },
                onPullNotificationShade = viewModel::expandNotificationShade,
                onToggleNavBar = viewModel::toggleSystemNavBar,
                onRemoveReminder = viewModel::removeReminder,
                onOpenAccessibility = viewModel::openAccessibilitySettings,
                onOpenDefaultHome = viewModel::openDefaultHomeSettings,
                onOpenSetupWizard = viewModel::openSetupWizard,
                onOpenWifi = viewModel::openWifiSettings,
                onOpenBluetooth = viewModel::openBluetoothSettings,
                onOpenDisplaySettings = viewModel::openDisplaySettings,
                onOpenSoundSettings = viewModel::openSoundSettings,
                onOpenBatterySettings = viewModel::openBatterySettings,
                onOpenSettings = viewModel::openAndroidSettings,
                onOpenSystemSettingsAction = viewModel::openSystemSettingsAction,
                onRefreshApps = viewModel::refreshApps,
                onDismiss = viewModel::closeOverlays,
            )
        }

        // Mobile-Friendly Custom Theme Studio (Pick Photos + Auto-Match Colors + 1-Tap Swatches)
        OmarchyOverlayMotion(visible = state.isThemeCreatorOpen, onDismiss = viewModel::closeOverlays) {
            CustomThemeCreatorModal(
                onSave = viewModel::saveCustomTheme,
                onDismiss = viewModel::closeOverlays,
            )
        }

        // Omarchy Community Themes Explorer (omarchy.org/themes)
        OmarchyOverlayMotion(visible = state.isCommunityThemesOpen, onDismiss = viewModel::closeOverlays) {
            CommunityThemesModal(
                themes = state.communityThemes,
                isLoading = state.isLoadingCommunityThemes,
                installingSlug = state.installingThemeSlug,
                installedSlugs = state.themes.map { it.slug }.toSet(),
                onInstallTheme = viewModel::installCommunityTheme,
                onViewUrl = viewModel::openWebUrl,
                onRefresh = viewModel::refreshCommunityThemes,
                onDismiss = viewModel::closeOverlays,
            )
        }

        // Distraction-Free Focus Search (opens directly in Brave Browser)
        OmarchyOverlayMotion(visible = state.isFocusSearchOpen, onDismiss = viewModel::closeOverlays) {
            FocusSearchModal(
                onSubmit = viewModel::submitFocusSearch,
                onDismiss = viewModel::closeOverlays,
            )
        }

        // Plug-and-Play First-Run Setup Wizard (HyperOS-aware!)
        OmarchyOverlayMotion(visible = state.showSetupWizard, onDismiss = viewModel::dismissSetupWizard) {
            OmarchySetupWizard(
                isDefaultHome = state.isDefaultHomeApp,
                isGestureServiceActive = state.isGestureServiceActive,
                isHyperOsNavHidden = state.isHyperOsNavHidden,
                isCrispTransitions = state.isCrispTransitions,
                isFreeformShrink = state.isFreeformShrink,
                isNotificationAccessActive = state.isNotificationServiceConnected,
                shizukuStatus = state.shizukuStatus,
                onRequestDefaultHome = {
                    val act = context as? com.omarchy.launcher.MainActivity
                    if (act != null) act.requestDefaultHomeRole() else viewModel.openDefaultHomeSettings()
                },
                onOpenAccessibility = viewModel::openAccessibilitySettings,
                onOpenOwnAppInfo = viewModel::openOwnAppInfo,
                onToggleHyperOsNavHidden = viewModel::toggleHyperOsNavHidden,
                onToggleCrispTransitions = viewModel::toggleCrispTransitions,
                onToggleFreeformShrink = viewModel::toggleFreeformShrink,
                onOpenNotificationAccess = viewModel::openNotificationAccessSettings,
                onDismiss = viewModel::dismissSetupWizard,
            )
        }
    }
}
