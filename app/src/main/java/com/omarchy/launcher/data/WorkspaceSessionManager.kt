package com.omarchy.launcher.data

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import com.omarchy.launcher.MainActivity
import com.omarchy.launcher.OmarchyWebActivity
import com.omarchy.launcher.R
import com.omarchy.launcher.gesture.OmarchyGestureService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class DynamicAppWorkspace(
    val number: Int, // Starts at 2 (0=N/Feeds, 1=Home Desktop)
    val packageName: String,
    val label: String,
    val webUrl: String? = null,
    val themeSlug: String? = null,
    val splitPackageName: String? = null,
    val splitLabel: String? = null,
)

/**
 * Hyprland-style Dynamic App Workspaces manager.
 *
 * Every app you open gets its own numbered workspace (`3`, `4`, `5`...) shown live on both
 * the Home Waybar and the Persistent Waybar inside apps.
 * - Tap any workspace number (or swipe left/right on the Waybar) to jump straight to that app or Home.
 * - Long-press a workspace number (or close it from the switcher) to remove it from the Waybar.
 */
object WorkspaceSessionManager {

    private val _openWorkspaces = MutableStateFlow<List<DynamicAppWorkspace>>(emptyList())
    val openWorkspaces: StateFlow<List<DynamicAppWorkspace>> = _openWorkspaces.asStateFlow()

    private val _activeAppPackage = MutableStateFlow<String?>(null)
    val activeAppPackage: StateFlow<String?> = _activeAppPackage.asStateFlow()

    @Volatile
    private var activeHomePage: Int = 1

    @Volatile
    private var pendingHomeWorkspace: Int = -1

    @Volatile
    var focusedTiledPackage: String? = null

    fun consumePendingHomeWorkspace(): Int {
        val v = pendingHomeWorkspace
        pendingHomeWorkspace = -1
        return v
    }

    // Prevents dying-window accessibility events right after dismissing an app in Recents
    // from accidentally re-adding the just-closed app back onto the Waybar!
    private val recentlyClosedAt = mutableMapOf<String, Long>()
    private val reTilingUntil = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private const val REOPEN_COOLDOWN_MS = 2500L

    private const val PREFS_NAME = "omarchy_workspaces"
    private const val KEY_LIST = "open_workspaces_json"

