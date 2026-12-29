package com.example

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Smart Quick Settings tile:
 *  - If ShadeAutoService is running -> tap pauses it cleanly (great right before opening a bank app).
 *  - Else if Shizuku is ready -> re-applies saved Native System Blur mode (after reboot) or
 *    re-enables ShadeAutoService if it was paused for a banking app.
 *  - Else -> opens the translucent frosted blur sheet.
 */
class BlurSheetTile : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() = refresh()

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        ShizukuEngine.init()
        val autoService = ShadeAutoService.instance
        if (autoService != null) {
            autoService.disableSelf()
            Toast.makeText(this, getString(R.string.toast_auto_paused), Toast.LENGTH_SHORT).show()
            refresh()
            return
        }

        if (ShizukuEngine.isReady()) {
            val pausedPkg = Prefs.pausedAppPkg(this)
            if (!pausedPkg.isNullOrBlank()) {
                scope.launch {
                    val ok = ShizukuEngine.setShadeAutoEnabled(this@BlurSheetTile, true)
                    Toast.makeText(
                        this@BlurSheetTile,
                        if (ok) getString(R.string.toast_auto_resumed) else getString(R.string.toast_shizuku_failed),
                        Toast.LENGTH_SHORT
                    ).show()
                    refresh()
                }
                return
            }
            val savedMode = Prefs.nativeBlurMode(this)
            if (savedMode != NativeBlurMode.STOCK) {
                scope.launch {
                    val result = ShizukuEngine.applyNativeBlur(this@BlurSheetTile, savedMode)
                    Toast.makeText(
                        this@BlurSheetTile,
                        if (result.isSuccess) getString(R.string.toast_native_applied, savedMode.label)
                        else getString(R.string.toast_shizuku_failed),
                        Toast.LENGTH_SHORT
                    ).show()
                    refresh()
                }
                return
            }
        }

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
        tile.state = if (ShadeAutoService.instance != null || BackdropActivity.isOpen) {
            Tile.STATE_ACTIVE
        } else {
            Tile.STATE_INACTIVE
        }
        tile.updateTile()
    }

    @Suppress("DEPRECATION")
    private fun openAndCollapse(intent: Intent) {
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
