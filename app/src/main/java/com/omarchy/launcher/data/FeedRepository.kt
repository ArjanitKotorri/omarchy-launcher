package com.omarchy.launcher.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Xml
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL

@Immutable
data class FeedSource(
    val id: String,
    val name: String,
    val url: String,
)

@Immutable
data class FeedPost(
    val title: String,
    val link: String,
    val sourceName: String,
    val publishedLabel: String,
)

/**
 * Lightweight, zero-dependency RSS 2.0 & Atom feed fetcher with HTML auto-discovery.
 * Paste either a direct RSS/Atom URL or a regular website URL (e.g. `https://archlinux.org`)
 * and this will automatically discover its `<link rel="alternate" type="application/rss+xml">`.
 */
class FeedRepository(private val context: Context) {

    suspend fun fetchAllFeeds(sources: List<FeedSource>): List<FeedPost> = withContext(Dispatchers.IO) {
        coroutineScope {
            val perSource = sources.map { source ->
                async {
                    runCatching { fetchSingleFeed(source) }.getOrDefault(emptyList())
                }
            }.awaitAll()
            // Interleave across sources round-robin so "All" mixes every site cleanly!
            val maxLen = perSource.maxOfOrNull { it.size } ?: 0
            buildList {
                for (i in 0 until maxLen) {
                    for (list in perSource) {
                        if (i < list.size) add(list[i])
                    }
                }
            }
        }
    }

    /** Resolves a user-entered URL (auto-discovering RSS/Atom link if needed) and returns a FeedSource. */
    suspend fun resolveFeedSource(rawUrl: String, customName: String? = null): Result<FeedSource> =
        withContext(Dispatchers.IO) {
            runCatching {
                val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
                    rawUrl.trim()
                } else {
                    "https://${rawUrl.trim()}"
                }
                val body = httpGet(normalized)
                val looksLikeFeed = body.contains("<rss", ignoreCase = true) ||
                    body.contains("<feed", ignoreCase = true) ||
                    body.contains("<rdf:RDF", ignoreCase = true)

                val finalUrl = if (looksLikeFeed) {
                    normalized
                } else {
                    discoverFeedUrl(normalized, body)
                        ?: error("No RSS/Atom feed found at $normalized")
                }

                val feedXml = if (finalUrl == normalized) body else httpGet(finalUrl)
                val discoveredTitle = extractChannelTitle(feedXml)
                val hostFallback = runCatching { URL(finalUrl).host.removePrefix("www.") }.getOrDefault(finalUrl)

                FeedSource(
                    id = System.currentTimeMillis().toString(),
                    name = customName?.takeIf { it.isNotBlank() } ?: discoveredTitle ?: hostFallback,
                    url = finalUrl,
                )
            }
        }

    fun openUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }
    }

    suspend fun fetchFeedsPage(
        sources: List<FeedSource>,
        page: Int,
        existingLinks: Set<String>,
    ): List<FeedPost> = withContext(Dispatchers.IO) {
        coroutineScope {
            val perSource = sources.map { source ->
                async {
                    runCatching { fetchSingleFeedPage(source, page, existingLinks) }.getOrDefault(emptyList())
                }
            }.awaitAll()
            val maxLen = perSource.maxOfOrNull { it.size } ?: 0
            buildList {
                for (i in 0 until maxLen) {
                    for (list in perSource) {
                        if (i < list.size) add(list[i])
                    }
                }
            }.distinctBy { it.link }
        }
    }

    private fun fetchSingleFeed(source: FeedSource): List<FeedPost> {
        val xml = httpGet(source.url)
        return parseFeedXml(xml, source.name)
    }

    private fun fetchSingleFeedPage(
        source: FeedSource,
        page: Int,
        existingLinks: Set<String>,
    ): List<FeedPost> {
        val sep = if (source.url.contains('?')) '&' else '?'
        val candidates = buildList {
            if (source.url.contains("ycombinator.com", ignoreCase = true)) {
                add("https://hnrss.org/frontpage?count=${25 * page}")
                add("https://hnrss.org/newest?count=${25 * page}")
            }
            add("${source.url}${sep}paged=$page")
            add("${source.url}${sep}page=$page")
        }
        for (url in candidates) {
            val fresh = runCatching {
                val xml = httpGet(url)
                parseFeedXml(xml, source.name).filter { it.link !in existingLinks }
            }.getOrDefault(emptyList())
            if (fresh.isNotEmpty()) return fresh
        }
        return emptyList()
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "OmarchyLauncher/0.3 (Android RSS)")
        }
        return try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun discoverFeedUrl(baseUrl: String, html: String): String? {
        val linkRegex = Regex(
            """<link[^>]+type=["']application/(rss|atom)\+xml["'][^>]*>""",
            RegexOption.IGNORE_CASE,
        )
        val hrefRegex = Regex("""href=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val match = linkRegex.find(html) ?: return null
        val href = hrefRegex.find(match.value)?.groupValues?.getOrNull(1) ?: return null
        return runCatching { URL(URL(baseUrl), href).toString() }.getOrNull()
    }

    private fun extractChannelTitle(xml: String): String? {
        val match = Regex("""<title[^>]*>(?:<!\[CDATA\[)?([^<\]]+)""", RegexOption.IGNORE_CASE)
            .find(xml)
        return match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun parseFeedXml(xml: String, sourceName: String): List<FeedPost> {
        val posts = mutableListOf<FeedPost>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var inItem = false
        var title = ""
        var link = ""
        var pubDate = ""
        var currentTag = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.lowercase()
                    currentTag = tag
                    if (tag == "item" || tag == "entry") {
                        inItem = true
                        title = ""
                        link = ""
                        pubDate = ""
                    } else if (inItem && tag == "link") {
                        // Atom uses <link href="..."/>
                        val href = parser.getAttributeValue(null, "href")
                        if (!href.isNullOrBlank() && link.isBlank()) {
                            link = href.trim()
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inItem) {
                        val text = parser.text?.trim().orEmpty()
                        if (text.isNotEmpty()) {
                            when (currentTag) {
                                "title" -> if (title.isBlank()) title = decodeHtmlEntities(text)
                                "link" -> if (link.isBlank()) link = text
                                "pubdate", "published", "updated" -> if (pubDate.isBlank()) {
                                    pubDate = text.take(16)
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.lowercase()
                    if (tag == "item" || tag == "entry") {
                        inItem = false
                        if (title.isNotBlank() && link.isNotBlank()) {
                            posts += FeedPost(
                                title = title,
                                link = link,
                                sourceName = sourceName,
                                publishedLabel = pubDate,
                            )
                        }
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return posts
    }

    private fun decodeHtmlEntities(text: String): String {
        return text
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
    }

    companion object {
        val DefaultFeeds = listOf(
            FeedSource("hn", "Hacker News", "https://hnrss.org/frontpage"),
            FeedSource("arch", "Arch Linux", "https://archlinux.org/feeds/news/"),
        )
    }
}
