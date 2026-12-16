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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.omarchy.launcher.compositor.HyprlandCompositorManager
import com.omarchy.launcher.data.AppInfo
import com.omarchy.launcher.theme.LocalOmarchyColors

/**
 * Live hardware-accelerated Hyprland tiled Android app surface!
 *
 * Hosts a `TextureView` backed by a Shizuku `VirtualDisplay` sized to the exact pixel rectangle
 * inside our rounded Hyprland accent border — zero pixel clipping, zero HyperOS 0.55x popup bug,
 * zero Android status bar bleed, and silky 120Hz workspace paging right inside `MainActivity`.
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

    val tileShape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 8.5.dp, end = 8.5.dp, top = 2.dp, bottom = 8.dp)
            .clip(tileShape)
            .background(c.darkerBackground)
            .border(2.dp, c.accent, tileShape),
    ) {
        // Sleek 26dp Hyprland window title bar — swipe horizontally here to glide workspaces,
        // or tap Back / Pop Native Fullscreen / Close!
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .background(c.background.copy(alpha = 0.94f))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "$workspaceNumber",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = c.accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = c.brightForeground.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            // Back inside tiled app
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back inside app",
                tint = c.foreground.copy(alpha = 0.78f),
                modifier = Modifier
                    .size(16.dp)
                    .clickable { HyprlandCompositorManager.injectBack(packageName) },
            )

            // Pop to native Display 0 fullscreen (escape hatch for FLAG_SECURE / camera / video)
            Icon(
                imageVector = Icons.Rounded.OpenInFull,
                contentDescription = "Open fullscreen",
                tint = c.cyan.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(15.dp)
                    .clickable(onClick = onPopToNativeFullscreen),
            )

            // Close workspace & release VirtualDisplay immediately
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close workspace",
                tint = c.red.copy(alpha = 0.90f),
                modifier = Modifier
                    .size(16.dp)
                    .clickable(onClick = onCloseWorkspace),
            )
        }

        // Live Hardware-Accelerated VirtualDisplay Texture Surface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(c.darkerBackground),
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
                            // Claim touch inside the live app surface so Vertical/Horizontal scrolling
                            // inside the app feels 100% native (use title bar or Waybar to switch pages!)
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
                        text = "COMPOSITOR FALLBACK",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.yellow,
                    )
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.foreground.copy(alpha = 0.78f),
                    )
                    Text(
                        text = "[OPEN NATIVE FULLSCREEN]",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.accent,
                        modifier = Modifier.clickable(onClick = onPopToNativeFullscreen),
                    )
                }
            }
        }
    }
}
