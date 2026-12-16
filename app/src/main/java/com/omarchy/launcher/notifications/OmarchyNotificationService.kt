package com.omarchy.launcher.notifications

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
data class OmarchyNotification(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val timeLabel: String,
    val isClearable: Boolean,
    val contentIntent: PendingIntent?,
)

@Immutable
data class NowPlayingState(
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
    val packageName: String,
)

/**
 * Omarchy Notification Center & Media Controller Service.
 * Streams live Android notifications + active MediaSession (Spotify, YouTube Music, etc.)
 * directly into our `colors.toml`-themed Omarchy Top Bar, Notification Panel, and Widgets Drawer.
 */
class OmarchyNotificationService : NotificationListenerService() {

    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        _isConnected.value = true
        refreshNotifications()
        refreshNowPlaying()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (instance === this) instance = null
        _isConnected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshNotifications()
        refreshNowPlaying()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshNotifications()
        refreshNowPlaying()
    }

    private fun refreshNotifications() {
        val pm = packageManager
        val list = runCatching { activeNotifications }.getOrNull().orEmpty()
            .filter { sbn ->
                sbn.packageName != packageName &&
                    !sbn.isOngoing &&
                    (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
            }
            .sortedByDescending { it.postTime }
            .mapNotNull { sbn ->
                val extras = sbn.notification.extras
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
                if (title.isEmpty() && text.isEmpty()) return@mapNotNull null

                val appLabel = runCatching {
                    val ai = pm.getApplicationInfo(sbn.packageName, 0)
                    pm.getApplicationLabel(ai).toString()
                }.getOrDefault(sbn.packageName.substringAfterLast('.'))

                OmarchyNotification(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    appLabel = appLabel,
                    title = title.ifEmpty { appLabel },
                    text = text,
                    timeLabel = timeFormat.format(Date(sbn.postTime)),
                    isClearable = sbn.isClearable,
                    contentIntent = sbn.notification.contentIntent,
                )
            }
        _notifications.value = list
    }

    private fun refreshNowPlaying() {
        val controller = getActiveMediaController()
        if (controller == null) {
            _nowPlaying.value = null
            return
        }
        val meta = controller.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        val state = controller.playbackState?.state
        val playing = state == PlaybackState.STATE_PLAYING
        if (title.isBlank()) {
            _nowPlaying.value = null
        } else {
            _nowPlaying.value = NowPlayingState(
                title = title,
                artist = artist,
                isPlaying = playing,
                packageName = controller.packageName,
            )
        }
    }

    private fun getActiveMediaController(): MediaController? {
        return runCatching {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val controllers = msm.getActiveSessions(ComponentName(this, OmarchyNotificationService::class.java))
            controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: controllers.firstOrNull()
        }.getOrNull()
    }

    companion object {
        @Volatile
        private var instance: OmarchyNotificationService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _notifications = MutableStateFlow<List<OmarchyNotification>>(emptyList())
        val notifications: StateFlow<List<OmarchyNotification>> = _notifications.asStateFlow()

        private val _nowPlaying = MutableStateFlow<NowPlayingState?>(null)
        val nowPlaying: StateFlow<NowPlayingState?> = _nowPlaying.asStateFlow()

        fun dismiss(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }

        fun clearAll() {
            runCatching { instance?.cancelAllNotifications() }
        }

        fun open(context: Context, notification: OmarchyNotification) {
            val pi = notification.contentIntent
            val opened = if (pi != null) {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        val opts = ActivityOptions.makeBasic()
                            .setPendingIntentBackgroundActivityStartMode(
                                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
                            )
                            .toBundle()
                        pi.send(context, 0, null, null, null, null, opts)
                    } else {
                        pi.send()
                    }
                    true
                }.getOrDefault(false)
            } else {
                false
            }

            if (!opened) {
                // Fallback: open the source app directly if PendingIntent was null or blocked
                runCatching {
                    val launch = context.packageManager.getLaunchIntentForPackage(notification.packageName)
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                        context.startActivity(launch)
                    }
                }
            }

            if (notification.isClearable) {
                dismiss(notification.key)
            }
        }

        fun mediaPlayPause() {
            val svc = instance ?: return
            val controller = svc.getActiveMediaController() ?: return
            val playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING
            if (playing) controller.transportControls.pause() else controller.transportControls.play()
            svc.refreshNowPlaying()
        }

        fun mediaNext() {
            val svc = instance ?: return
            svc.getActiveMediaController()?.transportControls?.skipToNext()
            svc.refreshNowPlaying()
        }

        fun mediaPrev() {
            val svc = instance ?: return
            svc.getActiveMediaController()?.transportControls?.skipToPrevious()
            svc.refreshNowPlaying()
        }

        fun refreshMedia() {
            instance?.refreshNowPlaying()
        }
    }
}
