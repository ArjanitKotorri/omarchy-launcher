package com.omarchy.launcher.data

import android.app.ActivityOptions
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.provider.Settings
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.omarchy.launcher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppRepository(private val context: Context) {

    suspend fun loadInstalledApps(): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val iconSizePx = (40 * context.resources.displayMetrics.density).toInt().coerceIn(48, 128)
        val resolveInfos = pm.queryIntentActivities(intent, 0)
        resolveInfos
            .mapNotNull { info ->
                val activityInfo = info.activityInfo ?: return@mapNotNull null
                if (activityInfo.packageName == context.packageName) return@mapNotNull null
                val iconBitmap = runCatching {
                    info.loadIcon(pm)
                        ?.toBitmap(width = iconSizePx, height = iconSizePx)
                        ?.asImageBitmap()
                }.getOrNull()
                AppInfo(
                    label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                        .ifEmpty { activityInfo.packageName },
                    packageName = activityInfo.packageName,
                    activityName = activityInfo.name,
                    icon = iconBitmap,
                )
            }
            .distinctBy { "${it.packageName}/${it.activityName}" }
            .sortedBy { it.label.lowercase() }
    }

    fun launchApp(app: AppInfo): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(app.packageName, app.activityName)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
            val options = ShizukuTaskEngine.buildHyprlandLaunchBundle(context)
            if (options != null) {
                context.startActivity(intent, options)
            } else {
                context.startActivity(intent)
            }
            ShizukuTaskEngine.scheduleHyprlandResize(context, app.packageName)
            WorkspaceSessionManager.onAppOpened(context, app.packageName)
            com.omarchy.launcher.gesture.OmarchyGestureService.notifyAppLaunched()
            true
        }.getOrDefault(false)
    }

    /** Explicitly launches an app fullscreen on Display 0 (used when popping out of a VirtualDisplay tile). */
    fun launchAppOnDefaultDisplay(app: AppInfo): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(app.packageName, app.activityName)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
            val opts = android.app.ActivityOptions.makeBasic().apply {
                launchDisplayId = android.view.Display.DEFAULT_DISPLAY
            }.toBundle()
            context.startActivity(intent, opts)
            true
        }.getOrDefault(false)
    }

    /** Launches an app into Xiaomi HyperOS's native Floating Window / Pop-Up (`WINDOWING_MODE_FREEFORM = 5`). */
    fun launchAppFloating(app: AppInfo): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(app.packageName, app.activityName)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
            }
            val options = ShizukuTaskEngine.buildFloatingLaunchBundle(context)
            if (options != null) {
                context.startActivity(intent, options)
            } else {
                context.startActivity(intent)
            }
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }

    fun openSystemSettings(action: String) {
        runCatching {
            val intent = Intent(action).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }
    }

    fun openWebSearch(query: String) {
        val encoded = Uri.encode(query)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://duckduckgo.com/?q=$encoded")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { context.startActivity(intent) }
    }

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Returns recently used launchable apps ordered by most recently active (for Omarchy Super+Tab Switcher). */
    suspend fun loadRecentApps(allApps: List<AppInfo>): List<AppInfo> = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission()) return@withContext emptyList()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 1000L * 60 * 60 * 24, now)
            .orEmpty()
            .filter { it.lastTimeUsed > 0L && it.packageName != context.packageName }
            .sortedByDescending { it.lastTimeUsed }

        val byPkg = allApps.associateBy { it.packageName }
        stats.mapNotNull { byPkg[it.packageName] }
            .distinctBy { it.packageName }
            .take(12)
    }

    fun uninstallApp(packageName: String) {
        val opened = runCatching {
            val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!opened) {
            runCatching {
                val info = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(info)
            }
        }
    }

    /**
     * Opens a distraction-free search query (or direct URL) inside Brave Browser
     * (`com.brave.browser` / beta / nightly), falling back to the default browser if Brave is absent.
     */
    fun openBraveFocusSearch(
        rawInput: String,
        engine: com.omarchy.launcher.ui.search.FocusSearchEngine,
    ) {
        val clean = rawInput.trim()
        if (clean.isEmpty()) return

        val looksLikeUrl = !clean.contains(' ') && (
            clean.startsWith("http://", ignoreCase = true) ||
                clean.startsWith("https://", ignoreCase = true) ||
                Regex("""^[a-zA-Z0-9-]+(\.[a-zA-Z]{2,})+(/.*)?$""").matches(clean)
            )
        val targetUrl = if (looksLikeUrl) {
            if (clean.startsWith("http://", true) || clean.startsWith("https://", true)) clean else "https://$clean"
        } else {
            val encoded = java.net.URLEncoder.encode(clean, "UTF-8")
            when (engine) {
                com.omarchy.launcher.ui.search.FocusSearchEngine.BRAVE -> "https://search.brave.com/search?q=$encoded"
                com.omarchy.launcher.ui.search.FocusSearchEngine.DDG -> "https://duckduckgo.com/?q=$encoded"
                com.omarchy.launcher.ui.search.FocusSearchEngine.GOOGLE -> "https://www.google.com/search?q=$encoded"
            }
        }

        val bravePackages = listOf(
            "com.brave.browser",
            "com.brave.browser_beta",
            "com.brave.browser_nightly",
        )
        val installedBrave = bravePackages.firstOrNull { pkg ->
            runCatching { context.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)
        }

        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (installedBrave != null) setPackage(installedBrave)
        }
        runCatching {
            val options = ShizukuTaskEngine.buildHyprlandLaunchBundle(context)
            if (options != null) {
                context.startActivity(intent, options)
            } else {
                context.startActivity(intent)
            }
            if (installedBrave != null) {
                WorkspaceSessionManager.onAppOpened(
                    context = context,
                    packageName = installedBrave,
                    labelHint = "Brave",
                    explicitLaunch = true,
                )
            }
        }
    }
}
