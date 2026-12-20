package com.example

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Switching the detector on or off using only standard Android APIs:
 *  - OFF: disableSelf() switches the service off instantly.
 *  - ON: opens its Accessibility settings page so the user can flip it on in one tap.
 */
object Detector {
    private const val CHANNEL = "detector"
    private const val NOTICE_ID = 42

    private val _serviceRunning = MutableStateFlow(false)
    val serviceRunning: StateFlow<Boolean> = _serviceRunning.asStateFlow()

    internal fun setServiceRunning(running: Boolean) {
        _serviceRunning.value = running
    }

    private fun component(c: Context) = ComponentName(c, ShadeBlurService::class.java)

    fun isEnabled(c: Context): Boolean {
        val list = Settings.Secure.getString(
            c.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        val me = component(c)
        return list.split(':').any { it.isNotBlank() && ComponentName.unflattenFromString(it) == me }
    }

    fun openEnablePage(c: Context) {
        val newTask = Intent.FLAG_ACTIVITY_NEW_TASK
        if (Build.VERSION.SDK_INT >= 31) {
            val opened = runCatching {
                val details = Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
                details.putExtra(Intent.EXTRA_COMPONENT_NAME, component(c))
                details.addFlags(newTask)
                c.startActivity(details)
            }.isSuccess
            if (opened) return
        }
        runCatching {
            c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(newTask))
        }
    }

    fun turnOff(c: Context, why: String): Boolean {
        val s = ShadeBlurService.instance ?: return false
        notice(c, why)
        s.disableSelf()
        return true
    }

    fun notice(c: Context, text: String) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val open = PendingIntent.getActivity(
            c,
            2,
            Intent(c, ToggleActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    c.getString(R.string.detector_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
            Notification.Builder(c, CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(c)
        }
        val body = "$text. ${c.getString(R.string.detector_off_suffix)}"
        nm.notify(
            NOTICE_ID,
            builder
                .setSmallIcon(R.drawable.ic_tile)
                .setContentTitle(c.getString(R.string.detector_off_title))
                .setContentText(body)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        )
    }

    fun clearNotice(c: Context) {
        (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NOTICE_ID)
    }
}
