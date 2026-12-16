package com.omarchy.launcher.theme

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.compose.ui.graphics.toArgb
import org.json.JSONObject

/**
 * Syncs the active Omarchy theme's exact accent color into Android 12–16's native
 * Monet / Material You palette (`Settings.Secure.theme_customization_overlay_packages`).
 *
 * When Gboard is set to **Dynamic Color**, Gboard (and Material You apps across the system)
 * automatically re-color their dark surfaces, keycaps, Enter/Shift highlights, and suggestion
 * bar to match the active Omarchy theme with 0% battery overhead and 0 MB extra RAM.
 */
object MonetThemeSync {

    private const val TAG = "MonetThemeSync"
    private const val KEY_MONET = "theme_customization_overlay_packages"

    @Volatile
    private var lastSyncedHex: String? = null

    fun syncPaletteToSystem(context: Context, palette: OmarchyPalette, force: Boolean = false): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val hex = String.format("%06X", 0xFFFFFF and palette.accent.toArgb())
        if (!force && lastSyncedHex == hex) return true

        return runCatching {
            val cr = context.contentResolver
            val existingRaw = Settings.Secure.getString(cr, KEY_MONET)
            val json = if (!existingRaw.isNullOrBlank()) {
                runCatching { JSONObject(existingRaw) }.getOrElse { JSONObject() }
            } else {
                JSONObject()
            }

            if (!force &&
                json.optString("android.theme.customization.system_palette").equals(hex, ignoreCase = true) &&
                json.optString("android.theme.customization.color_source") == "preset"
            ) {
                lastSyncedHex = hex
                return true
            }

            json.put("android.theme.customization.color_both", "1")
            json.put("android.theme.customization.color_source", "preset")
            json.put("android.theme.customization.system_palette", hex)
            json.put("android.theme.customization.accent_color", hex)
            json.put("android.theme.customization.theme_style", "TONAL_SPOT")
            json.put("_applied_timestamp", System.currentTimeMillis())

            val ok = Settings.Secure.putString(cr, KEY_MONET, json.toString())
            if (ok) {
                lastSyncedHex = hex
                Log.i(TAG, "Synced Monet/Gboard palette -> #$hex (${palette.displayName})")
            }
            ok
        }.onFailure { e ->
            Log.w(TAG, "Monet sync skipped (grant WRITE_SECURE_SETTINGS): ${e.message}")
        }.getOrDefault(false)
    }

    /**
     * Opens Gboard's Theme picker directly so the user can select **Dynamic Color** in 1 tap.
     * Falls back cleanly to Gboard settings or Android's Keyboard settings if needed.
     */
    fun openGboardThemeSettings(context: Context) {
        val candidates = listOf(
            Intent().apply {
                component = ComponentName(
                    "com.google.android.inputmethod.latin",
                    "com.google.android.apps.inputmethod.libs.theme.listing.ThemeListingActivity",
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent().apply {
                component = ComponentName(
                    "com.google.android.inputmethod.latin",
                    "com.google.android.apps.inputmethod.libs.framework.preference.SettingsActivity",
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
        for (intent in candidates) {
            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return
        }
    }
}
