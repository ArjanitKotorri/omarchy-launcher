package com.omarchy.launcher.ui.workspace

import android.annotation.SuppressLint
import android.graphics.SurfaceTexture
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.omarchy.launcher.compositor.HyprlandCompositorManager
import com.omarchy.launcher.data.AppInfo
import com.omarchy.launcher.data.WorkspaceSessionManager
import com.omarchy.launcher.theme.LocalOmarchyColors

/**
 * Pure, borderless Hyprland tiled Android app surface (zero title bar!).
 *
 * Hosts a hardware-accelerated `TextureView` backed by a Shizuku `VirtualDisplay` inside
 * a crisp rounded `2dp` Hyprland accent border with outer gaps over the live wallpaper.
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
    isFocused: Boolean = true,
    onFocused: () -> Unit = {},
    outerPadding: PaddingValues = PaddingValues(start = 8.5.dp, end = 8.5.dp, top = 2.dp, bottom = 16.dp),
    modifier: Modifier = Modifier,
) {
    val c = LocalOmarchyColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val densityDpi = remember(context) { context.resources.displayMetrics.densityDpi }

    val bypassEpoch by HyprlandCompositorManager.bypassEpoch.collectAsState()
    var resumeTick by remember(packageName) { mutableIntStateOf(0) }
    var textureViewRef by remember(packageName) { mutableStateOf<TextureView?>(null) }

    var activeDisplayId by remember(packageName) {
        mutableIntStateOf(HyprlandCompositorManager.getDisplayId(packageName))
    }
    var errorMessage by remember(packageName) { mutableStateOf("") }
    var currentSurface by remember(packageName) { mutableStateOf<Surface?>(null) }

    DisposableEffect(lifecycleOwner, packageName) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            HyprlandCompositorManager.detachSurface(packageName)
            currentSurface?.release()
            currentSurface = null
        }
    }

    LaunchedEffect(packageName, bypassEpoch, resumeTick, textureViewRef) {
        val tv = textureViewRef ?: return@LaunchedEffect
        if (HyprlandCompositorManager.isSessionBypassed(packageName)) return@LaunchedEffect
        val liveId = HyprlandCompositorManager.getDisplayId(packageName)
        if (liveId > 0) {
            activeDisplayId = liveId
            return@LaunchedEffect
        }
        val st = tv.surfaceTexture
        if (tv.isAvailable && st != null && tv.width > 0 && tv.height > 0) {
            st.setDefaultBufferSize(tv.width, tv.height)
            currentSurface?.release()
            val surface = Surface(st)
            currentSurface = surface
            HyprlandCompositorManager.attachSurfaceAndLaunch(
                context = context,
                packageName = packageName,
                activityName = appInfo?.activityName,
                width = tv.width,
                height = tv.height,
                densityDpi = densityDpi,
                surface = surface,
            ) { did, err ->
                activeDisplayId = did
                errorMessage = err
            }
        }
    }

    LaunchedEffect(packageName, activeDisplayId) {
        if (activeDisplayId > 0) {
            kotlinx.coroutines.delay(900L)
            com.omarchy.launcher.compositor.WorkspaceSnapshotCache.capturePackage(packageName)
        }
    }

    val tileShape = RoundedCornerShape(16.dp)
    val innerShape = RoundedCornerShape(14.dp)
    val borderColor = if (isFocused) c.accent else c.foreground.copy(alpha = 0.25f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(outerPadding)
            .clip(tileShape)
            .background(c.darkerBackground)
            .border(2.dp, borderColor, tileShape)
            .padding(2.dp)
            .clip(innerShape),
    ) {
        key(packageName) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    textureViewRef = this
                    isOpaque = true
                    com.omarchy.launcher.compositor.WorkspaceSnapshotCache.registerTextureView(packageName, this)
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
                            com.omarchy.launcher.compositor.WorkspaceSnapshotCache.unregisterTextureView(packageName, this@apply)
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
                            onFocused()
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
        }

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
                    color = c.accent,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.foreground.copy(alpha = 0.78f),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.accent.copy(alpha = 0.22f))
                        .border(1.dp, c.accent, RoundedCornerShape(8.dp))
                        .clickable(onClick = onPopToNativeFullscreen)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "OPEN FULLSCREEN",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.brightForeground,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

/**
 * True 2-Window Vertical Hyprland Split Workspace!
 * Stacks two live `VirtualDisplay` tiles (Top + Bottom) on the same workspace with:
 * - Active/inactive Hyprland window borders (last-tapped tile gets bright accent border)
 * - Draggable center divider (resize 30%..70%, double-tap for 50/50)
 * - Inline `⇅` swap and `×` close-split buttons tucked cleanly in the gap.
 */
