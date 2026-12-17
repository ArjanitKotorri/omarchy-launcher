package com.omarchy.launcher

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.omarchy.launcher.data.WorkspaceSessionManager
import com.omarchy.launcher.theme.OmarchyPalette
import com.omarchy.launcher.theme.OmarchyTheme
import com.omarchy.launcher.theme.OmarchyThemeParser

/**
 * Omarchy-themed Custom Web App & Link Container.
 * Launches Web Apps and Feed links inside a sleek, `colors.toml`-styled frame instead of
 * jarring stock Chrome chrome, with Back, Reload, and Open-in-Browser actions.
 */
class OmarchyWebActivity : ComponentActivity() {

    private var activeUrl: String = "https://omarchy.org"
    private var activeTitle: String = "Omarchy"
    private var activeThemeSlug: String = "tokyo-night"
    private var webViewInstance: WebView? = null

    private val webMediaBridge = object : com.omarchy.launcher.media.OmarchyMediaEngine.WebAppMediaBridge {
        override val url: String get() = activeUrl
        override val title: String get() = activeTitle
        override fun togglePlayPause() {
            runOnUiThread {
                webViewInstance?.evaluateJavascript(
                    "(function(){var els=document.querySelectorAll('video,audio');for(var i=0;i<els.length;i++){if(!els[i].paused){els[i].pause();return;} } if(els.length>0){els[0].play();}})();",
                    null,
                )
            }
        }
        override fun bringToFront(context: Context) {
            launch(context, activeUrl, activeTitle, activeThemeSlug)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        hideSystemStatusBar()

        val initialUrl = intent.getStringExtra(EXTRA_URL) ?: "https://omarchy.org"
        val initialTitle = intent.getStringExtra(EXTRA_TITLE) ?: initialUrl
        val themeSlug = intent.getStringExtra(EXTRA_THEME_SLUG) ?: "tokyo-night"
        activeUrl = initialUrl
        activeTitle = initialTitle
        activeThemeSlug = themeSlug
        activeInstance = this
        WorkspaceSessionManager.onWebAppOpened(activeUrl, activeTitle, activeThemeSlug)
        val palette = OmarchyThemeParser.loadAllBundledThemes(this)
            .find { it.slug == themeSlug }
            ?: OmarchyPalette.DefaultTokyoNight

        setContent {
            var pageTitle by remember { mutableStateOf(initialTitle) }
            var currentUrl by remember { mutableStateOf(initialUrl) }
            var loadProgress by remember { mutableIntStateOf(0) }
            var webViewRef by remember { mutableStateOf<WebView?>(null) }

            val topSafeDp = remember {
                val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
                val statusPx = if (resId > 0) resources.getDimensionPixelSize(resId) else 0
                val statusDp = statusPx / resources.displayMetrics.density
                maxOf(statusDp, 44f).dp + 12.dp
            }

            OmarchyTheme(palette = palette) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.background)
                        .padding(top = topSafeDp, start = 9.dp, end = 9.dp, bottom = 8.dp),
                ) {
                    // Sleek Omarchy Web App Header Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.background)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = palette.accent,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable {
                                    val wv = webViewRef
                                    if (wv != null && wv.canGoBack()) {
                                        wv.goBack()
                                    } else {
                                        closeAndFinish()
                                    }
                                },
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pageTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.brightForeground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = currentUrl.removePrefix("https://").removePrefix("http://"),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.foreground.copy(alpha = 0.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reload",
                            tint = palette.foreground.copy(alpha = 0.8f),
                            modifier = Modifier
                                .size(19.dp)
                                .clickable { webViewRef?.reload() },
                        )

                        Icon(
                            imageVector = Icons.Rounded.OpenInBrowser,
                            contentDescription = "Open in external browser",
                            tint = palette.cyan,
                            modifier = Modifier
                                .size(19.dp)
                                .clickable {
                                    runCatching {
                                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
                                    }
                                },
                        )

                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = palette.red,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { closeAndFinish() },
                        )
                    }

                    if (loadProgress in 1..99) {
                        LinearProgressIndicator(
                            progress = { loadProgress / 100f },
                            color = palette.accent,
                            trackColor = palette.darkerBackground,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                        )
                    } else {
                        HorizontalDivider(thickness = 1.dp, color = palette.accent.copy(alpha = 0.35f))
                    }

                    // Embedded Mobile WebView
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    )
                                    setBackgroundColor(AndroidColor.parseColor("#1A1B26"))
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                                    settings.useWideViewPort = true
                                    settings.loadWithOverviewMode = true
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            if (!url.isNullOrBlank()) currentUrl = url
                                            val t = view?.title
                                            if (!t.isNullOrBlank()) pageTitle = t
                                        }
                                    }
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                            loadProgress = newProgress
                                        }
                                    }
                                    loadUrl(initialUrl)
                                    webViewRef = this
                                    webViewInstance = this
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val nextUrl = intent.getStringExtra(EXTRA_URL) ?: return
        val nextTitle = intent.getStringExtra(EXTRA_TITLE) ?: nextUrl
        val nextTheme = intent.getStringExtra(EXTRA_THEME_SLUG) ?: activeThemeSlug
        val urlChanged = nextUrl != activeUrl
        activeUrl = nextUrl
        activeTitle = nextTitle
        activeThemeSlug = nextTheme
        WorkspaceSessionManager.onWebAppOpened(activeUrl, activeTitle, activeThemeSlug)
        if (urlChanged) {
            webViewInstance?.loadUrl(nextUrl)
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemStatusBar()
        WorkspaceSessionManager.onWebAppOpened(activeUrl, activeTitle, activeThemeSlug)
        com.omarchy.launcher.media.OmarchyMediaEngine.registerWebAppBridge(webMediaBridge)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemStatusBar()
    }

    override fun onDestroy() {
        com.omarchy.launcher.media.OmarchyMediaEngine.unregisterWebAppBridge(webMediaBridge)
        if (activeInstance === this) {
            activeInstance = null
        }
        if (isFinishing) {
            WorkspaceSessionManager.closeWorkspace(WorkspaceSessionManager.webAppKey(activeUrl))
        }
        super.onDestroy()
    }

    private fun closeAndFinish() {
        WorkspaceSessionManager.closeWorkspace(WorkspaceSessionManager.webAppKey(activeUrl))
        finishAndRemoveTask()
    }

    private fun hideSystemStatusBar() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars())
    }

    companion object {
        private const val EXTRA_URL = "url"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_THEME_SLUG = "theme_slug"

        @Volatile
        private var activeInstance: OmarchyWebActivity? = null

        fun closeTaskIfOpen() {
            activeInstance?.let { act ->
                act.runOnUiThread {
                    runCatching { act.finishAndRemoveTask() }
                }
            }
        }

        fun launch(context: Context, url: String, title: String, themeSlug: String) {
            val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
            val intent = Intent(context, OmarchyWebActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                putExtra(EXTRA_URL, normalized)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_THEME_SLUG, themeSlug)
            }
            val fadeAnim = ActivityOptions.makeCustomAnimation(
                context,
                R.anim.omarchy_ws_fade_in,
                R.anim.omarchy_ws_fade_out,
            ).toBundle()
            context.startActivity(intent, fadeAnim)
        }
    }
}
