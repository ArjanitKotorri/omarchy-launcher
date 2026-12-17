package com.omarchy.launcher

import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.omarchy.launcher.gesture.OmarchyGestureService
import com.omarchy.launcher.theme.OmarchyTheme
import com.omarchy.launcher.ui.LauncherScreen
import com.omarchy.launcher.ui.LauncherViewModel
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    private val shizukuPermListener = Shizuku.OnRequestPermissionResultListener { _, _ ->
        com.omarchy.launcher.compositor.HyprlandCompositorManager.ensureBound()
        viewModel.refreshGestureServiceStatus()
    }

    private val defaultHomeLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshGestureServiceStatus()
    }

    fun requestDefaultHomeRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                runCatching {
                    defaultHomeLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                    return
                }
            }
        }
        runCatching {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.omarchy.launcher.data.WorkspaceSessionManager.init(this)
        com.omarchy.launcher.data.ShizukuTaskEngine.ensureBinderConnected(this)
        com.omarchy.launcher.compositor.HyprlandCompositorManager.ensureBound()
        runCatching { Shizuku.addRequestPermissionResultListener(shizukuPermListener) }
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Allow our Omarchy Top Bar & wallpaper to draw 100% edge-to-edge from y=0 into the display cutout area,
        // even when Android Freeform support is enabled (fitInsetsTypes = 0 prevents DecorView's 136px black top margin!)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        // Android 14+ (API 34): returning left from an open app (2 -> 1) slides Home in from the left!
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                OVERRIDE_TRANSITION_OPEN,
                R.anim.omarchy_slide_in_left,
                R.anim.omarchy_slide_out_right,
            )
        }

        // Pressing Back on a Home launcher closes overlays or returns to Workspace 1, never finish()
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val s = viewModel.uiState.value
                    when {
                        s.isWalkerOpen || s.isMenuOpen || s.isWidgetsOpen || s.isCalendarOpen || s.isDockEditorOpen || s.isSwitcherOpen || s.isWeatherOpen || s.isNotificationsOpen || s.isThemeCreatorOpen || s.isCommunityThemesOpen || s.isFocusSearchOpen || s.isMediaOpen -> viewModel.closeOverlays()
                        s.activeWorkspace >= 2 -> {
                            val dyn = s.dynamicWorkspaces.getOrNull(s.activeWorkspace - 2)
                            val targetPkg = if (dyn != null) {
                                val focused = com.omarchy.launcher.data.WorkspaceSessionManager.focusedTiledPackage
                                if (focused != null && (focused == dyn.packageName || focused == dyn.splitPackageName)) {
                                    focused
                                } else {
                                    dyn.packageName
                                }
                            } else null
                            if (targetPkg != null && com.omarchy.launcher.compositor.HyprlandCompositorManager.injectBack(targetPkg)) {
                                // Forwarded Back straight into the focused live Hyprland-tiled VirtualDisplay app!
                            } else {
                                viewModel.setWorkspace(1)
                            }
                        }
                        s.activeWorkspace != 1 -> viewModel.setWorkspace(1)
                    }
                }
            },
        )

        handleOverlayIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsState()

            // Hide Android's system status bar so Omarchy's Waybar is the single sleek top bar,
            // and toggle the bottom 3-button nav bar on demand.
            LaunchedEffect(state.preferences.showSystemNavBar, state.activePalette.isDark) {
                applySystemBarVisibility(
                    showNavBar = state.preferences.showSystemNavBar,
                    isDarkTheme = state.activePalette.isDark,
                )
            }

            OmarchyTheme(palette = state.activePalette) {
                LauncherScreen(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isHomeForeground = true
        com.omarchy.launcher.data.ShizukuTaskEngine.ensureBinderConnected(this)
        com.omarchy.launcher.compositor.HyprlandCompositorManager.ensureBound()
        // Re-assert HyperOS 3.0 gestural navbar overlay on a background thread (0% idle overhead)
        Thread { com.omarchy.launcher.data.ShizukuTaskEngine.ensureHyperOsGesturesActive(applicationContext) }.start()
        // Auto-migrate legacy global `immersive.status=*` so MainActivity is never letterboxed at the cutout
        runCatching {
            val cur = Settings.Global.getString(contentResolver, "policy_control")
            if (cur == "immersive.status=*") {
                Settings.Global.putString(
                    contentResolver,
                    "policy_control",
                    "immersive.status=apps,-$packageName",
                )
            }
        }
        OmarchyGestureService.notifyReturnedHome()
        val pendingWs = com.omarchy.launcher.data.WorkspaceSessionManager.consumePendingHomeWorkspace()
        if (pendingWs >= 0) {
            viewModel.closeOverlays()
            viewModel.setWorkspace(pendingWs)
        } else {
            // Only reset activeWorkspace to Home (1) if it is NOT a live Hyprland-tiled VirtualDisplay workspace
            val curState = viewModel.uiState.value
            if (curState.activeWorkspace >= 2) {
                val dyn = curState.dynamicWorkspaces.getOrNull(curState.activeWorkspace - 2)
                val isLiveTile = dyn != null &&
                    com.omarchy.launcher.compositor.HyprlandCompositorManager.canTilePackage(dyn.packageName)
                if (!isLiveTile) {
                    viewModel.setWorkspace(1)
                }
            }
        }
        viewModel.refreshGestureServiceStatus()
        val s = viewModel.uiState.value
        applySystemBarVisibility(
            showNavBar = s.preferences.showSystemNavBar,
            isDarkTheme = s.activePalette.isDark,
        )
    }

    override fun onPause() {
        super.onPause()
        isHomeForeground = false
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            val s = viewModel.uiState.value
            applySystemBarVisibility(
                showNavBar = s.preferences.showSystemNavBar,
                isDarkTheme = s.activePalette.isDark,
            )
        }
    }

    override fun onDestroy() {
        runCatching { Shizuku.removeRequestPermissionResultListener(shizukuPermListener) }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOverlayIntent(intent)
    }

    private fun handleOverlayIntent(intent: Intent?) {
        val wsIndex = intent?.getIntExtra(EXTRA_WORKSPACE_INDEX, -1) ?: -1
        if (wsIndex >= 0) {
            viewModel.closeOverlays()
            viewModel.setWorkspace(wsIndex)
        }
        when (intent?.getStringExtra(EXTRA_OPEN_OVERLAY)) {
            OVERLAY_WALKER -> viewModel.openWalker()
            OVERLAY_SPLIT_PICKER -> viewModel.openSplitPicker()
            OVERLAY_MENU -> viewModel.openMenu()
            OVERLAY_SWITCHER -> viewModel.openSwitcher()
            OVERLAY_WEATHER -> viewModel.openWeather()
            OVERLAY_CALENDAR -> viewModel.toggleCalendar()
            OVERLAY_NOTIFICATIONS -> viewModel.openNotifications()
            OVERLAY_MEDIA -> viewModel.openMedia()
            OVERLAY_WIDGETS -> viewModel.toggleWidgets()
            OVERLAY_SETUP -> viewModel.openSetupWizard()
        }
    }

    private fun applySystemBarVisibility(showNavBar: Boolean, isDarkTheme: Boolean) {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0
            }
        }
        // Clear any top cutout margin Android's DecorView may inject on LinearLayout under Freeform/immersive
        window.decorView.post {
            val contentParent = findViewById<android.view.View>(android.R.id.content)?.parent as? android.view.View
            val lp = contentParent?.layoutParams as? android.view.ViewGroup.MarginLayoutParams
            if (lp != null && lp.topMargin != 0) {
                lp.topMargin = 0
                contentParent.layoutParams = lp
            }
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !isDarkTheme
        controller.isAppearanceLightNavigationBars = !isDarkTheme
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        // Always hide Android's status bar so Omarchy Bar is the sole top bar (no double bar!)
        controller.hide(WindowInsetsCompat.Type.statusBars())

        if (showNavBar) {
            controller.show(WindowInsetsCompat.Type.navigationBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.navigationBars())
        }
    }

    companion object {
        @Volatile
        var isHomeForeground: Boolean = false

        const val EXTRA_OPEN_OVERLAY = "com.omarchy.launcher.OPEN_OVERLAY"
        const val EXTRA_WORKSPACE_INDEX = "com.omarchy.launcher.WORKSPACE_INDEX"
        const val OVERLAY_WALKER = "walker"
        const val OVERLAY_SPLIT_PICKER = "split_picker"
        const val OVERLAY_MENU = "menu"
        const val OVERLAY_SWITCHER = "switcher"
        const val OVERLAY_WEATHER = "weather"
        const val OVERLAY_CALENDAR = "calendar"
        const val OVERLAY_NOTIFICATIONS = "notifications"
        const val OVERLAY_MEDIA = "media"
        const val OVERLAY_WIDGETS = "widgets"
        const val OVERLAY_SETUP = "setup"
    }
}
