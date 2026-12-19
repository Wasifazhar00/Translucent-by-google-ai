package com.example

import android.app.Notification
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.ConcurrentHashMap

/**
 * Standard Android NotificationListenerService. Reads active notifications so FrostedShadeActivity
 * can display, open, and dismiss them with zero AccessibilityService permissions.
 */
class PanelNotificationListener : NotificationListenerService() {
    private val appNameCache = ConcurrentHashMap<String, String>()
    private val appIconCache = ConcurrentHashMap<String, Bitmap>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationStore.attach(this)
        syncActiveNotifications()
    }

    override fun onListenerDisconnected() {
        NotificationStore.detach(this)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        syncActiveNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        syncActiveNotifications()
    }

    fun syncActiveNotifications() {
        val raw = runCatching { activeNotifications }.getOrNull() ?: return
        val mapped = raw
            .asSequence()
            .filter { it.packageName != packageName }
            .filter { sbn ->
                val extras = sbn.notification.extras
                val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
                val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
                val isGroupSummary = (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
                !isGroupSummary && (title.isNotBlank() || text.isNotBlank() || bigText.isNotBlank())
            }
            .sortedWith(
                compareBy<StatusBarNotification> { it.isOngoing }
                    .thenByDescending { it.postTime }
            )
            .map { sbn -> toShadeNotification(sbn) }
            .toList()
        NotificationStore.updateList(mapped)
    }

    private fun toShadeNotification(sbn: StatusBarNotification): ShadeNotification {
        val n = sbn.notification
        val extras = n.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        val normalText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val body = if (!bigText.isNullOrBlank()) bigText else normalText
        val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim()

        val actions = n.actions.orEmpty()
            .filter { it.title != null && it.actionIntent != null }
            .take(3)
            .map { ShadeNotificationAction(it.title.toString(), it.actionIntent) }

        return ShadeNotification(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = resolveAppName(sbn.packageName),
            title = title.ifBlank { resolveAppName(sbn.packageName) },
            text = body,
            subText = subText?.takeIf { it.isNotBlank() },
            postTime = sbn.postTime,
            isOngoing = sbn.isOngoing,
            isClearable = sbn.isClearable,
            contentIntent = n.contentIntent,
            actions = actions,
            iconBitmap = resolveIconBitmap(sbn.packageName)
        )
    }

    private fun resolveAppName(pkg: String): String {
        appNameCache[pkg]?.let { return it }
        val resolved = runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrElse { pkg }
        appNameCache[pkg] = resolved
        return resolved
    }

    private fun resolveIconBitmap(pkg: String): Bitmap? {
        appIconCache[pkg]?.let { return it }
        val bmp = runCatching {
            val drawable = packageManager.getApplicationIcon(pkg)
            drawableToBitmap(drawable, 72)
        }.getOrNull()
        if (bmp != null && bmp.width > 0) {
            appIconCache[pkg] = bmp
        }
        return bmp
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bitmap
    }
}
