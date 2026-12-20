package com.example

import android.Manifest
import android.app.AppOpsManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Controls enabling/disabling ShadeBlurService cleanly:
 *  - With WRITE_SECURE_SETTINGS (one-time ADB grant): toggles silently in-place without
 *    affecting any other enabled Accessibility services.
 *  - Without WRITE_SECURE_SETTINGS: uses disableSelf() for OFF and opens Settings for ON.
 */
object Detector {
    private const val CHANNEL = "detector"
    private const val NOTICE_ID = 42

    private val _serviceRunning = MutableStateFlow(false)
    val serviceRunning: StateFlow<Boolean> = _serviceRunning.asStateFlow()

    internal fun setServiceRunning(running: Boolean) {
        _serviceRunning.value = running
    }

    fun component(c: Context): ComponentName = ComponentName(c, ShadeBlurService::class.java)

    fun canAutoToggle(c: Context): Boolean =
        ContextCompat.checkSelfPermission(c, Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasUsageAccess(c: Context): Boolean {
        val appOps = c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                c.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                c.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun canFullAutoResume(c: Context): Boolean = canAutoToggle(c) && hasUsageAccess(c)

    fun isEnabled(c: Context): Boolean {
        val list = Settings.Secure.getString(
            c.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        val me = component(c)
        return list.split(':').any { it.isNotBlank() && ComponentName.unflattenFromString(it) == me }
    }

    /**
     * Enables or disables ONLY our AccessibilityService in ENABLED_ACCESSIBILITY_SERVICES.
     * Requires WRITE_SECURE_SETTINGS. Returns true if the write succeeded.
     */
    fun setEnabledViaSecureSettings(c: Context, enabled: Boolean): Boolean {
        if (!canAutoToggle(c)) return false
        return runCatching {
            val cr = c.contentResolver
            val me = component(c)
            val current = Settings.Secure.getString(
                cr,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            val others = current
                .split(':')
                .mapNotNull { raw ->
                    val trimmed = raw.trim()
                    if (trimmed.isEmpty()) return@mapNotNull null
                    val parsed = ComponentName.unflattenFromString(trimmed)
                    if (parsed == me) null else trimmed
                }
                .toMutableList()
            if (enabled) {
                others.add(me.flattenToString())
            }
            val updated = others.joinToString(":")
            Settings.Secure.putString(
                cr,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                updated
            )
            if (enabled) {
                Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            }
            true
        }.getOrDefault(false)
    }

    fun enableNowOrOpenPage(c: Context): Boolean {
        if (canAutoToggle(c) && setEnabledViaSecureSettings(c, true)) {
            Prefs.clearPausedBank(c)
            clearNotice(c)
            BankResumeService.stop(c)
            return true
        }
        openEnablePage(c)
        return false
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

    fun openUsageAccessPage(c: Context) {
        runCatching {
            c.startActivity(
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun turnOff(c: Context, why: String, showNotice: Boolean = true): Boolean {
        val s = ShadeBlurService.instance
        if (canAutoToggle(c)) {
            val ok = setEnabledViaSecureSettings(c, false)
            if (ok) {
                if (showNotice) notice(c, why)
                return true
            }
        }
        if (s == null) return false
        if (showNotice) notice(c, why)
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
