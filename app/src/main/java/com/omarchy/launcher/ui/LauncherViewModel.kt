package com.omarchy.launcher.ui

import android.app.ActivityManager
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.Settings
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.omarchy.launcher.OmarchyWebActivity
import com.omarchy.launcher.data.AppInfo
import com.omarchy.launcher.data.AppRepository
import com.omarchy.launcher.data.CityWeather
import com.omarchy.launcher.data.CommandEngine
import com.omarchy.launcher.data.CommunityThemeEntry
import com.omarchy.launcher.data.CommunityThemeRepository
import com.omarchy.launcher.data.DynamicAppWorkspace
import com.omarchy.launcher.data.FeedPost
import com.omarchy.launcher.data.FeedRepository
import com.omarchy.launcher.data.LauncherPreferences
import com.omarchy.launcher.data.PreferencesStore
import com.omarchy.launcher.data.ReminderItem
import com.omarchy.launcher.data.ShizukuStatus
import com.omarchy.launcher.data.ShizukuTaskEngine
import com.omarchy.launcher.data.WalkerResult
import com.omarchy.launcher.data.WeatherCity
import com.omarchy.launcher.data.WeatherRepository
import com.omarchy.launcher.data.WebAppIconCache
import com.omarchy.launcher.data.WebAppItem
import com.omarchy.launcher.data.WorkspaceSessionManager
import com.omarchy.launcher.gesture.OmarchyGestureService
import com.omarchy.launcher.notifications.NowPlayingState
import com.omarchy.launcher.notifications.OmarchyNotification
import com.omarchy.launcher.notifications.OmarchyNotificationService
import com.omarchy.launcher.theme.CustomThemeConfig
import com.omarchy.launcher.theme.OmarchyPalette
import com.omarchy.launcher.theme.OmarchyThemeParser
import com.omarchy.launcher.theme.deleteCustomThemeFiles
import com.omarchy.launcher.theme.saveCustomWallpaperUris
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LauncherUiState(
    val themes: List<OmarchyPalette> = listOf(OmarchyPalette.DefaultTokyoNight),
    val activePalette: OmarchyPalette = OmarchyPalette.DefaultTokyoNight,
    val apps: List<AppInfo> = emptyList(),
    val preferences: LauncherPreferences = LauncherPreferences(),
    val activeWorkspace: Int = 1,
    val isWalkerOpen: Boolean = false,
    val splitTargetWorkspace: Int? = null,
    val isMenuOpen: Boolean = false,
    val menuInitialSection: String = "ROOT",
    val isWidgetsOpen: Boolean = false,
    val isCalendarOpen: Boolean = false,
    val isDockEditorOpen: Boolean = false,
    val isSwitcherOpen: Boolean = false,
    val isWeatherOpen: Boolean = false,
    val isNotificationsOpen: Boolean = false,
    val isThemeCreatorOpen: Boolean = false,
    val isCommunityThemesOpen: Boolean = false,
    val isFocusSearchOpen: Boolean = false,
    val isMediaOpen: Boolean = false,
    val communityThemes: List<CommunityThemeEntry> = emptyList(),
    val isLoadingCommunityThemes: Boolean = false,
    val installingThemeSlug: String? = null,
    val recentApps: List<AppInfo> = emptyList(),
    val hasUsageStatsPermission: Boolean = false,
    val weatherList: List<CityWeather> = emptyList(),
    val isLoadingWeather: Boolean = false,
    val weatherSearchResults: List<WeatherCity> = emptyList(),
    val notifications: List<OmarchyNotification> = emptyList(),
    val isNotificationServiceConnected: Boolean = false,
    val nowPlaying: NowPlayingState? = null,
    val mediaSessions: List<com.omarchy.launcher.media.OmarchyMediaSession> = emptyList(),
    val activeMediaSession: com.omarchy.launcher.media.OmarchyMediaSession? = null,
    val dynamicWorkspaces: List<DynamicAppWorkspace> = emptyList(),
    val searchQuery: String = "",
    val walkerResults: List<WalkerResult> = emptyList(),
    val timeText: String = "--:--",
    val dayShort: String = "Wed",
    val dateText: String = "",
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val ramUsedPercent: Int = 0,
    val storageUsedPercent: Int = 0,
    val isGestureServiceActive: Boolean = false,
    val isDefaultHomeApp: Boolean = true,
    val isHyperOsNavHidden: Boolean = false,
    val isCrispTransitions: Boolean = false,
    val isFreeformShrink: Boolean = false,
    val showSetupWizard: Boolean = false,
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_INSTALLED,
    val feedPosts: List<FeedPost> = emptyList(),
    val isLoadingFeeds: Boolean = false,
    val isLoadingMoreFeeds: Boolean = false,
    val hasMoreFeeds: Boolean = true,
    val feedPage: Int = 1,
    val feedError: String? = null,
    val statusToast: String? = null,
) {
    /** Ordered apps shown in the customizable scrollable bottom Dock. */
    val effectiveDockApps: List<AppInfo>
        get() {
            val byPkg = apps.associateBy { it.packageName }
            return if (preferences.hasCustomizedDock) {
                preferences.dockPackages.mapNotNull { byPkg[it] }
            } else {
                apps.filterNot { it.packageName in preferences.hiddenPackages }.take(8)
            }
        }

    val activeCityWeather: CityWeather?
        get() = weatherList.find { it.city.id == preferences.activeWeatherCityId }
            ?: weatherList.firstOrNull()
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val appRepository = AppRepository(appContext)
    private val feedRepository = FeedRepository(appContext)
    private val weatherRepository = WeatherRepository()
    private val preferencesStore = PreferencesStore(appContext)

    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dayShortFormat = SimpleDateFormat("EEE", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("EEEE, MMMM dd", Locale.getDefault())

    private var lastLoadedFeedUrls: List<String> = emptyList()
    private var lastLoadedWeatherCityIds: List<String> = emptyList()

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshApps()
        }
    }

    private var bundledThemes: List<OmarchyPalette> = emptyList()

    init {
        bundledThemes = OmarchyThemeParser.loadAllBundledThemes(appContext)
        _uiState.update { it.copy(themes = bundledThemes, activePalette = bundledThemes.first()) }

        observePreferences()
        observeNotificationsAndMedia()
        refreshApps()
        startClockAndSystemTicker()
        registerPackageWatcher()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesStore.preferencesFlow.collect { prefs ->
                _uiState.update { state ->
                    val mergedThemes = prefs.customThemes.map { it.toPalette() } + bundledThemes
                    val palette = mergedThemes.find { it.slug == prefs.themeSlug }
                        ?: mergedThemes.firstOrNull()
                        ?: OmarchyPalette.DefaultTokyoNight
                    OmarchyGestureService.updateAppBorderStyle(
                        accentColorArgb = palette.accent.toArgb(),
                        gapColorArgb = palette.darkerBackground.toArgb(),
                        barBgArgb = palette.background.toArgb(),
                        fgColorArgb = palette.brightForeground.toArgb(),
                        yellowColorArgb = palette.yellow.toArgb(),
                        greenColorArgb = palette.green.toArgb(),
                        redColorArgb = palette.red.toArgb(),
                        cyanColorArgb = palette.cyan.toArgb(),
                        enabled = prefs.appWindowBorderEnabled,
                        waybarTransparent = prefs.waybarTransparent,
                    )
                    com.omarchy.launcher.theme.MonetThemeSync.syncPaletteToSystem(appContext, palette)
                    val updatedResults = CommandEngine.search(
                        rawQuery = state.searchQuery,
                        apps = state.apps,
                        webApps = prefs.webApps,
                        hiddenPackages = prefs.hiddenPackages,
                        themes = mergedThemes,
                    )
                    state.copy(
                        themes = mergedThemes,
                        preferences = prefs,
                        activePalette = palette,
                        walkerResults = updatedResults,
                    )
                }

                val urls = prefs.feedSources.map { it.url }
                if (urls != lastLoadedFeedUrls) {
                    lastLoadedFeedUrls = urls
                    refreshFeeds()
                }

                val cityIds = prefs.weatherCities.map { it.id }
                if (cityIds != lastLoadedWeatherCityIds) {
                    lastLoadedWeatherCityIds = cityIds
                    refreshWeather()
                }
            }
        }
    }

    private fun observeNotificationsAndMedia() {
        viewModelScope.launch {
            OmarchyNotificationService.notifications.collect { list ->
                OmarchyGestureService.updateUnreadCount(list.size)
                _uiState.update { it.copy(notifications = list) }
            }
        }
        viewModelScope.launch {
            OmarchyNotificationService.isConnected.collect { connected ->
                _uiState.update { it.copy(isNotificationServiceConnected = connected) }
            }
        }
        viewModelScope.launch {
            OmarchyNotificationService.mediaSessions.collect { sessions ->
                _uiState.update { it.copy(mediaSessions = sessions) }
            }
        }
        viewModelScope.launch {
            OmarchyNotificationService.activeMediaSession.collect { session ->
                val legacy = session?.let {
                    NowPlayingState(
                        title = it.title,
                        artist = it.artist,
                        isPlaying = it.isPlaying,
                        packageName = it.packageName,
                        appLabel = it.appLabel,
                        albumArt = it.albumArt,
                        durationMs = it.durationMs,
                        positionMs = it.positionMs,
                        audioOutputLabel = it.audioOutputLabel,
                    )
                }
                _uiState.update { it.copy(activeMediaSession = session, nowPlaying = legacy) }
            }
        }
        viewModelScope.launch {
            WorkspaceSessionManager.openWorkspaces.collect { list ->
                _uiState.update { it.copy(dynamicWorkspaces = list) }
            }
        }
        viewModelScope.launch {
            WeatherRepository.cachedWeather.collect { list ->
                if (list.isNotEmpty()) {
                    _uiState.update { state ->
                        val updated = state.copy(weatherList = list, isLoadingWeather = false)
                        updated.activeCityWeather?.let { cw ->
                            OmarchyGestureService.updateWeatherLabel("${cw.tempC}°")
                        }
                        updated
                    }
                }
            }
        }
    }

    private fun startClockAndSystemTicker() {
        viewModelScope.launch {
            while (true) {
                val now = Date()
                val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL

                val ramPct = readRamPercent()
                val storagePct = readStoragePercent()

                _uiState.update {
                    it.copy(
                        timeText = timeFormat.format(now),
                        dayShort = dayShortFormat.format(now),
                        dateText = dateFormat.format(now).uppercase(Locale.getDefault()),
                        batteryPercent = pct,
                        isCharging = charging,
                        ramUsedPercent = ramPct,
                        storageUsedPercent = storagePct,
                        isGestureServiceActive = OmarchyGestureService.isServiceRunning,
                    )
                }
                delay(5_000L)
            }
        }
    }

    private fun readRamPercent(): Int {
        return runCatching {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memInfo)
            if (memInfo.totalMem > 0) {
                (((memInfo.totalMem - memInfo.availMem) * 100) / memInfo.totalMem).toInt()
            } else 0
        }.getOrDefault(0)
    }

    private fun readStoragePercent(): Int {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            if (total > 0) (((total - free) * 100) / total).toInt() else 0
        }.getOrDefault(0)
    }

    private fun registerPackageWatcher() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        runCatching { appContext.registerReceiver(packageReceiver, filter) }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { appContext.unregisterReceiver(packageReceiver) }
    }

    fun refreshApps() {
        viewModelScope.launch {
            val loaded = appRepository.loadInstalledApps()
            _uiState.update { state ->
                state.copy(
                    apps = loaded,
                    walkerResults = CommandEngine.search(
                        rawQuery = state.searchQuery,
                        apps = loaded,
                        hiddenPackages = state.preferences.hiddenPackages,
                        themes = state.themes,
                    ),
                )
            }
        }
    }

    fun refreshFeeds() {
        val sources = _uiState.value.preferences.feedSources
        if (sources.isEmpty()) {
            _uiState.update {
                it.copy(
                    feedPosts = emptyList(),
                    isLoadingFeeds = false,
                    isLoadingMoreFeeds = false,
                    hasMoreFeeds = false,
                    feedPage = 1,
                    feedError = null,
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingFeeds = true,
                    isLoadingMoreFeeds = false,
                    hasMoreFeeds = true,
                    feedPage = 1,
                    feedError = null,
                )
            }
            val posts = feedRepository.fetchAllFeeds(sources)
            _uiState.update {
                it.copy(
                    feedPosts = posts,
                    isLoadingFeeds = false,
                    hasMoreFeeds = posts.isNotEmpty(),
                    feedError = if (posts.isEmpty()) "Could not load posts (check internet or feed URL)" else null,
                )
            }
        }
    }

    fun loadMoreFeeds() {
        val s = _uiState.value
        if (s.isLoadingFeeds || s.isLoadingMoreFeeds || !s.hasMoreFeeds) return
        val sources = s.preferences.feedSources
        if (sources.isEmpty()) return
        val nextPage = s.feedPage + 1
        val existingLinks = s.feedPosts.map { it.link }.toSet()

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreFeeds = true) }
            val more = feedRepository.fetchFeedsPage(sources, nextPage, existingLinks)
            _uiState.update { cur ->
                if (more.isEmpty()) {
                    cur.copy(isLoadingMoreFeeds = false, hasMoreFeeds = false)
                } else {
                    cur.copy(
                        feedPosts = cur.feedPosts + more,
                        feedPage = nextPage,
                        isLoadingMoreFeeds = false,
                        hasMoreFeeds = true,
                    )
                }
            }
        }
    }

    fun addFeedByUrl(rawUrl: String) {
        if (rawUrl.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFeeds = true, feedError = null) }
            val resolved = feedRepository.resolveFeedSource(rawUrl)
            resolved.onSuccess { source ->
                preferencesStore.addFeedSource(source)
                showToast("feed added -> ${source.name}")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingFeeds = false,
                        feedError = err.message ?: "Could not find RSS/Atom feed",
                    )
                }
            }
        }
    }

    fun removeFeedSource(id: String) {
        viewModelScope.launch {
            preferencesStore.removeFeedSource(id)
            showToast("feed removed")
        }
    }

    fun openFeedPost(url: String) {
        OmarchyWebActivity.launch(
            context = appContext,
            url = url,
            title = "Feed",
            themeSlug = _uiState.value.activePalette.slug,
        )
    }

    fun launchWebApp(item: WebAppItem) {
        closeOverlays()
        OmarchyWebActivity.launch(
            context = appContext,
            url = item.url,
            title = item.name,
            themeSlug = _uiState.value.activePalette.slug,
        )
    }

    fun addWebApp(name: String, rawUrl: String) {
        val cleanName = name.trim()
        val cleanUrl = rawUrl.trim()
        if (cleanName.isEmpty() || cleanUrl.isEmpty()) return
        val normalizedUrl = if (cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
            cleanUrl
        } else {
            "https://$cleanUrl"
        }
        viewModelScope.launch {
            preferencesStore.addWebApp(
                WebAppItem(
                    id = System.currentTimeMillis().toString(),
                    name = cleanName,
                    url = normalizedUrl,
                ),
            )
            showToast("web app -> $cleanName")
        }
    }

    fun removeWebApp(id: String) {
        viewModelScope.launch {
            WebAppIconCache.deleteIcon(appContext, id)
            preferencesStore.removeWebApp(id)
            showToast("web app removed")
        }
    }

    private var setupWizardDismissedThisSession = false

    private fun checkIsDefaultHomeApp(): Boolean {
        return runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                val rm = appContext.getSystemService(android.app.role.RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME)) {
                    return rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)
                }
            }
            val intent = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME)
            val resolved = appContext.packageManager.resolveActivity(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
            resolved?.activityInfo?.packageName == appContext.packageName
        }.getOrDefault(false)
    }

    fun openSetupWizard() {
        setupWizardDismissedThisSession = false
        val isHome = checkIsDefaultHomeApp()
        _uiState.update {
            it.copy(
                showSetupWizard = true,
                isDefaultHomeApp = isHome,
                isGestureServiceActive = OmarchyGestureService.isServiceRunning,
                isHyperOsNavHidden = ShizukuTaskEngine.isHyperOsNavHidden(appContext),
                isCrispTransitions = ShizukuTaskEngine.isCrispTransitionsEnabled(appContext),
                isFreeformShrink = ShizukuTaskEngine.isFreeformShrinkEnabled(appContext),
                shizukuStatus = ShizukuTaskEngine.getStatus(appContext),
                isMenuOpen = false,
                isWalkerOpen = false,
                isWidgetsOpen = false,
                isCalendarOpen = false,
                isDockEditorOpen = false,
                isSwitcherOpen = false,
                isWeatherOpen = false,
                isNotificationsOpen = false,
                isThemeCreatorOpen = false,
                isCommunityThemesOpen = false,
                isFocusSearchOpen = false,
            )
        }
    }

    fun openOwnAppInfo() {
        appRepository.openAppInfo(appContext.packageName)
    }

    fun toggleHyperOsNavHidden() {
        val next = !ShizukuTaskEngine.isHyperOsNavHidden(appContext)
        if (!ShizukuTaskEngine.hasWriteSecureSettings(appContext) && !ShizukuTaskEngine.isReady()) {
            handleShizukuAction()
            return
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val ok = ShizukuTaskEngine.setHyperOsNavHidden(appContext, next)
            _uiState.update { it.copy(isHyperOsNavHidden = ShizukuTaskEngine.isHyperOsNavHidden(appContext)) }
            showToast(
                if (ok) {
                    if (next) "3-button bar hidden globally" else "3-button bar restored"
                } else {
                    "grant Shizuku first to hide 3-button bar"
                },
            )
        }
    }

    fun toggleCrispTransitions() {
        val next = !ShizukuTaskEngine.isCrispTransitionsEnabled(appContext)
        if (!ShizukuTaskEngine.hasWriteSecureSettings(appContext) && !ShizukuTaskEngine.isReady()) {
            handleShizukuAction()
            return
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val ok = ShizukuTaskEngine.setCrispTransitions(appContext, next)
            _uiState.update { it.copy(isCrispTransitions = ShizukuTaskEngine.isCrispTransitionsEnabled(appContext)) }
            showToast(
                if (ok) {
                    if (next) "crisp Hyprland transitions -> on" else "stock transitions restored"
                } else {
                    "grant Shizuku first for crisp transitions"
                },
            )
        }
    }

    fun toggleFreeformShrink() {
        val next = !ShizukuTaskEngine.isFreeformShrinkEnabled(appContext)
        if (!ShizukuTaskEngine.hasWriteSecureSettings(appContext) && !ShizukuTaskEngine.isReady()) {
            handleShizukuAction()
            return
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val ok = ShizukuTaskEngine.setFreeformShrinkEnabled(appContext, next)
            _uiState.update { it.copy(isFreeformShrink = ShizukuTaskEngine.isFreeformShrinkEnabled(appContext)) }
            showToast(
                if (ok) {
                    if (next) "true Hyprland window shrink -> on" else "window shrink -> off"
                } else {
                    "grant Shizuku first for window shrink"
                },
            )
        }
    }

    fun dismissSetupWizard() {
        setupWizardDismissedThisSession = true
        _uiState.update { it.copy(showSetupWizard = false) }
    }

    fun refreshGestureServiceStatus() {
        val shizuku = ShizukuTaskEngine.getStatus(appContext)
        val isHome = checkIsDefaultHomeApp()
        val gesturesOn = OmarchyGestureService.isServiceRunning
        val navHidden = ShizukuTaskEngine.isHyperOsNavHidden(appContext)
        val crisp = ShizukuTaskEngine.isCrispTransitionsEnabled(appContext)
        val shrink = ShizukuTaskEngine.isFreeformShrinkEnabled(appContext)
        _uiState.update { cur ->
            // Auto-show on first launch if Default Home isn't set yet;
            // once open, KEEP it open across Step 1 -> Step 2 -> Step 3 until the user taps Done/Skip!
            val keepOrAutoShow = if (cur.showSetupWizard) {
                true
            } else {
                !isHome && !setupWizardDismissedThisSession
            }
            cur.copy(
                isGestureServiceActive = gesturesOn,
                isDefaultHomeApp = isHome,
                isHyperOsNavHidden = navHidden,
                isCrispTransitions = crisp,
                isFreeformShrink = shrink,
                showSetupWizard = keepOrAutoShow,
                shizukuStatus = shizuku,
            )
        }
        if (shizuku == ShizukuStatus.READY) {
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                WorkspaceSessionManager.syncFromShizuku(appContext)
            }
        }
    }

    fun setWorkspace(index: Int) {
        val maxIdx = 1 + _uiState.value.dynamicWorkspaces.size
        _uiState.update { it.copy(activeWorkspace = index.coerceIn(0, maxIdx)) }
    }

    fun openWalker(initialQuery: String = "") {
        _uiState.update { state ->
            state.copy(
                isWalkerOpen = true,
                splitTargetWorkspace = null,
                isMenuOpen = false,
                isWidgetsOpen = false,
                isCalendarOpen = false,
                searchQuery = initialQuery,
                walkerResults = CommandEngine.search(
                    rawQuery = initialQuery,
                    apps = state.apps,
                    webApps = state.preferences.webApps,
                    hiddenPackages = state.preferences.hiddenPackages,
                    themes = state.themes,
                ),
            )
        }
    }

    fun openSplitPicker() {
        val state = _uiState.value
        val activeNum = state.activeWorkspace
        val targetWs = when {
            activeNum >= 2 && state.dynamicWorkspaces.any {
                it.number == activeNum &&
                    it.webUrl == null &&
                    com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(it.packageName)
            } -> activeNum
            else -> state.dynamicWorkspaces.firstOrNull {
                it.webUrl == null &&
                    com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(it.packageName)
            }?.number
        }
        if (targetWs == null) {
            showToast("open a tiled app first to split")
            return
        }
        _uiState.update { cur ->
            cur.copy(
                isWalkerOpen = true,
                splitTargetWorkspace = targetWs,
                isMenuOpen = false,
                isWidgetsOpen = false,
                isCalendarOpen = false,
                isSwitcherOpen = false,
                searchQuery = "",
                walkerResults = CommandEngine.search(
                    rawQuery = "",
                    apps = cur.apps,
                    webApps = cur.preferences.webApps,
                    hiddenPackages = cur.preferences.hiddenPackages,
                    themes = cur.themes,
                ),
            )
        }
    }

    fun splitWorkspaceWithApp(app: AppInfo) {
        val state = _uiState.value
        val targetWs = state.splitTargetWorkspace
            ?: state.activeWorkspace.takeIf { num ->
                num >= 2 && state.dynamicWorkspaces.any {
                    it.number == num &&
                        it.webUrl == null &&
                        com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(it.packageName)
                }
            }
            ?: state.dynamicWorkspaces.firstOrNull {
                it.webUrl == null &&
                    com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(it.packageName)
            }?.number
        if (targetWs == null) {
            launchApp(app)
            return
        }
        if (!com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(app.packageName)) {
            showToast("${app.label} cannot be split-tiled")
            return
        }
        val hostWs = state.dynamicWorkspaces.find { it.number == targetWs }
        if (hostWs?.packageName == app.packageName) {
            showToast("${app.label} is already in ws $targetWs")
            return
        }
        val finalWsNum = WorkspaceSessionManager.splitWorkspaceWith(targetWs, app.packageName, app.label)
        viewModelScope.launch { preferencesStore.recordAppLaunch(app.packageName) }
        closeOverlays()
        setWorkspace(finalWsNum)
        showToast("split ws $finalWsNum + ${app.label}")
    }

    fun swapSplitWorkspace(workspaceNumber: Int) {
        WorkspaceSessionManager.swapSplitWorkspace(workspaceNumber)
        showToast("swapped split panes")
    }

    fun closeSplitBottom(workspaceNumber: Int) {
        WorkspaceSessionManager.closeSplitPane(appContext, workspaceNumber, closeBottom = true)
        showToast("closed split pane")
    }

    fun openMenu(initialSection: String = "ROOT") {
        _uiState.update {
            it.copy(
                isMenuOpen = true,
                menuInitialSection = initialSection,
                isWalkerOpen = false,
                isWidgetsOpen = false,
                isCalendarOpen = false,
                isDockEditorOpen = false,
                isSwitcherOpen = false,
                isWeatherOpen = false,
                isNotificationsOpen = false,
                isThemeCreatorOpen = false,
                isCommunityThemesOpen = false,
                isGestureServiceActive = OmarchyGestureService.isServiceRunning,
            )
        }
    }

    fun openThemesMenu() = openMenu("THEMES")

    fun openSystemSettingsAction(action: String) {
        closeOverlays()
        appRepository.openSystemSettings(action)
    }

    fun toggleWidgets() {
        _uiState.update {
            it.copy(
                isWidgetsOpen = !it.isWidgetsOpen,
                isWalkerOpen = false,
                isMenuOpen = false,
                isCalendarOpen = false,
            )
        }
    }

    fun toggleCalendar() {
        _uiState.update {
            it.copy(
                isCalendarOpen = !it.isCalendarOpen,
                isWalkerOpen = false,
                isMenuOpen = false,
                isWidgetsOpen = false,
            )
        }
    }

    fun openDockEditor() {
        _uiState.update {
            it.copy(
                isDockEditorOpen = true,
                isWalkerOpen = false,
                isMenuOpen = false,
                isWidgetsOpen = false,
                isCalendarOpen = false,
            )
        }
    }

    fun toggleAppWindowBorder() {
        viewModelScope.launch {
            val next = !_uiState.value.preferences.appWindowBorderEnabled
            preferencesStore.setAppWindowBorder(next)
            showToast(if (next) "app border -> on" else "app border -> off")
        }
    }

    fun openSwitcher() {
        val hasPerm = appRepository.hasUsageStatsPermission()
        val shizuku = ShizukuTaskEngine.getStatus(appContext)
        _uiState.update {
            it.copy(
                isSwitcherOpen = true,
                isWalkerOpen = false,
                isMenuOpen = false,
                isWidgetsOpen = false,
                isCalendarOpen = false,
                isDockEditorOpen = false,
                hasUsageStatsPermission = hasPerm,
                shizukuStatus = shizuku,
            )
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            WorkspaceSessionManager.syncFromShizuku(appContext)
        }
    }

    fun openUsageAccessSettings() {
        closeOverlays()
        appRepository.openSystemSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }

    fun openSystemRecents() {
        closeOverlays()
        OmarchyGestureService.openSystemRecents()
    }

    fun openWeather() {
        _uiState.update {
            it.copy(
                isWeatherOpen = true,
                isWalkerOpen = false,
                isMenuOpen = false,
                isWidgetsOpen = false,
                isCalendarOpen = false,
                isDockEditorOpen = false,
                isSwitcherOpen = false,
                isNotificationsOpen = false,
                weatherSearchResults = emptyList(),
            )
        }
        if (_uiState.value.weatherList.isEmpty()) refreshWeather()
    }

    fun refreshWeather() {
        val cities = _uiState.value.preferences.weatherCities
        if (cities.isEmpty()) {
            _uiState.update { it.copy(weatherList = emptyList(), isLoadingWeather = false) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingWeather = true) }
            val result = weatherRepository.fetchAllCities(cities)
            _uiState.update { state ->
                val updated = state.copy(weatherList = result, isLoadingWeather = false)
                updated.activeCityWeather?.let { cw ->
                    OmarchyGestureService.updateWeatherLabel("${cw.tempC}°")
                }
                updated
            }
        }
    }

    fun searchWeatherCities(query: String) {
        viewModelScope.launch {
            val matches = weatherRepository.searchCities(query)
            _uiState.update { it.copy(weatherSearchResults = matches) }
        }
    }

    fun addWeatherCity(city: WeatherCity) {
        viewModelScope.launch {
            preferencesStore.addWeatherCity(city)
            _uiState.update { it.copy(weatherSearchResults = emptyList()) }
            showToast("weather -> ${city.name}")
        }
    }

    /**
     * One-shot, zero-battery-drain current location lookup (uses coarse Wi-Fi/cell location
     * or last known fix; never starts background GPS tracking!).
     */
    @android.annotation.SuppressLint("MissingPermission")
    fun detectCurrentLocationWeather() {
        val hasCoarse = androidx.core.content.ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val hasFine = androidx.core.content.ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.ACCESS_FINE_LOCATION,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!hasCoarse && !hasFine) {
            showToast("location permission required")
            return
        }

        val lm = appContext.getSystemService(android.content.Context.LOCATION_SERVICE) as? android.location.LocationManager
        if (lm == null) {
            showToast("location unavailable")
            return
        }

        _uiState.update { it.copy(isLoadingWeather = true) }

        fun applyLocation(loc: android.location.Location?) {
            if (loc == null) {
                _uiState.update { it.copy(isLoadingWeather = false) }
                showToast("turn on device location & retry")
                return
            }
            viewModelScope.launch {
                val city = weatherRepository.reverseGeocode(loc.latitude, loc.longitude)
                preferencesStore.addWeatherCity(city)
                preferencesStore.setActiveWeatherCity(city.id)
                _uiState.update { it.copy(weatherSearchResults = emptyList()) }
                showToast("location -> ${city.name}")
            }
        }

        val cached = listOfNotNull(
            runCatching { lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER) }.getOrNull(),
            runCatching { lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER) }.getOrNull(),
            runCatching { lm.getLastKnownLocation(android.location.LocationManager.PASSIVE_PROVIDER) }.getOrNull(),
        ).maxByOrNull { it.time }

        if (cached != null) {
            applyLocation(cached)
            return
        }

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            val provider = when {
                lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER) ->
                    android.location.LocationManager.NETWORK_PROVIDER
                lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ->
                    android.location.LocationManager.GPS_PROVIDER
                else -> null
            }
            if (provider != null) {
                runCatching {
                    lm.getCurrentLocation(provider, null, appContext.mainExecutor) { loc ->
                        applyLocation(loc)
                    }
                }.onFailure { applyLocation(null) }
                return
            }
        }
        applyLocation(null)
    }

    fun removeWeatherCity(id: String) {
        viewModelScope.launch {
            preferencesStore.removeWeatherCity(id)
        }
    }

    fun selectActiveWeatherCity(id: String) {
        viewModelScope.launch {
            preferencesStore.setActiveWeatherCity(id)
            val match = _uiState.value.weatherList.find { it.city.id == id }
            if (match != null) {
                OmarchyGestureService.updateWeatherLabel("${match.tempC}°")
            }
            showToast("waybar weather updated")
        }
    }

    fun toggleWaybarTransparent() {
        viewModelScope.launch {
            val next = !_uiState.value.preferences.waybarTransparent
            preferencesStore.setWaybarTransparent(next)
            showToast(if (next) "waybar -> transparent" else "waybar -> solid")
        }
    }

    fun switchToDynamicWorkspace(number: Int) {
        val target = WorkspaceSessionManager.openWorkspaces.value.find { it.number == number }
        if (target != null &&
            target.webUrl == null &&
            com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(target.packageName)
        ) {
            closeOverlays()
            setWorkspace(number)
        } else {
            WorkspaceSessionManager.switchToWorkspaceNumber(appContext, number)
        }
    }

    /** Pops a tiled VirtualDisplay workspace out to native Display 0 fullscreen (e.g. for FLAG_SECURE apps). */
    fun popWorkspaceToNativeFullscreen(packageName: String) {
        setWorkspace(1)
        val app = _uiState.value.apps.find { it.packageName == packageName }
        // Wait for VirtualDisplay release & old task teardown BEFORE launching on Display 0!
        com.omarchy.launcher.compositor.HyprlandCompositorManager.markNativeBypassAndRelease(packageName) {
            if (app != null) {
                appRepository.launchAppOnDefaultDisplay(app)
            } else {
                WorkspaceSessionManager.launchPackage(appContext, packageName)
            }
            WorkspaceSessionManager.onAppOpened(appContext, packageName, app?.label, explicitLaunch = true)
            OmarchyGestureService.notifyAppLaunched()
            showToast("opened fullscreen")
        }
    }

    /** Restores a Display-0 fullscreen app back into live Hyprland VirtualDisplay tiling (with 8.5dp gaps). */
    fun reTileWorkspace(packageName: String) {
        closeOverlays()
        WorkspaceSessionManager.reTileWorkspace(appContext, packageName)
        showToast("restoring hyprland gaps...")
    }

    fun closeDynamicWorkspace(packageName: String) {
        val ws = WorkspaceSessionManager.openWorkspaces.value.find { it.packageName == packageName }
        com.omarchy.launcher.compositor.HyprlandCompositorManager.releaseSession(packageName)
        WorkspaceSessionManager.closeWorkspace(packageName)
        // If we were viewing the closed tiled workspace, return smoothly to Home (1)
        val newMax = 1 + WorkspaceSessionManager.openWorkspaces.value.size
        if (_uiState.value.activeWorkspace > newMax || (ws != null && _uiState.value.activeWorkspace == ws.number)) {
            setWorkspace(1)
        }
        if (ws?.webUrl != null || packageName.startsWith("webapp:")) {
            OmarchyWebActivity.closeTaskIfOpen()
            showToast("web app closed")
        } else if (ShizukuTaskEngine.isReady()) {
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                val removed = ShizukuTaskEngine.removeTaskForPackage(appContext, packageName)
                showToast(
                    if (removed) "closed ${ws?.label ?: "app"} (os + ram)" else "closed ${ws?.label ?: "workspace"}",
                )
            }
        } else {
            OmarchyGestureService.killBackgroundApp(appContext, packageName)
            showToast("closed ${ws?.label ?: "workspace"}")
        }
    }

    fun clearAllWorkspaces() {
        val pkgs = WorkspaceSessionManager.openWorkspaces.value.map { it.packageName }
        com.omarchy.launcher.compositor.HyprlandCompositorManager.releaseAllSessions()
        OmarchyWebActivity.closeTaskIfOpen()
        WorkspaceSessionManager.clearAllWorkspaces()
        setWorkspace(1)
        if (ShizukuTaskEngine.isReady()) {
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                ShizukuTaskEngine.clearAllTasks(appContext)
            }
            showToast("all apps closed (os + ram)")
        } else {
            pkgs.forEach { OmarchyGestureService.killBackgroundApp(appContext, it) }
            showToast("all workspaces cleared")
        }
    }

    fun handleShizukuAction() {
        val status = ShizukuTaskEngine.getStatus(appContext)
        _uiState.update { it.copy(shizukuStatus = status) }
        when (status) {
            ShizukuStatus.READY -> {
                viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    WorkspaceSessionManager.syncFromShizuku(appContext)
                }
                showToast("shizuku active -> tasks synced")
            }
            ShizukuStatus.NEEDS_PERMISSION -> {
                ShizukuTaskEngine.requestPermission()
            }
            ShizukuStatus.NOT_RUNNING -> {
                closeOverlays()
                val launch = appContext.packageManager.getLaunchIntentForPackage(ShizukuTaskEngine.SHIZUKU_PACKAGE)
                if (launch != null) {
                    launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { appContext.startActivity(launch) }
                }
            }
            ShizukuStatus.NOT_INSTALLED -> {
                openWebUrl("Shizuku", "https://shizuku.rikka.app/")
            }
        }
    }

    fun openNotifications() {
        _uiState.update {
            it.copy(
                isNotificationsOpen = true,
                isWalkerOpen = false,
                isMenuOpen = false,
                isWidgetsOpen = false,
                isCalendarOpen = false,
                isDockEditorOpen = false,
                isSwitcherOpen = false,
                isWeatherOpen = false,
            )
        }
    }

    fun openNotificationAccessSettings() {
        closeOverlays()
        appRepository.openSystemSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    }

    fun openNotification(item: OmarchyNotification) {
        closeOverlays()
        OmarchyNotificationService.open(appContext, item)
    }

    fun dismissNotification(key: String) {
        OmarchyNotificationService.dismiss(key)
    }

    fun clearAllNotifications() {
        OmarchyNotificationService.clearAll()
        showToast("notifications cleared")
    }

    fun openMedia() {
        OmarchyNotificationService.refreshMedia()
        _uiState.update {
            it.copy(
                isMediaOpen = true,
                isWalkerOpen = false,
                isMenuOpen = false,
                isWidgetsOpen = false,
                isCalendarOpen = false,
                isDockEditorOpen = false,
                isSwitcherOpen = false,
                isWeatherOpen = false,
                isNotificationsOpen = false,
                isThemeCreatorOpen = false,
                isCommunityThemesOpen = false,
                isFocusSearchOpen = false,
            )
        }
    }

    fun selectMediaSession(key: String) = OmarchyNotificationService.selectMediaSession(key)
    fun mediaPlayPause(key: String? = null) = OmarchyNotificationService.mediaPlayPause(key)
    fun mediaNext(key: String? = null) = OmarchyNotificationService.mediaNext(key)
    fun mediaPrev(key: String? = null) = OmarchyNotificationService.mediaPrev(key)
    fun mediaSeekTo(key: String? = null, positionMs: Long) = OmarchyNotificationService.mediaSeekTo(positionMs, key)
    fun openMediaSourceApp(key: String? = null) = OmarchyNotificationService.openMediaApp(appContext, key)

    fun openThemeCreator() {
        _uiState.update {
            it.copy(
                isThemeCreatorOpen = true,
                isWalkerOpen = false,
                isMenuOpen = false,
                isWidgetsOpen = false,
                isCalendarOpen = false,
                isDockEditorOpen = false,
                isSwitcherOpen = false,
                isWeatherOpen = false,
                isNotificationsOpen = false,
            )
        }
    }

    fun saveCustomTheme(config: CustomThemeConfig, imageUris: List<Uri>) {
        viewModelScope.launch {
            if (imageUris.isNotEmpty()) {
                saveCustomWallpaperUris(appContext, config.slug, imageUris)
            }
            preferencesStore.saveCustomTheme(config)
            closeOverlays()
            showToast("theme -> ${config.displayName}")
        }
    }

    fun deleteCustomTheme(slug: String) {
        viewModelScope.launch {
            deleteCustomThemeFiles(appContext, slug)
            preferencesStore.removeCustomTheme(slug)
            showToast("custom theme removed")
        }
    }

    fun openCommunityThemes() {
        _uiState.update {
            it.copy(
                isCommunityThemesOpen = true,
                isThemeCreatorOpen = false,
                isWalkerOpen = false,
                isMenuOpen = false,
                isWidgetsOpen = false,
                isCalendarOpen = false,
                isDockEditorOpen = false,
                isSwitcherOpen = false,
                isWeatherOpen = false,
                isNotificationsOpen = false,
            )
        }
        if (_uiState.value.communityThemes.isEmpty()) {
            refreshCommunityThemes(forceRefresh = false)
        }
    }

    fun refreshCommunityThemes(forceRefresh: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCommunityThemes = true) }
            val list = CommunityThemeRepository.fetchCatalog(forceRefresh = forceRefresh)
            _uiState.update {
                it.copy(
                    communityThemes = list,
                    isLoadingCommunityThemes = false,
                )
            }
        }
    }

    fun installCommunityTheme(entry: CommunityThemeEntry) {
        val alreadyInstalled = _uiState.value.themes.any { it.slug == entry.slug }
        if (alreadyInstalled) {
            setTheme(entry.slug)
            closeOverlays()
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(installingThemeSlug = entry.slug) }
            val installed = CommunityThemeRepository.installTheme(appContext, entry)
            _uiState.update { it.copy(installingThemeSlug = null) }
            if (installed != null) {
                preferencesStore.saveCustomTheme(installed)
                closeOverlays()
                showToast("installed -> ${entry.name}")
            } else {
                showToast("install failed (check internet)")
            }
        }
    }

    fun openWebUrl(title: String, url: String) {
        closeOverlays()
        OmarchyWebActivity.launch(
            context = appContext,
            url = url,
            title = title,
            themeSlug = _uiState.value.activePalette.slug,
        )
    }

    fun uninstallApp(packageName: String) {
        closeOverlays()
        appRepository.uninstallApp(packageName)
    }

    fun toggleHideApp(packageName: String) {
        val wasHidden = packageName in _uiState.value.preferences.hiddenPackages
        viewModelScope.launch {
            preferencesStore.toggleHidden(packageName)
            showToast(if (wasHidden) "app restored" else "app hidden")
        }
    }

    fun openFocusSearch() {
        _uiState.update {
            it.copy(
                isFocusSearchOpen = true,
                isWalkerOpen = false,
                isMenuOpen = false,
                isWidgetsOpen = false,
                isCalendarOpen = false,
                isDockEditorOpen = false,
                isSwitcherOpen = false,
                isWeatherOpen = false,
                isNotificationsOpen = false,
                isThemeCreatorOpen = false,
                isCommunityThemesOpen = false,
            )
        }
    }

    fun submitFocusSearch(query: String, engine: com.omarchy.launcher.ui.search.FocusSearchEngine) {
        closeOverlays()
        appRepository.openBraveFocusSearch(query, engine)
    }

    fun closeOverlays() {
        _uiState.update {
            it.copy(
                isWalkerOpen = false,
                splitTargetWorkspace = null,
                isMenuOpen = false,
                isWidgetsOpen = false,
                isCalendarOpen = false,
                isDockEditorOpen = false,
                isSwitcherOpen = false,
                isWeatherOpen = false,
                isNotificationsOpen = false,
                isThemeCreatorOpen = false,
                isCommunityThemesOpen = false,
                isFocusSearchOpen = false,
                isMediaOpen = false,
                weatherSearchResults = emptyList(),
                searchQuery = "",
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { state ->
            state.copy(
                searchQuery = query,
                walkerResults = CommandEngine.search(
                    rawQuery = query,
                    apps = state.apps,
                    webApps = state.preferences.webApps,
                    hiddenPackages = state.preferences.hiddenPackages,
                    themes = state.themes,
                ),
            )
        }
    }

    fun setTheme(slug: String) {
        viewModelScope.launch {
            preferencesStore.setTheme(slug)
            showToast("theme -> $slug")
        }
    }

    fun nextBackground() {
        viewModelScope.launch {
            preferencesStore.nextBackground()
            showToast("background -> next")
        }
    }

    fun cycleWallpaperFitMode() {
        viewModelScope.launch {
            val next = preferencesStore.cycleWallpaperFitMode()
            showToast("wallpaper -> ${next.label}")
        }
    }

    /**
     * Pulls down Android's Notification Shade effortlessly from a home-screen swipe-down gesture.
     * Uses OmarchyGestureService (Accessibility) first, with a StatusBarManager reflection fallback.
     */
    fun expandNotificationShade() {
        if (OmarchyGestureService.openNotifications()) return
        val reflected = runCatching {
            val service = appContext.getSystemService("statusbar") ?: return@runCatching false
            val statusBarManager = Class.forName("android.app.StatusBarManager")
            val expand = statusBarManager.getMethod("expandNotificationsPanel")
            expand.invoke(service)
            true
        }.getOrDefault(false)

        if (!reflected) {
            showToast("enable Omarchy Edge Gestures for shade swipe")
        }
    }

    fun toggleSystemNavBar() {
        viewModelScope.launch {
            val next = !_uiState.value.preferences.showSystemNavBar
            preferencesStore.setShowSystemNavBar(next)
            showToast(if (next) "nav bar -> visible" else "nav bar -> hidden")
        }
    }

    fun togglePin(packageName: String) {
        val currentEffective = _uiState.value.effectiveDockApps.map { it.packageName }
        viewModelScope.launch {
            preferencesStore.toggleDockApp(packageName, currentEffective)
            showToast("updated dock apps")
        }
    }

    fun removeFromDock(packageName: String) {
        val currentEffective = _uiState.value.effectiveDockApps.map { it.packageName }
        viewModelScope.launch {
            preferencesStore.removeDockApp(packageName, currentEffective)
            showToast("removed from dock")
        }
    }

    fun moveDockApp(packageName: String, delta: Int) {
        val currentEffective = _uiState.value.effectiveDockApps.map { it.packageName }
        viewModelScope.launch {
            preferencesStore.moveDockApp(packageName, delta, currentEffective)
        }
    }

    fun updateScratchpad(text: String) {
        _uiState.update { it.copy(preferences = it.preferences.copy(scratchpadNote = text)) }
        viewModelScope.launch {
            preferencesStore.setScratchpadNote(text)
        }
    }

    fun launchApp(app: AppInfo) {
        closeOverlays()
        viewModelScope.launch { preferencesStore.recordAppLaunch(app.packageName) }
        com.omarchy.launcher.compositor.HyprlandCompositorManager.ensureBound()
        if (com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(app.packageName)) {
            // Open directly inside our live hardware-accelerated Hyprland VirtualDisplay tile!
            WorkspaceSessionManager.onAppOpened(appContext, app.packageName, app.label, explicitLaunch = true)
            val wsNum = WorkspaceSessionManager.openWorkspaces.value
                .find { it.packageName == app.packageName }?.number ?: 2
            _uiState.update { it.copy(dynamicWorkspaces = WorkspaceSessionManager.openWorkspaces.value, activeWorkspace = wsNum) }
            OmarchyGestureService.updateHomePage(wsNum)
            return
        }
        if (appRepository.launchApp(app)) {
            WorkspaceSessionManager.onAppOpened(appContext, app.packageName, app.label, explicitLaunch = true)
            OmarchyGestureService.notifyAppLaunched()
        }
    }

    /** Opens an app directly in Xiaomi HyperOS's native Floating Window / Pop-Up (`Super+V`). */
    fun launchAppFloating(app: AppInfo) {
        closeOverlays()
        if (appRepository.launchAppFloating(app)) {
            showToast("Floating · ${app.label}")
        } else {
            launchApp(app)
        }
    }

    fun openAppInfo(packageName: String) {
        closeOverlays()
        appRepository.openAppInfo(packageName)
    }

    fun openAccessibilitySettings() {
        closeOverlays()
        appRepository.openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }

    fun openDefaultHomeSettings() {
        closeOverlays()
        appRepository.openSystemSettings(Settings.ACTION_HOME_SETTINGS)
    }

    fun openWifiSettings() {
        closeOverlays()
        appRepository.openSystemSettings(Settings.ACTION_WIFI_SETTINGS)
    }

    fun openBluetoothSettings() {
        closeOverlays()
        appRepository.openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
    }

    fun openDisplaySettings() {
        closeOverlays()
        appRepository.openSystemSettings(Settings.ACTION_DISPLAY_SETTINGS)
    }

    fun openSoundSettings() {
        closeOverlays()
        appRepository.openSystemSettings(Settings.ACTION_SOUND_SETTINGS)
    }

    fun openBatterySettings() {
        closeOverlays()
        appRepository.openSystemSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS)
    }

    fun openAlarms() {
        closeOverlays()
        appRepository.openSystemSettings(AlarmClock.ACTION_SHOW_ALARMS)
    }

    fun openTimers() {
        closeOverlays()
        appRepository.openSystemSettings(AlarmClock.ACTION_SHOW_TIMERS)
    }

    fun openAndroidSettings() {
        closeOverlays()
        appRepository.openSystemSettings(Settings.ACTION_SETTINGS)
    }

    fun addReminder(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val item = ReminderItem(
                id = System.currentTimeMillis().toString(),
                text = clean,
                createdAtLabel = timeFormat.format(Date()),
            )
            preferencesStore.addReminder(item)
            showToast("reminder saved")
        }
    }

    fun removeReminder(id: String) {
        viewModelScope.launch {
            preferencesStore.removeReminder(id)
        }
    }

    fun executeWalkerResult(result: WalkerResult) {
        when (result) {
            is WalkerResult.AppMatch -> launchApp(result.app)
            is WalkerResult.WebAppMatch -> launchWebApp(result.webApp)
            is WalkerResult.WebSearchResult -> {
                if (result.query.isNotBlank() && !result.query.startsWith("Type to")) {
                    closeOverlays()
                    appRepository.openWebSearch(result.query)
                }
            }
            is WalkerResult.CalcResult -> {
                showToast("= ${result.value}")
            }
            is WalkerResult.CommandMatch -> {
                val cmd = result.commandText
                when {
                    cmd == "windows" -> openSwitcher()
                    cmd == "bg" -> {
                        closeOverlays()
                        nextBackground()
                    }
                    cmd == "nav" -> {
                        closeOverlays()
                        toggleSystemNavBar()
                    }
                    cmd == "menu" -> openMenu()
                    cmd == "gestures" -> openAccessibilitySettings()
                    cmd == "default" -> openDefaultHomeSettings()
                    cmd == "wifi" -> openWifiSettings()
                    cmd == "bt" -> openBluetoothSettings()
                    cmd == "settings" -> openAndroidSettings()
                    cmd.startsWith("theme:") -> {
                        val slug = cmd.removePrefix("theme:")
                        closeOverlays()
                        setTheme(slug)
                    }
                    cmd.startsWith("remind:") -> {
                        val note = cmd.removePrefix("remind:").trim()
                        if (note.isNotEmpty()) {
                            closeOverlays()
                            addReminder(note)
                        }
                    }
                }
            }
        }
    }

    private fun showToast(message: String) {
        _uiState.update { it.copy(statusToast = message) }
        viewModelScope.launch {
            delay(2_200L)
            _uiState.update { if (it.statusToast == message) it.copy(statusToast = null) else it }
        }
    }
}
