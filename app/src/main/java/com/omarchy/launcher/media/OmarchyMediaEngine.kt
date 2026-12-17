package com.omarchy.launcher.media

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.runtime.Immutable
import com.omarchy.launcher.gesture.OmarchyGestureService
import com.omarchy.launcher.notifications.OmarchyNotificationService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class OmarchyMediaSession(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
    val isStubSession: Boolean,
    val albumArt: Bitmap?,
    val durationMs: Long,
    val positionMs: Long,
    val lastPositionUpdateTimeMs: Long,
    val playbackSpeed: Float,
    val canPlayPause: Boolean,
    val canSkipNext: Boolean,
    val canSkipPrev: Boolean,
    val canSeek: Boolean,
    val audioOutputLabel: String,
    val webUrl: String? = null,
) {
    /** Computes live extrapolated playback position without any background polling. */
    fun livePositionMs(nowElapsedRealtime: Long = SystemClock.elapsedRealtime()): Long {
        if (durationMs <= 0L) return 0L
        if (!isPlaying || lastPositionUpdateTimeMs <= 0L) {
            return positionMs.coerceIn(0L, durationMs)
        }
        val delta = (nowElapsedRealtime - lastPositionUpdateTimeMs).coerceAtLeast(0L)
        val speed = if (playbackSpeed > 0f) playbackSpeed else 1f
        return (positionMs + (delta * speed).toLong()).coerceIn(0L, durationMs)
    }
}

/**
 * Unified, event-driven Android Media Controller Engine (Omarchy MPRIS equivalent).
 *
 * Properly handles:
 * - Multiple concurrent MediaSessions (Spotify + YouTube + Brave + Podcasts + Facebook)
 *   with per-controller callbacks and instant switching.
 * - Real capability detection (`canPlayPause`, `canSkipNext`, `canSkipPrev`, `canSeek`)
 *   so unsupported buttons are cleanly disabled instead of dead-tapping.
 * - Ghost/stub session filtering (e.g., Facebook Reels leaving `PLAYING(3)` with `actions=48`
 *   after audio has stopped) cross-checked against `AudioManager.activePlaybackConfigurations`.
 * - Omarchy Web-App (`OmarchyWebActivity`) HTML5 audio/video bridge.
 * - 0% idle battery drain (100% event-driven, zero polling timers).
 */
object OmarchyMediaEngine {

    interface WebAppMediaBridge {
        val url: String
        val title: String
        fun togglePlayPause()
        fun bringToFront(context: Context)
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val trackedControllers = ConcurrentHashMap<String, Pair<MediaController, MediaController.Callback>>()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var notificationComponent: ComponentName? = null

    @Volatile
    private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null

    @Volatile
    private var audioCallback: AudioManager.AudioPlaybackCallback? = null

    @Volatile
    private var heldFocusKey: String? = null

    @Volatile
    private var heldFocusRequest: AudioFocusRequest? = null

    @Volatile
    private var activeWebBridge: WebAppMediaBridge? = null

    @Volatile
    private var webBridgeIsPlaying: Boolean = false

    private val _sessions = MutableStateFlow<List<OmarchyMediaSession>>(emptyList())
    val sessions: StateFlow<List<OmarchyMediaSession>> = _sessions.asStateFlow()

    private val _selectedKey = MutableStateFlow<String?>(null)
    val selectedKey: StateFlow<String?> = _selectedKey.asStateFlow()

    private val _currentSession = MutableStateFlow<OmarchyMediaSession?>(null)
    val currentSession: StateFlow<OmarchyMediaSession?> = _currentSession.asStateFlow()

    fun attachNotificationListener(context: Context, component: ComponentName) {
        val ctx = context.applicationContext
        appContext = ctx
        notificationComponent = component

        detachListenersOnly(ctx)

        runCatching {
            val msm = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val listener = MediaSessionManager.OnActiveSessionsChangedListener {
                refresh()
            }
            msm.addOnActiveSessionsChangedListener(listener, component)
            sessionsListener = listener
        }
        runCatching {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val cb = object : AudioManager.AudioPlaybackCallback() {
                override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
                    refresh()
                }
            }
            am.registerAudioPlaybackCallback(cb, mainHandler)
            audioCallback = cb
        }
        refresh()
    }

