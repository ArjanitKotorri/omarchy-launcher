package com.omarchy.launcher

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import com.omarchy.launcher.theme.OmarchyTheme
import com.omarchy.launcher.theme.rememberOmarchyWallpaper
import com.omarchy.launcher.theme.syncSystemAndLockWallpaper
import com.omarchy.launcher.ui.LauncherViewModel
import com.omarchy.launcher.ui.OmarchyMotion
import com.omarchy.launcher.ui.OmarchyOverlayMotion
import com.omarchy.launcher.ui.clock.ClockCalendarPopup
import com.omarchy.launcher.ui.dock.DockEditorModal
import com.omarchy.launcher.ui.menu.OmarchyMenu
import com.omarchy.launcher.ui.theme.CommunityThemesModal
import com.omarchy.launcher.ui.theme.CustomThemeCreatorModal
import com.omarchy.launcher.ui.notifications.NotificationsPanel
import com.omarchy.launcher.ui.switcher.WindowSwitcherOverlay
import com.omarchy.launcher.ui.walker.WalkerOverlay
import com.omarchy.launcher.ui.weather.WeatherPanel
import com.omarchy.launcher.ui.widgets.WidgetsDrawer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Transparent Floating Overlay Activity!
 *
 * When you tap `>_`, Widgets, Weather, Clock, or Notifications on the persistent Waybar while
 * inside Chrome, Clock, YouTube, etc., this activity opens directly ON TOP of that app using
 * `Theme.OmarchyOverlay` (`windowIsTranslucent = true`, separate `taskAffinity`) so you never
 * lose your place in the open app!
 */
class OmarchyOverlayActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        hideSystemStatusBar()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    finishCleanly()
                }
            },
        )

        openRequestedOverlay(intent)

        setContent {
            val state by viewModel.uiState.collectAsState()
            val coroutineScope = rememberCoroutineScope()
            val wallpaper = rememberOmarchyWallpaper(
                themeSlug = state.activePalette.slug,
                bgIndex = state.preferences.bgIndex,
            )
            var visible by remember { mutableStateOf(false) }
            var isClosing by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) { visible = true }

            val dismissAndClose: () -> Unit = {
                if (!isClosing) {
                    isClosing = true
                    visible = false
                    coroutineScope.launch {
                        delay(OmarchyMotion.EXIT_DURATION_MS.toLong() + 10L)
                        viewModel.closeOverlays()
                        finishCleanly()
                    }
                }
            }

            val anyOpen = state.isMenuOpen ||
                state.isWalkerOpen ||
                state.isWidgetsOpen ||
                state.isCalendarOpen ||
                state.isWeatherOpen ||
                state.isNotificationsOpen ||
                state.isSwitcherOpen ||
                state.isDockEditorOpen ||
                state.isThemeCreatorOpen ||
                state.isCommunityThemesOpen ||
                state.isMediaOpen

            LaunchedEffect(anyOpen) {
                if (visible && !anyOpen && !isClosing) {
                    dismissAndClose()
                }
            }

            OmarchyTheme(palette = state.activePalette) {
                OmarchyOverlayMotion(
                    visible = visible && anyOpen,
                    onDismiss = dismissAndClose,
                ) {
                    when {
                        state.isMediaOpen -> com.omarchy.launcher.ui.media.MediaPlayerOverlay(
                            sessions = state.mediaSessions,
                            activeSession = state.activeMediaSession,
                            onSelectSession = viewModel::selectMediaSession,
                            onPlayPause = { key -> viewModel.mediaPlayPause(key) },
                            onPrev = { key -> viewModel.mediaPrev(key) },
                            onNext = { key -> viewModel.mediaNext(key) },
                            onSeekTo = { key, pos -> viewModel.mediaSeekTo(key, pos) },
                            onOpenSourceApp = { key ->
                                viewModel.openMediaSourceApp(key)
                                finishCleanly()
                            },
                            onDismiss = dismissAndClose,
                        )
                        state.isWidgetsOpen -> WidgetsDrawer(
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
                            onDismiss = dismissAndClose,
                        )
                        state.isCalendarOpen -> ClockCalendarPopup(
                            onOpenWidgets = { viewModel.toggleWidgets() },
                            onOpenAlarms = {
                                viewModel.openAlarms()
                                finishCleanly()
                            },
                            onOpenTimers = {
                                viewModel.openTimers()
                                finishCleanly()
                            },
                            onDismiss = dismissAndClose,
                        )
                        state.isWeatherOpen -> WeatherPanel(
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
                            onDismiss = dismissAndClose,
                        )
                        state.isNotificationsOpen -> NotificationsPanel(
                            notifications = state.notifications,
                            isServiceConnected = state.isNotificationServiceConnected,
                            mediaSessions = state.mediaSessions,
                            activeMediaSession = state.activeMediaSession,
                            onSelectMediaSession = viewModel::selectMediaSession,
                            onMediaPlayPause = { key -> viewModel.mediaPlayPause(key) },
                            onMediaPrev = { key -> viewModel.mediaPrev(key) },
                            onMediaNext = { key -> viewModel.mediaNext(key) },
                            onMediaSeekTo = { key, pos -> viewModel.mediaSeekTo(key, pos) },
                            onOpenMediaApp = { key ->
                                viewModel.openMediaSourceApp(key)
                                finishCleanly()
                            },
                            onOpenNotification = {
                                viewModel.openNotification(it)
                                finishCleanly()
                            },
                            onDismissNotification = viewModel::dismissNotification,
                            onClearAll = viewModel::clearAllNotifications,
                            onRequestNotificationAccess = {
                                viewModel.openNotificationAccessSettings()
                                finishCleanly()
                            },
                            onDismiss = dismissAndClose,
                        )
                        state.isSwitcherOpen -> WindowSwitcherOverlay(
                            activeWorkspaceNumber = com.omarchy.launcher.data.WorkspaceSessionManager.getActiveWorkspaceNumber(),
                            dynamicWorkspaces = state.dynamicWorkspaces,
                            allApps = state.apps,
                            shizukuStatus = state.shizukuStatus,
                            onSelectBaseWorkspace = { idx ->
                                com.omarchy.launcher.data.WorkspaceSessionManager.switchToWorkspaceNumber(
                                    this@OmarchyOverlayActivity,
                                    idx,
                                )
                                finishCleanly()
                            },
                            onSwitchToDynamicWorkspace = { ws ->
                                viewModel.switchToDynamicWorkspace(ws.number)
                                finishCleanly()
                            },
                            onCloseDynamicWorkspace = viewModel::closeDynamicWorkspace,
                            onReTileWorkspace = { pkg ->
                                viewModel.reTileWorkspace(pkg)
                                finishCleanly()
                            },
                            onClearAllWorkspaces = {
                                viewModel.clearAllWorkspaces()
                                finishCleanly()
                            },
                            onShizukuAction = viewModel::handleShizukuAction,
                            onOpenSystemRecents = {
                                viewModel.openSystemRecents()
                                finishCleanly()
                            },
                            onDismiss = dismissAndClose,
                        )
                        state.isThemeCreatorOpen -> CustomThemeCreatorModal(
                            onSave = { cfg, uris ->
                                viewModel.saveCustomTheme(cfg, uris)
                                dismissAndClose()
                            },
                            onDismiss = dismissAndClose,
                        )
                        state.isCommunityThemesOpen -> CommunityThemesModal(
                            themes = state.communityThemes,
                            isLoading = state.isLoadingCommunityThemes,
                            installingSlug = state.installingThemeSlug,
                            installedSlugs = state.themes.map { it.slug }.toSet(),
                            onInstallTheme = viewModel::installCommunityTheme,
                            onViewUrl = { title, url ->
                                viewModel.openWebUrl(title, url)
                                finishCleanly()
                            },
                            onRefresh = viewModel::refreshCommunityThemes,
                            onDismiss = dismissAndClose,
                        )
                        state.isDockEditorOpen -> DockEditorModal(
                            dockApps = state.effectiveDockApps,
                            allApps = state.apps.filterNot { it.packageName in state.preferences.hiddenPackages },
                            onToggleDockApp = viewModel::togglePin,
                            onRemoveDockApp = viewModel::removeFromDock,
                            onMoveDockApp = viewModel::moveDockApp,
                            onDismiss = dismissAndClose,
                        )
                        state.isWalkerOpen -> {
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
                                onExecuteResult = {
                                    viewModel.executeWalkerResult(it)
                                },
                                onPinApp = viewModel::togglePin,
                                onFloatApp = {
                                    viewModel.launchAppFloating(it)
                                    finishCleanly()
                                },
                                onSplitApp = { app ->
                                    val targetWs = state.splitTargetWorkspace
                                        ?: state.dynamicWorkspaces.firstOrNull {
                                            it.webUrl == null &&
                                                com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(it.packageName)
                                        }?.number
                                    viewModel.splitWorkspaceWithApp(app)
                                    if (targetWs != null) {
                                        startActivity(
                                            Intent(this@OmarchyOverlayActivity, MainActivity::class.java).apply {
                                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                                putExtra(MainActivity.EXTRA_WORKSPACE_INDEX, targetWs)
                                            },
                                        )
                                    }
                                    finishCleanly()
                                },
                                onDismiss = dismissAndClose,
                            )
                        }
                        state.isMenuOpen -> OmarchyMenu(
                            state = state,
                            onOpenWalker = { q -> viewModel.openWalker(q) },
                            onLaunchApp = {
                                viewModel.launchApp(it)
                                finishCleanly()
                            },
                            onSelectTheme = viewModel::setTheme,
                            onNextBackground = viewModel::nextBackground,
                            onSyncLockWallpaper = {
                                wallpaper?.asAndroidBitmap()?.let { bmp ->
                                    coroutineScope.launch {
                                        syncSystemAndLockWallpaper(this@OmarchyOverlayActivity, bmp)
                                    }
                                }
                            },
                            onCycleWallpaperFit = viewModel::cycleWallpaperFitMode,
                            onLaunchWebApp = {
                                viewModel.launchWebApp(it)
                                finishCleanly()
                            },
                            onAddWebApp = viewModel::addWebApp,
                            onRemoveWebApp = viewModel::removeWebApp,
                            onOpenDockEditor = viewModel::openDockEditor,
                            onToggleAppBorder = viewModel::toggleAppWindowBorder,
                            onToggleWaybarTransparent = viewModel::toggleWaybarTransparent,
                            onOpenThemeCreator = viewModel::openThemeCreator,
                            onOpenCommunityThemes = viewModel::openCommunityThemes,
                            onDeleteCustomTheme = viewModel::deleteCustomTheme,
                            onUninstallApp = { pkg ->
                                viewModel.uninstallApp(pkg)
                                finishCleanly()
                            },
                            onToggleHideApp = viewModel::toggleHideApp,
                            onRemoveFeedSource = viewModel::removeFeedSource,
                            onShizukuAction = viewModel::handleShizukuAction,
                            onOpenWidgets = viewModel::toggleWidgets,
                            onOpenCalendar = viewModel::toggleCalendar,
                            onOpenWeather = viewModel::openWeather,
                            onOpenNotifications = viewModel::openNotifications,
                            onOpenSwitcher = viewModel::openSwitcher,
                            onOpenFeeds = {
                                startActivity(
                                    Intent(this@OmarchyOverlayActivity, MainActivity::class.java).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                        putExtra(MainActivity.EXTRA_WORKSPACE_INDEX, 0)
                                    },
                                )
                                finishCleanly()
                            },
                            onPullNotificationShade = {
                                viewModel.expandNotificationShade()
                                finishCleanly()
                            },
                            onToggleNavBar = viewModel::toggleSystemNavBar,
                            onRemoveReminder = viewModel::removeReminder,
                            onOpenAccessibility = {
                                viewModel.openAccessibilitySettings()
                                finishCleanly()
                            },
                            onOpenDefaultHome = {
                                viewModel.openDefaultHomeSettings()
                                finishCleanly()
                            },
                            onOpenSetupWizard = {
                                startActivity(
                                    Intent(this@OmarchyOverlayActivity, MainActivity::class.java).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                        putExtra(MainActivity.EXTRA_OPEN_OVERLAY, MainActivity.OVERLAY_SETUP)
                                    },
                                )
                                finishCleanly()
                            },
                            onOpenWifi = {
                                viewModel.openWifiSettings()
                                finishCleanly()
                            },
                            onOpenBluetooth = {
                                viewModel.openBluetoothSettings()
                                finishCleanly()
                            },
                            onOpenDisplaySettings = {
                                viewModel.openDisplaySettings()
                                finishCleanly()
                            },
                            onOpenSoundSettings = {
                                viewModel.openSoundSettings()
                                finishCleanly()
                            },
                            onOpenBatterySettings = {
                                viewModel.openBatterySettings()
                                finishCleanly()
                            },
                            onOpenSettings = {
                                viewModel.openAndroidSettings()
                                finishCleanly()
                            },
                            onOpenSystemSettingsAction = { action ->
                                viewModel.openSystemSettingsAction(action)
                                finishCleanly()
                            },
                            onRefreshApps = viewModel::refreshApps,
                            onDismiss = dismissAndClose,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openRequestedOverlay(intent)
    }

    private fun openRequestedOverlay(intent: Intent?) {
        when (intent?.getStringExtra(MainActivity.EXTRA_OPEN_OVERLAY)) {
            MainActivity.OVERLAY_WALKER -> viewModel.openWalker()
            MainActivity.OVERLAY_SPLIT_PICKER -> viewModel.openSplitPicker()
            MainActivity.OVERLAY_MENU -> viewModel.openMenu()
            MainActivity.OVERLAY_SWITCHER -> viewModel.openSwitcher()
            MainActivity.OVERLAY_WEATHER -> viewModel.openWeather()
            MainActivity.OVERLAY_CALENDAR -> viewModel.toggleCalendar()
            MainActivity.OVERLAY_NOTIFICATIONS -> viewModel.openNotifications()
            MainActivity.OVERLAY_MEDIA -> viewModel.openMedia()
            MainActivity.OVERLAY_WIDGETS -> viewModel.toggleWidgets()
            else -> viewModel.openMenu()
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemStatusBar()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemStatusBar()
    }

    private fun hideSystemStatusBar() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars())
    }

    @Suppress("DEPRECATION")
    private fun finishCleanly() {
        finish()
        overridePendingTransition(0, 0)
    }
}
