package com.omarchy.launcher.ui.menu

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omarchy.launcher.data.AppInfo
import com.omarchy.launcher.data.CommandEngine
import com.omarchy.launcher.data.WebAppItem
import com.omarchy.launcher.data.rememberWebAppIcon
import com.omarchy.launcher.theme.LocalOmarchyColors
import com.omarchy.launcher.ui.LauncherUiState

private enum class MenuSection(val title: String) {
    ROOT("Omarchy Menu"),
    WEB_APPS("Web Apps"),
    TRIGGER("Trigger"),
    STYLE("Style"),
    THEMES("Style / Theme"),
    REMOVE("Remove"),
    GESTURES("Gestures"),
    REMINDERS("Reminders"),
    SETUP("Setup"),
    ABOUT("About"),
}

private enum class RemoveTab(val label: String) {
    APPS("Apps"),
    WEB_APPS("Web Apps"),
    THEMES("Themes"),
    FEEDS("Feeds"),
    REMINDERS("Reminders"),
}

/**
 * Full-featured, sleek hierarchical Omarchy Menu (mobile counterpart to Omarchy Quattro's menu):
 * Apps, Trigger, Style (Themes/BG/Dock/Nav), Gestures, Feeds, Widgets, Reminders, Setup, About.
 */
@Composable
fun OmarchyMenu(
    state: LauncherUiState,
    onOpenWalker: (String) -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onSelectTheme: (String) -> Unit,
    onNextBackground: () -> Unit,
    onSyncLockWallpaper: () -> Unit,
    onCycleWallpaperFit: () -> Unit,
    onLaunchWebApp: (WebAppItem) -> Unit,
    onAddWebApp: (String, String) -> Unit,
    onRemoveWebApp: (String) -> Unit,
    onOpenDockEditor: () -> Unit,
    onToggleAppBorder: () -> Unit,
    onToggleWaybarTransparent: () -> Unit = {},
    onOpenThemeCreator: () -> Unit = {},
    onOpenCommunityThemes: () -> Unit = {},
    onDeleteCustomTheme: (String) -> Unit = {},
    onUninstallApp: (String) -> Unit = {},
    onToggleHideApp: (String) -> Unit = {},
    onRemoveFeedSource: (String) -> Unit = {},
    onShizukuAction: () -> Unit = {},
    onOpenWidgets: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenWeather: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSwitcher: () -> Unit,
    onOpenFeeds: () -> Unit,
    onPullNotificationShade: () -> Unit,
    onToggleNavBar: () -> Unit,
    onRemoveReminder: (String) -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenDefaultHome: () -> Unit,
    onOpenSetupWizard: () -> Unit = {},
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onOpenSoundSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSystemSettingsAction: (String) -> Unit = {},
    onRefreshApps: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    var section by remember(state.menuInitialSection) {
        mutableStateOf(
            runCatching { MenuSection.valueOf(state.menuInitialSection) }.getOrDefault(MenuSection.ROOT),
        )
    }
    var filter by remember { mutableStateOf("") }

    // Quattro-style Universal Fuzzy Search Index: searches EVERY menu action, theme, web app, and installed app!
    val universalMatches = remember(filter, state.themes, state.apps, state.preferences.webApps, state.isGestureServiceActive, state.preferences.appWindowBorderEnabled, state.preferences.showSystemNavBar) {
        val q = filter.trim()
        if (q.isEmpty()) {
            emptyList()
        } else {
            val allItems = buildList {
                // 1. All Omarchy Menu Actions across every submenu
                add(SearchableMenuItem(Icons.Rounded.Image, "Next Background", "Style › bg next", "wallpaper background bg next cycle", c.cyan) { onNextBackground(); onDismiss() })
                add(SearchableMenuItem(Icons.Rounded.Image, "Sync to Lock Screen", "Style › Wallpaper", "lock screen wallpaper sync apply", c.green) { onSyncLockWallpaper(); onDismiss() })
                add(SearchableMenuItem(Icons.Rounded.Apps, "Customize Dock", "Style › Dock", "dock pin add remove reorder bottom bar", c.accent) { onOpenDockEditor() })
                add(SearchableMenuItem(Icons.Rounded.Tune, "Wallpaper Mode", "Style › ${state.preferences.wallpaperFitMode.label}", "wallpaper blur ambient full screen", c.foreground) { onCycleWallpaperFit(); onDismiss() })
                add(SearchableMenuItem(Icons.Rounded.Visibility, "Toggle System Nav Bar", "Style › Nav Bar", "nav bar buttons hide show hyperos", c.accent) { onToggleNavBar(); onDismiss() })
                add(SearchableMenuItem(Icons.Rounded.Gesture, "Omarchy Edge Gestures", "Gestures › Accessibility", "gestures edge swipe accessibility hyperos", c.green) { onOpenAccessibility() })
                add(SearchableMenuItem(Icons.Rounded.Palette, "Hyprland App Window Border", "Gestures › Border", "hyprland border gaps window frame", c.accent) { onToggleAppBorder(); onDismiss() })
                add(SearchableMenuItem(Icons.Rounded.Layers, "Window Switcher", "Trigger › Super+Tab", "tabs windows recent apps switcher", c.accent) { onOpenSwitcher() })
                add(SearchableMenuItem(Icons.Rounded.Notifications, "Notification Shade", "Trigger › Pull Down", "notifications status bar shade dropdown", c.accent) { onDismiss(); onPullNotificationShade() })
                add(SearchableMenuItem(Icons.Rounded.Notifications, "Omarchy Notifications", "Notifications › ${state.notifications.size}", "notifications unread alerts inbox messages", c.accent) { onOpenNotifications() })
                add(SearchableMenuItem(Icons.Rounded.WbSunny, "World Weather", "Weather › ${state.activeCityWeather?.city?.name ?: "Cities"}", "weather temperature forecast city world clock", c.yellow) { onOpenWeather() })
                add(SearchableMenuItem(Icons.Rounded.CalendarMonth, "Clock & Calendar", "Trigger › Quattro", "clock calendar date week year", c.accent) { onOpenCalendar() })
                add(SearchableMenuItem(Icons.Rounded.Widgets, "Widgets Drawer", "Widgets › btop / notes", "widgets btop ram battery scratchpad notes", c.accent) { onOpenWidgets() })
                add(SearchableMenuItem(Icons.Rounded.Calculate, "Calculator", "Trigger › = expr", "calc math calculator", c.green) { onOpenWalker("=") })
                add(SearchableMenuItem(Icons.Rounded.Public, "Web Search", "Trigger › ? query", "web search internet google duckduckgo", c.cyan) { onOpenWalker("?") })
                add(SearchableMenuItem(Icons.Rounded.RssFeed, "Feeds / News", "Workspace N", "feeds news rss links articles", c.accent) { onOpenFeeds() })
                add(SearchableMenuItem(Icons.Rounded.Tune, "Waybar Background", if (state.preferences.waybarTransparent) "Style › Transparent" else "Style › Solid", "waybar bar transparent background clear color topbar", c.accent) { onToggleWaybarTransparent(); onDismiss() })
                add(SearchableMenuItem(Icons.Rounded.Palette, "Create Custom Theme", "Style › Theme Studio", "create custom theme own wallpaper background photo color maker studio", c.accent) { onOpenThemeCreator() })
                add(SearchableMenuItem(Icons.Rounded.Public, "Explore omarchy.org/themes", "Style › Community Themes", "explore community themes omarchy.org download install browse store", c.cyan) { onOpenCommunityThemes() })
                add(SearchableMenuItem(Icons.Rounded.DeleteOutline, "Remove", "Uninstall Apps / Web Apps / Themes / Feeds", "remove delete uninstall hide clean apps themes webapps feeds reminders", c.red) { section = MenuSection.REMOVE; filter = "" })
                add(SearchableMenuItem(Icons.Rounded.NotificationsNone, "New Reminder", "Reminders › >remind", "remind reminder todo note", c.accent) { onOpenWalker(">remind ") })
                add(SearchableMenuItem(Icons.Rounded.Home, "Default Home App", "Setup › Launcher", "default home launcher set", c.cyan) { onOpenDefaultHome() })
                add(SearchableMenuItem(Icons.Rounded.Tune, "Quick Setup Wizard", "Setup › Plug & Play", "quick setup wizard permissions default home gestures notifications", c.accent) { onOpenSetupWizard() })
                add(SearchableMenuItem(Icons.Rounded.Bolt, "Shizuku Task Engine", "Setup › ${state.shizukuStatus.label}", "shizuku recents removeTask close apps ram silent", if (state.shizukuStatus == com.omarchy.launcher.data.ShizukuStatus.READY) c.green else c.yellow) { onShizukuAction() })
                add(SearchableMenuItem(Icons.Rounded.Wifi, "Wi-Fi", "Setup › Network", "wifi internet network wireless", c.blue) { onOpenWifi() })
                add(SearchableMenuItem(Icons.Rounded.Bluetooth, "Bluetooth", "Setup › Devices", "bluetooth bt headphones audio", c.magenta) { onOpenBluetooth() })
                add(SearchableMenuItem(Icons.Rounded.Brightness6, "Display & Brightness", "Setup › Screen", "display brightness screen dark mode font", c.yellow) { onOpenDisplaySettings() })
                add(SearchableMenuItem(Icons.Rounded.VolumeUp, "Sound & Vibration", "Setup › Audio", "sound volume audio ringtone vibration", c.green) { onOpenSoundSettings() })
                add(SearchableMenuItem(Icons.Rounded.BatteryStd, "Battery", "Setup › Power", "battery power saver health drain", c.green) { onOpenBatterySettings() })
                add(SearchableMenuItem(Icons.Rounded.Refresh, "Reload Packages", "Setup › Sync", "reload refresh apps packages", c.cyan) { onRefreshApps(); onDismiss() })
                add(SearchableMenuItem(Icons.Rounded.Settings, "Android Settings", "Setup › System", "settings android system", c.foreground) { onOpenSettings() })

                // 1b. Deep Android System Settings Shortcuts (1-tap jump to any system settings screen!)
                add(SearchableMenuItem(Icons.Rounded.Settings, "Mobile Network & SIM", "Settings › Network", "mobile data cellular sim 5g 4g lte roaming carrier apn", c.blue) { onOpenSystemSettingsAction(Settings.ACTION_DATA_ROAMING_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Settings, "Airplane Mode & Wireless", "Settings › Network", "airplane mode flight wireless hotspot tethering", c.blue) { onOpenSystemSettingsAction(Settings.ACTION_AIRPLANE_MODE_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Settings, "VPN", "Settings › Network", "vpn tunnel wireguard tailscale proxy", c.blue) { onOpenSystemSettingsAction(Settings.ACTION_VPN_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Settings, "NFC & Contactless", "Settings › Connected Devices", "nfc tap pay contactless wallet", c.cyan) { onOpenSystemSettingsAction(Settings.ACTION_NFC_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Settings, "Cast / Wireless Display", "Settings › Connected Devices", "cast screen mirror chromecast miracast tv display", c.cyan) { onOpenSystemSettingsAction(Settings.ACTION_CAST_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Settings, "Night Light / Reading Mode", "Settings › Display", "night light blue light eye comfort warm screen", c.yellow) { onOpenSystemSettingsAction(Settings.ACTION_NIGHT_DISPLAY_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Settings, "Do Not Disturb", "Settings › Sound", "dnd do not disturb silent mute focus mode", c.magenta) { onOpenSystemSettingsAction(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Settings, "Storage & Space", "Settings › System", "storage disk space memory clean files cache", c.green) { onOpenSystemSettingsAction(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Apps, "Manage All Apps", "Settings › Apps", "manage apps installed permissions force stop cache clear", c.accent) { onOpenSystemSettingsAction(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.BatteryStd, "Battery Optimization", "Settings › Battery", "battery optimization background unrestricted power saver", c.green) { onOpenSystemSettingsAction(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Settings, "Location / GPS", "Settings › Privacy", "location gps maps tracking", c.red) { onOpenSystemSettingsAction(Settings.ACTION_LOCATION_SOURCE_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Settings, "Security & Lock Screen", "Settings › Security", "security lock screen pin password pattern screen lock", c.red) { onOpenSystemSettingsAction(Settings.ACTION_SECURITY_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Settings, "Privacy Dashboard", "Settings › Privacy", "privacy permissions camera mic clipboard", c.red) { onOpenSystemSettingsAction(Settings.ACTION_PRIVACY_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Settings, "Fingerprint & Biometrics", "Settings › Security", "fingerprint face unlock biometric enroll", c.accent) { onOpenSystemSettingsAction(Settings.ACTION_BIOMETRIC_ENROLL) })
                add(SearchableMenuItem(Icons.Rounded.Settings, "Date & Time", "Settings › System", "date time timezone clock 24 hour", c.foreground) { onOpenSystemSettingsAction(Settings.ACTION_DATE_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Settings, "Languages & Region", "Settings › System", "language locale region keyboard translate", c.foreground) { onOpenSystemSettingsAction(Settings.ACTION_LOCALE_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Settings, "Keyboard & Input Method", "Settings › System", "keyboard gboard input method typing spell", c.foreground) { onOpenSystemSettingsAction(Settings.ACTION_INPUT_METHOD_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Notifications, "Notification Access", "Settings › Notifications", "notification access listener permissions", c.accent) { onOpenSystemSettingsAction(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Bolt, "Developer Options", "Settings › System", "developer options usb debugging wireless adb shizuku animation scale", c.yellow) { onOpenSystemSettingsAction(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Info, "About Phone", "Settings › System", "about phone device info model android version hyperos imei", c.cyan) { onOpenSystemSettingsAction(Settings.ACTION_DEVICE_INFO_SETTINGS) })
                add(SearchableMenuItem(Icons.Rounded.Settings, "Accounts & Sync", "Settings › Accounts", "accounts google sync email backup", c.blue) { onOpenSystemSettingsAction(Settings.ACTION_SYNC_SETTINGS) })

                // 2. All 11 Omarchy Themes directly searchable!
                state.themes.forEach { palette ->
                    add(
                        SearchableMenuItem(
                            icon = Icons.Rounded.Palette,
                            label = palette.displayName,
                            breadcrumb = "Style › Theme",
                            keywords = "theme color palette ${palette.slug} ${if (palette.isDark) "dark" else "light"}",
                            tint = palette.accent,
                            onClick = { onSelectTheme(palette.slug); onDismiss() },
                        ),
                    )
                }

                // 3. All Web Apps directly searchable!
                state.preferences.webApps.forEach { wa ->
                    add(
                        SearchableMenuItem(
                            icon = Icons.Rounded.Public,
                            label = wa.name,
                            breadcrumb = "Web App › ${wa.url.removePrefix("https://")}",
                            keywords = "web app site ${wa.url}",
                            tint = c.cyan,
                            onClick = { onLaunchWebApp(wa) },
                        ),
                    )
                }

                // 4. All Installed Android Apps directly searchable!
                state.apps.filterNot { it.packageName in state.preferences.hiddenPackages }.forEach { app ->
                    add(
                        SearchableMenuItem(
                            icon = Icons.Rounded.Apps,
                            label = app.label,
                            breadcrumb = "Apps",
                            keywords = "app ${app.packageName}",
                            tint = c.brightForeground,
                            onClick = { onLaunchApp(app) },
                        ),
                    )
                }
            }

            allItems.mapNotNull { item ->
                val labelScore = CommandEngine.fuzzyScore(q, item.label)
                val keywordScore = CommandEngine.fuzzyScore(q, "${item.breadcrumb} ${item.keywords}") / 2
                val best = maxOf(labelScore, keywordScore)
                if (best > 0) item to best else null
            }.sortedByDescending { it.second }.map { it.first }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 22.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .background(c.background.copy(alpha = 0.95f))
                .border(1.5.dp, c.accent.copy(alpha = 0.9f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .padding(vertical = 8.dp),
        ) {
            // Search / Section Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (section != MenuSection.ROOT) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = c.accent,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable {
                                section = when (section) {
                                    MenuSection.THEMES -> MenuSection.STYLE
                                    else -> MenuSection.ROOT
                                }
                                filter = ""
                            },
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    if (filter.isEmpty()) {
                        Text(
                            text = if (section == MenuSection.ROOT) "Search..." else section.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.foreground.copy(alpha = 0.5f),
                            maxLines = 1,
                        )
                    }
                    BasicTextField(
                        value = filter,
                        onValueChange = { filter = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.brightForeground),
                        cursorBrush = SolidColor(c.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = { universalMatches.firstOrNull()?.onClick?.invoke() },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = c.foreground.copy(alpha = 0.55f),
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onDismiss),
                )
            }

            HorizontalDivider(thickness = 1.dp, color = c.foreground.copy(alpha = 0.12f))

            if (filter.isNotBlank()) {
                // Quattro Universal Fuzzy Search Results across EVERYTHING!
                if (universalMatches.isEmpty()) {
                    Text(
                        text = "No matches for \"$filter\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.foreground.copy(alpha = 0.55f),
                        modifier = Modifier.padding(16.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.padding(vertical = 4.dp)) {
                        items(universalMatches.size) { idx ->
                            val item = universalMatches[idx]
                            val highlight = idx == 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (highlight) c.foreground.copy(alpha = 0.10f) else Color.Transparent)
                                    .clickable(onClick = item.onClick)
                                    .padding(horizontal = 16.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = item.tint,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                        color = c.brightForeground,
                                    )
                                    Text(
                                        text = item.breadcrumb,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.foreground.copy(alpha = 0.55f),
                                    )
                                }
                            }
                        }
                    }
                }
            } else AnimatedContent(
                targetState = section,
                label = "omarchy-menu-section",
            ) { current ->
                when (current) {
                    MenuSection.ROOT -> {
                        val launchRows = listOf(
                            MenuEntry(Icons.Rounded.Apps, "Apps", subtitle = "${state.apps.size}", hasSubmenu = true) {
                                onOpenWalker("")
                            },
                            MenuEntry(Icons.Rounded.Public, "Web Apps", subtitle = "${state.preferences.webApps.size}", accentColor = c.cyan, hasSubmenu = true) {
                                section = MenuSection.WEB_APPS
                                filter = ""
                            },
                            MenuEntry(Icons.Rounded.Layers, "Workspaces", subtitle = "${state.dynamicWorkspaces.size} open", accentColor = c.accent, hasSubmenu = true) {
                                onOpenSwitcher()
                            },
                        )
                        val workspaceRows = listOf(
                            MenuEntry(Icons.Rounded.Palette, "Style", subtitle = state.activePalette.displayName, hasSubmenu = true) {
                                section = MenuSection.STYLE
                                filter = ""
                            },
                            MenuEntry(Icons.Rounded.Widgets, "Widgets", subtitle = "btop / notes", hasSubmenu = true) {
                                onOpenWidgets()
                            },
                            MenuEntry(Icons.Rounded.Notifications, "Notifications & Media", subtitle = "${state.notifications.size}", accentColor = c.accent, hasSubmenu = true) {
                                onOpenNotifications()
                            },
                            MenuEntry(Icons.Rounded.WbSunny, "Weather", subtitle = state.activeCityWeather?.let { "${it.city.name} ${it.tempC}°" } ?: "World", accentColor = c.yellow, hasSubmenu = true) {
                                onOpenWeather()
                            },
                            MenuEntry(Icons.Rounded.RssFeed, "Feeds", subtitle = "${state.preferences.feedSources.size} sites", hasSubmenu = true) {
                                onOpenFeeds()
                            },
                            MenuEntry(Icons.Rounded.NotificationsNone, "Reminders", subtitle = "${state.preferences.reminders.size}", hasSubmenu = true) {
                                section = MenuSection.REMINDERS
                                filter = ""
                            },
                            MenuEntry(Icons.Rounded.Bolt, "Quick Actions", subtitle = "calc / web", hasSubmenu = true) {
                                section = MenuSection.TRIGGER
                                filter = ""
                            },
                        )
                        val systemRows = listOf(
                            MenuEntry(Icons.Rounded.DeleteOutline, "Remove", subtitle = "Apps / Themes / Web", accentColor = c.red, hasSubmenu = true) {
                                section = MenuSection.REMOVE
                                filter = ""
                            },
                            MenuEntry(
                                Icons.Rounded.Gesture,
                                "Gestures",
                                subtitle = if (state.isGestureServiceActive) "Active" else "Setup",
                                accentColor = if (state.isGestureServiceActive) c.green else c.yellow,
                                hasSubmenu = true,
                            ) {
                                section = MenuSection.GESTURES
                                filter = ""
                            },
                            MenuEntry(Icons.Rounded.Tune, "Setup", subtitle = state.shizukuStatus.label, hasSubmenu = true) {
                                section = MenuSection.SETUP
                                filter = ""
                            },
                            MenuEntry(Icons.Rounded.Info, "About", subtitle = "v${com.omarchy.launcher.BuildConfig.VERSION_NAME}", hasSubmenu = true) {
                                section = MenuSection.ABOUT
                                filter = ""
                            },
                        )

                        LazyColumn(modifier = Modifier.padding(vertical = 4.dp)) {
                            item { MenuGroupHeader("LAUNCH") }
                            items(launchRows) { row -> SleekMenuRow(entry = row) }
                            item {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = c.foreground.copy(alpha = 0.12f),
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                                MenuGroupHeader("WORKSPACE & STYLE")
                            }
                            items(workspaceRows) { row -> SleekMenuRow(entry = row) }
                            item {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = c.foreground.copy(alpha = 0.12f),
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                                MenuGroupHeader("SYSTEM")
                            }
                            items(systemRows) { row -> SleekMenuRow(entry = row) }
                        }
                    }

                    MenuSection.WEB_APPS -> {
                        var newName by remember { mutableStateOf("") }
                        var newUrl by remember { mutableStateOf("") }
                        LazyColumn(modifier = Modifier.padding(vertical = 6.dp)) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "ADD MOBILE WEB APP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.cyan,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(c.darkerBackground.copy(alpha = 0.8f))
                                            .border(1.dp, c.foreground.copy(alpha = 0.16f))
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                    ) {
                                        if (newName.isEmpty()) {
                                            Text("Name (e.g. X, ChatGPT, Docs)", style = MaterialTheme.typography.bodyMedium, color = c.foreground.copy(alpha = 0.45f))
                                        }
                                        BasicTextField(
                                            value = newName,
                                            onValueChange = { newName = it },
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.brightForeground),
                                            cursorBrush = SolidColor(c.accent),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .background(c.darkerBackground.copy(alpha = 0.8f))
                                                .border(1.dp, c.foreground.copy(alpha = 0.16f))
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                        ) {
                                            if (newUrl.isEmpty()) {
                                                Text("URL (e.g. x.com)", style = MaterialTheme.typography.bodyMedium, color = c.foreground.copy(alpha = 0.45f))
                                            }
                                            BasicTextField(
                                                value = newUrl,
                                                onValueChange = { newUrl = it },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.brightForeground),
                                                cursorBrush = SolidColor(c.accent),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .background(c.accent.copy(alpha = 0.2f))
                                                .border(1.dp, c.accent)
                                                .clickable {
                                                    if (newName.isNotBlank() && newUrl.isNotBlank()) {
                                                        onAddWebApp(newName, newUrl)
                                                        newName = ""
                                                        newUrl = ""
                                                    }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                        ) {
                                            Text("ADD", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = c.accent)
                                        }
                                    }
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.14f))
                            }
                            items(state.preferences.webApps, key = { it.id }) { wa ->
                                val siteIcon = rememberWebAppIcon(wa)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onLaunchWebApp(wa) }
                                        .padding(horizontal = 16.dp, vertical = 11.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        if (siteIcon != null) {
                                            Image(
                                                bitmap = siteIcon,
                                                contentDescription = wa.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(RoundedCornerShape(6.dp)),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Public,
                                                contentDescription = null,
                                                tint = c.cyan,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        Column {
                                            Text(wa.name, style = MaterialTheme.typography.bodyLarge, color = c.brightForeground)
                                            Text(wa.url.removePrefix("https://"), style = MaterialTheme.typography.labelSmall, color = c.foreground.copy(alpha = 0.55f))
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete",
                                        tint = c.red.copy(alpha = 0.8f),
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { onRemoveWebApp(wa.id) },
                                    )
                                }
                            }
                        }
                    }

                    MenuSection.TRIGGER -> {
                        LazyColumn(modifier = Modifier.padding(vertical = 4.dp)) {
                            item {
                                SleekMenuRow(MenuEntry(Icons.Rounded.Layers, "Window Switcher", subtitle = "Super+Tab", accentColor = c.accent) {
                                    onOpenSwitcher()
                                })
                            }
                            item {
                                SleekMenuRow(MenuEntry(Icons.Rounded.Image, "Next Background", subtitle = "bg next", accentColor = c.cyan) {
                                    onNextBackground()
                                    onDismiss()
                                })
                            }
                            item {
                                SleekMenuRow(MenuEntry(Icons.Rounded.Notifications, "Notification Shade", subtitle = "Pull down", accentColor = c.accent) {
                                    onDismiss()
                                    onPullNotificationShade()
                                })
                            }
                            item {
                                SleekMenuRow(MenuEntry(Icons.Rounded.CalendarMonth, "Clock & Calendar", subtitle = "Quattro") {
                                    onOpenCalendar()
                                })
                            }
                            item {
                                SleekMenuRow(MenuEntry(Icons.Rounded.Widgets, "Widgets Drawer", subtitle = "btop / notes") {
                                    onOpenWidgets()
                                })
                            }
                            item {
                                SleekMenuRow(MenuEntry(Icons.Rounded.Calculate, "Calculator", subtitle = "= expr", accentColor = c.green) {
                                    onOpenWalker("=")
                                })
                            }
                            item {
                                SleekMenuRow(MenuEntry(Icons.Rounded.Public, "Web Search", subtitle = "? query", accentColor = c.cyan) {
                                    onOpenWalker("?")
                                })
                            }
                        }
                    }

                    MenuSection.STYLE -> {
                        LazyColumn(modifier = Modifier.padding(vertical = 4.dp)) {
                            item {
                                SleekMenuRow(MenuEntry(Icons.Rounded.Palette, "Theme", subtitle = state.activePalette.displayName, hasSubmenu = true) {
                                    section = MenuSection.THEMES
                                    filter = ""
                                })
                            }
                            item {
                                SleekMenuRow(MenuEntry(Icons.Rounded.Image, "Next Background", subtitle = "bg next", accentColor = c.cyan) {
                                    onNextBackground()
                                })
                            }
                            item {
                                SleekMenuRow(MenuEntry(Icons.Rounded.Image, "Sync to Lock Screen", subtitle = "Apply", accentColor = c.green) {
                                    onSyncLockWallpaper()
                                    onDismiss()
                                })
                            }
                            item {
                                val ctx = androidx.compose.ui.platform.LocalContext.current
                                SleekMenuRow(MenuEntry(Icons.Rounded.Palette, "Keyboard Theme (Gboard)", subtitle = "Dynamic Color", accentColor = c.accent) {
                                    com.omarchy.launcher.theme.MonetThemeSync.syncPaletteToSystem(ctx, state.activePalette, force = true)
                                    com.omarchy.launcher.theme.MonetThemeSync.openGboardThemeSettings(ctx)
                                    onDismiss()
                                })
                            }
                            item {
                                SleekMenuRow(MenuEntry(Icons.Rounded.Apps, "Customize Dock", subtitle = "${state.effectiveDockApps.size} apps", accentColor = c.accent, hasSubmenu = true) {
                                    onOpenDockEditor()
                                })
                            }
                            item {
                                SleekMenuRow(MenuEntry(Icons.Rounded.Tune, "Wallpaper Mode", subtitle = state.preferences.wallpaperFitMode.label) {
                                    onCycleWallpaperFit()
                                })
                            }
                            item {
                                SleekMenuRow(
                                    MenuEntry(
                                        Icons.Rounded.Tune,
                                        "Waybar Background",
                                        subtitle = if (state.preferences.waybarTransparent) "Transparent" else "Solid",
                                        accentColor = if (state.preferences.waybarTransparent) c.accent else c.cyan,
                                    ) {
                                        onToggleWaybarTransparent()
                                    },
                                )
                            }
                            item {
                                SleekMenuRow(
                                    MenuEntry(
                                        if (state.preferences.showSystemNavBar) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                        "System Nav Bar",
                                        subtitle = if (state.preferences.showSystemNavBar) "Shown" else "Hidden",
                                        accentColor = if (state.preferences.showSystemNavBar) c.accent else c.foreground.copy(alpha = 0.6f),
                                    ) {
                                        onToggleNavBar()
                                    },
                                )
                            }
                        }
                    }

                    MenuSection.THEMES -> {
                        val filteredThemes = state.themes.filter {
                            filter.isBlank() ||
                                it.displayName.contains(filter, ignoreCase = true) ||
                                it.slug.contains(filter, ignoreCase = true)
                        }
                        LazyColumn(modifier = Modifier.padding(vertical = 4.dp)) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(c.accent.copy(alpha = 0.12f))
                                        .clickable { onOpenThemeCreator() }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Palette,
                                        contentDescription = null,
                                        tint = c.accent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "+ Create Custom Theme",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                        color = c.accent,
                                    )
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.14f))
                            }
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(c.cyan.copy(alpha = 0.10f))
                                        .clickable { onOpenCommunityThemes() }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = c.cyan,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Column {
                                            Text(
                                                text = "Explore omarchy.org/themes",
                                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                                color = c.cyan,
                                            )
                                            Text(
                                                text = "Browse, preview & install 200+ community themes",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.foreground.copy(alpha = 0.6f),
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = c.cyan,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.14f))
                            }
                            items(filteredThemes, key = { it.slug }) { palette ->
                                val active = palette.slug == state.activePalette.slug
                                val isCustom = palette.slug.startsWith("custom-")
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (active) c.foreground.copy(alpha = 0.10f) else Color.Transparent)
                                        .clickable { onSelectTheme(palette.slug) }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(palette.accent)
                                                .border(1.dp, palette.brightForeground.copy(alpha = 0.4f), CircleShape),
                                        )
                                        Text(
                                            text = palette.displayName,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                            ),
                                            color = if (active) c.brightForeground else c.foreground,
                                        )
                                        if (isCustom) {
                                            Text(
                                                text = "CUSTOM",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                                color = c.accent.copy(alpha = 0.85f),
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        listOf(palette.background, palette.green, palette.yellow, palette.red).forEach { sw ->
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(sw),
                                            )
                                        }
                                        if (active) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Active",
                                                tint = c.accent,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                        if (isCustom) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete custom theme",
                                                tint = c.red.copy(alpha = 0.85f),
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clickable { onDeleteCustomTheme(palette.slug) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MenuSection.REMOVE -> {
                        var activeTab by remember { mutableStateOf(RemoveTab.APPS) }
                        var removeQuery by remember { mutableStateOf("") }
                        val customThemes = remember(state.themes) {
                            state.themes.filter { it.slug.startsWith("custom-") }
                        }
                        val filteredApps = remember(state.apps, removeQuery) {
                            val q = removeQuery.trim()
                            if (q.isEmpty()) state.apps else state.apps.filter {
                                it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
                            }
                        }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                items(RemoveTab.entries) { tab ->
                                    val selected = tab == activeTab
                                    val count = when (tab) {
                                        RemoveTab.APPS -> state.apps.size
                                        RemoveTab.WEB_APPS -> state.preferences.webApps.size
                                        RemoveTab.THEMES -> customThemes.size
                                        RemoveTab.FEEDS -> state.preferences.feedSources.size
                                        RemoveTab.REMINDERS -> state.preferences.reminders.size
                                    }
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                if (selected) c.red.copy(alpha = 0.20f) else c.darkerBackground.copy(alpha = 0.7f),
                                                RoundedCornerShape(4.dp),
                                            )
                                            .border(
                                                1.dp,
                                                if (selected) c.red else c.foreground.copy(alpha = 0.16f),
                                                RoundedCornerShape(4.dp),
                                            )
                                            .clickable { activeTab = tab }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = "${tab.label} ($count)",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            ),
                                            color = if (selected) c.red else c.foreground.copy(alpha = 0.8f),
                                        )
                                    }
                                }
                            }
                            if (activeTab == RemoveTab.APPS) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                        .background(c.darkerBackground.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                                        .border(1.dp, c.foreground.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                ) {
                                    if (removeQuery.isEmpty()) {
                                        Text(
                                            text = "Filter apps to hide or uninstall...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.foreground.copy(alpha = 0.45f),
                                        )
                                    }
                                    BasicTextField(
                                        value = removeQuery,
                                        onValueChange = { removeQuery = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall.copy(color = c.brightForeground),
                                        cursorBrush = SolidColor(c.red),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.14f))

                            LazyColumn(modifier = Modifier.padding(vertical = 4.dp)) {
                                when (activeTab) {
                                    RemoveTab.APPS -> {
                                        items(filteredApps, key = { it.packageName }) { app ->
                                            val isHidden = app.packageName in state.preferences.hiddenPackages
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                    Text(
                                                        text = app.label,
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        color = if (isHidden) c.foreground.copy(alpha = 0.45f) else c.brightForeground,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = if (isHidden) "Hidden from Walker" else app.packageName,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isHidden) c.yellow.copy(alpha = 0.8f) else c.foreground.copy(alpha = 0.5f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .background(
                                                                if (isHidden) c.accent.copy(alpha = 0.16f) else c.darkerBackground.copy(alpha = 0.8f),
                                                                RoundedCornerShape(4.dp),
                                                            )
                                                            .border(
                                                                1.dp,
                                                                if (isHidden) c.accent else c.foreground.copy(alpha = 0.2f),
                                                                RoundedCornerShape(4.dp),
                                                            )
                                                            .clickable { onToggleHideApp(app.packageName) }
                                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                                    ) {
                                                        Text(
                                                            text = if (isHidden) "SHOW" else "HIDE",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                            color = if (isHidden) c.accent else c.foreground.copy(alpha = 0.8f),
                                                        )
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .background(c.red.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                                                            .border(1.dp, c.red.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                                            .clickable { onUninstallApp(app.packageName) }
                                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                                    ) {
                                                        Text(
                                                            text = "UNINSTALL",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                            color = c.red,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    RemoveTab.WEB_APPS -> {
                                        if (state.preferences.webApps.isEmpty()) {
                                            item {
                                                Text(
                                                    text = "No web apps installed.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = c.foreground.copy(alpha = 0.55f),
                                                    modifier = Modifier.padding(16.dp),
                                                )
                                            }
                                        } else {
                                            items(state.preferences.webApps, key = { it.id }) { wa ->
                                                val siteIcon = rememberWebAppIcon(wa)
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                        modifier = Modifier.weight(1f),
                                                    ) {
                                                        if (siteIcon != null) {
                                                            Image(
                                                                bitmap = siteIcon,
                                                                contentDescription = wa.name,
                                                                contentScale = ContentScale.Crop,
                                                                modifier = Modifier.size(22.dp).clip(RoundedCornerShape(5.dp)),
                                                            )
                                                        } else {
                                                            Icon(Icons.Rounded.Public, null, tint = c.cyan, modifier = Modifier.size(18.dp))
                                                        }
                                                        Column {
                                                            Text(wa.name, style = MaterialTheme.typography.bodyLarge, color = c.brightForeground)
                                                            Text(wa.url.removePrefix("https://"), style = MaterialTheme.typography.labelSmall, color = c.foreground.copy(alpha = 0.55f))
                                                        }
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .background(c.red.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                                                            .border(1.dp, c.red.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                                            .clickable { onRemoveWebApp(wa.id) }
                                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                                    ) {
                                                        Text("REMOVE", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = c.red)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    RemoveTab.THEMES -> {
                                        if (customThemes.isEmpty()) {
                                            item {
                                                Text(
                                                    text = "No custom or community themes installed.\nBuilt-in Omarchy themes are protected.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = c.foreground.copy(alpha = 0.55f),
                                                    modifier = Modifier.padding(16.dp),
                                                )
                                            }
                                        } else {
                                            items(customThemes, key = { it.slug }) { palette ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                        modifier = Modifier.weight(1f),
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(14.dp)
                                                                .clip(CircleShape)
                                                                .background(palette.accent),
                                                        )
                                                        Text(palette.displayName, style = MaterialTheme.typography.bodyLarge, color = c.brightForeground)
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .background(c.red.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                                                            .border(1.dp, c.red.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                                            .clickable { onDeleteCustomTheme(palette.slug) }
                                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                                    ) {
                                                        Text("REMOVE", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = c.red)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    RemoveTab.FEEDS -> {
                                        if (state.preferences.feedSources.isEmpty()) {
                                            item {
                                                Text(
                                                    text = "No RSS feeds configured.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = c.foreground.copy(alpha = 0.55f),
                                                    modifier = Modifier.padding(16.dp),
                                                )
                                            }
                                        } else {
                                            items(state.preferences.feedSources, key = { it.id }) { feed ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                        Text(feed.name, style = MaterialTheme.typography.bodyLarge, color = c.brightForeground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text(feed.url.removePrefix("https://"), style = MaterialTheme.typography.labelSmall, color = c.foreground.copy(alpha = 0.55f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .background(c.red.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                                                            .border(1.dp, c.red.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                                            .clickable { onRemoveFeedSource(feed.id) }
                                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                                    ) {
                                                        Text("REMOVE", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = c.red)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    RemoveTab.REMINDERS -> {
                                        if (state.preferences.reminders.isEmpty()) {
                                            item {
                                                Text(
                                                    text = "No active reminders.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = c.foreground.copy(alpha = 0.55f),
                                                    modifier = Modifier.padding(16.dp),
                                                )
                                            }
                                        } else {
                                            items(state.preferences.reminders, key = { it.id }) { rem ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                        Text(rem.text, style = MaterialTheme.typography.bodyLarge, color = c.brightForeground)
                                                        Text(rem.createdAtLabel, style = MaterialTheme.typography.labelSmall, color = c.foreground.copy(alpha = 0.55f))
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .background(c.red.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                                                            .border(1.dp, c.red.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                                            .clickable { onRemoveReminder(rem.id) }
                                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                                    ) {
                                                        Text("REMOVE", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = c.red)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MenuSection.GESTURES -> {
                        LazyColumn(modifier = Modifier.padding(vertical = 4.dp)) {
                            item {
                                SleekMenuRow(
                                    MenuEntry(
                                        Icons.Rounded.Gesture,
                                        "Omarchy Edge Gestures",
                                        subtitle = if (state.isGestureServiceActive) "Active" else "Enable",
                                        accentColor = if (state.isGestureServiceActive) c.green else c.yellow,
                                        hasSubmenu = true,
                                        onClick = onOpenAccessibility,
                                    ),
                                )
                            }
                            item {
                                SleekMenuRow(
                                    MenuEntry(
                                        Icons.Rounded.Palette,
                                        "Hyprland App Window Border",
                                        subtitle = if (state.preferences.appWindowBorderEnabled) "On" else "Off",
                                        accentColor = if (state.preferences.appWindowBorderEnabled) c.accent else c.foreground.copy(alpha = 0.55f),
                                        onClick = onToggleAppBorder,
                                    ),
                                )
                            }
                            item {
                                SleekMenuRow(
                                    MenuEntry(
                                        if (state.preferences.showSystemNavBar) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                        "3-Button Nav Bar",
                                        subtitle = if (state.preferences.showSystemNavBar) "Shown" else "Hidden",
                                        onClick = onToggleNavBar,
                                    ),
                                )
                            }
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "GESTURE MAP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.accent,
                                    )
                                    Text(
                                        text = "Bottom rail ← / →    →  Carousel Workspaces\nBottom rail ↑        →  Home / Exit Fullscreen\nHome swipe ↑         →  Apps & Walker Search\nWaybar pull ↓        →  Media + Notifications\nWaybar right pull ↓  →  Android Quick Settings\nWaybar [⛶]/[⊡] & [×] →  Fullscreen / Tile / Close\nMenu swipe ↓ / ← / → →  Close Overlay",
                                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                                        color = c.foreground.copy(alpha = 0.85f),
                                    )
                                }
                            }
                        }
                    }

                    MenuSection.REMINDERS -> {
                        LazyColumn(modifier = Modifier.padding(vertical = 4.dp)) {
                            item {
                                SleekMenuRow(
                                    MenuEntry(
                                        Icons.Rounded.NotificationsNone,
                                        "New Reminder...",
                                        subtitle = ">remind",
                                        accentColor = c.accent,
                                    ) {
                                        onOpenWalker(">remind ")
                                    },
                                )
                            }
                            if (state.preferences.reminders.isEmpty()) {
                                item {
                                    Text(
                                        text = "No active reminders.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.foreground.copy(alpha = 0.55f),
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    )
                                }
                            } else {
                                items(state.preferences.reminders, key = { it.id }) { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.text,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = c.brightForeground,
                                            )
                                            Text(
                                                text = item.createdAtLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.foreground.copy(alpha = 0.55f),
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete",
                                            tint = c.red,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { onRemoveReminder(item.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    MenuSection.SETUP -> {
                        LazyColumn(modifier = Modifier.padding(vertical = 4.dp)) {
                            item { SleekMenuRow(MenuEntry(Icons.Rounded.Tune, "Quick Setup Wizard", subtitle = "3-step guide", accentColor = c.accent, hasSubmenu = true, onClick = onOpenSetupWizard)) }
                            item { SleekMenuRow(MenuEntry(Icons.Rounded.Home, "Default Home App", hasSubmenu = true, onClick = onOpenDefaultHome)) }
                            item {
                                SleekMenuRow(
                                    MenuEntry(
                                        Icons.Rounded.Bolt,
                                        "Shizuku Task Engine",
                                        subtitle = state.shizukuStatus.label,
                                        accentColor = if (state.shizukuStatus == com.omarchy.launcher.data.ShizukuStatus.READY) c.green else c.yellow,
                                        hasSubmenu = true,
                                        onClick = onShizukuAction,
                                    ),
                                )
                            }
                            item { SleekMenuRow(MenuEntry(Icons.Rounded.Wifi, "Wi-Fi", hasSubmenu = true, onClick = onOpenWifi)) }
                            item { SleekMenuRow(MenuEntry(Icons.Rounded.Bluetooth, "Bluetooth", hasSubmenu = true, onClick = onOpenBluetooth)) }
                            item { SleekMenuRow(MenuEntry(Icons.Rounded.Brightness6, "Display & Brightness", hasSubmenu = true, onClick = onOpenDisplaySettings)) }
                            item { SleekMenuRow(MenuEntry(Icons.Rounded.VolumeUp, "Sound & Vibration", hasSubmenu = true, onClick = onOpenSoundSettings)) }
                            item { SleekMenuRow(MenuEntry(Icons.Rounded.BatteryStd, "Battery", hasSubmenu = true, onClick = onOpenBatterySettings)) }
                            item {
                                SleekMenuRow(MenuEntry(Icons.Rounded.Refresh, "Reload Packages") {
                                    onRefreshApps()
                                    onDismiss()
                                })
                            }
                            item { SleekMenuRow(MenuEntry(Icons.Rounded.Settings, "Android Settings", hasSubmenu = true, onClick = onOpenSettings)) }
                        }
                    }

                    MenuSection.ABOUT -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "OMARCHY MOBILE",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.accent,
                            )
                            Text(
                                text = "Version: v${com.omarchy.launcher.BuildConfig.VERSION_NAME}\nDevice: ${Build.MANUFACTURER} ${Build.MODEL}\nAndroid: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\nTheme: ${state.activePalette.displayName} (${state.activePalette.slug}.toml)\nPackages: ${state.apps.size} installed\nCompositor: ${state.shizukuStatus.label}\nGestures: ${if (state.isGestureServiceActive) "Active" else "Not enabled"}",
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                                color = c.foreground,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class SearchableMenuItem(
    val icon: ImageVector,
    val label: String,
    val breadcrumb: String,
    val keywords: String,
    val tint: Color,
    val onClick: () -> Unit,
)

private data class MenuEntry(
    val icon: ImageVector,
    val label: String,
    val subtitle: String? = null,
    val accentColor: Color? = null,
    val hasSubmenu: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
private fun MenuGroupHeader(title: String) {
    val c = LocalOmarchyColors.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
        ),
        color = c.accent.copy(alpha = 0.72f),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 3.dp),
    )
}

@Composable
private fun SleekMenuRow(entry: MenuEntry) {
    val c = LocalOmarchyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = entry.onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = entry.icon,
                contentDescription = null,
                tint = entry.accentColor ?: c.accent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = entry.label,
                style = MaterialTheme.typography.bodyLarge,
                color = c.brightForeground,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (entry.subtitle != null) {
                Text(
                    text = entry.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = entry.accentColor ?: c.foreground.copy(alpha = 0.55f),
                )
            }
            if (entry.hasSubmenu) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = c.foreground.copy(alpha = 0.45f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