    @Volatile
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        val appCtx = context.applicationContext
        val p = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = p
        if (_openWorkspaces.value.isEmpty()) {
            val raw = p.getString(KEY_LIST, null) ?: return
            runCatching {
                val arr = JSONArray(raw)
                val restored = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val pkg = obj.optString("pkg").takeIf { it.isNotBlank() } ?: continue
                        val lbl = obj.optString("lbl").ifBlank { pkg.substringAfterLast('.') }
                        val webUrl = obj.optString("url").takeIf { it.isNotBlank() }
                        val slug = obj.optString("slug").takeIf { it.isNotBlank() }
                        // Drop uninstalled apps on restore
                        if (webUrl == null && appCtx.packageManager.getLaunchIntentForPackage(pkg) == null) {
                            continue
                        }
                        add(
                            DynamicAppWorkspace(
                                number = 2 + size,
                                packageName = pkg,
                                label = lbl,
                                webUrl = webUrl,
                                themeSlug = slug,
                            ),
                        )
                    }
                }
                if (restored.isNotEmpty()) {
                    _openWorkspaces.value = restored
                }
            }
        }
    }

    private fun persist() {
        val p = prefs ?: return
        runCatching {
            val arr = JSONArray()
            _openWorkspaces.value.forEach { ws ->
                arr.put(
                    JSONObject().apply {
                        put("pkg", ws.packageName)
                        put("lbl", ws.label)
                        if (ws.webUrl != null) put("url", ws.webUrl)
                        if (ws.themeSlug != null) put("slug", ws.themeSlug)
                    },
                )
            }
            p.edit().putString(KEY_LIST, arr.toString()).apply()
        }
    }

    fun setActiveHomePage(page: Int) {
        activeHomePage = page.coerceAtLeast(0)
    }

    fun onAppOpened(
        context: Context,
        packageName: String,
        labelHint: String? = null,
        explicitLaunch: Boolean = false,
    ) {
        if (packageName == context.packageName ||
            packageName == "com.android.systemui" ||
            packageName == "com.android.launcher3" ||
            packageName == "com.google.android.apps.nexuslauncher" ||
            packageName == "com.miui.home" ||
            packageName == "com.mi.android.globallauncher" ||
            packageName.contains("inputmethod") ||
            packageName.contains("keyboard") ||
            packageName.contains("permissioncontroller") ||
            packageName.contains("packageinstaller") ||
            packageName.contains("intentresolver")
        ) {
            return
        }

        // Only register real launchable user apps (never non-launchable system overlays/dialogs
        // that would block `‹` / `›` workspace switching!)
        if (!explicitLaunch && context.packageManager.getLaunchIntentForPackage(packageName) == null) {
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (!explicitLaunch) {
            val closedTs = recentlyClosedAt[packageName]
            if (closedTs != null && (now - closedTs) < REOPEN_COOLDOWN_MS) {
                return
            }
        } else {
            recentlyClosedAt.remove(packageName)
        }

        val current = _openWorkspaces.value
        val existing = current.find { it.packageName == packageName }
        if (existing == null) {
            val resolvedLabel = labelHint ?: runCatching {
                val pm = context.packageManager
                val ai = pm.getApplicationInfo(packageName, 0)
                pm.getApplicationLabel(ai).toString()
            }.getOrDefault(packageName.substringAfterLast('.'))

            val nextList = (current + DynamicAppWorkspace(
                number = 2 + current.size,
                packageName = packageName,
                label = resolvedLabel,
            )).mapIndexed { idx, item -> item.copy(number = 2 + idx) }

            _openWorkspaces.value = nextList
            persist()
        }
        _activeAppPackage.value = packageName
    }

    /**
     * Two-way Recents discovery: if Android System Recents has a real launchable app open
     * (e.g. opened before a launcher restart) that isn't in our Waybar list yet, register it
     * silently without stealing `_activeAppPackage` or overriding recent-close cooldowns.
     */
    fun onAppDiscoveredInRecents(
        context: Context,
        packageName: String,
        label: String,
    ) {
        if (packageName == context.packageName) return
        val now = SystemClock.elapsedRealtime()
        val closedTs = recentlyClosedAt[packageName]
        if (closedTs != null && (now - closedTs) < REOPEN_COOLDOWN_MS) return
        val current = _openWorkspaces.value
        if (current.any { it.packageName == packageName }) return
        if (context.packageManager.getLaunchIntentForPackage(packageName) == null) return

        val nextList = (current + DynamicAppWorkspace(
            number = 2 + current.size,
            packageName = packageName,
            label = label,
        )).mapIndexed { idx, item -> item.copy(number = 2 + idx) }
        _openWorkspaces.value = nextList
        persist()
        OmarchyGestureService.invalidateWaybar()
    }

    /**
     * Exact 1-to-1 OS sync via Shizuku (`IActivityTaskManager.getRecentTasks`).
     * Runs on demand (never polled in background) so idle battery usage is 0%.
     */
    fun syncFromShizuku(context: Context): Boolean {
        val liveTasks = ShizukuTaskEngine.getLiveRecentTasks(context) ?: return false
        val now = SystemClock.elapsedRealtime()
        val livePkgs = liveTasks.mapTo(mutableSetOf()) { it.packageName }
        val existingByPkg = _openWorkspaces.value.associateBy { it.packageName }
        val activeSplitBottomPkgs = _openWorkspaces.value.mapNotNull { it.splitPackageName }.toSet()
        // Preserve web apps, active VirtualDisplay tiles, and any app mid-transition via [⊡] reTileWorkspace!
        val preserved = _openWorkspaces.value.filter { ws ->
            ws.webUrl != null ||
                (ws.packageName !in livePkgs && (
                    com.omarchy.launcher.compositor.HyprlandCompositorManager.getDisplayId(ws.packageName) > 0 ||
                        (reTilingUntil[ws.packageName] ?: 0L) > now
                    ))
        }
        val osEntries = liveTasks
            .filterNot { it.packageName in activeSplitBottomPkgs }
            .map { t ->
                val prev = existingByPkg[t.packageName]
                DynamicAppWorkspace(
                    number = 2,
                    packageName = t.packageName,
                    label = t.label,
                    splitPackageName = prev?.splitPackageName,
                    splitLabel = prev?.splitLabel,
                )
            }
        val merged = (osEntries + preserved).mapIndexed { idx, item ->
            item.copy(number = 2 + idx)
        }
        if (merged != _openWorkspaces.value) {
            _openWorkspaces.value = merged
            persist()
            OmarchyGestureService.invalidateWaybar()
        }
        return true
    }

    fun webAppKey(url: String): String = "webapp:$url"

    fun onWebAppOpened(
        url: String,
        title: String,
        themeSlug: String,
    ) {
        val key = webAppKey(url)
        recentlyClosedAt.remove(key)
        val current = _openWorkspaces.value
        val existing = current.find { it.packageName == key }
        if (existing == null) {
            val nextList = (current + DynamicAppWorkspace(
                number = 2 + current.size,
                packageName = key,
                label = title.ifBlank { url.removePrefix("https://").removePrefix("http://") },
                webUrl = url,
                themeSlug = themeSlug,
            )).mapIndexed { idx, item -> item.copy(number = 2 + idx) }
            _openWorkspaces.value = nextList
            persist()
        }
        _activeAppPackage.value = key
        OmarchyGestureService.notifyAppLaunched()
    }

    fun onReturnedHome() {
        _activeAppPackage.value = null
    }

    fun closeWorkspace(packageName: String) {
        recentlyClosedAt[packageName] = SystemClock.elapsedRealtime()
        val closingWs = _openWorkspaces.value.find { it.packageName == packageName }
        closingWs?.splitPackageName?.let { sp ->
            recentlyClosedAt[sp] = SystemClock.elapsedRealtime()
            com.omarchy.launcher.compositor.HyprlandCompositorManager.releaseSession(sp)
            com.omarchy.launcher.compositor.WorkspaceSnapshotCache.evict(sp)
        }
        com.omarchy.launcher.compositor.WorkspaceSnapshotCache.evict(packageName)
        val next = _openWorkspaces.value
            .filterNot { it.packageName == packageName }
            .mapIndexed { idx, item -> item.copy(number = 2 + idx) }
        _openWorkspaces.value = next
        if (_activeAppPackage.value == packageName) {
            _activeAppPackage.value = null
        }
        persist()
        OmarchyGestureService.invalidateWaybar()
    }

    fun clearAllWorkspaces() {
        val now = SystemClock.elapsedRealtime()
        _openWorkspaces.value.forEach { ws ->
            recentlyClosedAt[ws.packageName] = now
            ws.splitPackageName?.let { recentlyClosedAt[it] = now }
        }
        com.omarchy.launcher.compositor.WorkspaceSnapshotCache.clearAll()
        if (_openWorkspaces.value.isNotEmpty()) {
            _openWorkspaces.value = emptyList()
        }
        _activeAppPackage.value = null
        persist()
        OmarchyGestureService.invalidateWaybar()
    }

    fun getActiveWorkspaceNumber(): Int {
        val pkg = _activeAppPackage.value ?: return activeHomePage
        return _openWorkspaces.value.find { it.packageName == pkg }?.number ?: activeHomePage
    }

    /**
     * Lifecycle-safe restore: moves a Display-0 fullscreen app cleanly back into our live
     * Hyprland VirtualDisplay tile (with 8.5dp gaps). Safe to call from MainActivity,
     * OmarchyOverlayActivity, or the persistent Waybar!
     */
    /**
     * Lifecycle-safe pop-out: tears down the VirtualDisplay tile and immediately launches
     * `packageName` native fullscreen on Display 0. Safe to call directly from the Waybar!
     */
    fun popToFullscreen(context: Context, packageName: String) {
        val appCtx = context.applicationContext
        val ws = _openWorkspaces.value.find { it.packageName == packageName }
        reTilingUntil[packageName] = SystemClock.elapsedRealtime() + 4500L
        com.omarchy.launcher.compositor.HyprlandCompositorManager.markNativeBypassAndRelease(packageName) {
            val launchIntent = appCtx.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED,
                )
                val opts = ActivityOptions.makeBasic().apply {
                    launchDisplayId = android.view.Display.DEFAULT_DISPLAY
                }.toBundle()
                runCatching { appCtx.startActivity(launchIntent, opts) }
                _activeAppPackage.value = packageName
                OmarchyGestureService.notifyAppLaunched()
            } else if (ws != null) {
                switchToWorkspaceNumber(appCtx, ws.number)
            }
        }
    }

    /**
     * Attaches `packageName` as the bottom Hyprland split pane on `workspaceNumber`.
     * If `packageName` was open as its own standalone workspace, merges it cleanly into the split.
     */
    fun splitWorkspaceWith(workspaceNumber: Int, packageName: String, label: String): Int {
        recentlyClosedAt.remove(packageName)
        val current = _openWorkspaces.value
        val host = current.find { it.number == workspaceNumber } ?: return workspaceNumber
        if (host.packageName == packageName) return host.number
        // Release any previous bottom split pane on this workspace if replacing it
        host.splitPackageName?.takeIf { it != packageName }?.let { oldSplit ->
            com.omarchy.launcher.compositor.HyprlandCompositorManager.releaseSession(oldSplit)
        }
        val cleaned = current
            .filterNot { it.packageName == packageName && it.number != host.number }
            .map { ws ->
                if (ws.packageName == host.packageName) {
                    ws.copy(splitPackageName = packageName, splitLabel = label)
                } else if (ws.splitPackageName == packageName) {
                    ws.copy(splitPackageName = null, splitLabel = null)
                } else {
                    ws
                }
            }
            .mapIndexed { idx, item -> item.copy(number = 2 + idx) }
        _openWorkspaces.value = cleaned
        focusedTiledPackage = packageName
        persist()
        OmarchyGestureService.invalidateWaybar()
        return cleaned.find { it.packageName == host.packageName }?.number ?: workspaceNumber
    }

    /** Swaps Top <-> Bottom panes on a split Hyprland workspace. */
    fun swapSplitWorkspace(workspaceNumber: Int) {
        val updated = _openWorkspaces.value.map { ws ->
            val sp = ws.splitPackageName
            if (ws.number == workspaceNumber && sp != null) {
                ws.copy(
                    packageName = sp,
                    label = ws.splitLabel ?: sp.substringAfterLast('.'),
                    splitPackageName = ws.packageName,
                    splitLabel = ws.label,
                )
            } else {
                ws
            }
        }
        _openWorkspaces.value = updated
        persist()
        OmarchyGestureService.invalidateWaybar()
    }

    /** Closes either the bottom or top pane of a split workspace and expands the remaining pane to 100%. */
    fun closeSplitPane(context: Context, workspaceNumber: Int, closeBottom: Boolean) {
        val appCtx = context.applicationContext
        val ws = _openWorkspaces.value.find { it.number == workspaceNumber } ?: return
        val bottomPkg = ws.splitPackageName ?: return
        val pkgToClose = if (closeBottom) bottomPkg else ws.packageName
        recentlyClosedAt[pkgToClose] = SystemClock.elapsedRealtime()
        com.omarchy.launcher.compositor.HyprlandCompositorManager.releaseSession(pkgToClose)
        com.omarchy.launcher.compositor.WorkspaceSnapshotCache.evict(pkgToClose)
        val updated = _openWorkspaces.value.map { item ->
            if (item.number != workspaceNumber) {
                item
            } else if (closeBottom) {
                item.copy(splitPackageName = null, splitLabel = null)
            } else {
                item.copy(
                    packageName = bottomPkg,
                    label = item.splitLabel ?: bottomPkg.substringAfterLast('.'),
                    splitPackageName = null,
                    splitLabel = null,
                )
            }
        }
        _openWorkspaces.value = updated
        focusedTiledPackage = updated.find { it.number == workspaceNumber }?.packageName
        persist()
        OmarchyGestureService.invalidateWaybar()
        Thread {
            if (ShizukuTaskEngine.isReady()) {
                ShizukuTaskEngine.removeTaskForPackage(appCtx, pkgToClose)
            }
        }.start()
    }

    /** Lifecycle-safe close from Waybar: if split, closes focused pane first; otherwise closes workspace. */
    fun closeWorkspaceFromWaybar(context: Context, packageName: String) {
        val appCtx = context.applicationContext
        val ws = _openWorkspaces.value.find { it.packageName == packageName || it.splitPackageName == packageName }
        if (ws != null && ws.splitPackageName != null && _activeAppPackage.value == null) {
            val closeBottom = focusedTiledPackage == null || focusedTiledPackage == ws.splitPackageName
            closeSplitPane(appCtx, ws.number, closeBottom = closeBottom)
            return
        }
        val wasThirdParty = _activeAppPackage.value == packageName
        com.omarchy.launcher.compositor.HyprlandCompositorManager.releaseSession(packageName)
        ws?.splitPackageName?.let {
            com.omarchy.launcher.compositor.HyprlandCompositorManager.releaseSession(it)
        }
        closeWorkspace(packageName)
        Thread {
            if (ShizukuTaskEngine.isReady()) {
                ShizukuTaskEngine.removeTaskForPackage(appCtx, packageName)
            }
        }.start()
        if (wasThirdParty || activeHomePage >= 2) {
            switchToWorkspaceNumber(appCtx, 1)
        }
    }

    fun reTileWorkspace(context: Context, packageName: String) {
        val appCtx = context.applicationContext
        val ws = _openWorkspaces.value.find { it.packageName == packageName } ?: return
        val wsNum = ws.number
        reTilingUntil[packageName] = SystemClock.elapsedRealtime() + 4500L
        pendingHomeWorkspace = wsNum
        activeHomePage = wsNum
        _activeAppPackage.value = null
        Thread {
            if (ShizukuTaskEngine.isReady()) {
                ShizukuTaskEngine.removeTaskForPackage(appCtx, packageName)
                runCatching { Thread.sleep(120L) }
            }
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                // Only send GLOBAL_ACTION_HOME if Display-0 app didn't already yield back to MainActivity —
                // NEVER send GLOBAL_ACTION_HOME after clearNativeBypass, or Android minimizes the new VirtualDisplay!
                if (!com.omarchy.launcher.MainActivity.isHomeForeground) {
                    OmarchyGestureService.minimizeToHome()
                }
                pendingHomeWorkspace = wsNum
                activeHomePage = wsNum
                _activeAppPackage.value = null
                OmarchyGestureService.notifyReturnedHome()
                OmarchyGestureService.updateHomePage(wsNum)
                // Now that Display 0 is cleanly back on MainActivity, clear native bypass so
                // WorkspacePager + HyprlandTiledAppSurface spin up the fresh VirtualDisplay undisturbed!
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    com.omarchy.launcher.compositor.HyprlandCompositorManager.clearNativeBypass(packageName)
                    val intent = Intent(appCtx, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(MainActivity.EXTRA_WORKSPACE_INDEX, wsNum)
                    }
                    runCatching { appCtx.startActivity(intent) }
                    OmarchyGestureService.invalidateWaybar()
                }, 140L)
            }
        }.start()
    }

    fun switchToWorkspaceNumber(context: Context, number: Int) {
        val currentNum = getActiveWorkspaceNumber()

        if (number <= 1) {
            if (number == currentNum && _activeAppPackage.value == null && com.omarchy.launcher.MainActivity.isHomeForeground) {
                return
            }
            val clamped = number.coerceIn(0, 1)
            activeHomePage = clamped
            pendingHomeWorkspace = clamped
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_WORKSPACE_INDEX, clamped)
            }
            if (currentNum <= 1 && _activeAppPackage.value == null && com.omarchy.launcher.MainActivity.isHomeForeground) {
                // Already on Home -> let Compose HorizontalPager animate smoothly without Activity flash
                context.startActivity(intent)
            } else {
                // Always trigger GLOBAL_ACTION_HOME when leaving a Display-0 fullscreen app so Android 16 /
                // HyperOS 3.0 BAL never blocks returning to MainActivity!
                OmarchyGestureService.minimizeToHome()
                val fadeAnim = ActivityOptions.makeCustomAnimation(
                    context,
                    R.anim.omarchy_ws_fade_in,
                    R.anim.omarchy_ws_fade_out,
                ).toBundle()
                runCatching { context.startActivity(intent, fadeAnim) }
                OmarchyGestureService.notifyReturnedHome()
                OmarchyGestureService.updateHomePage(clamped)
            }
            return
        }

        val target = _openWorkspaces.value.find { it.number == number } ?: return
        // If we are ALREADY inside that Display-0 app (MainActivity is NOT foreground), skip redundant relaunch
        if (_activeAppPackage.value == target.packageName && !com.omarchy.launcher.MainActivity.isHomeForeground) {
            return
        }
        if (target.webUrl != null) {
            OmarchyWebActivity.launch(
                context = context,
                url = target.webUrl,
                title = target.label,
                themeSlug = target.themeSlug ?: "tokyo-night",
            )
            _activeAppPackage.value = target.packageName
            OmarchyGestureService.notifyAppLaunched()
        } else if (com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(target.packageName)) {
            // Switch smoothly into the live Hyprland VirtualDisplay tile right inside MainActivity!
            pendingHomeWorkspace = number
            activeHomePage = number
            _activeAppPackage.value = null
            if (!com.omarchy.launcher.MainActivity.isHomeForeground) {
                OmarchyGestureService.minimizeToHome()
            }
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_WORKSPACE_INDEX, number)
            }
            runCatching { context.startActivity(intent) }
            OmarchyGestureService.notifyReturnedHome()
            OmarchyGestureService.updateHomePage(number)
        } else {
            launchPackage(context, target.packageName)
        }
    }

    /** True wrap-around carousel cycling across `[0 (N), 1 (Home), 2, 3, 4...]`! */
    fun cycleWorkspace(context: Context, delta: Int) {
        val step = if (delta >= 0) 1 else -1
        var guard = 0
        while (guard < 16) {
            guard++
            val ring = listOf(0, 1) + _openWorkspaces.value.map { it.number }
            if (ring.size <= 1) return
            val currentNum = getActiveWorkspaceNumber()
            val idx = ring.indexOf(currentNum).takeIf { it >= 0 } ?: 1
            // True infinite wrap-around carousel: swiping past the last workspace wraps to N (and vice-versa)!
            val nextIdx = (idx + step + ring.size) % ring.size
            if (nextIdx == idx) return
            val targetNum = ring[nextIdx]
            if (targetNum <= 1) {
                switchToWorkspaceNumber(context, targetNum)
                return
            }
            val target = _openWorkspaces.value.find { it.number == targetNum } ?: return
            if (target.webUrl != null ||
                com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(target.packageName)
            ) {
                switchToWorkspaceNumber(context, targetNum)
                return
            }
            if (launchPackage(context, target.packageName)) {
                return
            } else {
                // Target app is no longer launchable -> prune it and keep advancing!
                closeWorkspace(target.packageName)
            }
        }
    }

    fun launchPackage(context: Context, packageName: String): Boolean {
        return runCatching {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED,
                )
                val optionsBundle = ShizukuTaskEngine.buildHyprlandLaunchBundle(context)
                    ?: ActivityOptions.makeBasic().apply {
                        launchDisplayId = android.view.Display.DEFAULT_DISPLAY
                    }.toBundle()
                context.startActivity(launchIntent, optionsBundle)
                ShizukuTaskEngine.scheduleHyprlandResize(context, packageName)
                _activeAppPackage.value = packageName
                OmarchyGestureService.notifyAppLaunched()
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }
}
