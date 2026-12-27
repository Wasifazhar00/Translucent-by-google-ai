package com.example

import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Quick Settings tile that opens the translucent frosted blur sheet behind the system panel.
 * Uses only the normal system-bound BIND_QUICK_SETTINGS_TILE permission.
 */
class BlurSheetTile : TileService() {
    override fun onStartListening() = refresh()

    override fun onClick() {
        val intent = BackdropActivity.createIntent(
            context = this,
            mode = Prefs.panelMode(this),
            fromTile = true
        )
        openAndCollapse(intent)
    }

    private fun refresh() {
        val tile = qsTile ?: return
        tile.label = getString(R.string.tile_label)
        tile.state = if (BackdropActivity.isOpen) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    @Suppress("DEPRECATION")
    private fun openAndCollapse(intent: android.content.Intent) {
        if (Build.VERSION.SDK_INT >= 34) {
            val pi = PendingIntent.getActivity(
                this,
                100,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pi)
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
