package com.omarchy.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.omarchy.launcher.theme.CustomThemeConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.omarchyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "omarchy_launcher_prefs"
)

enum class WallpaperFitMode(val label: String) {
    FULL_FILL("Full Screen"),
    AMBIENT("Ambient Blur"),
}

data class LauncherPreferences(
    val themeSlug: String = "tokyo-night",
    val bgIndex: Int = 0,
    val wallpaperFitMode: WallpaperFitMode = WallpaperFitMode.FULL_FILL,
    val showSystemNavBar: Boolean = false,
    val appWindowBorderEnabled: Boolean = true,
    val waybarTransparent: Boolean = true,
    val dockPackages: List<String> = emptyList(),
    val hasCustomizedDock: Boolean = false,
    val hiddenPackages: Set<String> = emptySet(),
    val reminders: List<ReminderItem> = emptyList(),
    val scratchpadNote: String = "",
    val feedSources: List<FeedSource> = FeedRepository.DefaultFeeds,
    val webApps: List<WebAppItem> = DefaultWebApps,
    val weatherCities: List<WeatherCity> = WeatherRepository.DefaultCities,
    val activeWeatherCityId: String = WeatherRepository.DefaultCities.first().id,
    val customThemes: List<CustomThemeConfig> = emptyList(),
    val appLaunchCounts: Map<String, Int> = emptyMap(),
    val appLastUsed: Map<String, Long> = emptyMap(),
)

val DefaultWebApps = listOf(
    WebAppItem("omarchy", "Omarchy", "https://omarchy.org"),
    WebAppItem("github", "GitHub", "https://github.com"),
    WebAppItem("youtube", "YouTube", "https://m.youtube.com"),
)

class PreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_SLUG = stringPreferencesKey("theme_slug")
        val BG_INDEX = intPreferencesKey("bg_index")
        val WALLPAPER_FIT_MODE = stringPreferencesKey("wallpaper_fit_mode")
        val SHOW_SYSTEM_NAV_BAR = booleanPreferencesKey("show_system_nav_bar")
        val APP_WINDOW_BORDER = booleanPreferencesKey("app_window_border_enabled")
        val WAYBAR_TRANSPARENT = booleanPreferencesKey("waybar_transparent")
        val DOCK_PACKAGES = stringPreferencesKey("dock_packages_ordered")
        val HAS_CUSTOMIZED_DOCK = booleanPreferencesKey("has_customized_dock")
        val HIDDEN_PACKAGES = stringSetPreferencesKey("hidden_packages")
        val REMINDERS = stringSetPreferencesKey("reminders")
        val SCRATCHPAD_NOTE = stringPreferencesKey("scratchpad_note")
        val FEED_SOURCES = stringPreferencesKey("feed_sources_v1")
        val HAS_CUSTOMIZED_FEEDS = booleanPreferencesKey("has_customized_feeds")
        val APP_USAGE = stringPreferencesKey("app_usage_v1")
        val WEB_APPS = stringPreferencesKey("web_apps_v1")
        val HAS_CUSTOMIZED_WEB_APPS = booleanPreferencesKey("has_customized_web_apps")
        val WEATHER_CITIES = stringPreferencesKey("weather_cities_v1")
        val HAS_CUSTOMIZED_WEATHER = booleanPreferencesKey("has_customized_weather")
        val ACTIVE_WEATHER_CITY_ID = stringPreferencesKey("active_weather_city_id")
        val CUSTOM_THEMES = stringPreferencesKey("custom_themes_v1")
    }

    val preferencesFlow: Flow<LauncherPreferences> = context.omarchyDataStore.data.map { prefs ->
        val rawReminders = prefs[Keys.REMINDERS].orEmpty()
        val parsedReminders = rawReminders.mapNotNull { entry ->
            val parts = entry.split("||", limit = 3)
            if (parts.size == 3) {
                ReminderItem(id = parts[0], createdAtLabel = parts[1], text = parts[2])
            } else {
                null
            }
        }.sortedByDescending { it.id }

        val dockList = prefs[Keys.DOCK_PACKAGES]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        val hasCustomFeeds = prefs[Keys.HAS_CUSTOMIZED_FEEDS] ?: false
        val parsedFeeds = if (!hasCustomFeeds) {
            FeedRepository.DefaultFeeds
        } else {
            prefs[Keys.FEED_SOURCES]
                ?.split("\n")
                ?.mapNotNull { line ->
                    val parts = line.split("||", limit = 3)
                    if (parts.size == 3) FeedSource(parts[0], parts[1], parts[2]) else null
                }
                .orEmpty()
        }

        val fitMode = runCatching {
            WallpaperFitMode.valueOf(prefs[Keys.WALLPAPER_FIT_MODE] ?: WallpaperFitMode.FULL_FILL.name)
        }.getOrDefault(WallpaperFitMode.FULL_FILL)

        val hasCustomWebApps = prefs[Keys.HAS_CUSTOMIZED_WEB_APPS] ?: false
        val parsedWebApps = if (!hasCustomWebApps) {
            DefaultWebApps
        } else {
            prefs[Keys.WEB_APPS]
                ?.split("\n")
                ?.mapNotNull { line ->
                    val parts = line.split("||", limit = 3)
                    if (parts.size == 3) WebAppItem(parts[0], parts[1], parts[2]) else null
                }
                .orEmpty()
        }

        val hasCustomWeather = prefs[Keys.HAS_CUSTOMIZED_WEATHER] ?: false
        val parsedWeatherCities = if (!hasCustomWeather) {
            WeatherRepository.DefaultCities
        } else {
            prefs[Keys.WEATHER_CITIES]
                ?.split("\n")
                ?.mapNotNull { line ->
                    val p = line.split("||", limit = 5)
                    if (p.size == 5) {
                        val lat = p[3].toDoubleOrNull() ?: return@mapNotNull null
                        val lon = p[4].toDoubleOrNull() ?: return@mapNotNull null
                        WeatherCity(p[0], p[1], p[2], lat, lon)
                    } else null
                }
                .orEmpty()
        }

        val countsMap = mutableMapOf<String, Int>()
        val lastUsedMap = mutableMapOf<String, Long>()
        prefs[Keys.APP_USAGE]?.split("\n")?.forEach { line ->
            val p = line.split("||", limit = 3)
            if (p.size == 3) {
                val cnt = p[1].toIntOrNull()
                val ts = p[2].toLongOrNull()
                if (cnt != null && ts != null && p[0].isNotBlank()) {
                    countsMap[p[0]] = cnt
                    lastUsedMap[p[0]] = ts
                }
            }
        }

        LauncherPreferences(
            themeSlug = prefs[Keys.THEME_SLUG] ?: "tokyo-night",
            bgIndex = prefs[Keys.BG_INDEX] ?: 0,
            wallpaperFitMode = fitMode,
            showSystemNavBar = prefs[Keys.SHOW_SYSTEM_NAV_BAR] ?: false,
            appWindowBorderEnabled = prefs[Keys.APP_WINDOW_BORDER] ?: true,
            waybarTransparent = prefs[Keys.WAYBAR_TRANSPARENT] ?: true,
            dockPackages = dockList,
            hasCustomizedDock = prefs[Keys.HAS_CUSTOMIZED_DOCK] ?: false,
            hiddenPackages = prefs[Keys.HIDDEN_PACKAGES].orEmpty(),
            reminders = parsedReminders,
            scratchpadNote = prefs[Keys.SCRATCHPAD_NOTE].orEmpty(),
            feedSources = parsedFeeds,
            webApps = parsedWebApps,
            weatherCities = parsedWeatherCities,
            activeWeatherCityId = prefs[Keys.ACTIVE_WEATHER_CITY_ID]
                ?: parsedWeatherCities.firstOrNull()?.id.orEmpty(),
            customThemes = prefs[Keys.CUSTOM_THEMES]
                ?.split("\n")
                ?.mapNotNull { CustomThemeConfig.deserialize(it) }
                .orEmpty(),
            appLaunchCounts = countsMap,
            appLastUsed = lastUsedMap,
        )
    }

    suspend fun recordAppLaunch(packageName: String) {
        if (packageName.isBlank()) return
        context.omarchyDataStore.edit { prefs ->
            val counts = mutableMapOf<String, Int>()
            val lastUsed = mutableMapOf<String, Long>()
            prefs[Keys.APP_USAGE]?.split("\n")?.forEach { line ->
                val p = line.split("||", limit = 3)
                if (p.size == 3 && p[0].isNotBlank()) {
                    val cnt = p[1].toIntOrNull() ?: return@forEach
                    val ts = p[2].toLongOrNull() ?: return@forEach
                    counts[p[0]] = cnt
                    lastUsed[p[0]] = ts
                }
            }
            counts[packageName] = (counts[packageName] ?: 0) + 1
            lastUsed[packageName] = System.currentTimeMillis()
            // Keep top 120 entries bounded so DataStore stays tiny
            val serialized = counts.entries
                .sortedByDescending { lastUsed[it.key] ?: 0L }
                .take(120)
                .joinToString("\n") { (pkg, cnt) -> "$pkg||$cnt||${lastUsed[pkg] ?: 0L}" }
            prefs[Keys.APP_USAGE] = serialized
        }
    }

    suspend fun saveCustomTheme(theme: CustomThemeConfig) {
        context.omarchyDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_THEMES]
                ?.split("\n")
                ?.mapNotNull { CustomThemeConfig.deserialize(it) }
                .orEmpty()
                .filterNot { it.slug == theme.slug }
            val updated = listOf(theme) + current
            prefs[Keys.CUSTOM_THEMES] = updated.joinToString("\n") { it.serialize() }
            prefs[Keys.THEME_SLUG] = theme.slug
            prefs[Keys.BG_INDEX] = 0
        }
    }

    suspend fun removeCustomTheme(slug: String) {
        context.omarchyDataStore.edit { prefs ->
            val updated = prefs[Keys.CUSTOM_THEMES]
                ?.split("\n")
                ?.mapNotNull { CustomThemeConfig.deserialize(it) }
                .orEmpty()
                .filterNot { it.slug == slug }
            prefs[Keys.CUSTOM_THEMES] = updated.joinToString("\n") { it.serialize() }
            if (prefs[Keys.THEME_SLUG] == slug) {
                prefs[Keys.THEME_SLUG] = "tokyo-night"
                prefs[Keys.BG_INDEX] = 0
            }
        }
    }

    suspend fun cycleWallpaperFitMode(): WallpaperFitMode {
        var nextMode = WallpaperFitMode.FULL_FILL
        context.omarchyDataStore.edit { prefs ->
            val current = runCatching {
                WallpaperFitMode.valueOf(prefs[Keys.WALLPAPER_FIT_MODE] ?: WallpaperFitMode.FULL_FILL.name)
            }.getOrDefault(WallpaperFitMode.FULL_FILL)
            val entries = WallpaperFitMode.entries
            nextMode = entries[(current.ordinal + 1) % entries.size]
            prefs[Keys.WALLPAPER_FIT_MODE] = nextMode.name
        }
        return nextMode
    }

    suspend fun setAppWindowBorder(enabled: Boolean) {
        context.omarchyDataStore.edit { it[Keys.APP_WINDOW_BORDER] = enabled }
    }

    suspend fun setWaybarTransparent(transparent: Boolean) {
        context.omarchyDataStore.edit { it[Keys.WAYBAR_TRANSPARENT] = transparent }
    }

    suspend fun setTheme(slug: String) {
        context.omarchyDataStore.edit {
            it[Keys.THEME_SLUG] = slug
            it[Keys.BG_INDEX] = 0
        }
    }

    suspend fun nextBackground() {
        context.omarchyDataStore.edit {
            it[Keys.BG_INDEX] = (it[Keys.BG_INDEX] ?: 0) + 1
        }
    }

    suspend fun setShowSystemNavBar(show: Boolean) {
        context.omarchyDataStore.edit { it[Keys.SHOW_SYSTEM_NAV_BAR] = show }
    }

    suspend fun toggleDockApp(packageName: String, currentEffectiveDock: List<String>) {
        context.omarchyDataStore.edit { prefs ->
            val base = if (prefs[Keys.HAS_CUSTOMIZED_DOCK] == true) {
                prefs[Keys.DOCK_PACKAGES]
                    ?.split(",")
                    ?.filter { it.isNotBlank() }
                    ?.toMutableList()
                    ?: mutableListOf()
            } else {
                currentEffectiveDock.toMutableList()
            }
            if (packageName in base) {
                base.remove(packageName)
            } else {
                base.add(packageName)
            }
            prefs[Keys.HAS_CUSTOMIZED_DOCK] = true
            prefs[Keys.DOCK_PACKAGES] = base.joinToString(",")
        }
    }

    suspend fun removeDockApp(packageName: String, currentEffectiveDock: List<String>) {
        context.omarchyDataStore.edit { prefs ->
            val base = if (prefs[Keys.HAS_CUSTOMIZED_DOCK] == true) {
                prefs[Keys.DOCK_PACKAGES]
                    ?.split(",")
                    ?.filter { it.isNotBlank() }
                    ?.toMutableList()
                    ?: mutableListOf()
            } else {
                currentEffectiveDock.toMutableList()
            }
            base.remove(packageName)
            prefs[Keys.HAS_CUSTOMIZED_DOCK] = true
            prefs[Keys.DOCK_PACKAGES] = base.joinToString(",")
        }
    }

    suspend fun moveDockApp(packageName: String, delta: Int, currentEffectiveDock: List<String>) {
        context.omarchyDataStore.edit { prefs ->
            val base = if (prefs[Keys.HAS_CUSTOMIZED_DOCK] == true) {
                prefs[Keys.DOCK_PACKAGES]
                    ?.split(",")
                    ?.filter { it.isNotBlank() }
                    ?.toMutableList()
                    ?: mutableListOf()
            } else {
                currentEffectiveDock.toMutableList()
            }
            val idx = base.indexOf(packageName)
            if (idx >= 0) {
                val target = (idx + delta).coerceIn(0, base.lastIndex)
                if (target != idx) {
                    val item = base.removeAt(idx)
                    base.add(target, item)
                }
            }
            prefs[Keys.HAS_CUSTOMIZED_DOCK] = true
            prefs[Keys.DOCK_PACKAGES] = base.joinToString(",")
        }
    }

    suspend fun toggleHidden(packageName: String) {
        context.omarchyDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_PACKAGES].orEmpty().toMutableSet()
            if (!current.add(packageName)) current.remove(packageName)
            prefs[Keys.HIDDEN_PACKAGES] = current
        }
    }

    suspend fun addReminder(item: ReminderItem) {
        context.omarchyDataStore.edit { prefs ->
            val current = prefs[Keys.REMINDERS].orEmpty().toMutableSet()
            current.add("${item.id}||${item.createdAtLabel}||${item.text}")
            prefs[Keys.REMINDERS] = current
        }
    }

    suspend fun removeReminder(id: String) {
        context.omarchyDataStore.edit { prefs ->
            val current = prefs[Keys.REMINDERS].orEmpty()
                .filterNot { it.startsWith("$id||") }
                .toSet()
            prefs[Keys.REMINDERS] = current
        }
    }

    suspend fun setScratchpadNote(text: String) {
        context.omarchyDataStore.edit { it[Keys.SCRATCHPAD_NOTE] = text }
    }

    suspend fun addFeedSource(source: FeedSource) {
        context.omarchyDataStore.edit { prefs ->
            val existing = if (prefs[Keys.HAS_CUSTOMIZED_FEEDS] == true) {
                prefs[Keys.FEED_SOURCES]
                    ?.split("\n")
                    ?.mapNotNull { line ->
                        val p = line.split("||", limit = 3)
                        if (p.size == 3) FeedSource(p[0], p[1], p[2]) else null
                    }
                    .orEmpty()
            } else {
                FeedRepository.DefaultFeeds
            }
            val updated = (existing.filterNot { it.url == source.url } + source)
            prefs[Keys.HAS_CUSTOMIZED_FEEDS] = true
            prefs[Keys.FEED_SOURCES] = updated.joinToString("\n") { "${it.id}||${it.name}||${it.url}" }
        }
    }

    suspend fun removeFeedSource(id: String) {
        context.omarchyDataStore.edit { prefs ->
            val existing = if (prefs[Keys.HAS_CUSTOMIZED_FEEDS] == true) {
                prefs[Keys.FEED_SOURCES]
                    ?.split("\n")
                    ?.mapNotNull { line ->
                        val p = line.split("||", limit = 3)
                        if (p.size == 3) FeedSource(p[0], p[1], p[2]) else null
                    }
                    .orEmpty()
            } else {
                FeedRepository.DefaultFeeds
            }
            val updated = existing.filterNot { it.id == id }
            prefs[Keys.HAS_CUSTOMIZED_FEEDS] = true
            prefs[Keys.FEED_SOURCES] = updated.joinToString("\n") { "${it.id}||${it.name}||${it.url}" }
        }
    }

    suspend fun addWebApp(item: WebAppItem) {
        context.omarchyDataStore.edit { prefs ->
            val existing = if (prefs[Keys.HAS_CUSTOMIZED_WEB_APPS] == true) {
                prefs[Keys.WEB_APPS]
                    ?.split("\n")
                    ?.mapNotNull { line ->
                        val p = line.split("||", limit = 3)
                        if (p.size == 3) WebAppItem(p[0], p[1], p[2]) else null
                    }
                    .orEmpty()
            } else {
                DefaultWebApps
            }
            val updated = existing.filterNot { it.url == item.url } + item
            prefs[Keys.HAS_CUSTOMIZED_WEB_APPS] = true
            prefs[Keys.WEB_APPS] = updated.joinToString("\n") { "${it.id}||${it.name}||${it.url}" }
        }
    }

    suspend fun removeWebApp(id: String) {
        context.omarchyDataStore.edit { prefs ->
            val existing = if (prefs[Keys.HAS_CUSTOMIZED_WEB_APPS] == true) {
                prefs[Keys.WEB_APPS]
                    ?.split("\n")
                    ?.mapNotNull { line ->
                        val p = line.split("||", limit = 3)
                        if (p.size == 3) WebAppItem(p[0], p[1], p[2]) else null
                    }
                    .orEmpty()
            } else {
                DefaultWebApps
            }
            val updated = existing.filterNot { it.id == id }
            prefs[Keys.HAS_CUSTOMIZED_WEB_APPS] = true
            prefs[Keys.WEB_APPS] = updated.joinToString("\n") { "${it.id}||${it.name}||${it.url}" }
        }
    }

    suspend fun addWeatherCity(city: WeatherCity) {
        context.omarchyDataStore.edit { prefs ->
            val existing = readCities(prefs)
            val updated = existing.filterNot { it.id == city.id } + city
            prefs[Keys.HAS_CUSTOMIZED_WEATHER] = true
            prefs[Keys.WEATHER_CITIES] = updated.joinToString("\n") {
                "${it.id}||${it.name}||${it.country}||${it.latitude}||${it.longitude}"
            }
            prefs[Keys.ACTIVE_WEATHER_CITY_ID] = city.id
        }
    }

    suspend fun removeWeatherCity(id: String) {
        context.omarchyDataStore.edit { prefs ->
            val updated = readCities(prefs).filterNot { it.id == id }
            prefs[Keys.HAS_CUSTOMIZED_WEATHER] = true
            prefs[Keys.WEATHER_CITIES] = updated.joinToString("\n") {
                "${it.id}||${it.name}||${it.country}||${it.latitude}||${it.longitude}"
            }
            if (prefs[Keys.ACTIVE_WEATHER_CITY_ID] == id) {
                prefs[Keys.ACTIVE_WEATHER_CITY_ID] = updated.firstOrNull()?.id.orEmpty()
            }
        }
    }

    suspend fun setActiveWeatherCity(id: String) {
        context.omarchyDataStore.edit { it[Keys.ACTIVE_WEATHER_CITY_ID] = id }
    }

    private fun readCities(prefs: Preferences): List<WeatherCity> {
        return if (prefs[Keys.HAS_CUSTOMIZED_WEATHER] == true) {
            prefs[Keys.WEATHER_CITIES]
                ?.split("\n")
                ?.mapNotNull { line ->
                    val p = line.split("||", limit = 5)
                    if (p.size == 5) {
                        val lat = p[3].toDoubleOrNull() ?: return@mapNotNull null
                        val lon = p[4].toDoubleOrNull() ?: return@mapNotNull null
                        WeatherCity(p[0], p[1], p[2], lat, lon)
                    } else null
                }
                .orEmpty()
        } else {
            WeatherRepository.DefaultCities
        }
    }
}
