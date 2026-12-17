package com.omarchy.launcher.gesture

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.omarchy.launcher.MainActivity
import com.omarchy.launcher.OmarchyOverlayActivity
import com.omarchy.launcher.data.WorkspaceSessionManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * System-wide Omarchy Shell Overlay, Dynamic Hyprland Workspaces & Gesture Engine:
 *
 * 1. Persistent Omarchy Waybar across open third-party apps (matches Home Waybar 1:1):
 *    - Left:  `>_` (Omarchy Menu) + base workspace dots + live dynamic app workspaces (`3`, `4`, `5`...)
 *    - Right: Live Weather (`-4°` -> Weather Panel) + Clock (`02:47` -> Quattro Calendar) + Battery %
 *    - Swipe LEFT / RIGHT on the Waybar -> cycles smoothly between open app workspaces & Home!
 *    - Swipe DOWN on the Waybar -> pulls down Android Notification Shade directly!
 * 2. Real-Wallpaper Hyprland Window Frame (`gaps_out` + crisp `accent` border) right below Waybar.
 * 3. Full-screen edge gestures (Back, Home, Walker, Menu, Window Switcher).
 */
class OmarchyGestureService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private val overlayViews = mutableListOf<View>()
    private var leftNavArrowView: SideNavArrowView? = null
    private var rightNavArrowView: SideNavArrowView? = null
    private var appBorderView: HyprlandFrameView? = null
    private var persistentBarView: PersistentWaybarView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var isInThirdPartyApp: Boolean = false
    private var isSystemOverviewOpen: Boolean = false
    private val seenPackagesInRecents = mutableSetOf<String>()
    private var lastTouchedRecentsLabel: String? = null
    private var cachedBatteryPercent: Int = 100
    private var cachedIsCharging: Boolean = false
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    private val barTickerRunnable = object : Runnable {
        override fun run() {
            val batteryIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            if (level >= 0 && scale > 0) {
                cachedBatteryPercent = (level * 100) / scale
            }
            cachedIsCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            if (!isSystemOverviewOpen) {
                persistentBarView?.invalidate()
            }
            handler.postDelayed(this, 15_000L)
        }
    }

    private fun isSystemOverviewPackage(pkg: String?): Boolean {
        return pkg == "com.android.systemui" ||
            pkg == "com.android.launcher3" ||
            pkg == "com.google.android.apps.nexuslauncher" ||
            pkg == "com.miui.home" ||
            pkg == "com.mi.android.globallauncher"
    }

    private fun getAllOverviewRoots(): List<AccessibilityNodeInfo> {
        return runCatching {
            windows.mapNotNull { w ->
                val root = w.root ?: return@mapNotNull null
                val pkg = root.packageName?.toString()
                val matches = when {
                    pkg == "com.android.systemui" -> w.type == AccessibilityWindowInfo.TYPE_APPLICATION
                    isSystemOverviewPackage(pkg) -> true
                    else -> false
                }
                if (matches) root else null
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Inspects Android's native Recents (`Overview`) node tree across ALL overview windows so that
     * swiping away an app closes it, AND any already-open app in Recents is discovered & synced!
     */
    private fun syncWorkspacesWithNativeRecents(roots: List<AccessibilityNodeInfo>) {
        if (roots.isEmpty()) return
        val texts = mutableListOf<String>()
        val allOverviewCardLabels = mutableListOf<String>()
        val swipedUpCardLabels = mutableListOf<String>()
        val screenH = resources.displayMetrics.heightPixels
        val dismissedCutoffY = (screenH * 0.55f).toInt()
        val rect = Rect()
        var foundOverviewPanel = false
        var totalOverviewChildren = 0

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        roots.forEach { queue.add(it) }
        var visited = 0
        while (queue.isNotEmpty() && visited < 240) {
            val node = queue.removeFirst()
            visited++
            val resId = node.viewIdResourceName.orEmpty()
            val t = node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.lowercase(Locale.getDefault())
            val cd = node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.lowercase(Locale.getDefault())
            if (t != null) texts += t
            if (cd != null) texts += cd

            if (resId.endsWith("overview_panel") ||
                resId.endsWith("recents_view") ||
                node.className?.toString() == "android.widget.ListView"
            ) {
                foundOverviewPanel = true
                totalOverviewChildren = node.childCount
                for (i in 0 until node.childCount) {
                    val child = node.getChild(i) ?: continue
                    val cardLabel = (
                        child.contentDescription?.toString()?.trim()
                            ?: child.text?.toString()?.trim()
                        )?.lowercase(Locale.getDefault())
                    if (!cardLabel.isNullOrEmpty()) {
                        allOverviewCardLabels += cardLabel
                        child.getBoundsInScreen(rect)
                        // Catch a card being swiped UP off-screen (including the last card before Recents auto-closes!)
                        if (rect.bottom < dismissedCutoffY) {
                            swipedUpCardLabels += cardLabel
                        }
                    }
                }
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        // 1. Truly empty Recents ("No recent items" / "No recently used")
        val isRecentsEmpty = texts.any {
            it.contains("no recent") ||
                it.contains("no recently used") ||
                it.contains("no apps open")
        }

        if (isRecentsEmpty) {
            seenPackagesInRecents.clear()
            WorkspaceSessionManager.clearAllWorkspaces()
            return
        }

        val openWorkspaces = WorkspaceSessionManager.openWorkspaces.value

        // 2. Immediately close ONLY the specific card actively swiped UP off the top of the screen
        if (openWorkspaces.isNotEmpty() && swipedUpCardLabels.isNotEmpty()) {
            for (ws in openWorkspaces) {
                val lbl = ws.label.lowercase(Locale.getDefault())
                val pkgTail = ws.packageName.substringAfterLast('.').lowercase(Locale.getDefault())
                val wasSwipedUp = swipedUpCardLabels.any { card ->
                    card == lbl || card.contains(lbl) || (pkgTail.length >= 4 && card.contains(pkgTail))
                }
                if (wasSwipedUp) {
                    WorkspaceSessionManager.closeWorkspace(ws.packageName)
                }
            }
        }

        // 3. Two-way Recents discovery: if System Recents shows a real open app (e.g. Chrome)
        // that isn't in our Waybar list yet (for example after a launcher restart), add it!
        if (allOverviewCardLabels.isNotEmpty()) {
            val labelMap = getLaunchableAppsByLabel()
            for (cardLabel in allOverviewCardLabels) {
                if (cardLabel in swipedUpCardLabels) continue
                val clean = cardLabel.substringBefore(',').trim()
                val match = labelMap[cardLabel] ?: labelMap[clean] ?: continue
                WorkspaceSessionManager.onAppDiscoveredInRecents(
                    context = this,
                    packageName = match.first,
                    label = match.second,
                )
            }
        }
    }

    private var cachedLaunchableByLabel: Map<String, Pair<String, String>> = emptyMap()
    private var cachedLaunchableAtMs: Long = 0L

    private fun getLaunchableAppsByLabel(): Map<String, Pair<String, String>> {
        val now = System.currentTimeMillis()
        if (cachedLaunchableByLabel.isNotEmpty() && (now - cachedLaunchableAtMs) < 60_000L) {
            return cachedLaunchableByLabel
        }
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val map = mutableMapOf<String, Pair<String, String>>()
        runCatching {
            pm.queryIntentActivities(intent, 0).forEach { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@forEach
                if (pkg == packageName) return@forEach
                val display = ri.loadLabel(pm)?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEach
                map[display.lowercase(Locale.getDefault())] = pkg to display
            }
        }
        cachedLaunchableByLabel = map
        cachedLaunchableAtMs = now
        return map
    }

    private val windowCheckRunnable: Runnable = object : Runnable {
        override fun run() {
            // Check ALL visible AccessibilityWindows FIRST: Android's RecentsActivity (NexusLauncher / HyperOS)
            // often has `rootInActiveWindow == null`, so checking `windows` catches it 100% of the time!
            val overviewRoots = getAllOverviewRoots()

            if (overviewRoots.isNotEmpty()) {
                isSystemOverviewOpen = true
                isInThirdPartyApp = false
                syncWorkspacesWithNativeRecents(overviewRoots)
                refreshAppChromeVisibility()
                // While user is inside native Recents, keep a fast 60ms poll to catch fast swipe-ups
                // before Recents auto-closes back to Home (stops immediately upon leaving Recents!)
                handler.removeCallbacks(this)
                handler.postDelayed(this, 60L)
                return
            }

            val root = rootInActiveWindow
            val activePkg = root?.packageName?.toString()
            if (activePkg != null && (activePkg.contains("inputmethod") || activePkg.contains("keyboard"))) {
                return
            }

            if (isSystemOverviewPackage(activePkg)) {
                isSystemOverviewOpen = true
                isInThirdPartyApp = false
                if (root != null) {
                    syncWorkspacesWithNativeRecents(listOf(root))
                }
                refreshAppChromeVisibility()
                return
            }

            // Leaving System Overview -> reset per-visit Recents tracker
            seenPackagesInRecents.clear()

            // Only treat Home as foreground when the active focused window is NOT a Display-0 third-party app!
            // If the app is running inside our live Hyprland VirtualDisplay tile, MainActivity itself
            // draws the rounded Hyprland border & wallpaper, so keep overlay chrome cleanly off.
            val isTiledInCompositor = activePkg != null &&
                com.omarchy.launcher.compositor.HyprlandCompositorManager.getDisplayId(activePkg) > 0
            val thirdPartyFocused = activePkg != null &&
                activePkg != packageName &&
                !isSystemOverviewPackage(activePkg) &&
                !isTiledInCompositor
            if (MainActivity.isHomeForeground && !thirdPartyFocused) {
                isSystemOverviewOpen = false
                isInThirdPartyApp = false
                refreshAppChromeVisibility()
                return
            }

            if (activePkg == null || activePkg == packageName) {
                // Our own transparent OmarchyOverlayActivity or Waybar overlay is on top of an open app —
                // preserve isInThirdPartyApp so the Hyprland border & active workspace number stay intact!
                isSystemOverviewOpen = false
                refreshAppChromeVisibility()
                return
            }

            // Real third-party app is foreground -> register its dynamic Hyprland workspace!
            val prevPkg = WorkspaceSessionManager.activeAppPackage.value
            WorkspaceSessionManager.onAppOpened(this@OmarchyGestureService, activePkg)
            if (prevPkg != activePkg &&
                com.omarchy.launcher.data.ShizukuTaskEngine.isFreeformShrinkEnabled(this@OmarchyGestureService) &&
                com.omarchy.launcher.data.ShizukuTaskEngine.isReady()
            ) {
                com.omarchy.launcher.data.ShizukuTaskEngine.scheduleHyprlandResize(
                    this@OmarchyGestureService,
                    activePkg,
                )
            }
            isSystemOverviewOpen = false
            isInThirdPartyApp = true
            refreshAppChromeVisibility()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        isServiceRunning = true
        WorkspaceSessionManager.init(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        // Z-order matters! Border -> Waybar -> Side arrows & bottom pill (top!)
        attachAppBorderOverlay()
        attachPersistentWaybar()
        attachEdgeZones()
        refreshAppChromeVisibility()
        handler.post(barTickerRunnable)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event != null && isSystemOverviewPackage(event.packageName?.toString())) {
            val eventText = buildString {
                event.text?.forEach { append(it).append(' ') }
                event.contentDescription?.let { append(it) }
            }.trim().lowercase(Locale.getDefault())

            val openWorkspaces = WorkspaceSessionManager.openWorkspaces.value

            // 1. Track which app card is currently being interacted with / swiped in Recents
            //    (Quickstep fires TYPE_WINDOW_CONTENT_CHANGED with the card's label, e.g. "clock", "chrome")
            if (eventText.isNotEmpty() &&
                !eventText.contains("pixel launcher") &&
                !eventText.contains("task closed") &&
                !eventText.contains("clear all") &&
                !eventText.contains("no recent")
            ) {
                val matchingWs = openWorkspaces.firstOrNull { ws ->
                    val lbl = ws.label.lowercase(Locale.getDefault())
                    eventText == lbl || eventText.contains(lbl)
                }
                if (matchingWs != null) {
                    lastTouchedRecentsLabel = matchingWs.packageName
                }
            }

            // 2. "Clear all" (ONLY when actually clicked/announced!) or "No recent items" -> clear all
            val clickedClearAll = eventText.contains("clear all") && (
                event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
                    event.eventType == AccessibilityEvent.TYPE_ANNOUNCEMENT
                )
            if (clickedClearAll ||
                eventText.contains("no recent") ||
                eventText.contains("no recently used")
            ) {
                seenPackagesInRecents.clear()
                lastTouchedRecentsLabel = null
                WorkspaceSessionManager.clearAllWorkspaces()
            } else if (eventText.contains("task closed") ||
                eventText.contains("dismiss") ||
                eventText.contains("removed") ||
                eventText.contains("closed")
            ) {
                // 3. Exact surgical close on Quickstep's "Task closed" announcement!
                val exactPkg = lastTouchedRecentsLabel
                if (exactPkg != null) {
                    lastTouchedRecentsLabel = null
                    seenPackagesInRecents.remove(exactPkg)
                    WorkspaceSessionManager.closeWorkspace(exactPkg)
                } else {
                    val matched = openWorkspaces.filter { ws ->
                        eventText.contains(ws.label.lowercase(Locale.getDefault()))
                    }
                    if (matched.isNotEmpty()) {
                        matched.forEach { ws ->
                            seenPackagesInRecents.remove(ws.packageName)
                            WorkspaceSessionManager.closeWorkspace(ws.packageName)
                        }
                    } else if (openWorkspaces.size == 1) {
                        val only = openWorkspaces.first()
                        seenPackagesInRecents.remove(only.packageName)
                        WorkspaceSessionManager.closeWorkspace(only.packageName)
                    }
                }
            }

            // 4. Also run immediate Recents node-tree sync across ALL overview windows
            val overviewRoots = getAllOverviewRoots().ifEmpty { listOfNotNull(event.source) }
            if (overviewRoots.isNotEmpty()) {
                syncWorkspacesWithNativeRecents(overviewRoots)
            }
        }
        handler.removeCallbacks(windowCheckRunnable)
        handler.postDelayed(windowCheckRunnable, 80L)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(windowCheckRunnable)
        handler.removeCallbacks(barTickerRunnable)
        if (instance === this) instance = null
        isServiceRunning = false
        removeAllOverlays()
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density
    private fun dpInt(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun statusBarHeightPx(): Int {
        val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
        val systemPx = if (resId > 0) resources.getDimensionPixelSize(resId) else dpInt(34)
        return systemPx.coerceAtLeast(dpInt(34))
    }

    private fun attachAppBorderOverlay() {
        val barH = statusBarHeightPx().toFloat()
        val borderView = HyprlandFrameView(this, barH).apply {
            visibility = View.GONE
            updateStyle(activeAccentColor, activeGapColor, activeWallpaperBitmap)
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        runCatching {
            windowManager.addView(borderView, params)
            appBorderView = borderView
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachPersistentWaybar() {
        val barH = statusBarHeightPx()
        val barView = PersistentWaybarView(this).apply {
            visibility = View.GONE
        }

        val swipeDownThreshold = dp(24f)
        val swipeHorizThreshold = dp(30f)
        var downX = 0f
        var downY = 0f
        var gestureHandled = false

        barView.setOnTouchListener { v, event ->
            val w = v.width.toFloat().coerceAtLeast(1f)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    gestureHandled = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!gestureHandled) {
                        val dx = event.rawX - downX
                        val dy = event.rawY - downY
                        when {
                            dy > swipeDownThreshold && dy > abs(dx) -> {
                                // HyperOS-style split pull-down:
                                // Left/Center pull-down -> Omarchy Notifications & Media Center
                                // Right-third pull-down -> Android Quick Settings / System Shade
                                gestureHandled = true
                                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                if (downX > w * 0.66f) {
                                    isInThirdPartyApp = false
                                    refreshAppChromeVisibility()
                                    performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
                                } else {
                                    launchOmarchyOverlay(MainActivity.OVERLAY_NOTIFICATIONS)
                                }
                            }
                            abs(dx) > swipeHorizThreshold && abs(dx) > abs(dy) -> {
                                // Swipe left/right on Waybar -> Cycle Dynamic App Workspaces!
                                gestureHandled = true
                                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                val delta = if (dx < 0) 1 else -1
                                WorkspaceSessionManager.cycleWorkspace(this, delta)
                            }
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!gestureHandled) {
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        barView.handleTap(downX, w)
                    }
                    true
                }
                else -> false
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            barH,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        runCatching {
            windowManager.addView(barView, params)
            persistentBarView = barView
        }
    }

    private fun refreshAppChromeVisibility() {
        val showBorder = appBorderEnabled && isInThirdPartyApp && !isSystemOverviewOpen
        // Single Permanent Waybar: stays rock-solid across BOTH Home Desktop AND every open app!
        val showWaybar = !isSystemOverviewOpen
        // Side arrow buttons permanently hidden — workspace carousel switching is now 100% gesture-driven
        // (swipe left/right along the bottom carousel bar or the top Waybar) with zero app obstruction!
        leftNavArrowView?.visibility = View.GONE
        rightNavArrowView?.visibility = View.GONE
        appBorderView?.let { v ->
            v.updateStyle(activeAccentColor, activeGapColor, activeWallpaperBitmap)
            v.visibility = if (showBorder) View.VISIBLE else View.GONE
        }
        persistentBarView?.let { v ->
            v.visibility = if (showWaybar) View.VISIBLE else View.GONE
            if (showWaybar) v.invalidate()
        }
    }

    /**
     * Single Permanent Omarchy Waybar rendered seamlessly across BOTH Home Desktop and open apps.
     * Matches the sleek Omarchy Quattro aesthetic:
     * - Left  (0%..44%): Rounded Terminal `[>_]` + spacious workspace strip (`‹ • 1 2 3 4 ›`)
     * - Center(44%..56%): Camera punch-hole breathing space
     * - Right (56%..100%): Bell icon (with unread count) + Weather (`-4°`) + Clock (`03:26`) + Vertical Battery (`100%`)
     */
    private inner class PersistentWaybarView(context: Context) : View(context) {
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(1f)
        }
        private val iconStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(1.45f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val iconFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val accentTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textSize = dp(13f)
            isFakeBoldText = true
        }
        private val weatherTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textSize = dp(12f)
            isFakeBoldText = true
        }
        private val clockTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textSize = dp(13f)
            isFakeBoldText = true
        }
        private val batteryTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textSize = dp(11f)
        }
        private val unreadTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textSize = dp(10.5f)
            isFakeBoldText = true
        }
        private val dimTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textSize = dp(12f)
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val waybarBitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val waybarSrcRect = Rect()
        private val waybarDstRect = RectF()
        private val tempRect = RectF()
        private val tempPath = Path()

        // Hit-test regions recorded on draw so every icon and workspace number responds accurately
        private val workspaceHitZones = mutableListOf<Pair<RectF, Int>>()
        private var menuEndX = 0f
        private var prevArrowStartX = 0f
        private var prevArrowEndX = 0f
        private var nextArrowStartX = 0f
        private var nextArrowEndX = 0f
        private var modeToggleStartX = -1f
        private var modeToggleEndX = -1f
        private var modeTogglePkg: String? = null
        private var modeToggleIsExpand: Boolean = false
        private var closeBtnStartX = -1f
        private var closeBtnEndX = -1f
        private var closeBtnPkg: String? = null
        private var notifStartX = 0f
        private var notifEndX = 0f
        private var mediaStartX = -1f
        private var mediaEndX = -1f
        private var weatherStartX = 0f
        private var clockStartX = 0f
        private var batteryStartX = 0f

        fun handleTap(x: Float, totalWidth: Float) {
            if (x <= menuEndX) {
                launchOmarchyOverlay(MainActivity.OVERLAY_MENU)
                return
            }
            if (x in prevArrowStartX..prevArrowEndX) {
                WorkspaceSessionManager.cycleWorkspace(context, -1)
                return
            }
            if (x in nextArrowStartX..nextArrowEndX) {
                WorkspaceSessionManager.cycleWorkspace(context, 1)
                return
            }
            if (modeTogglePkg != null && x in modeToggleStartX..modeToggleEndX) {
                val pkg = modeTogglePkg!!
                if (modeToggleIsExpand) {
                    WorkspaceSessionManager.popToFullscreen(context, pkg)
                } else {
                    WorkspaceSessionManager.reTileWorkspace(context, pkg)
                }
                return
            }
            if (closeBtnPkg != null && x in closeBtnStartX..closeBtnEndX) {
                closeBtnPkg?.let { pkg ->
                    WorkspaceSessionManager.closeWorkspaceFromWaybar(context, pkg)
                }
                return
            }
            workspaceHitZones.firstOrNull { (rect, _) -> x >= rect.left && x <= rect.right }?.let { (_, wsNum) ->
                WorkspaceSessionManager.switchToWorkspaceNumber(context, wsNum)
                return
            }
            if (mediaStartX >= 0f && x in mediaStartX..mediaEndX) {
                launchOmarchyOverlay(MainActivity.OVERLAY_MEDIA)
                return
            }
            if (x in notifStartX..notifEndX) {
                launchOmarchyOverlay(MainActivity.OVERLAY_NOTIFICATIONS)
                return
            }
            when {
                x >= batteryStartX -> launchOmarchyOverlay(MainActivity.OVERLAY_WIDGETS)
                x >= clockStartX -> launchOmarchyOverlay(MainActivity.OVERLAY_CALENDAR)
                x >= weatherStartX -> launchOmarchyOverlay(MainActivity.OVERLAY_WEATHER)
                x < totalWidth * 0.46f -> launchOmarchyOverlay(MainActivity.OVERLAY_SWITCHER)
                else -> launchOmarchyOverlay(MainActivity.OVERLAY_NOTIFICATIONS)
            }
        }

        private fun drawTerminalIcon(canvas: Canvas, left: Float, centerY: Float, color: Int) {
            val boxW = dp(15.5f)
            val boxH = dp(13f)
            val top = centerY - boxH / 2f
            iconStrokePaint.color = color
            iconStrokePaint.strokeWidth = dp(1.45f)
            tempRect.set(left, top, left + boxW, top + boxH)
            canvas.drawRoundRect(tempRect, dp(2.4f), dp(2.4f), iconStrokePaint)

            // Crisp `>` chevron inside the box
            val cx = left + dp(3.6f)
            tempPath.reset()
            tempPath.moveTo(cx, centerY - dp(2.4f))
            tempPath.lineTo(cx + dp(3.0f), centerY)
            tempPath.lineTo(cx, centerY + dp(2.4f))
            canvas.drawPath(tempPath, iconStrokePaint)

            // Crisp `_` prompt bar
            val ux = left + dp(8.4f)
            canvas.drawLine(ux, centerY + dp(2.3f), ux + dp(3.8f), centerY + dp(2.3f), iconStrokePaint)
        }

        private fun drawBellIcon(canvas: Canvas, centerX: Float, centerY: Float, color: Int) {
            iconFillPaint.color = color
            val s = dp(1f)
            // Classic rounded Material notification bell silhouette
            tempPath.reset()
            tempPath.moveTo(centerX, centerY - 5.8f * s)
            tempPath.cubicTo(
                centerX - 3.0f * s, centerY - 5.8f * s,
                centerX - 4.2f * s, centerY - 3.6f * s,
                centerX - 4.2f * s, centerY - 0.8f * s,
            )
            tempPath.lineTo(centerX - 4.2f * s, centerY + 2.2f * s)
            tempPath.lineTo(centerX - 5.4f * s, centerY + 3.5f * s)
            tempPath.lineTo(centerX + 5.4f * s, centerY + 3.5f * s)
            tempPath.lineTo(centerX + 4.2f * s, centerY + 2.2f * s)
            tempPath.lineTo(centerX + 4.2f * s, centerY - 0.8f * s)
            tempPath.cubicTo(
                centerX + 4.2f * s, centerY - 3.6f * s,
                centerX + 3.0f * s, centerY - 5.8f * s,
                centerX, centerY - 5.8f * s,
            )
            tempPath.close()
            canvas.drawPath(tempPath, iconFillPaint)
            // Tiny clapper at bottom
            canvas.drawCircle(centerX, centerY + 4.6f * s, 1.35f * s, iconFillPaint)
        }

        private fun drawBatteryIcon(canvas: Canvas, left: Float, centerY: Float, percent: Int, color: Int) {
            val bodyW = dp(7.5f)
            val bodyH = dp(11.5f)
            val nubW = dp(3.5f)
            val nubH = dp(1.6f)
            val top = centerY - bodyH / 2f + dp(0.6f)

            // Top battery terminal nub
            iconFillPaint.color = color
            tempRect.set(
                left + (bodyW - nubW) / 2f,
                top - nubH,
                left + (bodyW + nubW) / 2f,
                top + dp(0.2f),
            )
            canvas.drawRoundRect(tempRect, dp(0.8f), dp(0.8f), iconFillPaint)

            // Subtle translucent body background
            iconFillPaint.color = Color.argb(
                65,
                Color.red(color),
                Color.green(color),
                Color.blue(color),
            )
            tempRect.set(left, top, left + bodyW, top + bodyH)
            canvas.drawRoundRect(tempRect, dp(1.4f), dp(1.4f), iconFillPaint)

            // Proportional filled charge bar from bottom up
            val frac = (percent.coerceIn(0, 100) / 100f)
            val fillH = (bodyH * frac).coerceAtLeast(dp(1.5f))
            iconFillPaint.color = color
            tempRect.set(left, top + bodyH - fillH, left + bodyW, top + bodyH)
            canvas.drawRoundRect(tempRect, dp(1.3f), dp(1.3f), iconFillPaint)
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            // Fully opaque background cleanly masks Android's native status bar icons inside open apps
            bgPaint.color = activeBarBgColor
            dividerPaint.color = Color.argb(
                90,
                Color.red(activeAccentColor),
                Color.green(activeAccentColor),
                Color.blue(activeAccentColor),
            )
            accentTextPaint.color = activeAccentColor
            weatherTextPaint.color = activeYellowColor
            clockTextPaint.color = activeFgColor
            unreadTextPaint.color = activeAccentColor
            dimTextPaint.color = Color.argb(
                178,
                Color.red(activeFgColor),
                Color.green(activeFgColor),
                Color.blue(activeFgColor),
            )
            dotPaint.color = Color.argb(
                95,
                Color.red(activeFgColor),
                Color.green(activeFgColor),
                Color.blue(activeFgColor),
            )

            val batteryColor = when {
                cachedIsCharging -> activeCyanColor
                cachedBatteryPercent <= 20 -> activeRedColor
                cachedBatteryPercent <= 45 -> activeYellowColor
                else -> activeGreenColor
            }
            batteryTextPaint.color = batteryColor

            if (activeWaybarTransparent) {
                if (isInThirdPartyApp) {
                    // Inside open apps, draw the seamless top strip of the active Omarchy wallpaper
                    // (matching HyprlandFrameView below it) so it feels transparent with ZERO Android clock bleed-through!
                    val bmp = activeWallpaperBitmap
                    if (bmp != null && !bmp.isRecycled) {
                        val fullH = resources.displayMetrics.heightPixels.toFloat().coerceAtLeast(h)
                        val scale = maxOf(w / bmp.width.toFloat(), fullH / bmp.height.toFloat())
                        val drawW = bmp.width * scale
                        val drawH = bmp.height * scale
                        val left = (w - drawW) / 2f
                        val top = (fullH - drawH) / 2f
                        waybarSrcRect.set(0, 0, bmp.width, bmp.height)
                        waybarDstRect.set(left, top, left + drawW, top + drawH)
                        canvas.save()
                        canvas.clipRect(0f, 0f, w, h)
                        canvas.drawBitmap(bmp, waybarSrcRect, waybarDstRect, waybarBitmapPaint)
                        // Smooth top-to-bottom fade scrim (0 alpha at bottom edge -> zero horizontal seam!)
                        bgPaint.shader = android.graphics.LinearGradient(
                            0f,
                            0f,
                            0f,
                            h,
                            Color.argb(72, 0, 0, 0),
                            Color.TRANSPARENT,
                            android.graphics.Shader.TileMode.CLAMP,
                        )
                        canvas.drawRect(0f, 0f, w, h, bgPaint)
                        bgPaint.shader = null
                        canvas.restore()
                    } else {
                        bgPaint.color = activeGapColor
                        canvas.drawRect(0f, 0f, w, h, bgPaint)
                    }
                }
                // On Home Desktop: completely transparent (no fill, no bottom hairline)!
            } else {
                // Solid Waybar: opaque background cleanly masks Android's native status bar inside open apps
                bgPaint.color = activeBarBgColor
                canvas.drawRect(0f, 0f, w, h, bgPaint)
                canvas.drawLine(0f, h - dp(0.5f), w, h - dp(0.5f), dividerPaint)
            }

            val centerY = h * 0.51f
            val baseline = centerY + dp(4.5f)
            val padX = dp(14f)

            // 1. Left: Sleek Rounded Terminal Box Icon `[>_]` -> Omarchy Menu
            drawTerminalIcon(canvas, padX, centerY, activeAccentColor)
            var cursorX = padX + dp(22f)
            menuEndX = cursorX

            // 2. Spacious Workspace Strip — uses the FULL left half up to the camera punch-hole!
            val openApps = WorkspaceSessionManager.openWorkspaces.value
            val activeNum = if (isInThirdPartyApp) WorkspaceSessionManager.getActiveWorkspaceNumber() else activeHomePage
            val notchLeftEdge = w * 0.44f

            prevArrowStartX = -1f
            prevArrowEndX = -1f
            nextArrowStartX = -1f
            nextArrowEndX = -1f
            cursorX += dp(4f)

            workspaceHitZones.clear()

            // Base 2 static workspaces (`N`, `1`) with generous spacing
            val baseLabels = listOf("N", "1")
            for (baseNum in 0..1) {
                val isCurrent = !isInThirdPartyApp && baseNum == activeNum
                if (isCurrent) {
                    val lbl = baseLabels[baseNum]
                    val tw = accentTextPaint.measureText(lbl)
                    canvas.drawText(lbl, cursorX + dp(3f), baseline, accentTextPaint)
                    workspaceHitZones += RectF(cursorX, 0f, cursorX + tw + dp(8f), h) to baseNum
                    cursorX += tw + dp(12f)
                } else {
                    val cx = cursorX + dp(4.5f)
                    canvas.drawCircle(cx, centerY, dp(2.4f), dotPaint)
                    workspaceHitZones += RectF(cursorX - dp(1f), 0f, cursorX + dp(12f), h) to baseNum
                    cursorX += dp(14f)
                }
            }

            // Dynamic Open App Workspaces (`2`, `3`, `4`, ... unlimited!) with an infinite sliding window
            // that ALWAYS keeps the active workspace number visible AND reserves room for `[⛶]/[⊡]` + `[×]`.
            val activeWsObj = openApps.find { it.number == activeNum }
            val activePkgNow = if (isInThirdPartyApp) {
                WorkspaceSessionManager.activeAppPackage.value ?: activeWsObj?.packageName
            } else {
                activeWsObj?.packageName
            }
            val isRealAppWs = activeNum >= 2 && activePkgNow != null && !activePkgNow.startsWith("webapp:")
            val isCurrentlyTiled = isRealAppWs &&
                !isInThirdPartyApp &&
                com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(activePkgNow!!)
            val isPoppedFullscreen = isRealAppWs &&
                isInThirdPartyApp &&
                com.omarchy.launcher.compositor.HyprlandCompositorManager.isSessionBypassed(activePkgNow!!)

            val controlsReserve = when {
                isCurrentlyTiled || isPoppedFullscreen -> dp(78f)
                isRealAppWs -> dp(32f)
                else -> dp(4f)
            }
            val maxWsX = notchLeftEdge - controlsReserve
            val availableW = (maxWsX - cursorX).coerceAtLeast(0f)

            // Determine the contiguous slice of `openApps` that fits inside `availableW`
            // while guaranteeing the active app workspace is ALWAYS inside the visible slice.
            val visibleApps = if (openApps.isEmpty()) {
                emptyList()
            } else {
                val itemWidths = openApps.map { ws ->
                    val isCurr = ws.number == activeNum
                    val p = if (isCurr) accentTextPaint else dimTextPaint
                    p.measureText("${ws.number}") + dp(12f)
                }
                val activeIdx = openApps.indexOfFirst { it.number == activeNum }
                var startIdx = if (activeIdx >= 0) activeIdx else 0
                var endIdx = startIdx
                var usedW = itemWidths[startIdx]

                // Expand symmetrically around activeIdx (preferring right then left, or left-to-right if on Home)
                if (activeIdx < 0) {
                    while (endIdx + 1 < openApps.size && usedW + itemWidths[endIdx + 1] <= availableW) {
                        endIdx++
                        usedW += itemWidths[endIdx]
                    }
                } else {
                    var expanded = true
                    while (expanded) {
                        expanded = false
                        if (endIdx + 1 < openApps.size && usedW + itemWidths[endIdx + 1] <= availableW) {
                            endIdx++
                            usedW += itemWidths[endIdx]
                            expanded = true
                        }
                        if (startIdx - 1 >= 0 && usedW + itemWidths[startIdx - 1] <= availableW) {
                            startIdx--
                            usedW += itemWidths[startIdx]
                            expanded = true
                        }
                    }
                }
                openApps.subList(startIdx, endIdx + 1)
            }

            for (ws in visibleApps) {
                val label = "${ws.number}"
                val isCurrent = ws.number == activeNum
                val paint = if (isCurrent) accentTextPaint else dimTextPaint
                val textW = paint.measureText(label)
                canvas.drawText(label, cursorX + dp(3f), baseline, paint)
                workspaceHitZones += RectF(cursorX, 0f, cursorX + textW + dp(8f), h) to ws.number
                cursorX += textW + dp(12f)
            }

            // Sleek Hyprland window controls right on the Waybar whenever viewing an app workspace (>= 2):
            //  - Tiled app -> `[⛶]` (Expand Fullscreen) + `[×]` (Close)
            //  - Fullscreen app -> `[⊡]` (Restore Hyprland Gaps) + `[×]` (Close)
            modeToggleStartX = -1f
            modeToggleEndX = -1f
            modeTogglePkg = null
            closeBtnStartX = -1f
            closeBtnEndX = -1f
            closeBtnPkg = null

            if ((isCurrentlyTiled || isPoppedFullscreen) && cursorX + dp(28f) <= notchLeftEdge) {
                val bx = cursorX + dp(10f)
                val boxSize = dp(13f)
                val topY = centerY - boxSize / 2f
                iconStrokePaint.color = activeAccentColor
                iconStrokePaint.strokeWidth = dp(1.45f)
                if (isCurrentlyTiled) {
                    // Crisp `[⛶]` expand corners icon -> 1-tap Fullscreen
                    val seg = dp(4f)
                    canvas.drawLine(bx, topY, bx + seg, topY, iconStrokePaint)
                    canvas.drawLine(bx, topY, bx, topY + seg, iconStrokePaint)
                    canvas.drawLine(bx + boxSize - seg, topY, bx + boxSize, topY, iconStrokePaint)
                    canvas.drawLine(bx + boxSize, topY, bx + boxSize, topY + seg, iconStrokePaint)
                    canvas.drawLine(bx, topY + boxSize - seg, bx, topY + boxSize, iconStrokePaint)
                    canvas.drawLine(bx, topY + boxSize, bx + seg, topY + boxSize, iconStrokePaint)
                    canvas.drawLine(bx + boxSize - seg, topY + boxSize, bx + boxSize, topY + boxSize, iconStrokePaint)
                    canvas.drawLine(bx + boxSize, topY + boxSize - seg, bx + boxSize, topY + boxSize, iconStrokePaint)
                    modeToggleIsExpand = true
                } else {
                    // Crisp `[⊡]` nested tile icon -> 1-tap Restore Hyprland Gaps
                    tempRect.set(bx, topY, bx + boxSize, topY + boxSize)
                    canvas.drawRoundRect(tempRect, dp(2f), dp(2f), iconStrokePaint)
                    tempRect.set(bx + dp(3f), topY + dp(3f), bx + boxSize - dp(3f), topY + boxSize - dp(3f))
                    canvas.drawRect(tempRect, iconStrokePaint)
                    modeToggleIsExpand = false
                }
                modeToggleStartX = cursorX + dp(2f)
                modeToggleEndX = bx + boxSize + dp(8f)
                modeTogglePkg = activePkgNow
                // Generous dead-zone gap + subtle vertical separator tick so you never mis-tap `[×]`!
                val sepX = modeToggleEndX + dp(5f)
                if (isRealAppWs && sepX + dp(22f) <= notchLeftEdge) {
                    iconStrokePaint.color = Color.argb(
                        75,
                        Color.red(activeFgColor),
                        Color.green(activeFgColor),
                        Color.blue(activeFgColor),
                    )
                    iconStrokePaint.strokeWidth = dp(1f)
                    canvas.drawLine(sepX, centerY - dp(5f), sepX, centerY + dp(5f), iconStrokePaint)
                }
                cursorX = modeToggleEndX + dp(10f)
            }

            if (isRealAppWs && cursorX + dp(22f) <= notchLeftEdge) {
                val cx = cursorX + dp(10f)
                val r = dp(4.5f)
                iconStrokePaint.color = activeRedColor
                iconStrokePaint.strokeWidth = dp(1.45f)
                canvas.drawLine(cx - r, centerY - r, cx + r, centerY + r, iconStrokePaint)
                canvas.drawLine(cx + r, centerY - r, cx - r, centerY + r, iconStrokePaint)
                closeBtnStartX = cursorX
                closeBtnEndX = cx + r + dp(10f)
                closeBtnPkg = activePkgNow
            }

            // 3. Right Side Status Cluster: Weather (`-4°`) + Clock (`03:26`) + Vertical Battery (`100%`)
            val batText = "$cachedBatteryPercent%"
            val clockText = timeFormat.format(Date())
            val weatherText = activeWeatherLabel

            val batTextW = batteryTextPaint.measureText(batText)
            val batIconW = dp(7.5f)
            val batGap = dp(3.5f)
            val clockW = clockTextPaint.measureText(clockText)
            val weatherW = weatherTextPaint.measureText(weatherText)
            val gap = dp(9f)

            val batTextX = w - padX - batTextW
            val batIconX = batTextX - batGap - batIconW
            val clockX = batIconX - gap - clockW
            val weatherX = clockX - gap - weatherW

            batteryStartX = batIconX - gap / 2f
            clockStartX = clockX - gap / 2f
            weatherStartX = weatherX - gap / 2f

            canvas.drawText(weatherText, weatherX, baseline, weatherTextPaint)
            canvas.drawText(clockText, clockX, baseline, clockTextPaint)
            drawBatteryIcon(canvas, batIconX, centerY, cachedBatteryPercent, batteryColor)
            canvas.drawText(batText, batTextX, baseline, batteryTextPaint)

            // 4. Notification Bell pinned cleanly in the breathing room right beside the camera notch!
            val notchRightEdge = w * 0.565f
            val bellAvailable = weatherStartX - notchRightEdge
            if (bellAvailable >= dp(18f)) {
                val bellColor = if (activeUnreadCount > 0) {
                    activeAccentColor
                } else {
                    Color.argb(
                        145,
                        Color.red(activeFgColor),
                        Color.green(activeFgColor),
                        Color.blue(activeFgColor),
                    )
                }
                val bellCenterX = notchRightEdge + dp(10f)
                drawBellIcon(canvas, bellCenterX, centerY, bellColor)
                var bellRight = bellCenterX + dp(8f)
                if (activeUnreadCount > 0) {
                    val badge = "$activeUnreadCount"
                    canvas.drawText(badge, bellRight, baseline, unreadTextPaint)
                    bellRight += unreadTextPaint.measureText(badge) + dp(3f)
                }
                notifStartX = notchRightEdge - dp(2f)
                notifEndX = bellRight + dp(4f)
                mediaStartX = -1f
                mediaEndX = -1f

                // 5. Sleek MPRIS Media Note (`♫`) right beside the Bell whenever media is active!
                val mediaSpaceLeft = weatherStartX - notifEndX
                if (activeHasMedia && mediaSpaceLeft >= dp(18f)) {
                    val notePaint = if (activeMediaIsPlaying) accentTextPaint else dimTextPaint
                    val noteText = "♫"
                    val noteW = notePaint.measureText(noteText)
                    val noteX = notifEndX + ((mediaSpaceLeft - noteW) / 2f).coerceAtLeast(dp(3f))
                    canvas.drawText(noteText, noteX, baseline, notePaint)
                    mediaStartX = notifEndX + dp(1f)
                    mediaEndX = weatherStartX
                } else {
                    notifEndX = maxOf(notifEndX, weatherStartX)
                }
            } else {
                notifStartX = -1f
                notifEndX = -1f
                mediaStartX = -1f
                mediaEndX = -1f
            }
        }
    }

    /**
     * Draws Hyprland's `gaps_out` frame filled with your actual active Omarchy wallpaper peeking
     * around the perimeter RIGHT BELOW the persistent Omarchy Waybar, plus a crisp `accent` border.
     */
    private inner class HyprlandFrameView(
        context: Context,
        private val topBarHeight: Float,
    ) : View(context) {
        private val fallbackGapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#0E0E14")
        }
        private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(2.5f)
            color = Color.parseColor("#7AA2F7")
        }
        private val outerPath = Path()
        private val innerRect = RectF()
        private val srcRect = Rect()
        private val dstRect = RectF()
        private val sideGapSize = dp(8.5f)
        private val topGapSize = dp(1.5f)
        private val bottomGapSize = dp(7f)
        private val cornerRadius = dp(12f)
        private var wallpaper: Bitmap? = null

        fun updateStyle(accent: Int, gapBg: Int, bmp: Bitmap?) {
            borderPaint.color = accent
            fallbackGapPaint.color = gapBg
            wallpaper = bmp
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= topBarHeight) return

            // For Display-0 fullscreen apps: sharp 0dp top corners flush with the Waybar,
            // and hardware-matched rounded bottom corners hugging the phone's curved AMOLED display!
            val rim = dp(1f)
            innerRect.set(
                rim,
                topBarHeight + rim,
                w - rim,
                h - rim,
            )
            val bottomCornerR = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val hwRadius = rootWindowInsets
                    ?.getRoundedCorner(android.view.RoundedCorner.POSITION_BOTTOM_LEFT)
                    ?.radius
                    ?.toFloat()
                if (hwRadius != null && hwRadius > 0f) (hwRadius - rim).coerceAtLeast(dp(16f)) else dp(32f)
            } else {
                dp(32f)
            }
            outerPath.reset()
            outerPath.addRoundRect(
                innerRect,
                floatArrayOf(0f, 0f, 0f, 0f, bottomCornerR, bottomCornerR, bottomCornerR, bottomCornerR),
                Path.Direction.CW,
            )
            borderPaint.strokeWidth = dp(2f)
            canvas.drawPath(outerPath, borderPaint)
        }
    }

    /**
     * Sleek Omarchy floating side-border workspace arrow (`‹` on left edge, `›` on right edge)
     * tucked neatly on the Hyprland outer border spacing inside open apps.
     * Tapping (or swiping inward from the arrow tab) smoothly switches to the adjacent workspace!
     */
    @SuppressLint("ClickableViewAccessibility")
    private inner class SideNavArrowView(
        context: Context,
        private val isLeft: Boolean,
    ) : View(context) {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(1.2f)
        }
        private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(1.8f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val pillRect = RectF()
        private val chevronPath = Path()

        init {
            var downX = 0f
            var downY = 0f
            var handled = false
            val swipeDist = dp(24f)
            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        handled = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!handled) {
                            val dx = event.rawX - downX
                            val inward = if (isLeft) dx > swipeDist else dx < -swipeDist
                            if (inward) {
                                handled = true
                                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                WorkspaceSessionManager.cycleWorkspace(context, if (isLeft) -1 else 1)
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!handled && abs(event.rawY - downY) < dp(32f)) {
                            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            WorkspaceSessionManager.cycleWorkspace(context, if (isLeft) -1 else 1)
                        }
                        true
                    }
                    else -> false
                }
            }
        }

        fun updateStyle(accent: Int, barBg: Int) {
            fillPaint.color = Color.argb(210, Color.red(barBg), Color.green(barBg), Color.blue(barBg))
            borderPaint.color = Color.argb(185, Color.red(accent), Color.green(accent), Color.blue(accent))
            arrowPaint.color = accent
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            // Strictly INSIDE the 8.5dp outer Hyprland wallpaper spacing (never overlaps inside the app!)
            val pillW = dp(8f)
            val pillH = dp(40f)
            val top = (h - pillH) / 2f
            val r = dp(3.5f)
            val margin = dp(0.5f)
            if (isLeft) {
                pillRect.set(margin, top, margin + pillW, top + pillH)
            } else {
                pillRect.set(w - margin - pillW, top, w - margin, top + pillH)
            }
            canvas.drawRoundRect(pillRect, r, r, fillPaint)
            canvas.drawRoundRect(pillRect, r, r, borderPaint)

            val cx = (pillRect.left + pillRect.right) / 2f
            val cy = h / 2f
            val halfW = dp(1.8f)
            val halfH = dp(3.8f)
            chevronPath.reset()
            if (isLeft) {
                chevronPath.moveTo(cx + halfW, cy - halfH)
                chevronPath.lineTo(cx - halfW, cy)
                chevronPath.lineTo(cx + halfW, cy + halfH)
            } else {
                chevronPath.moveTo(cx - halfW, cy - halfH)
                chevronPath.lineTo(cx + halfW, cy)
                chevronPath.lineTo(cx - halfW, cy + halfH)
            }
            canvas.drawPath(chevronPath, arrowPaint)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachEdgeZones() {
        // Generous 28dp bottom carousel rail — easy thumb-swipe left/right to carousel workspaces,
        // or swipe up from center to exit any fullscreen app straight back to Home (1)!
        val bottomThickness = dpInt(28)
        addOverlay(
            view = createBottomEdgeView(),
            width = WindowManager.LayoutParams.MATCH_PARENT,
            height = bottomThickness,
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
        )
    }

    private fun addOverlay(view: View, width: Int, height: Int, gravity: Int, yOffset: Int = 0) {
        val params = WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            this.gravity = gravity
            this.y = yOffset
        }
        runCatching {
            windowManager.addView(view, params)
            overlayViews.add(view)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createBottomEdgeView(): View {
        val view = object : View(this) {
            private val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
            }
            private val pillRect = RectF()
            override fun onDraw(canvas: Canvas) {
                if (WorkspaceSessionManager.openWorkspaces.value.isEmpty() && !isInThirdPartyApp) return
                val w = width.toFloat()
                val h = height.toFloat()
                val pillW = dp(52f)
                val pillH = dp(3f)
                val left = (w - pillW) / 2f
                val top = h - dp(7f) - pillH
                pillPaint.color = Color.argb(
                    95,
                    Color.red(activeAccentColor),
                    Color.green(activeAccentColor),
                    Color.blue(activeAccentColor),
                )
                pillRect.set(left, top, left + pillW, top + pillH)
                canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillPaint)
            }
        }
        val swipeUpThreshold = dp(40f)
        val swipeHorizThreshold = dp(28f)
        var downX = 0f
        var downY = 0f
        var holdTriggered = false
        var actionFired = false

        val recentsHoldRunnable = Runnable {
            if (!actionFired) {
                holdTriggered = true
                actionFired = true
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                launchOmarchyOverlay(MainActivity.OVERLAY_SWITCHER)
            }
        }

        view.setOnTouchListener { v, event ->
            val screenWidth = resources.displayMetrics.widthPixels.toFloat().coerceAtLeast(1f)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    holdTriggered = false
                    actionFired = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = downY - event.rawY
                    if (!actionFired && abs(dx) > swipeHorizThreshold && abs(dx) > abs(dy) * 1.25f) {
                        // Horizontal pill swipe along bottom edge -> Smoothly cycle workspaces (N <-> 1 <-> 2 <-> 3)!
                        handler.removeCallbacks(recentsHoldRunnable)
                        actionFired = true
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        val delta = if (dx < 0) 1 else -1
                        WorkspaceSessionManager.cycleWorkspace(this, delta)
                    } else if (dy > swipeUpThreshold && dy > abs(dx) && !actionFired && !holdTriggered) {
                        val ratio = downX / screenWidth
                        if (ratio in 0.25f..0.75f) {
                            handler.removeCallbacks(recentsHoldRunnable)
                            handler.postDelayed(recentsHoldRunnable, 260L)
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(recentsHoldRunnable)
                    val dx = event.rawX - downX
                    val dy = downY - event.rawY
                    if (!actionFired && dy > swipeUpThreshold && dy > abs(dx)) {
                        actionFired = true
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        val ratio = downX / screenWidth
                        when {
                            ratio < 0.25f -> launchOmarchyOverlay(MainActivity.OVERLAY_WALKER)
                            ratio > 0.75f -> launchOmarchyOverlay(MainActivity.OVERLAY_MENU)
                            else -> {
                                // Instant exit from ANY fullscreen or tiled app straight to Workspace 1 (Home)!
                                performGlobalAction(GLOBAL_ACTION_HOME)
                                WorkspaceSessionManager.switchToWorkspaceNumber(this, 1)
                            }
                        }
                    }
                    true
                }
                else -> false
            }
        }
        return view
    }

    private fun launchOmarchyOverlay(overlay: String) {
        val intent = Intent(this, OmarchyOverlayActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
            putExtra(MainActivity.EXTRA_OPEN_OVERLAY, overlay)
        }
        startActivity(intent)
    }

    private fun removeAllOverlays() {
        overlayViews.forEach { view ->
            runCatching { windowManager.removeView(view) }
        }
        overlayViews.clear()
        leftNavArrowView = null
        rightNavArrowView = null
        appBorderView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        appBorderView = null
        persistentBarView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        persistentBarView = null
    }

    companion object {
        @Volatile
        private var instance: OmarchyGestureService? = null

        @Volatile
        var isServiceRunning: Boolean = false
            private set

        @Volatile
        private var activeAccentColor: Int = Color.parseColor("#7AA2F7")

        @Volatile
        private var activeGapColor: Int = Color.parseColor("#0E0E14")

        @Volatile
        private var activeBarBgColor: Int = Color.parseColor("#1A1B26")

        @Volatile
        private var activeFgColor: Int = Color.parseColor("#C0CAF5")

        @Volatile
        private var activeYellowColor: Int = Color.parseColor("#E0AF68")

        @Volatile
        private var activeGreenColor: Int = Color.parseColor("#9ECE6A")

        @Volatile
        private var activeRedColor: Int = Color.parseColor("#F7768E")

        @Volatile
        private var activeCyanColor: Int = Color.parseColor("#7DCFFF")

        @Volatile
        private var activeWeatherLabel: String = "--°"

        @Volatile
        private var activeHomePage: Int = 1

        @Volatile
        private var activeUnreadCount: Int = 0

        @Volatile
        private var activeHasMedia: Boolean = false

        @Volatile
        private var activeMediaIsPlaying: Boolean = false

        @Volatile
        private var activeWallpaperBitmap: Bitmap? = null

        @Volatile
        private var appBorderEnabled: Boolean = true

        @Volatile
        private var activeWaybarTransparent: Boolean = true

        fun updateHomePage(page: Int) {
            val clamped = page.coerceAtLeast(0)
            activeHomePage = clamped
            WorkspaceSessionManager.setActiveHomePage(clamped)
            instance?.let { svc ->
                svc.handler.post { svc.persistentBarView?.invalidate() }
            }
        }

        fun updateUnreadCount(count: Int) {
            activeUnreadCount = count.coerceAtLeast(0)
            instance?.let { svc ->
                svc.handler.post { svc.persistentBarView?.invalidate() }
            }
        }

        fun updateMediaState(hasMedia: Boolean, isPlaying: Boolean) {
            activeHasMedia = hasMedia
            activeMediaIsPlaying = isPlaying
            instance?.let { svc ->
                svc.handler.post { svc.persistentBarView?.invalidate() }
            }
        }

        fun updateAppBorderStyle(
            accentColorArgb: Int,
            gapColorArgb: Int,
            barBgArgb: Int,
            fgColorArgb: Int,
            yellowColorArgb: Int,
            greenColorArgb: Int = Color.parseColor("#9ECE6A"),
            redColorArgb: Int = Color.parseColor("#F7768E"),
            cyanColorArgb: Int = Color.parseColor("#7DCFFF"),
            enabled: Boolean,
            waybarTransparent: Boolean = false,
        ) {
            activeAccentColor = accentColorArgb
            activeGapColor = gapColorArgb
            activeBarBgColor = barBgArgb
            activeFgColor = fgColorArgb
            activeYellowColor = yellowColorArgb
            activeGreenColor = greenColorArgb
            activeRedColor = redColorArgb
            activeCyanColor = cyanColorArgb
            appBorderEnabled = enabled
            activeWaybarTransparent = waybarTransparent
            instance?.let { svc ->
                svc.handler.post { svc.refreshAppChromeVisibility() }
            }
        }

        fun updateWeatherLabel(label: String) {
            activeWeatherLabel = label
            instance?.let { svc ->
                svc.handler.post { svc.persistentBarView?.invalidate() }
            }
        }

        fun updateWallpaperBitmap(bitmap: Bitmap?) {
            activeWallpaperBitmap = bitmap
            instance?.let { svc ->
                svc.handler.post { svc.refreshAppChromeVisibility() }
            }
        }

        fun notifyAppLaunched() {
            instance?.let { svc ->
                svc.isInThirdPartyApp = true
                svc.handler.post { svc.refreshAppChromeVisibility() }
            }
        }

        fun notifyReturnedHome() {
            WorkspaceSessionManager.onReturnedHome()
            instance?.let { svc ->
                svc.isInThirdPartyApp = false
                svc.isSystemOverviewOpen = false
                svc.handler.post { svc.refreshAppChromeVisibility() }
            }
        }

        /** Triggers Android's native Home action so any floating Freeform window is cleanly minimized. */
        fun minimizeToHome() {
            instance?.let { svc ->
                svc.handler.post {
                    runCatching { svc.performGlobalAction(GLOBAL_ACTION_HOME) }
                }
            }
        }

        fun openNotifications(): Boolean {
            return instance?.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) ?: false
        }

        fun openSystemRecents(): Boolean {
            return instance?.performGlobalAction(GLOBAL_ACTION_RECENTS) ?: false
        }

        fun killBackgroundApp(context: Context, packageName: String) {
            if (packageName.startsWith("webapp:")) return
            runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                am.killBackgroundProcesses(packageName)
            }
        }

        fun invalidateWaybar() {
            instance?.let { svc ->
                svc.handler.post { svc.persistentBarView?.invalidate() }
            }
        }
    }
}
