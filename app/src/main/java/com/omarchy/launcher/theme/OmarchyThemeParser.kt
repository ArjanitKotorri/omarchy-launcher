package com.omarchy.launcher.theme

import android.content.Context
import androidx.compose.ui.graphics.Color

/**
 * Parses Omarchy's `colors.toml` files directly from `assets/themes/`.
 * Example line: `accent = "#7aa2f7"`
 */
object OmarchyThemeParser {

    fun loadAllBundledThemes(context: Context): List<OmarchyPalette> {
        val assetManager = context.assets
        val files = assetManager.list("themes")
            ?.filter { it.endsWith(".toml") }
            ?.sorted()
            .orEmpty()

        if (files.isEmpty()) return listOf(OmarchyPalette.DefaultTokyoNight)

        return files.mapNotNull { fileName ->
            val slug = fileName.removeSuffix(".toml")
            runCatching {
                val content = assetManager.open("themes/$fileName").bufferedReader().use { it.readText() }
                parse(slug = slug, toml = content)
            }.getOrNull()
        }.ifEmpty { listOf(OmarchyPalette.DefaultTokyoNight) }
    }

    fun parse(slug: String, toml: String): OmarchyPalette {
        val map = mutableMapOf<String, String>()
        toml.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith('#') || !trimmed.contains('=')) return@forEach
            val key = trimmed.substringBefore('=').trim()
            val value = trimmed.substringAfter('=').trim().trim('"', '\'')
            map[key] = value
        }

        val fallback = OmarchyPalette.DefaultTokyoNight
        fun hex(key: String, default: Color): Color {
            val raw = map[key] ?: return default
            return runCatching {
                Color(android.graphics.Color.parseColor(raw))
            }.getOrDefault(default)
        }

        val displayName = slug
            .split('-')
            .joinToString(" ") { part ->
                part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }

        return OmarchyPalette(
            slug = slug,
            displayName = displayName,
            isDark = map["mode"]?.lowercase() != "light",
            accent = hex("accent", fallback.accent),
            selection = hex("selection", fallback.selection),
            muted = hex("muted", fallback.muted),
            background = hex("background", fallback.background),
            darkBackground = hex("dark_background", fallback.darkBackground),
            darkerBackground = hex("darker_background", fallback.darkerBackground),
            lighterBackground = hex("lighter_background", fallback.lighterBackground),
            foreground = hex("foreground", fallback.foreground),
            darkForeground = hex("dark_foreground", fallback.darkForeground),
            lightForeground = hex("light_foreground", fallback.lightForeground),
            brightForeground = hex("bright_foreground", fallback.brightForeground),
            red = hex("red", fallback.red),
            yellow = hex("yellow", fallback.yellow),
            orange = hex("orange", fallback.orange),
            green = hex("green", fallback.green),
            cyan = hex("cyan", fallback.cyan),
            blue = hex("blue", fallback.blue),
            magenta = hex("magenta", fallback.magenta),
        )
    }
}
