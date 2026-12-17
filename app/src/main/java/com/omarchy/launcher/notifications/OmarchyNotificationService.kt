package com.omarchy.launcher.notifications

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.Immutable
import com.omarchy.launcher.media.OmarchyMediaEngine
import com.omarchy.launcher.media.OmarchyMediaSession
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
    val appLabel: String = "",
    val albumArt: Bitmap? = null,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val audioOutputLabel: String = "Speaker",
)

/**
 * Omarchy Notification Center & Media Listener Service.
 * Streams live Android notifications and attaches [OmarchyMediaEngine] to Android's
 * `MediaSessionManager` + `AudioManager` for full multi-session, event-driven media control.
 */
class OmarchyNotificationService : NotificationListenerService() {

    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        _isConnected.value = true
        OmarchyMediaEngine.attachNotificationListener(
            this,
            ComponentName(this, OmarchyNotificationService::class.java),
        )
        refreshNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        OmarchyMediaEngine.detachNotificationListener(this)
        if (instance === this) instance = null
        _isConnected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshNotifications()
        OmarchyMediaEngine.refresh()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshNotifications()
        OmarchyMediaEngine.refresh()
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

    companion object {
        @Volatile
        private var instance: OmarchyNotificationService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _notifications = MutableStateFlow<List<OmarchyNotification>>(emptyList())
        val notifications: StateFlow<List<OmarchyNotification>> = _notifications.asStateFlow()

        val mediaSessions: StateFlow<List<OmarchyMediaSession>> get() = OmarchyMediaEngine.sessions
        val activeMediaSession: StateFlow<OmarchyMediaSession?> get() = OmarchyMediaEngine.currentSession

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

        fun selectMediaSession(key: String) = OmarchyMediaEngine.selectSession(key)
        fun mediaPlayPause(key: String? = null) = OmarchyMediaEngine.playPause(key)
        fun mediaNext(key: String? = null) = OmarchyMediaEngine.skipNext(key)
        fun mediaPrev(key: String? = null) = OmarchyMediaEngine.skipPrev(key)
        fun mediaSeekTo(positionMs: Long, key: String? = null) = OmarchyMediaEngine.seekTo(positionMs, key)
        fun openMediaApp(context: Context, key: String? = null) = OmarchyMediaEngine.openSourceApp(context, key)
        fun refreshMedia() = OmarchyMediaEngine.refresh()
    }
}