    fun detachNotificationListener(context: Context) {
        detachListenersOnly(context.applicationContext)
        clearTrackedControllers()
        releaseHeldFocus()
        _sessions.value = emptyList()
        _currentSession.value = null
        OmarchyGestureService.updateMediaState(hasMedia = false, isPlaying = false)
    }

    private fun detachListenersOnly(ctx: Context) {
        sessionsListener?.let { l ->
            runCatching {
                val msm = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
                msm.removeOnActiveSessionsChangedListener(l)
            }
            sessionsListener = null
        }
        audioCallback?.let { cb ->
            runCatching {
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.unregisterAudioPlaybackCallback(cb)
            }
            audioCallback = null
        }
    }

    private fun clearTrackedControllers() {
        trackedControllers.values.forEach { (ctrl, cb) ->
            runCatching { ctrl.unregisterCallback(cb) }
        }
        trackedControllers.clear()
    }

    fun registerWebAppBridge(bridge: WebAppMediaBridge) {
        activeWebBridge = bridge
        webBridgeIsPlaying = false
        refresh()
    }

    fun unregisterWebAppBridge(bridge: WebAppMediaBridge) {
        if (activeWebBridge === bridge) {
            activeWebBridge = null
            webBridgeIsPlaying = false
            refresh()
        }
    }

    fun updateWebAppMediaPlaying(bridge: WebAppMediaBridge, playing: Boolean) {
        if (activeWebBridge === bridge) {
            webBridgeIsPlaying = playing
            refresh()
        }
    }

    fun selectSession(key: String) {
        _selectedKey.value = key
        val list = _sessions.value
        _currentSession.value = list.find { it.key == key } ?: list.firstOrNull()
    }

