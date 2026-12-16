package com.omarchy.launcher.data

import android.Manifest
import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.omarchy.launcher.R
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

enum class ShizukuStatus(val label: String) {
    NOT_INSTALLED("Install"),
    NOT_RUNNING("Start Shizuku"),
    NEEDS_PERMISSION("Grant Access"),
    READY("Connected"),
}

data class LiveOsTask(
    val taskId: Int,
    val packageName: String,
    val label: String,
)

/**
 * Zero-overhead, battery-friendly Shizuku Task Engine.
 *
 * Uses direct on-demand Binder IPC (`ShizukuBinderWrapper` on Android's `activity_task` service)
 * with ZERO background polling, ZERO wake locks, and ZERO extra processes:
 *  - `getLiveRecentTasks()` reads the exact OS Recents task list (`IActivityTaskManager.getRecentTasks`).
 *  - `removeTaskForPackage()` calls `IActivityTaskManager.removeTask(taskId)` to silently remove
 *    an app from BOTH Omarchy's Waybar AND Android System Recents while freeing its RAM.
 *  - `clearAllTasks()` silently removes every open non-launcher task from Android System Recents.
 */
object ShizukuTaskEngine {

    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val REQUEST_CODE_SHIZUKU = 9417

    @Volatile
    private var hiddenApiUnlocked = false

