package com.omarchy.launcher.ui.workspace

import android.annotation.SuppressLint
import android.graphics.SurfaceTexture
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.omarchy.launcher.compositor.HyprlandCompositorManager
import com.omarchy.launcher.data.AppInfo
import com.omarchy.launcher.theme.LocalOmarchyColors

/**
 * Pure, borderless Hyprland tiled Android app surface (zero title bar!).
 *
 * Hosts a hardware-accelerated `TextureView` backed by a Shizuku `VirtualDisplay` inside
 * a crisp rounded `2dp` Hyprland accent border with `8.5dp` outer gaps over the live wallpaper.
 * Window controls (`[⛶]` Fullscreen / `[⊡]` Tile Gaps / `[×]` Close) live cleanly on the Waybar.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun HyprlandTiledAppSurface(
    workspaceNumber: Int,
    packageName: String,
    label: String,
    appInfo: AppInfo?,
    onPopToNativeFullscreen: () -> Unit,
    onCloseWorkspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalOmarchyColors.current
    val context = LocalContext.current
    val densityDpi = remember(context) { context.resources.displayMetrics.densityDpi }

    var activeDisplayId by remember(packageName) {
        mutableIntStateOf(HyprlandCompositorManager.getDisplayId(packageName))
    }
    var errorMessage by remember(packageName) { mutableStateOf("") }
    var currentSurface by remember(packageName) { mutableStateOf<Surface?>(null) }

    DisposableEffect(packageName) {
        onDispose {
            HyprlandCompositorManager.detachSurface(packageName)
            currentSurface?.release()
            currentSurface = null
        }
    }

    val tileShape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 8.5.dp, end = 8.5.dp, top = 2.dp, bottom = 10.dp)
            .clip(tileShape)
            .background(c.darkerBackground)
            .border(2.dp, c.accent, tileShape),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = true
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            st: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                            st.setDefaultBufferSize(width, height)
                            currentSurface?.release()
                            val surface = Surface(st)
                            currentSurface = surface
                            HyprlandCompositorManager.attachSurfaceAndLaunch(
                                context = ctx,
                                packageName = packageName,
                                activityName = appInfo?.activityName,
                                width = width,
                                height = height,
                                densityDpi = densityDpi,
                                surface = surface,
                            ) { did, err ->
                                activeDisplayId = did
                                errorMessage = err
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(
                            st: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                            st.setDefaultBufferSize(width, height)
                            val surface = currentSurface ?: Surface(st).also { currentSurface = it }
                            HyprlandCompositorManager.attachSurfaceAndLaunch(
                                context = ctx,
                                packageName = packageName,
                                activityName = appInfo?.activityName,
                                width = width,
                                height = height,
                                densityDpi = densityDpi,
                                surface = surface,
                            ) { did, err ->
                                activeDisplayId = did
                                errorMessage = err
                            }
                        }

                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            HyprlandCompositorManager.detachSurface(packageName)
                            currentSurface?.release()
                            currentSurface = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                    }

                    setOnTouchListener { view, event ->
                        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                            view.parent?.requestDisallowInterceptTouchEvent(true)
                        }
                        val did = activeDisplayId.takeIf { it > 0 }
                            ?: HyprlandCompositorManager.getDisplayId(packageName)
                        if (did > 0) {
                            HyprlandCompositorManager.injectTouch(did, event)
                            true
                        } else {
                            false
                        }
                    }
                }
            },
        )

        if (errorMessage.isNotBlank() && activeDisplayId <= 0) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "WORKSPACE $workspaceNumber · $label",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.yellow,
                )
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.foreground.copy(alpha = 0.78f),
                )
                Text(
                    text = "[OPEN FULLSCREEN]",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = c.accent,
                    modifier = Modifier.clickable(onClick = onPopToNativeFullscreen),
                )
                Text(
                    text = "[CLOSE]",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.red,
                    modifier = Modifier.clickable(onClick = onCloseWorkspace),
                )
            }
        }
    }
}
