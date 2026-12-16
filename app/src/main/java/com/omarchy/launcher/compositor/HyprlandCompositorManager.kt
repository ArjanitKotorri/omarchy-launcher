package com.omarchy.launcher.compositor

import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.display.IVirtualDisplayCallback
import android.hardware.display.VirtualDisplayConfig
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import com.omarchy.launcher.BuildConfig
import com.omarchy.launcher.data.ShizukuTaskEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

data class TiledDisplaySession(
    val packageName: String,
    val displayId: Int,
    val callback: IVirtualDisplayCallback.Stub,
    val width: Int,
    val height: Int,
    val densityDpi: Int,
    val lastActiveAt: Long = System.currentTimeMillis(),
)

/**
 * Zero-process, hardware-accelerated Hyprland VirtualDisplay Compositor using direct
 * `ShizukuBinderWrapper` IPC (`IDisplayManager`, `IInputManager`, `IWindowManager`, `IActivityTaskManager`).
 *
 * Works cleanly on Android 14–16 & Xiaomi HyperOS 3.0 without requiring a separate Shizuku UserService
 * process (saving ~35 MB RAM and avoiding Android 16's `LoadedApk.makeApplication()` starter crash).
 */
object HyprlandCompositorManager {

    private const val TAG = "HyprCompositorMgr"
    private const val MAX_LIVE_DISPLAYS = 4

    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "omarchy-compositor-io").apply { isDaemon = true }
    }

    // Dedicated MAX_PRIORITY thread exclusively for 120Hz touch/key injection (never blocks on DisplayManager/ATM!)
    private val inputExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "omarchy-compositor-input").apply {
            isDaemon = true
            priority = Thread.MAX_PRIORITY
        }
    }

    @Volatile
    private var hiddenApiUnlocked = false

    // Cached Binder proxies & Method handles -> ZERO reflection and ZERO IPC lookup per touch frame!
    @Volatile
    private var cachedInputManager: Any? = null

    @Volatile
    private var cachedInjectMethod: java.lang.reflect.Method? = null

    @Volatile
    private var cachedSetDisplayIdMethod: java.lang.reflect.Method? = null

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _lastError = MutableStateFlow("")
    val lastError: StateFlow<String> = _lastError.asStateFlow()

    private val sessions = ConcurrentHashMap<String, TiledDisplaySession>()
    private val _activeSessions = MutableStateFlow<Map<String, TiledDisplaySession>>(emptyMap())
    val activeSessions: StateFlow<Map<String, TiledDisplaySession>> = _activeSessions.asStateFlow()

    // Apps the user explicitly popped out to Display 0 for this session
    private val sessionNativeBypass = ConcurrentHashMap.newKeySet<String>()
    private val _bypassEpoch = MutableStateFlow(0)
    val bypassEpoch: StateFlow<Int> = _bypassEpoch.asStateFlow()

    private fun unlockHiddenApis() {
        if (hiddenApiUnlocked) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { HiddenApiBypass.addHiddenApiExemptions("L") }
        }
        hiddenApiUnlocked = true
    }

    fun ensureBound() {
        val ready = isReady()
        _isConnected.value = ready
        if (ready) unlockHiddenApis()
    }

    fun isReady(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ShizukuTaskEngine.isReady()
    }

    private fun getDisplayManager(): Any? {
        if (!isReady()) return null
        unlockHiddenApis()
        return runCatching {
            val raw = SystemServiceHelper.getSystemService("display") ?: return null
            val wrapped = ShizukuBinderWrapper(raw)
            val stub = Class.forName("android.hardware.display.IDisplayManager\$Stub")
            stub.getMethod("asInterface", IBinder::class.java).invoke(null, wrapped)
        }.getOrNull()
    }

    private fun getInputManager(): Any? {
        if (!isReady()) {
            cachedInputManager = null
            return null
        }
        cachedInputManager?.let { return it }
        unlockHiddenApis()
        return runCatching {
            val raw = SystemServiceHelper.getSystemService("input") ?: return null
            val wrapped = ShizukuBinderWrapper(raw)
            val stub = Class.forName("android.hardware.input.IInputManager\$Stub")
            val im = stub.getMethod("asInterface", IBinder::class.java).invoke(null, wrapped)
            if (im != null) {
                cachedInputManager = im
                val imIface = Class.forName("android.hardware.input.IInputManager")
                cachedInjectMethod = imIface.methods.firstOrNull {
                    it.name == "injectInputEvent" && it.parameterTypes.size == 2
                }
                cachedSetDisplayIdMethod = InputEvent::class.java
                    .getMethod("setDisplayId", Int::class.javaPrimitiveType)
            }
            im
        }.getOrNull()
    }

    private fun getWindowManager(): Any? {
        if (!isReady()) return null
        unlockHiddenApis()
        return runCatching {
            val raw = SystemServiceHelper.getSystemService("window") ?: return null
            val wrapped = ShizukuBinderWrapper(raw)
            val stub = Class.forName("android.view.IWindowManager\$Stub")
            stub.getMethod("asInterface", IBinder::class.java).invoke(null, wrapped)
        }.getOrNull()
    }

    private fun getActivityTaskManager(): Any? {
        if (!isReady()) return null
        unlockHiddenApis()
        return runCatching {
            val raw = SystemServiceHelper.getSystemService("activity_task") ?: return null
            val wrapped = ShizukuBinderWrapper(raw)
            val stub = Class.forName("android.app.IActivityTaskManager\$Stub")
            stub.getMethod("asInterface", IBinder::class.java).invoke(null, wrapped)
        }.getOrNull()
    }

    /**
     * Smart auto-bypass: banking, NFC wallets, virtual cards, camera HAL, Shizuku, Play Store,
     * and Android system security apps open natively on Display 0 so `FLAG_SECURE`, NFC, and
     * camera hardware stay 100% untouched.
     */
    fun shouldBypassToNativeDisplay(packageName: String): Boolean {
        if (packageName.startsWith("webapp:")) return true
        if (packageName == BuildConfig.APPLICATION_ID) return true
        if (sessionNativeBypass.contains(packageName)) return true
        val lower = packageName.lowercase()
        val bypassTokens = listOf(
            "camera",
            "bank",
            "pay",
            "wallet",
            "revolut",
            "wise",
            "paypal",
            "raiffeisen",
            "procredit",
            "teb",
            "bkt",
            "nlb",
            "rbko",
            "shizuku",
            "securitycenter",
            "packageinstaller",
            "permissioncontroller",
            "com.android.vending",
            "com.android.phone",
            "dialer",
            "incallui",
        )
        return bypassTokens.any { lower.contains(it) }
    }

    fun canTilePackage(packageName: String): Boolean {
        return isReady() && !shouldBypassToNativeDisplay(packageName)
    }

    /**
     * Marks `packageName` for native Display-0 fullscreen, releases its VirtualDisplay & old task
     * FIRST on `ioExecutor`, and ONLY AFTER release completes invokes `onReleased` on the Main thread!
     * Eliminates the race condition where `removeTasksOnDisplay` killed the newly-launched fullscreen app.
     */
    fun markNativeBypassAndRelease(packageName: String, onReleased: () -> Unit) {
        sessionNativeBypass.add(packageName)
        _bypassEpoch.value = _bypassEpoch.value + 1
        val removed = sessions.remove(packageName)
        _activeSessions.value = sessions.toMap()
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        if (removed == null) {
            mainHandler.post(onReleased)
            return
        }
        ioExecutor.execute {
            val dm = getDisplayManager()
            if (dm != null) {
                releaseDisplayInternal(dm, removed)
            }
            // Brief settle so ActivityTaskManager finishes tearing down the virtual display before Display-0 launch
            mainHandler.postDelayed(onReleased, 90L)
        }
    }

    fun markNativeBypass(packageName: String) {
        sessionNativeBypass.add(packageName)
        _bypassEpoch.value = _bypassEpoch.value + 1
        releaseSession(packageName)
    }

    fun isSessionBypassed(packageName: String): Boolean = sessionNativeBypass.contains(packageName)

    /** Restores a previously popped-out fullscreen app back into Hyprland VirtualDisplay tiling (with gaps). */
    fun clearNativeBypass(packageName: String) {
        sessionNativeBypass.remove(packageName)
        _bypassEpoch.value = _bypassEpoch.value + 1
    }

    fun getDisplayId(packageName: String): Int = sessions[packageName]?.displayId ?: -1

    fun attachSurfaceAndLaunch(
        context: Context,
        packageName: String,
        activityName: String?,
        width: Int,
        height: Int,
        densityDpi: Int,
        surface: Surface,
        onResult: (Int, String) -> Unit = { _, _ -> },
    ) {
        val appCtx = context.applicationContext
        ioExecutor.execute {
            val dm = getDisplayManager()
            if (dm == null) {
                val err = "Shizuku DisplayManager unavailable"
                _lastError.value = err
                onResult(-1, err)
                return@execute
            }

            val existing = sessions[packageName]
            if (existing != null) {
                runCatching {
                    setVirtualDisplaySurfaceInternal(dm, existing.callback, surface)
                    if (existing.width != width || existing.height != height) {
                        resizeVirtualDisplayInternal(dm, existing.callback, width, height, densityDpi)
                    }
                    sessions[packageName] = existing.copy(
                        width = width,
                        height = height,
                        densityDpi = densityDpi,
                        lastActiveAt = System.currentTimeMillis(),
                    )
                    _activeSessions.value = sessions.toMap()
                    onResult(existing.displayId, "")
                }.onFailure { e ->
                    Log.w(TAG, "Reattach failed for $packageName: ${e.message}")
                    sessions.remove(packageName)
                    createFreshDisplayAndLaunch(appCtx, dm, packageName, activityName, width, height, densityDpi, surface, onResult)
                }
                return@execute
            }

            if (sessions.size >= MAX_LIVE_DISPLAYS) {
                val oldest = sessions.values.minByOrNull { it.lastActiveAt }
                if (oldest != null && oldest.packageName != packageName) {
                    releaseDisplayInternal(dm, oldest)
                    sessions.remove(oldest.packageName)
                }
            }

            createFreshDisplayAndLaunch(appCtx, dm, packageName, activityName, width, height, densityDpi, surface, onResult)
        }
    }

    private fun createFreshDisplayAndLaunch(
        context: Context,
        dm: Any,
        packageName: String,
        activityName: String?,
        width: Int,
        height: Int,
        densityDpi: Int,
        surface: Surface,
        onResult: (Int, String) -> Unit,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            onResult(-1, "Requires Android 13+")
            return
        }

        val w = width.coerceAtLeast(240)
        val h = height.coerceAtLeast(320)
        val dpi = densityDpi.coerceIn(160, 640)
        val safeName = "omarchy-${packageName.substringAfterLast('.').take(16)}"

        // PUBLIC | PRESENTATION | OWN_CONTENT_ONLY | SUPPORTS_TOUCH | ROTATES_WITH_CONTENT |
        // DESTROY_CONTENT_ON_REMOVAL | TRUSTED (omits SHOULD_SHOW_SYSTEM_DECORATIONS -> zero double bars!)
        val trustedFlags = (1 shl 0) or
            (1 shl 1) or
            (1 shl 3) or
            (1 shl 6) or
            (1 shl 7) or
            (1 shl 8) or
            (1 shl 10)

        val callback = object : IVirtualDisplayCallback.Stub() {
            override fun onPaused() = Unit
            override fun onResumed() = Unit
            override fun onStopped() {
                sessions.remove(packageName)
                _activeSessions.value = sessions.toMap()
            }
        }

        val configBuilder = VirtualDisplayConfig.Builder(safeName, w, h, dpi)
            .setSurface(surface)
            .setFlags(trustedFlags)
        // Match the phone's high-refresh OLED (up to 120Hz) on Android 14–16 instead of capping at 60Hz!
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                val displayRate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    context.display?.refreshRate ?: 120f
                } else {
                    120f
                }
                configBuilder.setRequestedRefreshRate(displayRate.coerceIn(60f, 120f))
            }
        }
        val config = configBuilder.build()

        var displayId = -1
        var createErr = ""

        runCatching {
            val dmIface = Class.forName("android.hardware.display.IDisplayManager")
            val createMethod = dmIface.methods.firstOrNull { m ->
                m.name == "createVirtualDisplay" && m.parameterTypes.firstOrNull() == VirtualDisplayConfig::class.java
            }
            if (createMethod != null) {
                val args = Array<Any?>(createMethod.parameterTypes.size) { idx ->
                    val pt = createMethod.parameterTypes[idx]
                    when {
                        pt == VirtualDisplayConfig::class.java -> config
                        pt.name.contains("IVirtualDisplayCallback") -> callback
                        pt == String::class.java -> "com.android.shell"
                        else -> null // IMediaProjection / virtualDevice
                    }
                }
                displayId = (createMethod.invoke(dm, *args) as? Int) ?: -1
            } else {
                createErr = "IDisplayManager.createVirtualDisplay(VirtualDisplayConfig, ...) not found"
            }
        }.onFailure { e ->
            val cause = e.cause ?: e
            createErr = "createVirtualDisplay failed: ${cause.javaClass.simpleName}: ${cause.message}"
            Log.e(TAG, createErr, cause)
        }

        if (displayId <= 0) {
            val err = createErr.ifBlank { "createVirtualDisplay returned $displayId" }
            _lastError.value = err
            onResult(-1, err)
            return
        }

        // Route soft keyboard (Gboard) to Display 0 so typing works natively inside tiled apps!
        configureDisplayImeFallback(displayId)

        val session = TiledDisplaySession(
            packageName = packageName,
            displayId = displayId,
            callback = callback,
            width = w,
            height = h,
            densityDpi = dpi,
        )
        sessions[packageName] = session
        _activeSessions.value = sessions.toMap()
        Log.e(TAG, "CREATED VirtualDisplay '$safeName' displayId=$displayId (${w}x${h}@${dpi}dpi)")

        val launchErr = launchPackageOnDisplayInternal(context, packageName, activityName, displayId)
        if (launchErr.isNotEmpty()) {
            _lastError.value = launchErr
            Log.e(TAG, launchErr)
            onResult(displayId, launchErr)
        } else {
            _lastError.value = ""
            onResult(displayId, "")
        }
    }

    private fun configureDisplayImeFallback(displayId: Int) {
        val wm = getWindowManager() ?: return
        runCatching {
            val wmIface = Class.forName("android.view.IWindowManager")
            wmIface.getMethod("setDisplayImePolicy", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                .invoke(wm, displayId, 1) // DISPLAY_IME_POLICY_FALLBACK_DISPLAY
        }
    }

    private fun setVirtualDisplaySurfaceInternal(dm: Any, callback: IVirtualDisplayCallback.Stub, surface: Surface?) {
        val dmIface = Class.forName("android.hardware.display.IDisplayManager")
        val m = dmIface.methods.firstOrNull { it.name == "setVirtualDisplaySurface" } ?: return
        m.invoke(dm, callback, surface)
    }

    private fun resizeVirtualDisplayInternal(
        dm: Any,
        callback: IVirtualDisplayCallback.Stub,
        width: Int,
        height: Int,
        densityDpi: Int,
    ) {
        val dmIface = Class.forName("android.hardware.display.IDisplayManager")
        val m = dmIface.methods.firstOrNull { it.name == "resizeVirtualDisplay" } ?: return
        m.invoke(dm, callback, width, height, densityDpi)
    }

    private fun releaseDisplayInternal(dm: Any, session: TiledDisplaySession) {
        runCatching { removeTasksOnDisplayInternal(session.displayId) }
        runCatching {
            val dmIface = Class.forName("android.hardware.display.IDisplayManager")
            val m = dmIface.methods.firstOrNull { it.name == "releaseVirtualDisplay" }
            m?.invoke(dm, session.callback)
        }
        Log.e(TAG, "RELEASED VirtualDisplay id=${session.displayId} (${session.packageName})")
    }

    private fun launchPackageOnDisplayInternal(
        context: Context,
        packageName: String,
        activityName: String?,
        displayId: Int,
    ): String {
        val intent = if (!activityName.isNullOrBlank()) {
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(packageName, activityName)
            }
        } else {
            context.packageManager.getLaunchIntentForPackage(packageName)
        } ?: return "No launch intent for $packageName"

        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

        val opts = ActivityOptions.makeBasic().apply {
            launchDisplayId = displayId
            // Force WINDOWING_MODE_FULLSCREEN (1) on our VirtualDisplay so HyperOS NEVER scales it to 0.55x!
            runCatching {
                ActivityOptions::class.java
                    .getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
                    .invoke(this, 1)
            }
        }.toBundle()

        // 1. Try privileged IActivityTaskManager.startActivityAsUser (runs as com.android.shell UID 2000!)
        val atm = getActivityTaskManager()
        if (atm != null) {
            val atmRes = runCatching {
                val atmIface = Class.forName("android.app.IActivityTaskManager")
                val method = atmIface.methods.firstOrNull { m ->
                    m.name == "startActivityAsUser" && m.parameterTypes.size >= 11
                }
                if (method != null) {
                    val userId = Process.myUserHandle().hashCode()
                    val args = Array<Any?>(method.parameterTypes.size) { idx ->
                        val pt = method.parameterTypes[idx]
                        when {
                            pt == Intent::class.java -> intent
                            pt == android.os.Bundle::class.java -> opts
                            pt == String::class.java && idx == 1 -> "com.android.shell"
                            pt == Int::class.javaPrimitiveType && idx == method.parameterTypes.lastIndex -> userId
                            pt == Int::class.javaPrimitiveType -> 0
                            else -> null
                        }
                    }
                    val code = (method.invoke(atm, *args) as? Int) ?: -1
                    code >= 0
                } else {
                    false
                }
            }.getOrDefault(false)
            if (atmRes) return ""
        }

        // 2. Fallback: direct Context.startActivity with launchDisplayId
        return runCatching {
            context.startActivity(intent, opts)
            ""
        }.getOrElse { e ->
            "launch($packageName -> d$displayId) failed: ${e.javaClass.simpleName}: ${e.message}"
        }
    }

    fun detachSurface(packageName: String) {
        val existing = sessions[packageName] ?: return
        ioExecutor.execute {
            val dm = getDisplayManager() ?: return@execute
            runCatching { setVirtualDisplaySurfaceInternal(dm, existing.callback, null) }
        }
    }

    fun releaseSession(packageName: String) {
        val removed = sessions.remove(packageName) ?: return
        _activeSessions.value = sessions.toMap()
        ioExecutor.execute {
            val dm = getDisplayManager() ?: return@execute
            releaseDisplayInternal(dm, removed)
        }
    }

    fun releaseAllSessions() {
        val all = sessions.values.toList()
        sessions.clear()
        _activeSessions.value = emptyMap()
        ioExecutor.execute {
            val dm = getDisplayManager() ?: return@execute
            all.forEach { releaseDisplayInternal(dm, it) }
        }
    }

    fun injectTouch(displayId: Int, event: MotionEvent) {
        if (displayId <= 0 || !isReady()) return
        val copy = MotionEvent.obtain(event)
        inputExecutor.execute {
            try {
                copy.source = InputDevice.SOURCE_TOUCHSCREEN
                setEventDisplayId(copy, displayId)
                injectInputEventInternal(copy)
            } finally {
                copy.recycle()
            }
        }
    }

    fun injectBack(packageName: String): Boolean {
        val displayId = sessions[packageName]?.displayId ?: return false
        if (!isReady()) return false
        inputExecutor.execute {
            val now = SystemClock.uptimeMillis()
            val down = KeyEvent(
                now,
                now,
                KeyEvent.ACTION_DOWN,
                KeyEvent.KEYCODE_BACK,
                0,
                0,
                KeyCharacterMap.VIRTUAL_KEYBOARD,
                0,
                KeyEvent.FLAG_FROM_SYSTEM,
                InputDevice.SOURCE_KEYBOARD,
            )
            val up = KeyEvent(
                now,
                now + 12L,
                KeyEvent.ACTION_UP,
                KeyEvent.KEYCODE_BACK,
                0,
                0,
                KeyCharacterMap.VIRTUAL_KEYBOARD,
                0,
                KeyEvent.FLAG_FROM_SYSTEM,
                InputDevice.SOURCE_KEYBOARD,
            )
            setEventDisplayId(down, displayId)
            setEventDisplayId(up, displayId)
            injectInputEventInternal(down)
            injectInputEventInternal(up)
        }
        return true
    }

    private fun setEventDisplayId(event: InputEvent, displayId: Int) {
        val m = cachedSetDisplayIdMethod ?: runCatching {
            InputEvent::class.java
                .getMethod("setDisplayId", Int::class.javaPrimitiveType)
                .also { cachedSetDisplayIdMethod = it }
        }.getOrNull() ?: return
        runCatching { m.invoke(event, displayId) }
    }

    private fun injectInputEventInternal(event: InputEvent) {
        val im = getInputManager() ?: return
        val m = cachedInjectMethod ?: return
        runCatching {
            m.invoke(im, event, 0) // INJECT_INPUT_EVENT_MODE_ASYNC
        }.onFailure {
            // Binder died -> clear cache so next touch re-acquires cleanly
            cachedInputManager = null
        }
    }

    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    private fun removeTasksOnDisplayInternal(displayId: Int) {
        val atm = getActivityTaskManager() ?: return
        runCatching {
            val getRecent = atm.javaClass.getMethod(
                "getRecentTasks",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
            )
            val slice = getRecent.invoke(atm, 24, ActivityManager.RECENT_WITH_EXCLUDED, Process.myUserHandle().hashCode())
            val tasks = if (slice != null) {
                (slice.javaClass.getMethod("getList").invoke(slice) as? List<ActivityManager.RecentTaskInfo>).orEmpty()
            } else {
                emptyList()
            }
            val removeTask = atm.javaClass.getMethod("removeTask", Int::class.javaPrimitiveType)
            val displayIdField = runCatching {
                ActivityManager.RecentTaskInfo::class.java.getField("displayId")
            }.getOrNull()
            for (t in tasks) {
                val tid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) t.taskId else t.persistentId
                val taskDisplay = runCatching { displayIdField?.getInt(t) ?: -1 }.getOrDefault(-1)
                if (taskDisplay == displayId && tid >= 0) {
                    runCatching { removeTask.invoke(atm, tid) }
                }
            }
        }
    }
}
