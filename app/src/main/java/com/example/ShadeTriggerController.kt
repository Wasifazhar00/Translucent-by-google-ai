package com.example

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ShadeTriggerController {
    private const val TRIGGER_CHANNEL = "shade_trigger"
    private const val TRIGGER_NOTIF_ID = 77

    private val _edgeRunning = MutableStateFlow(false)
    val edgeRunning: StateFlow<Boolean> = _edgeRunning.asStateFlow()

    internal fun setEdgeRunning(running: Boolean) {
        _edgeRunning.value = running
        runCatching { GlassWidget.refresh(appContextHolder ?: return) }
    }

    @Volatile
    private var appContextHolder: Context? = null

    fun startEdgeHandle(context: Context): Boolean {
        appContextHolder = context.applicationContext
        if (!Settings.canDrawOverlays(context)) return false
        Prefs.setEdgeHandleEnabled(context, true)
        val intent = Intent(context, EdgeHandleService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.startForegroundService(context, intent)
        } else {
            context.startService(intent)
        }
        return true
    }

    fun stopEdgeHandle(context: Context) {
        appContextHolder = context.applicationContext
        Prefs.setEdgeHandleEnabled(context, false)
        context.stopService(Intent(context, EdgeHandleService::class.java))
        _edgeRunning.value = false
        GlassWidget.refresh(context)
    }

    fun refreshEdgeHandleLayout(context: Context) {
        if (EdgeHandleService.instance != null) {
            EdgeHandleService.instance?.updateStripLayout()
        }
    }

    fun syncPersistentTriggerNotification(context: Context, enabled: Boolean) {
        Prefs.setPersistentTriggerNotif(context, enabled)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!enabled) {
            nm.cancel(TRIGGER_NOTIF_ID)
            EventLog.add("quick trigger notification turned off")
            return
        }

        val openIntent = PendingIntent.getActivity(
            context,
            101,
            Intent(context, ShadeLauncherActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    TRIGGER_CHANNEL,
                    context.getString(R.string.channel_shade_trigger_name),
                    NotificationManager.IMPORTANCE_MIN
                ).apply {
                    setShowBadge(false)
                }
            )
            Notification.Builder(context, TRIGGER_CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }

        nm.notify(
            TRIGGER_NOTIF_ID,
            builder
                .setSmallIcon(R.drawable.ic_tile)
                .setContentTitle(context.getString(R.string.shade_trigger_title))
                .setContentText(context.getString(R.string.shade_trigger_text))
                .setContentIntent(openIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .build()
        )
        EventLog.add("quick trigger notification turned on")
    }
}
