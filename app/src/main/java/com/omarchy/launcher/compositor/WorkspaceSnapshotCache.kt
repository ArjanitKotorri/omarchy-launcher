package com.omarchy.launcher.compositor

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.TextureView
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight, zero-polling, GPU-accelerated thumbnail cache for live Hyprland tiled apps.
 *
 * Captures compact downscaled snapshots directly from each app's live `TextureView` ONLY
 * when needed (when opening the Tabs overview, after first frame settles, or right before
 * a tile detaches). Evicts immediately when a workspace is closed so RAM stays tiny.
 */
object WorkspaceSnapshotCache {

    private const val MAX_ENTRIES = 12
    private const val TARGET_WIDTH_PX = 280
    private const val MAX_HEIGHT_PX = 560

    private val mainHandler = Handler(Looper.getMainLooper())
    private val activeViews = ConcurrentHashMap<String, WeakReference<TextureView>>()

    private val _snapshots = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    val snapshots: StateFlow<Map<String, ImageBitmap>> = _snapshots.asStateFlow()

    fun registerTextureView(packageName: String, view: TextureView) {
        activeViews[packageName] = WeakReference(view)
    }

    fun unregisterTextureView(packageName: String, view: TextureView) {
        // Grab a fresh final frame while the SurfaceTexture is still alive
        captureFromView(packageName, view)
        val current = activeViews[packageName]?.get()
        if (current == null || current === view) {
            activeViews.remove(packageName)
        }
    }

    fun capturePackage(packageName: String) {
        val view = activeViews[packageName]?.get() ?: return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            captureFromView(packageName, view)
        } else {
            mainHandler.post { captureFromView(packageName, view) }
        }
    }

    fun captureAllActive() {
        val runCapture = {
            activeViews.entries.toList().forEach { (pkg, ref) ->
                val v = ref.get()
                if (v != null) {
                    captureFromView(pkg, v)
                } else {
                    activeViews.remove(pkg)
                }
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runCapture()
        } else {
            mainHandler.post(runCapture)
        }
    }

    private fun captureFromView(packageName: String, view: TextureView) {
        if (!view.isAvailable || view.width <= 0 || view.height <= 0) return
        val bmp = runCatching {
            val aspect = view.height.toFloat() / view.width.toFloat().coerceAtLeast(1f)
            val w = TARGET_WIDTH_PX.coerceAtMost(view.width)
            val h = (w * aspect).toInt().coerceIn(120, MAX_HEIGHT_PX)
            val raw = view.getBitmap(w, h) ?: return
            // Skip completely blank/black frames (e.g. off-screen pre-composed TextureViews that haven't painted yet)
            if (isBlankFrame(raw)) {
                raw.recycle()
                return
            }
            // Convert to compact RGB_565 (half the RAM of ARGB_8888) for smooth Recents cards
            val compact = raw.copy(Bitmap.Config.RGB_565, false)
            if (compact != null) {
                raw.recycle()
                compact
            } else {
                raw
            }
        }.getOrNull() ?: return

        val img = bmp.asImageBitmap()
        val next = LinkedHashMap(_snapshots.value)
        next.remove(packageName)
        next[packageName] = img
        while (next.size > MAX_ENTRIES) {
            val oldestKey = next.keys.firstOrNull() ?: break
            next.remove(oldestKey)
        }
        _snapshots.value = next
    }

    private fun isBlankFrame(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        if (w < 8 || h < 8) return true
        val xs = intArrayOf(w / 5, w / 2, (w * 4) / 5)
        val ys = intArrayOf(h / 5, (h * 2) / 5, (h * 3) / 5, (h * 4) / 5)
        for (x in xs) {
            for (y in ys) {
                val p = bmp.getPixel(x, y)
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                if (r > 6 || g > 6 || b > 6) return false
            }
        }
        return true
    }

    fun evict(packageName: String) {
        activeViews.remove(packageName)
        if (packageName in _snapshots.value) {
            _snapshots.value = _snapshots.value - packageName
        }
    }

    fun clearAll() {
        activeViews.clear()
        if (_snapshots.value.isNotEmpty()) {
            _snapshots.value = emptyMap()
        }
    }
}
