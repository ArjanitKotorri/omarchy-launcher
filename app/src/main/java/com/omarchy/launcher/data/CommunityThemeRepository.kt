package com.omarchy.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.omarchy.launcher.theme.CustomThemeConfig
import com.omarchy.launcher.theme.clearWallpaperCache
import com.omarchy.launcher.theme.customWallpaperDir
import com.omarchy.launcher.theme.extractColorsFromBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

@Immutable
data class CommunityThemeEntry(
    val slug: String,
    val name: String,
    val repoUrl: String,
    val previewUrl: String,
)

/**
 * Fetches & installs community themes directly from https://omarchy.org/themes/
 * (matching Omarchy Linux's `Install > Style > Themes` experience on mobile).
 */
object CommunityThemeRepository {
    private const val CATALOG_URL = "https://omarchy.org/themes/"
    private var cachedCatalog: List<CommunityThemeEntry> = emptyList()
    private val previewCache = LruCache<String, ImageBitmap>(28)

    private val cardRegex = Regex(
        """<a\s+href="(https://github\.com/[^"]+)"[^>]*>\s*<img\s+src="([^"]+)"[^>]*/>\s*<span[^>]*>([^<]+)</span>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    suspend fun fetchCatalog(forceRefresh: Boolean = false): List<CommunityThemeEntry> {
        if (cachedCatalog.isNotEmpty() && !forceRefresh) return cachedCatalog
        return withContext(Dispatchers.IO) {
            val html = httpGetText(CATALOG_URL) ?: return@withContext cachedCatalog
            val parsed = cardRegex.findAll(html).mapNotNull { m ->
                val repo = m.groupValues[1].trim().trimEnd('/')
                val rawPreview = m.groupValues[2].trim()
                val name = m.groupValues[3].trim()
                if (name.isEmpty() || !repo.contains("github.com/")) return@mapNotNull null
                val preview = if (rawPreview.startsWith("http")) {
                    rawPreview
                } else {
                    "https://omarchy.org${if (rawPreview.startsWith("/")) rawPreview else "/$rawPreview"}"
                }
                val cleanSlug = "custom-comm-${name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')}"
                CommunityThemeEntry(
                    slug = cleanSlug,
                    name = name,
                    repoUrl = repo,
                    previewUrl = preview,
                )
            }.distinctBy { it.repoUrl }.toList()

            if (parsed.isNotEmpty()) {
                cachedCatalog = parsed
            }
            cachedCatalog
        }
    }

    suspend fun loadPreviewBitmap(previewUrl: String): ImageBitmap? {
        previewCache.get(previewUrl)?.let { return it }
        return withContext(Dispatchers.IO) {
            val bytes = httpGetBytes(previewUrl) ?: return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while ((bounds.outWidth / sample) > 480 || (bounds.outHeight / sample) > 480) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@withContext null
            val img = bmp.asImageBitmap()
            previewCache.put(previewUrl, img)
            img
        }
    }

    /**
     * Downloads a community theme's `colors.toml` + wallpapers from GitHub, saves them locally,
     * and returns a ready-to-activate `CustomThemeConfig`.
     */
    suspend fun installTheme(
        context: Context,
        entry: CommunityThemeEntry,
    ): CustomThemeConfig? = withContext(Dispatchers.IO) {
        val ownerRepo = extractOwnerRepo(entry.repoUrl) ?: return@withContext null
        val (owner, repo) = ownerRepo

        // 1. Try downloading official `colors.toml` from main or master branch
        val tomlText = httpGetText("https://raw.githubusercontent.com/$owner/$repo/main/colors.toml")
            ?: httpGetText("https://raw.githubusercontent.com/$owner/$repo/master/colors.toml")

        // 2. Download up to 4 wallpapers from `backgrounds/` (falling back to preview image)
        val dir = customWallpaperDir(context, entry.slug)
        if (dir.exists()) dir.deleteRecursively()
        dir.mkdirs()

        val wallpaperUrls = fetchBackgroundImageUrls(owner, repo).take(4)
        var firstDecodedBitmap: Bitmap? = null
        var savedCount = 0

        val urlsToDownload = wallpaperUrls.ifEmpty { listOf(entry.previewUrl) }
        urlsToDownload.forEachIndexed { idx, imgUrl ->
            val bytes = httpGetBytes(imgUrl) ?: return@forEachIndexed
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while ((bounds.outHeight / sample) > 2200 && (bounds.outWidth / sample) > 2200) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@runCatching
                val outFile = File(dir, "bg_${idx.toString().padStart(2, '0')}.jpg")
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 90, fos)
                }
                if (firstDecodedBitmap == null) {
                    firstDecodedBitmap = bmp
                } else {
                    bmp.recycle()
                }
                savedCount++
            }
        }

        clearWallpaperCache()

        // 3. Build theme palette from colors.toml OR auto-extract from first wallpaper
        val config = if (!tomlText.isNullOrBlank()) {
            parseColorsTomlToCustom(entry.slug, entry.name, tomlText)
        } else {
            val extracted = firstDecodedBitmap?.let { extractColorsFromBitmap(it) }
            CustomThemeConfig(
                slug = entry.slug,
                displayName = entry.name,
                backgroundHex = extracted?.backgroundHex ?: "#14161F",
                foregroundHex = extracted?.foregroundHex ?: "#D8DEE9",
                accentHex = extracted?.accentHex ?: "#7AA2F7",
                isDark = extracted?.isDark ?: true,
            )
        }

        firstDecodedBitmap?.recycle()
        if (savedCount == 0 && tomlText.isNullOrBlank()) return@withContext null
        config
    }

    private fun parseColorsTomlToCustom(slug: String, name: String, toml: String): CustomThemeConfig {
        val values = mutableMapOf<String, String>()
        toml.lineSequence().forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach
            val eq = trimmed.indexOf('=')
            if (eq <= 0) return@forEach
            val key = trimmed.substring(0, eq).trim().lowercase()
            val v = trimmed.substring(eq + 1).trim().trim('"', '\'')
            values[key] = v
        }
        val bg = values["background"] ?: "#14161F"
        val fg = values["bright_foreground"] ?: values["foreground"] ?: "#D8DEE9"
        val acc = values["accent"] ?: values["cyan"] ?: values["blue"] ?: "#7AA2F7"
        val mode = values["mode"]?.lowercase()
        val isDark = if (mode != null) mode != "light" else !isLightHex(bg)
        return CustomThemeConfig(
            slug = slug,
            displayName = name,
            backgroundHex = bg,
            foregroundHex = fg,
            accentHex = acc,
            isDark = isDark,
        )
    }

    private fun isLightHex(hex: String): Boolean {
        val clean = hex.trim().removePrefix("#")
        if (clean.length != 6) return false
        val rgb = clean.toLongOrNull(16) ?: return false
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        return (0.299 * r + 0.587 * g + 0.114 * b) > 155.0
    }

    private fun fetchBackgroundImageUrls(owner: String, repo: String): List<String> {
        val jsonStr = httpGetText("https://api.github.com/repos/$owner/$repo/contents/backgrounds")
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(jsonStr)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val type = obj.optString("type")
                    val name = obj.optString("name").lowercase()
                    val dl = obj.optString("download_url")
                    if (type == "file" && dl.isNotBlank() &&
                        (name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png") || name.endsWith(".webp"))
                    ) {
                        add(dl)
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun extractOwnerRepo(repoUrl: String): Pair<String, String>? {
        val clean = repoUrl.removePrefix("https://").removePrefix("http://").trimEnd('/')
        val parts = clean.split("/")
        val ghIdx = parts.indexOfFirst { it.equals("github.com", ignoreCase = true) }
        if (ghIdx < 0 || parts.size < ghIdx + 3) return null
        return parts[ghIdx + 1] to parts[ghIdx + 2].removeSuffix(".git")
    }

    private fun httpGetText(urlStr: String): String? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "OmarchyLauncher/1.0")
            setRequestProperty("Accept", "application/vnd.github+json, text/html, */*")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun httpGetBytes(urlStr: String): ByteArray? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 12000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "OmarchyLauncher/1.0")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}
