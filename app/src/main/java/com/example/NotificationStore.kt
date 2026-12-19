package com.example

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ShadeNotificationAction(
    val title: String,
    val intent: PendingIntent
)

data class ShadeNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val subText: String?,
    val postTime: Long,
    val isOngoing: Boolean,
    val isClearable: Boolean,
    val contentIntent: PendingIntent?,
    val actions: List<ShadeNotificationAction>,
    val iconBitmap: Bitmap?
)

/**
 * In-memory reactive store backed by PanelNotificationListener (standard NotificationListenerService).
 * No AccessibilityService is used anywhere.
 */
object NotificationStore {
    @Volatile
    private var listener: PanelNotificationListener? = null

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _notifications = MutableStateFlow<List<ShadeNotification>>(emptyList())
    val notifications: StateFlow<List<ShadeNotification>> = _notifications.asStateFlow()

    fun attach(service: PanelNotificationListener) {
        listener = service
        _connected.value = true
        EventLog.add("notification listener connected")
    }

    fun detach(service: PanelNotificationListener) {
        if (listener === service) {
            listener = null
            _connected.value = false
            _notifications.value = emptyList()
            EventLog.add("notification listener disconnected")
        }
    }

    fun updateList(items: List<ShadeNotification>) {
        _notifications.value = items
    }

    fun refresh() {
        listener?.syncActiveNotifications()
    }

    fun dismiss(key: String) {
        runCatching { listener?.cancelNotification(key) }
    }

    fun clearAllClearable() {
        val active = listener ?: return
        _notifications.value
            .filter { it.isClearable }
            .forEach { item ->
                runCatching { active.cancelNotification(item.key) }
            }
    }

    fun isAccessEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        val me = ComponentName(context, PanelNotificationListener::class.java)
        return enabled.split(':').any {
            it.isNotBlank() && ComponentName.unflattenFromString(it) == me
        }
    }

    fun openAccessSettings(context: Context) {
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK
        if (Build.VERSION.SDK_INT >= 30) {
            val detailOpened = runCatching {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).apply {
                    putExtra(
                        Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                        ComponentName(context, PanelNotificationListener::class.java).flattenToString()
                    )
                    addFlags(flags)
                }.also { context.startActivity(it) }
            }.isSuccess
            if (detailOpened) return
        }
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(flags)
            )
        }
    }
}
