package com.example

import android.app.Activity
import android.os.Bundle
import android.widget.Toast

/**
 * One-tap switch used by the Quick Settings tile and paused notification.
 * Uses instant silent toggle when WRITE_SECURE_SETTINGS is granted.
 */
class ToggleActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (ShadeBlurService.instance != null) {
            Detector.turnOff(this, "Paused by you")
            Toast.makeText(this, getString(R.string.toast_detector_off), Toast.LENGTH_SHORT).show()
        } else {
            val instant = Detector.enableNowOrOpenPage(this)
            if (instant) {
                Toast.makeText(this, getString(R.string.toast_detector_on), Toast.LENGTH_SHORT).show()
            }
        }
        finish()
    }
}