    fun refresh() {
        val ctx = appContext ?: return
        val comp = notificationComponent
        val audioOut = resolveAudioOutputLabel(ctx)
        val streamActive = isAudioStreamPlaying(ctx)

        val controllers = if (comp != null) {
            runCatching {
                val msm = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
                msm.getActiveSessions(comp)
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        // Sync per-controller callbacks across ALL active sessions
        val liveKeys = mutableSetOf<String>()
        val built = mutableListOf<OmarchyMediaSession>()

        for (ctrl in controllers) {
            val key = controllerKey(ctrl)
            liveKeys.add(key)
            if (!trackedControllers.containsKey(key)) {
                val cb = object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
                    override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
                    override fun onSessionDestroyed() = refresh()
                }
                runCatching { ctrl.registerCallback(cb, mainHandler) }
                trackedControllers[key] = ctrl to cb
            }

            val item = buildSessionItem(ctx, ctrl, key, audioOut, streamActive)
            if (item != null) {
                built.add(item)
            }
        }

        // Unregister callbacks for destroyed sessions
        val staleKeys = trackedControllers.keys.filterNot { it in liveKeys }
        for (stale in staleKeys) {
            trackedControllers.remove(stale)?.let { (ctrl, cb) ->
                runCatching { ctrl.unregisterCallback(cb) }
            }
            if (heldFocusKey == stale) releaseHeldFocus()
        }

        // Include active Omarchy Web-App media if playing inside OmarchyWebActivity
        val web = activeWebBridge
        if (web != null && (webBridgeIsPlaying || (streamActive && built.none { it.isPlaying }))) {
            built.add(
                OmarchyMediaSession(
                    key = "webapp:${web.url}",
                    packageName = ctx.packageName,
                    appLabel = web.title.ifBlank { "Web App" },
                    title = web.title.ifBlank { "Web Media" },
                    artist = web.url.removePrefix("https://").removePrefix("http://").substringBefore('/'),
                    isPlaying = webBridgeIsPlaying || streamActive,
                    isStubSession = false,
                    albumArt = null,
                    durationMs = 0L,
                    positionMs = 0L,
                    lastPositionUpdateTimeMs = 0L,
                    playbackSpeed = 1f,
                    canPlayPause = true,
                    canSkipNext = false,
                    canSkipPrev = false,
                    canSeek = false,
                    audioOutputLabel = audioOut,
                    webUrl = web.url,
                ),
            )
        }

        // Priority sort: real playing > stub playing > real paused > rest
        val sorted = built.sortedWith(
            compareByDescending<OmarchyMediaSession> { it.isPlaying && !it.isStubSession }
                .thenByDescending { it.isPlaying }
                .thenByDescending { !it.isStubSession }
                .thenByDescending { it.lastPositionUpdateTimeMs },
        )

        _sessions.value = sorted
        val chosen = _selectedKey.value?.let { sel -> sorted.find { it.key == sel } }
            ?: sorted.firstOrNull()
        _selectedKey.value = chosen?.key
        _currentSession.value = chosen

        OmarchyGestureService.updateMediaState(
            hasMedia = chosen != null,
            isPlaying = chosen?.isPlaying == true,
        )
    }

    private fun buildSessionItem(
        ctx: Context,
        ctrl: MediaController,
        key: String,
        audioOut: String,
        streamActive: Boolean,
    ): OmarchyMediaSession? {
        val pkg = ctrl.packageName
        if (pkg == "com.android.server.telecom") return null

        val meta = ctrl.metadata
        val rawTitle = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val duration = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)

        val pb = ctrl.playbackState
        val state = pb?.state ?: PlaybackState.STATE_NONE
        val actions = pb?.actions ?: 0L

        val supportsPlayPause = (actions and (
            PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE
            )) != 0L
        val canNext = (actions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L
        val canPrev = (actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L
        val canSeek = duration > 0L && (actions and PlaybackState.ACTION_SEEK_TO) != 0L

        val isStub = rawTitle.isBlank() && !supportsPlayPause

        // Drop dead/empty sessions (e.g. Spotify NONE with no title)
        if (rawTitle.isBlank() && state == PlaybackState.STATE_NONE) return null

        // Drop ghost stub sessions (e.g. Facebook Reels stuck in PLAYING(3) after audio stopped)
        val isHeldPausedByUs = heldFocusKey == key && heldFocusRequest != null
        if (isStub && !streamActive && !isHeldPausedByUs) {
            return null
        }

        val isPlaying = if (isStub) {
            !isHeldPausedByUs && streamActive
        } else {
            state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
        }

        val appLabel = runCatching {
            val ai = ctx.packageManager.getApplicationInfo(pkg, 0)
            ctx.packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(pkg.substringAfterLast('.'))

        return OmarchyMediaSession(
            key = key,
            packageName = pkg,
            appLabel = appLabel,
            title = rawTitle.ifBlank { if (isPlaying) "Playing in $appLabel" else appLabel },
            artist = artist,
            isPlaying = isPlaying,
            isStubSession = isStub,
            albumArt = art,
            durationMs = duration,
            positionMs = (pb?.position ?: 0L).coerceAtLeast(0L),
            lastPositionUpdateTimeMs = pb?.lastPositionUpdateTime ?: 0L,
            playbackSpeed = pb?.playbackSpeed ?: 1f,
            canPlayPause = supportsPlayPause || isStub,
            canSkipNext = canNext,
            canSkipPrev = canPrev,
            canSeek = canSeek,
            audioOutputLabel = audioOut,
        )
    }

    fun playPause(sessionKey: String? = _selectedKey.value) {
        val key = sessionKey ?: _currentSession.value?.key ?: return
        val web = activeWebBridge
        if (web != null && key == "webapp:${web.url}") {
            web.togglePlayPause()
            webBridgeIsPlaying = !webBridgeIsPlaying
            refresh()
            return
        }

        val ctrl = trackedControllers[key]?.first ?: return
        val item = _sessions.value.find { it.key == key }
        val pb = ctrl.playbackState
        val actions = pb?.actions ?: 0L
        val playing = item?.isPlaying ?: (pb?.state == PlaybackState.STATE_PLAYING)

        if (playing) {
            when {
                (actions and PlaybackState.ACTION_PAUSE) != 0L -> ctrl.transportControls.pause()
                (actions and PlaybackState.ACTION_PLAY_PAUSE) != 0L -> {
                    sendControllerKey(ctrl, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                }
                (actions and PlaybackState.ACTION_STOP) != 0L -> ctrl.transportControls.stop()
                else -> {
                    runCatching { ctrl.transportControls.pause() }
                    holdPauseFocus(key)
                }
            }
        } else {
            if (heldFocusKey == key) releaseHeldFocus()
            when {
                (actions and PlaybackState.ACTION_PLAY) != 0L -> ctrl.transportControls.play()
                (actions and PlaybackState.ACTION_PLAY_PAUSE) != 0L -> {
                    sendControllerKey(ctrl, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                }
                else -> {
                    runCatching { ctrl.transportControls.play() }
                    sendControllerKey(ctrl, KeyEvent.KEYCODE_MEDIA_PLAY)
                    dispatchSystemMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
                }
            }
        }
        refresh()
        mainHandler.postDelayed({ refresh() }, 220L)
    }

    fun skipNext(sessionKey: String? = _selectedKey.value) {
        val key = sessionKey ?: _currentSession.value?.key ?: return
        val ctrl = trackedControllers[key]?.first ?: return
        if (heldFocusKey == key) releaseHeldFocus()
        runCatching { ctrl.transportControls.skipToNext() }
        mainHandler.postDelayed({ refresh() }, 220L)
    }

    fun skipPrev(sessionKey: String? = _selectedKey.value) {
        val key = sessionKey ?: _currentSession.value?.key ?: return
        val ctrl = trackedControllers[key]?.first ?: return
        if (heldFocusKey == key) releaseHeldFocus()
        runCatching { ctrl.transportControls.skipToPrevious() }
        mainHandler.postDelayed({ refresh() }, 220L)
    }

    fun seekTo(positionMs: Long, sessionKey: String? = _selectedKey.value) {
        val key = sessionKey ?: _currentSession.value?.key ?: return
        val ctrl = trackedControllers[key]?.first ?: return
        runCatching { ctrl.transportControls.seekTo(positionMs.coerceAtLeast(0L)) }
        mainHandler.postDelayed({ refresh() }, 180L)
    }

    fun openSourceApp(context: Context, sessionKey: String? = _selectedKey.value) {
        val key = sessionKey ?: _currentSession.value?.key ?: return
        val web = activeWebBridge
        if (web != null && key == "webapp:${web.url}") {
            web.bringToFront(context)
            return
        }
        val ctrl = trackedControllers[key]?.first
        val sessionActivity = ctrl?.sessionActivity
        if (sessionActivity != null) {
            val ok = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val opts = ActivityOptions.makeBasic()
                        .setPendingIntentBackgroundActivityStartMode(
                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
                        )
                        .toBundle()
                    sessionActivity.send(context, 0, null, null, null, null, opts)
                } else {
                    sessionActivity.send()
                }
                true
            }.getOrDefault(false)
            if (ok) return
        }
        val pkg = _sessions.value.find { it.key == key }?.packageName ?: ctrl?.packageName ?: return
        runCatching {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                context.startActivity(launch)
            }
        }
    }

    private fun controllerKey(ctrl: MediaController): String {
        return "${ctrl.packageName}:${ctrl.sessionToken.hashCode()}"
    }

    private fun sendControllerKey(ctrl: MediaController, keyCode: Int) {
        runCatching {
            val now = SystemClock.uptimeMillis()
            ctrl.dispatchMediaButtonEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            ctrl.dispatchMediaButtonEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }

    private fun dispatchSystemMediaKey(keyCode: Int) {
        val ctx = appContext ?: return
        runCatching {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val now = SystemClock.uptimeMillis()
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }

    private fun holdPauseFocus(key: String) {
        val ctx = appContext ?: return
        runCatching {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            heldFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setOnAudioFocusChangeListener {}
                .build()
            am.requestAudioFocus(req)
            heldFocusRequest = req
            heldFocusKey = key
        }
    }

    private fun releaseHeldFocus() {
        val ctx = appContext ?: return
        val req = heldFocusRequest ?: return
        heldFocusRequest = null
        heldFocusKey = null
        runCatching {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.abandonAudioFocusRequest(req)
        }
    }

    private fun isAudioStreamPlaying(ctx: Context): Boolean {
        return runCatching {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (am.isMusicActive) return true
            am.activePlaybackConfigurations.any { cfg ->
                val usage = cfg.audioAttributes.usage
                usage == AudioAttributes.USAGE_MEDIA || usage == AudioAttributes.USAGE_GAME
            }
        }.getOrDefault(false)
    }

    private fun resolveAudioOutputLabel(ctx: Context): String {
        return runCatching {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val outs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            val bt = outs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            }
            if (bt != null) {
                val name = bt.productName?.toString()?.trim().orEmpty()
                return name.ifBlank { "Bluetooth" }
            }
            val wired = outs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }
            if (wired != null) "Headphones" else "Speaker"
        }.getOrDefault("Speaker")
    }
}
