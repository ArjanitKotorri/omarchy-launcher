package com.omarchy.launcher.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Mirrors Omarchy's official `colors.toml` palette schema 1:1.
 * Keeping the exact same keys makes future PC-to-phone theme syncing effortless.
 */
@Immutable
data class OmarchyPalette(
    val slug: String,
    val displayName: String,
    val isDark: Boolean,
    val accent: Color,
    val selection: Color,
    val muted: Color,
    val background: Color,
    val darkBackground: Color,
    val darkerBackground: Color,
    val lighterBackground: Color,
    val foreground: Color,
    val darkForeground: Color,
    val lightForeground: Color,
    val brightForeground: Color,
    val red: Color,
    val yellow: Color,
    val orange: Color,
    val green: Color,
    val cyan: Color,
    val blue: Color,
    val magenta: Color,
) {
    companion object {
        /** Fallback Tokyo Night palette if assets cannot be read. */
        val DefaultTokyoNight = OmarchyPalette(
            slug = "tokyo-night",
            displayName = "Tokyo Night",
            isDark = true,
            accent = Color(0xFF7AA2F7),
            selection = Color(0xFF292E42),
            muted = Color(0xFF414868),
            background = Color(0xFF1A1B26),
            darkBackground = Color(0xFF13141C),
            darkerBackground = Color(0xFF0E0E14),
            lighterBackground = Color(0xFF24283B),
            foreground = Color(0xFFA9B1D6),
            darkForeground = Color(0xFF565F89),
            lightForeground = Color(0xFFB4BEE6),
            brightForeground = Color(0xFFC0CAF5),
            red = Color(0xFFF7768E),
            yellow = Color(0xFFE0AF68),
            orange = Color(0xFFEB927B),
            green = Color(0xFF9ECE6A),
            cyan = Color(0xFF449DAB),
            blue = Color(0xFF7AA2F7),
            magenta = Color(0xFFAD8EE6),
        )
    }
}
