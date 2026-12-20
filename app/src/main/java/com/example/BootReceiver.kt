package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Ensures the detector never stays stuck paused if the phone reboots or the app updates
 * while a banking app was open.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val wasPaused = !Prefs.pausedBankPkg(context).isNullOrBlank()
        if (wasPaused) {
            Prefs.clearPausedBank(context)
            BankResumeService.stop(context)
            if (Detector.canAutoToggle(context)) {
                Detector.setEnabledViaSecureSettings(context, true)
            }
        }
    }
}
