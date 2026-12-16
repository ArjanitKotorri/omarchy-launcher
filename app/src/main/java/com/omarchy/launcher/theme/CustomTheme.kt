package com.omarchy.launcher.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@Immutable
data class CustomThemeConfig(
    val slug: String,
    val displayName: String,
    val backgroundHex: String,
    val foregroundHex: String,
    val accentHex: String,
    val isDark: Boolean = true,
) {
    fun toPalette(): OmarchyPalette {
        val bg = parseHexOr(backgroundHex, if (isDark) Color(0xFF14161F) else Color(0xFFF3F4F6))
        val fg = parseHexOr(foregroundHex, if (isDark) Color(0xFFD8DEE9) else Color(0xFF2E3440))
        val acc = parseHexOr(accentHex, Color(0xFF7AA2F7))

        val darkBg = if (isDark) lerp(bg, Color.Black, 0.25f) else lerp(bg, Color.Black, 0.08f)
        val darkerBg = if (isDark) lerp(bg, Color.Black, 0.45f) else lerp(bg, Color.Black, 0.14f)
        val lighterBg = if (isDark) lerp(bg, Color.White, 0.08f) else lerp(bg, Color.White, 0.5f)
        val brightFg = if (isDark) lerp(fg, Color.White, 0.35f) else lerp(fg, Color.Black, 0.35f)
        val darkFg = lerp(fg, bg, 0.45f)

        return OmarchyPalette(
            slug = slug,
            displayName = displayName,
            isDark = isDark,
            accent = acc,
            selection = lerp(bg, acc, 0.28f),
            muted = lerp(bg, fg, 0.28f),
            background = bg,
            darkBackground = darkBg,
            darkerBackground = darkerBg,
            lighterBackground = lighterBg,
            foreground = fg,
            darkForeground = darkFg,
            lightForeground = brightFg,
            brightForeground = brightFg,
            red = Color(0xFFF7768E),
            yellow = Color(0xFFE0AF68),
            orange = Color(0xFFEB927B),
            green = Color(0xFF9ECE6A),
            cyan = lerp(acc, Color(0xFF7DCFFF), 0.35f),
            blue = acc,
            magenta = lerp(acc, Color(0xFFBB9AF7), 0.45f),
        )
    }

    fun serialize(): String = listOf(
        slug,
        displayName.replace("||", " "),
        backgroundHex,
        foregroundHex,
        accentHex,
        isDark.toString(),
    ).joinToString("||")

    companion object {
        fun deserialize(line: String): CustomThemeConfig? {
            val parts = line.split("||")
            if (parts.size < 6) return null
            return CustomThemeConfig(
                slug = parts[0],
                displayName = parts[1],
                backgroundHex = parts[2],
                foregroundHex = parts[3],
                accentHex = parts[4],
                isDark = parts[5].toBooleanStrictOrNull() ?: true,
            )
        }
    }
}

data class ExtractedThemeColors(
    val backgroundHex: String,
    val foregroundHex: String,
    val accentHex: String,
    val isDark: Boolean,
)

fun parseHexOr(hex: String, fallback: Color): Color {
    return runCatching {
        val clean = hex.trim().removePrefix("#")
        val value = when (clean.length) {
            6 -> 0xFF000000L or clean.toLong(16)
            8 -> clean.toLong(16)
            else -> return fallback
        }
        Color(value)
    }.getOrDefault(fallback)
}

fun Color.toHexString(): String = String.format("#%06X", 0xFFFFFF and this.toArgb())

/**
 * Fast, dependency-free color extractor for mobile: samples a 48x48 grid of the picked photo
 * to find a vibrant accent color and a rich dark Omarchy background tint in <3ms!
 */
fun extractColorsFromBitmap(bitmap: Bitmap): ExtractedThemeColors {
    val w = bitmap.width.coerceAtLeast(1)
    val h = bitmap.height.coerceAtLeast(1)
    val stepX = (w / 48).coerceAtLeast(1)
    val stepY = (h / 48).coerceAtLeast(1)

    var bestAccentColor = android.graphics.Color.parseColor("#7AA2F7")
    var bestAccentScore = -1f

    var sumR = 0L
    var sumG = 0L
    var sumB = 0L
    var count = 0L
    val hsv = FloatArray(3)

    var y = 0
    while (y < h) {
        var x = 0
        while (x < w) {
            val px = bitmap.getPixel(x, y)
            val r = android.graphics.Color.red(px)
            val g = android.graphics.Color.green(px)
            val b = android.graphics.Color.blue(px)
            sumR += r
            sumG += g
            sumB += b
            count++

            android.graphics.Color.RGBToHSV(r, g, b, hsv)
            val sat = hsv[1]
            val bri = hsv[2]
            // Prefer vibrant, readable accents (high saturation, mid-to-bright value)
            if (sat > 0.30f && bri in 0.45f..0.98f) {
                val score = sat * 1.4f + bri * 0.6f
                if (score > bestAccentScore) {
                    bestAccentScore = score
                    bestAccentColor = px
                }
            }
            x += stepX
        }
        y += stepY
    }

    // Derive a sleek deep Omarchy dark background tinted subtly with the image's average hue
    val avgR = if (count > 0) (sumR / count).toInt() else 20
    val avgG = if (count > 0) (sumG / count).toInt() else 24
    val avgB = if (count > 0) (sumB / count).toInt() else 34
    val bgR = (avgR * 0.16f + 10f).toInt().coerceIn(8, 36)
    val bgG = (avgG * 0.16f + 10f).toInt().coerceIn(8, 36)
    val bgB = (avgB * 0.16f + 12f).toInt().coerceIn(10, 42)
    val bgColor = android.graphics.Color.rgb(bgR, bgG, bgB)

    // Ensure accent has enough brightness to pop on a dark Omarchy surface
    android.graphics.Color.colorToHSV(bestAccentColor, hsv)
    if (hsv[2] < 0.72f) hsv[2] = 0.82f
    if (hsv[1] < 0.42f && bestAccentScore > 0f) hsv[1] = 0.55f
    val boostedAccent = android.graphics.Color.HSVToColor(hsv)

    return ExtractedThemeColors(
        backgroundHex = String.format("#%06X", 0xFFFFFF and bgColor),
        foregroundHex = "#D8DEE9",
        accentHex = String.format("#%06X", 0xFFFFFF and boostedAccent),
        isDark = true,
    )
}

fun customWallpaperDir(context: Context, slug: String): File =
    File(File(context.filesDir, "custom_wallpapers"), slug)

/**
 * Copies & optimizes picked photos into app internal storage (`filesDir/custom_wallpapers/<slug>/`)
 * so custom themes work reliably offline and survive gallery moves/deletes.
 */
suspend fun saveCustomWallpaperUris(
    context: Context,
    slug: String,
    uris: List<Uri>,
): Int = withContext(Dispatchers.IO) {
    if (uris.isEmpty()) return@withContext 0
    val dir = customWallpaperDir(context, slug)
    if (dir.exists()) dir.deleteRecursively()
    dir.mkdirs()

    var saved = 0
    uris.forEachIndexed { idx, uri ->
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while ((bounds.outWidth / sample) > 1600 || (bounds.outHeight / sample) > 1600) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@runCatching

            val outFile = File(dir, "bg_${idx.toString().padStart(2, '0')}.jpg")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            bmp.recycle()
            saved++
        }
    }
    clearWallpaperCache()
    saved
}

fun deleteCustomThemeFiles(context: Context, slug: String) {
    runCatching {
        customWallpaperDir(context, slug).deleteRecursively()
        clearWallpaperCache()
    }
}