@Composable
fun HyprlandSplitWorkspaceSurface(
    workspaceNumber: Int,
    topPackageName: String,
    topLabel: String,
    topAppInfo: AppInfo?,
    bottomPackageName: String,
    bottomLabel: String,
    bottomAppInfo: AppInfo?,
    onPopToNativeFullscreen: (String) -> Unit,
    onSwapSplit: () -> Unit,
    onCloseSplitBottom: () -> Unit,
    onCloseWorkspace: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalOmarchyColors.current
    var splitRatio by remember(workspaceNumber) { mutableFloatStateOf(0.5f) }
    var totalWidthPx by remember { mutableIntStateOf(1) }
    var totalHeightPx by remember { mutableIntStateOf(1) }
    var focusedSlot by remember(workspaceNumber, topPackageName, bottomPackageName) { mutableIntStateOf(1) }

    LaunchedEffect(focusedSlot, topPackageName, bottomPackageName) {
        WorkspaceSessionManager.focusedTiledPackage =
            if (focusedSlot == 0) topPackageName else bottomPackageName
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { sz ->
                if (sz.width > 0) totalWidthPx = sz.width
                if (sz.height > 0) totalHeightPx = sz.height
            },
    ) {
        // Top Hyprland Tile
        HyprlandTiledAppSurface(
            workspaceNumber = workspaceNumber,
            packageName = topPackageName,
            label = topLabel,
            appInfo = topAppInfo,
            isFocused = focusedSlot == 0,
            onFocused = { focusedSlot = 0 },
            outerPadding = PaddingValues(start = 8.5.dp, end = 8.5.dp, top = 2.dp, bottom = 0.dp),
            onPopToNativeFullscreen = { onPopToNativeFullscreen(topPackageName) },
            onCloseWorkspace = { onCloseWorkspace(topPackageName) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(splitRatio),
        )

        // Sleek Draggable Hyprland Split Divider (drag up/down to resize, double-tap for 50/50)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .padding(horizontal = 16.dp)
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { splitRatio = 0.5f })
                }
                .pointerInput(totalWidthPx, totalHeightPx) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        val h = totalHeightPx.toFloat().coerceAtLeast(1f)
                        val w = totalWidthPx.toFloat().coerceAtLeast(1f)
                        // Keep both VirtualDisplay panes portrait (height > width) so portrait-locked apps
                        // like Facebook/Instagram never rotate 90° sideways while resizing!
                        val minPortraitRatio = ((w / h) + 0.015f).coerceIn(0.32f, 0.47f)
                        val maxPortraitRatio = (1f - minPortraitRatio).coerceAtLeast(minPortraitRatio)
                        val delta = dragAmount / h
                        splitRatio = (splitRatio + delta).coerceIn(minPortraitRatio, maxPortraitRatio)
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Left: Swap Top <-> Bottom (`⇅`)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(c.background.copy(alpha = 0.65f))
                    .clickable(onClick = onSwapSplit)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = "Swap Top & Bottom",
                    tint = c.accent,
                    modifier = Modifier.size(14.dp),
                )
            }

            // Center: Drag pill handle
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(c.accent.copy(alpha = 0.75f)),
            )

            // Right: Close bottom split (`×`)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(c.background.copy(alpha = 0.65f))
                    .clickable(onClick = onCloseSplitBottom)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close Split",
                    tint = c.red.copy(alpha = 0.9f),
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        // Bottom Hyprland Tile
        HyprlandTiledAppSurface(
            workspaceNumber = workspaceNumber,
            packageName = bottomPackageName,
            label = bottomLabel,
            appInfo = bottomAppInfo,
            isFocused = focusedSlot == 1,
            onFocused = { focusedSlot = 1 },
            outerPadding = PaddingValues(start = 8.5.dp, end = 8.5.dp, top = 0.dp, bottom = 16.dp),
            onPopToNativeFullscreen = { onPopToNativeFullscreen(bottomPackageName) },
            onCloseWorkspace = { onCloseWorkspace(bottomPackageName) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f - splitRatio),
        )
    }
}
