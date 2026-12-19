package com.example

import android.app.Activity
import android.os.Bundle

/**
 * Trampoline activity used by the Quick Settings tile, home-screen widget, app icon shortcut,
 * and quick trigger notification to launch FrostedShadeActivity smoothly.
 */
class ShadeLauncherActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FrostedShadeActivity.launch(this)
        finish()
    }
}
