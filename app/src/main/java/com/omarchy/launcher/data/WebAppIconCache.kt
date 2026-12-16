package com.omarchy.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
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
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Fetches, disk-caches, and memory-caches real website icons (favicons / touch icons)
 * for Mobile Web Apps so they display their authentic site icon instead of a generic globe.
 */
object WebAppIconCache {
    private val memCache = LruCache<String, ImageBitmap>(40)

    private fun iconFile(context: Context, id: String): File {
        val dir = File(context.filesDir, "webapp_icons")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "${id.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.png")
    }

    fun deleteIcon(context: Context, id: String) {
        memCache.remove(id)
        runCatching { iconFile(context, id).delete() }
    }

    suspend fun getOrFetch(context: Context, webApp: WebAppItem): ImageBitmap? {
        memCache.get(webApp.id)?.let { return it }
        return withContext(Dispatchers.IO) {
            val file = iconFile(context, webApp.id)
            if (file.exists() && file.length() > 100) {
                val cached = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
                if (cached != null) {
                    val img = cached.asImageBitmap()
                    memCache.put(webApp.id, img)
                    return@withContext img
                }
            }

            val host = extractHost(webApp.url) ?: return@withContext null
            val candidates = listOf(
                "https://www.google.com/s2/favicons?sz=128&domain=${Uri.encode(host)}",
                "https://$host/apple-touch-icon.png",
                "https://$host/favicon.ico",
            )

            for (urlStr in candidates) {
                val bmp = downloadBitmap(urlStr)
                if (bmp != null && bmp.width >= 16 && bmp.height >= 16) {
                    runCatching {
                        FileOutputStream(file).use { out ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                        }
                    }
                    val img = bmp.asImageBitmap()
                    memCache.put(webApp.id, img)
                    return@withContext img
                }
            }
            null
        }
    }

    private fun extractHost(rawUrl: String): String? {
        val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            rawUrl
        } else {
            "https://$rawUrl"
        }
        return runCatching { URL(normalized).host?.takeIf { it.isNotBlank() } }.getOrNull()
    }

    private fun downloadBitmap(urlStr: String): Bitmap? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "OmarchyLauncher/1.0")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.use { BitmapFactory.decodeStream(it) }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}

@Composable
fun rememberWebAppIcon(webApp: WebAppItem): ImageBitmap? {
    val context = LocalContext.current
    var icon by remember(webApp.id, webApp.url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(webApp.id, webApp.url) {
        icon = WebAppIconCache.getOrFetch(context, webApp)
    }
    return icon
}
