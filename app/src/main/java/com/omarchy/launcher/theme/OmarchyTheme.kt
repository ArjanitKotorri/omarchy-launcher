package com.omarchy.launcher.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val LocalOmarchyColors = staticCompositionLocalOf { OmarchyPalette.DefaultTokyoNight }

private val OmarchyTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        letterSpacing = (-1).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        letterSpacing = 0.5.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.8.sp,
    ),
)

@Composable
fun OmarchyTheme(
    palette: OmarchyPalette,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            secondary = palette.cyan,
            tertiary = palette.magenta,
            background = palette.darkerBackground,
            surface = palette.background,
            surfaceVariant = palette.lighterBackground,
            onPrimary = palette.darkerBackground,
            onBackground = palette.foreground,
            onSurface = palette.foreground,
            error = palette.red,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            secondary = palette.cyan,
            tertiary = palette.magenta,
            background = palette.darkerBackground,
            surface = palette.background,
            surfaceVariant = palette.lighterBackground,
            onPrimary = palette.brightForeground,
            onBackground = palette.foreground,
            onSurface = palette.foreground,
            error = palette.red,
        )
    }

    CompositionLocalProvider(LocalOmarchyColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OmarchyTypography,
            content = content,
        )
    }
}
