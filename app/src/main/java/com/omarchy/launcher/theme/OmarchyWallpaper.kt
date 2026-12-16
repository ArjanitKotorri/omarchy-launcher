package com.omarchy.launcher.theme

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Fast, LRU-cached Omarchy wallpaper loader (`assets/wallpapers/<slug>/`).
 * Keeps up to 6 decoded bitmaps in RAM so switching themes & `bg next` feel instant with zero lag.
 */
private val wallpaperCache = LruCache<String, ImageBitmap>(6)

fun clearWallpaperCache() {
    wallpaperCache.evictAll()
}

@Composable
fun rememberOmarchyWallpaper(themeSlug: String, bgIndex: Int): ImageBitmap? {
    val context = LocalContext.current
    val cacheKey = "$themeSlug#$bgIndex"
    var bitmap by remember(cacheKey) { mutableStateOf(wallpaperCache.get(cacheKey)) }

    LaunchedEffect(cacheKey) {
        if (bitmap == null) {
            val loaded = loadWallpaperAsset(context, themeSlug, bgIndex)
            if (loaded != null) {
                wallpaperCache.put(cacheKey, loaded)
                bitmap = loaded
            }
        }
    }
    return bitmap
}

private suspend fun loadWallpaperAsset(
    context: Context,
    slug: String,
    bgIndex: Int,
): ImageBitmap? = withContext(Dispatchers.IO) {
    // 1. Check user's custom theme wallpapers in app internal storage FIRST!
    val customDir = customWallpaperDir(context, slug)
    val customFiles = customDir.listFiles()
        ?.filter { it.isFile }
        ?.sortedBy { it.name }
        .orEmpty()
    if (customFiles.isNotEmpty()) {
        val chosen = customFiles[Math.floorMod(bgIndex, customFiles.size)]
        val decoded = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(chosen.absolutePath, bounds)
            var sample = 1
            while ((bounds.outWidth / sample) > 1440 || (bounds.outHeight / sample) > 1440) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(chosen.absolutePath, opts)?.asImageBitmap()
        }.getOrNull()
        if (decoded != null) return@withContext decoded
    }

    // 2. Fall back to bundled Omarchy theme wallpapers in assets/wallpapers/<slug>/
    val assets = context.assets
    val folder = "wallpapers/$slug"
    val slugFiles = assets.list(folder)?.sorted().orEmpty()
    val files = slugFiles.ifEmpty {
        assets.list("wallpapers/tokyo-night")?.sorted().orEmpty()
    }
    if (files.isEmpty()) return@withContext null

    val effectiveFolder = if (slugFiles.isNotEmpty()) folder else "wallpapers/tokyo-night"
    val fileName = files[Math.floorMod(bgIndex, files.size)]
    val path = "$effectiveFolder/$fileName"

    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }

        val targetMax = 1440
        var sample = 1
        while ((bounds.outWidth / sample) > targetMax || (bounds.outHeight / sample) > targetMax) {
            sample *= 2
        }

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        assets.open(path).use {
            BitmapFactory.decodeStream(it, null, opts)?.asImageBitmap()
        }
    }.getOrNull()
}

/**
 * Syncs the active Omarchy wallpaper to Android's System & Lock Screen wallpaper ON DEMAND
 * (never called automatically on every theme tap, keeping theme switching 100% lag-free!).
 */
suspend fun syncSystemAndLockWallpaper(context: Context, bitmap: Bitmap): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val wm = WallpaperManager.getInstance(context)
            wm.setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
            true
        }.getOrDefault(false)
    }
