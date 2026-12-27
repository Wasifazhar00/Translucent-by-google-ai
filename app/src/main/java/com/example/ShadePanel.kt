package com.example

import android.annotation.SuppressLint
import android.content.Context

/**
 * Safely tries to expand the system notification shade or Quick Settings panel using the
 * normal install-time EXPAND_STATUS_BAR permission. Gracefully returns false if the device
 * blocks the non-SDK StatusBarManager method so the user can swipe down manually.
 */
object ShadePanel {
    @SuppressLint("WrongConstant", "PrivateApi")
    fun expand(context: Context, mode: PanelMode): Boolean {
        val methodName = when (mode) {
            PanelMode.NOTIFICATIONS -> "expandNotificationsPanel"
            PanelMode.QUICK_SETTINGS -> "expandSettingsPanel"
            PanelMode.MANUAL -> return false
        }
        return runCatching {
            val service = context.getSystemService("statusbar") ?: return false
            val clazz = Class.forName("android.app.StatusBarManager")
            val method = clazz.getMethod(methodName)
            method.invoke(service)
            true
        }.getOrDefault(false)
    }
}