    private fun ensureHiddenApiUnlocked() {
        if (hiddenApiUnlocked) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                // Prefix exemptions (NO trailing ';') so $Stub and $Stub$Proxy are also unlocked!
                HiddenApiBypass.addHiddenApiExemptions(
                    "Landroid/app/IActivityTaskManager",
                    "Landroid/app/IActivityManager",
                    "Landroid/app/ActivityOptions",
                    "Landroid/content/pm/IPackageManager",
                    "Landroid/content/pm/ParceledListSlice",
                    "Landroid/content/om/IOverlayManager",
                )
            }
        }
        hiddenApiUnlocked = true
    }

    fun isShizukuInstalled(context: Context): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)
    }

    fun getStatus(context: Context): ShizukuStatus {
        if (!Shizuku.pingBinder()) {
            return if (isShizukuInstalled(context)) {
                ShizukuStatus.NOT_RUNNING
            } else {
                ShizukuStatus.NOT_INSTALLED
            }
        }
        return if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            ShizukuStatus.READY
        } else {
            ShizukuStatus.NEEDS_PERMISSION
        }
    }

    fun isReady(): Boolean {
        return runCatching {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    /**
     * Proactively requests the Shizuku binder if `shizuku_server` is running but hasn't pushed
     * the binder to our process yet (e.g., right after an APK update or launcher restart).
     */
    fun ensureBinderConnected(context: Context) {
        if (Shizuku.pingBinder()) return
        if (!isShizukuInstalled(context)) return
        runCatching {
            rikka.shizuku.ShizukuProvider.requestBinderForNonProviderProcess(context.applicationContext)
        }
    }

    fun requestPermission() {
        runCatching {
            if (Shizuku.pingBinder() && !Shizuku.isPreV11()) {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            }
        }
    }

    private fun getActivityTaskManager(): Any? {
        if (!isReady()) return null
        ensureHiddenApiUnlocked()
        return runCatching {
            val rawBinder = SystemServiceHelper.getSystemService("activity_task") ?: return null
            val wrapped = ShizukuBinderWrapper(rawBinder)
            val stubClass = Class.forName("android.app.IActivityTaskManager\$Stub")
            val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
            asInterface.invoke(null, wrapped)
        }.getOrNull()
    }

    private fun getActivityManager(): Any? {
        if (!isReady()) return null
        ensureHiddenApiUnlocked()
        return runCatching {
            val rawBinder = SystemServiceHelper.getSystemService("activity") ?: return null
            val wrapped = ShizukuBinderWrapper(rawBinder)
            val stubClass = Class.forName("android.app.IActivityManager\$Stub")
            val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
            asInterface.invoke(null, wrapped)
        }.getOrNull()
    }

    private fun currentUserId(): Int = Process.myUserHandle().hashCode()

    private fun extractPackageName(info: ActivityManager.RecentTaskInfo): String? {
        val base = info.baseIntent?.component?.packageName
        if (!base.isNullOrBlank()) return base
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            info.baseActivity?.packageName?.takeIf { it.isNotBlank() }?.let { return it }
            info.topActivity?.packageName?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return info.origActivity?.packageName?.takeIf { it.isNotBlank() }
    }

    /**
     * Reads the exact live list of open user-app tasks from Android's `IActivityTaskManager`.
     * Returns `null` if Shizuku is not ready (caller should keep local tracking as fallback).
     */
    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    fun getLiveRecentTasks(context: Context): List<LiveOsTask>? {
        val atm = getActivityTaskManager() ?: return null
        return runCatching {
            val method = atm.javaClass.getMethod(
                "getRecentTasks",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
            )
            // flags = 2 (RECENT_IGNORE_UNAVAILABLE) returns all real visible Recents tasks on HyperOS & AOSP
            val slice = method.invoke(atm, 32, ActivityManager.RECENT_IGNORE_UNAVAILABLE, currentUserId())
                ?: return emptyList()
            val listMethod = slice.javaClass.getMethod("getList")
            val tasks = (listMethod.invoke(slice) as? List<ActivityManager.RecentTaskInfo>).orEmpty()
            val pm = context.packageManager

            val seenPkgs = LinkedHashSet<String>()
            val result = mutableListOf<LiveOsTask>()
            for (info in tasks) {
                val pkg = extractPackageName(info) ?: continue
                if (pkg == context.packageName ||
                    pkg == "com.android.systemui" ||
                    pkg == "com.android.launcher3" ||
                    pkg == "com.google.android.apps.nexuslauncher" ||
                    pkg == "com.miui.home" ||
                    pkg == "com.mi.android.globallauncher" ||
                    pkg == SHIZUKU_PACKAGE ||
                    pkg.contains("permissioncontroller") ||
                    pkg.contains("packageinstaller") ||
                    pkg.contains("intentresolver")
                ) {
                    continue
                }
                if (pm.getLaunchIntentForPackage(pkg) == null) continue
                if (!seenPkgs.add(pkg)) continue

                val label = runCatching {
                    val ai = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(ai).toString()
                }.getOrDefault(pkg.substringAfterLast('.'))

                val id = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) info.taskId else info.persistentId
                if (id >= 0) {
                    result += LiveOsTask(taskId = id, packageName = pkg, label = label)
                }
            }
            // Reverse so oldest-opened is workspace 2 and most-recently-opened is highest number (stable numbering!)
            result.reversed()
        }.getOrNull()
    }

    /**
     * Silently removes the target app's task(s) from Android System Recents AND force-stops it
     * to free 100% of its background RAM immediately.
     */
    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    fun removeTaskForPackage(context: Context, packageName: String): Boolean {
        val atm = getActivityTaskManager() ?: return false
        return runCatching {
            val getMethod = atm.javaClass.getMethod(
                "getRecentTasks",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
            )
            val slice = getMethod.invoke(atm, 40, ActivityManager.RECENT_WITH_EXCLUDED, currentUserId())
            val tasks = if (slice != null) {
                (slice.javaClass.getMethod("getList").invoke(slice) as? List<ActivityManager.RecentTaskInfo>).orEmpty()
            } else {
                emptyList()
            }
            val removeMethod = atm.javaClass.getMethod("removeTask", Int::class.javaPrimitiveType)
            var removedAny = false
            for (info in tasks) {
                if (extractPackageName(info) == packageName) {
                    val id = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) info.taskId else info.persistentId
                    if (id >= 0) {
                        val ok = (removeMethod.invoke(atm, id) as? Boolean) == true
                        if (ok) removedAny = true
                    }
                }
            }
            // Also force-stop via IActivityManager to free 100% of RAM on HyperOS & AOSP
            runCatching {
                val am = getActivityManager()
                if (am != null) {
                    val forceStop = am.javaClass.getMethod("forceStopPackage", String::class.java, Int::class.javaPrimitiveType)
                    forceStop.invoke(am, packageName, currentUserId())
                    removedAny = true
                }
            }
            runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                am.killBackgroundProcesses(packageName)
            }
            removedAny
        }.getOrDefault(false)
    }

    /**
     * Silently removes ALL open non-launcher tasks from Android System Recents in one fast batch.
     */
    fun clearAllTasks(context: Context): Boolean {
        val atm = getActivityTaskManager() ?: return false
        return runCatching {
            val tasks = getLiveRecentTasks(context).orEmpty()
            val removeMethod = atm.javaClass.getMethod("removeTask", Int::class.javaPrimitiveType)
            val iAm = getActivityManager()
            val forceStop = iAm?.javaClass?.getMethod("forceStopPackage", String::class.java, Int::class.javaPrimitiveType)
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            for (t in tasks) {
                runCatching { removeMethod.invoke(atm, t.taskId) }
                runCatching { forceStop?.invoke(iAm, t.packageName, currentUserId()) }
                runCatching { am.killBackgroundProcesses(t.packageName) }
            }
            true
        }.getOrDefault(false)
    }

    // ── HyperOS Takeover Mode (WRITE_SECURE_SETTINGS granted once via Shizuku, persists across reboots!) ──

    fun hasWriteSecureSettings(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Grants `WRITE_SECURE_SETTINGS` to Omarchy Launcher via Shizuku (`IPackageManager`).
     * Once granted, this permission persists even after rebooting the phone!
     */
    fun ensureWriteSecureSettings(context: Context): Boolean {
        if (hasWriteSecureSettings(context)) return true
        if (!isReady()) return false
        ensureHiddenApiUnlocked()
        runCatching {
            val rawBinder = SystemServiceHelper.getSystemService("package") ?: return false
            val wrapped = ShizukuBinderWrapper(rawBinder)
            val stubClass = Class.forName("android.content.pm.IPackageManager\$Stub")
            val ipm = stubClass.getMethod("asInterface", IBinder::class.java).invoke(null, wrapped)
                ?: return false
            val grant = ipm.javaClass.getMethod(
                "grantRuntimePermission",
                String::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
            )
            grant.invoke(ipm, context.packageName, Manifest.permission.WRITE_SECURE_SETTINGS, currentUserId())
        }
        return hasWriteSecureSettings(context)
    }

    fun isHyperOsNavHidden(context: Context): Boolean {
        return runCatching {
            Settings.Global.getInt(context.contentResolver, "force_fsg_nav_bar", 0) == 1
        }.getOrDefault(false)
    }

    /** Returns true on Xiaomi / Redmi / POCO devices running MIUI or HyperOS. */
    fun isXiaomiHyperOs(): Boolean {
        val m = Build.MANUFACTURER.lowercase()
        val b = Build.BRAND.lowercase()
        return m.contains("xiaomi") || b.contains("xiaomi") || b.contains("redmi") || b.contains("poco")
    }

    /**
     * Enables Android's native gestural navigation overlay (`com.android.internal.systemui.navbar.gestural`)
     * directly via `IOverlayManager` over Shizuku Binder IPC — zero shell process, zero idle overhead!
     * Required on HyperOS 2/3 so full-screen edge gestures stay active with third-party launchers.
     */
    fun setGesturalNavOverlayEnabled(enabled: Boolean): Boolean {
        if (!isReady()) return false
        ensureHiddenApiUnlocked()
        return runCatching {
            val rawBinder = SystemServiceHelper.getSystemService("overlay") ?: return false
            val wrapped = ShizukuBinderWrapper(rawBinder)
            val stubClass = Class.forName("android.content.om.IOverlayManager\$Stub")
            val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
            val om = asInterface.invoke(null, wrapped) ?: return false
            val targetPkg = if (enabled) {
                "com.android.internal.systemui.navbar.gestural"
            } else {
                "com.android.internal.systemui.navbar.threebutton"
            }
            val omIface = Class.forName("android.content.om.IOverlayManager")
            val setExcl = omIface.getMethod(
                "setEnabledExclusiveInCategory",
                String::class.java,
                Int::class.javaPrimitiveType,
            )
            setExcl.invoke(om, targetPkg, currentUserId()) as? Boolean ?: true
        }.getOrDefault(false)
    }

    /**
     * Lightweight on-resume guard for HyperOS 2/3: if the user enabled Hide 3-Button Bar,
     * re-asserts `force_fsg_nav_bar=1` + `navbar.gestural` overlay in case HyperOS tried to revert it.
     */
    fun ensureHyperOsGesturesActive(context: Context) {
        if (!isHyperOsNavHidden(context)) return
        runCatching {
            if (hasWriteSecureSettings(context)) {
                Settings.Global.putInt(context.contentResolver, "force_fsg_nav_bar", 1)
                Settings.Global.putInt(context.contentResolver, "hide_gesture_line", 1)
            }
            if (isReady()) {
                setGesturalNavOverlayEnabled(true)
            }
        }
    }

    /**
     * Globally hides Xiaomi HyperOS's forced 3-button navigation bar (`force_fsg_nav_bar=1` +
     * `hide_gesture_line=1` + `IOverlayManager` gestural overlay) so full-screen gestures stay active!
     */
    fun setHyperOsNavHidden(context: Context, hidden: Boolean): Boolean {
        if (!ensureWriteSecureSettings(context)) return false
        return runCatching {
            val v = if (hidden) 1 else 0
            Settings.Global.putInt(context.contentResolver, "force_fsg_nav_bar", v)
            Settings.Global.putInt(context.contentResolver, "hide_gesture_line", v)
            // Globally suppress Android's native status bar in third-party apps while excluding
            // com.omarchy.launcher itself (which hides the status bar edge-to-edge without black cutout letterbox!)
            Settings.Global.putString(
                context.contentResolver,
                "policy_control",
                if (hidden) "immersive.status=apps,-${context.packageName}" else "",
            )
            // Enable native gestural navbar overlay so HyperOS 2/3 edge-swipe gestures stay alive!
            setGesturalNavOverlayEnabled(hidden)
            true
        }.getOrDefault(false)
    }

    fun isCrispTransitionsEnabled(context: Context): Boolean {
        return runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.TRANSITION_ANIMATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

    /**
     * Disables Xiaomi's stock app zoom transition (`transition_animation_scale = 0.0`)
     * so switching between Home and apps feels instant & crisp like Hyprland.
     */
    fun setCrispTransitions(context: Context, enabled: Boolean): Boolean {
        if (!ensureWriteSecureSettings(context)) return false
        return runCatching {
            Settings.Global.putFloat(
                context.contentResolver,
                Settings.Global.TRANSITION_ANIMATION_SCALE,
                if (enabled) 0f else 1f,
            )
            true
        }.getOrDefault(false)
    }

    // ── True Hyprland Window Shrinking (Android Freeform + setLaunchBounds — ZERO pixel clipping!) ──

    fun isFreeformShrinkEnabled(context: Context): Boolean {
        return runCatching {
            Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) == 1
        }.getOrDefault(false)
    }

    fun setFreeformShrinkEnabled(context: Context, enabled: Boolean): Boolean {
        if (!ensureWriteSecureSettings(context)) return false
        return runCatching {
            val v = if (enabled) 1 else 0
            Settings.Global.putInt(context.contentResolver, "enable_freeform_support", v)
            Settings.Global.putInt(context.contentResolver, "force_resizable_activities", v)
            true
        }.getOrDefault(false)
    }

    /**
     * Computes the exact Hyprland tiled window bounds matching `HyprlandFrameView.innerRect`
     * so apps genuinely shrink inside the border gap instead of having their edge pixels clipped!
     */
    fun computeHyprlandWindowBounds(context: Context): Rect {
        val dm = context.resources.displayMetrics
        val density = dm.density
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager
        val fullW: Int
        val fullH: Int
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
            val b = wm.maximumWindowMetrics.bounds
            fullW = b.width()
            fullH = b.height()
        } else {
            val realDm = android.util.DisplayMetrics()
            @Suppress("DEPRECATION")
            wm?.defaultDisplay?.getRealMetrics(realDm)
            fullW = realDm.widthPixels.takeIf { it > 0 } ?: dm.widthPixels
            fullH = realDm.heightPixels.takeIf { it > 0 } ?: dm.heightPixels
        }
        val sideGap = (8.5f * density).toInt()
        val topGap = (1.5f * density).toInt()
        val bottomGap = (7f * density).toInt()
        val statusResId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        val statusPx = if (statusResId > 0) context.resources.getDimensionPixelSize(statusResId) else 0
        val topBarPx = maxOf(statusPx, (42f * density).toInt())
        return Rect(
            sideGap,
            topBarPx + topGap,
            fullW - sideGap,
            fullH - bottomGap,
        )
    }

    /**
     * Builds the ActivityOptions Bundle for launching an app in normal tiled workspace mode:
     * - On Xiaomi/HyperOS, uses crisp fullscreen + fade (avoiding HyperOS's hardcoded 0.55x Freeform popup scale;
     *   use `buildFloatingLaunchBundle()` whenever the user explicitly wants Xiaomi's native Floating Pop-Up!).
     * - On AOSP/Pixel with Freeform Shrink enabled, launches in `WINDOWING_MODE_FREEFORM (5)` resized to Hyprland bounds.
     */
    fun buildHyprlandLaunchBundle(context: Context): Bundle? {
        if (!isXiaomiHyperOs() && isFreeformShrinkEnabled(context) && isReady()) {
            ensureHiddenApiUnlocked()
            val shrunk = runCatching {
                val options = ActivityOptions.makeBasic()
                options.launchBounds = computeHyprlandWindowBounds(context)
                val setMode = ActivityOptions::class.java.getMethod(
                    "setLaunchWindowingMode",
                    Int::class.javaPrimitiveType,
                )
                setMode.invoke(options, 5) // WINDOWING_MODE_FREEFORM
                options.toBundle()
            }.getOrNull()
            if (shrunk != null) return shrunk
        }
        return runCatching {
            ActivityOptions.makeCustomAnimation(
                context,
                R.anim.omarchy_ws_fade_in,
                R.anim.omarchy_ws_fade_out,
            ).toBundle()
        }.getOrNull()
    }

    /**
     * Builds an ActivityOptions Bundle that explicitly launches any app into Xiaomi HyperOS's
     * native Floating Window / Pop-Up mode (`WINDOWING_MODE_FREEFORM = 5`), just like Hyprland `Super+V`!
     */
    fun buildFloatingLaunchBundle(context: Context): Bundle? {
        ensureHiddenApiUnlocked()
        return runCatching {
            val options = ActivityOptions.makeBasic()
            val setMode = ActivityOptions::class.java.getMethod(
                "setLaunchWindowingMode",
                Int::class.javaPrimitiveType,
            )
            setMode.invoke(options, 5) // WINDOWING_MODE_FREEFORM -> Xiaomi native Floating Pop-Up
            options.toBundle()
        }.getOrNull()
    }

    /**
     * Forces the target app's Freeform window to the exact Hyprland tiled bounds
     * (`HyprlandFrameView.innerRect`) via `IActivityTaskManager.resizeTask(taskId, bounds, RESIZE_MODE_FORCED)`.
     * Fixes Android 14/HyperOS overriding `setLaunchBounds` with a small default floating box!
     */
    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    fun resizePackageToHyprlandBounds(context: Context, packageName: String): Boolean {
        if (!isFreeformShrinkEnabled(context) || !isReady()) {
            android.util.Log.w("OmarchyResize", "skip $packageName: enabled=${isFreeformShrinkEnabled(context)} ready=${isReady()}")
            return false
        }
        val atm = getActivityTaskManager() ?: run {
            android.util.Log.w("OmarchyResize", "atm is null for $packageName")
            return false
        }
        val bounds = computeHyprlandWindowBounds(context)
        return runCatching {
            var taskId = -1

            // Look up the live task ID via IActivityTaskManager.getRecentTasks
            val getMethod = atm.javaClass.getMethod(
                "getRecentTasks",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
            )
            val slice = getMethod.invoke(atm, 16, ActivityManager.RECENT_WITH_EXCLUDED, currentUserId())
            val tasks = if (slice != null) {
                (slice.javaClass.getMethod("getList").invoke(slice) as? List<ActivityManager.RecentTaskInfo>).orEmpty()
            } else {
                emptyList()
            }
            val match = tasks.firstOrNull { extractPackageName(it) == packageName }
            if (match != null) {
                taskId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) match.taskId else match.persistentId
            }

            if (taskId < 0) {
                android.util.Log.w("OmarchyResize", "no taskId found for $packageName")
                return false
            }

            val atmIface = Class.forName("android.app.IActivityTaskManager")
            // Ensure the task is in Freeform windowing mode (5) even if it was previously opened fullscreen
            runCatching {
                atmIface.getMethod(
                    "setTaskWindowingMode",
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                    Boolean::class.javaPrimitiveType,
                ).invoke(atm, taskId, 5, false)
            }.onFailure {
                runCatching {
                    atmIface.getMethod(
                        "setTaskWindowingMode",
                        Int::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType,
                    ).invoke(atm, taskId, 5)
                }
            }
            val resize = atmIface.getMethod(
                "resizeTask",
                Int::class.javaPrimitiveType,
                Rect::class.java,
                Int::class.javaPrimitiveType,
            )
            // RESIZE_MODE_FORCED (2) is the exact mode `am task resize` uses on Android 14/15
            runCatching { resize.invoke(atm, taskId, bounds, 2) }
                .onFailure { e1 ->
                    android.util.Log.w("OmarchyResize", "resizeTask(mode=2) failed for $packageName#$taskId: $e1")
                    resize.invoke(atm, taskId, bounds, 0)
                }
            android.util.Log.i("OmarchyResize", "resized $packageName#$taskId -> $bounds")
            true
        }.onFailure { e ->
            android.util.Log.e("OmarchyResize", "resizePackageToHyprlandBounds failed for $packageName: $e", e)
        }.getOrDefault(false)
    }

    /** Schedules 3 quick one-shot resize passes right after launching an app (0% idle overhead). */
    fun scheduleHyprlandResize(context: Context, packageName: String) {
        // On Xiaomi HyperOS, native Freeform is reserved for explicit Floating Pop-Ups (buildFloatingLaunchBundle),
        // not forced on normal tiled app launches (HyperOS hardcodes a 0.55x popup scale on mode=freeform).
        if (isXiaomiHyperOs()) return
        if (!isFreeformShrinkEnabled(context) || !isReady()) return
        val appCtx = context.applicationContext
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        for (delayMs in longArrayOf(100L, 280L, 600L)) {
            mainHandler.postDelayed(
                { Thread { resizePackageToHyprlandBounds(appCtx, packageName) }.start() },
                delayMs,
            )
        }
    }
}
