package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Translucent Notify", context.getString(R.string.app_name))
    }

    @Test
    fun `frost color at zero progress is transparent`() {
        assertEquals(Color.TRANSPARENT, Frost.color(FrostTone.DARK.rgb, 128, 64, 0f))
    }

    @Test
    fun `frost boosts tint and dim when cross window blur is off`() {
        val tintBlurOn = Frost.effectiveTintAlpha(40, blurActive = true)
        val tintBlurOff = Frost.effectiveTintAlpha(40, blurActive = false)
        assertTrue(tintBlurOff > tintBlurOn)

        val dimBlurOn = Frost.effectiveDimAlpha(30, blurActive = true)
        val dimBlurOff = Frost.effectiveDimAlpha(30, blurActive = false)
        assertTrue(dimBlurOff > dimBlurOn)

        val darkVeil = Frost.color(FrostTone.DARK.rgb, tintBlurOff, dimBlurOff, 1f)
        assertTrue(Color.alpha(darkVeil) > 150)
    }

    @Test
    fun `prefs stores and resets blur sheet settings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Prefs.setBlur(context, 75)
        Prefs.setTint(context, 50)
        Prefs.setDim(context, 30)
        Prefs.setTone(context, FrostTone.LIGHT)
        Prefs.setPanelMode(context, PanelMode.QUICK_SETTINGS)

        assertEquals(75, Prefs.blur(context))
        assertEquals(50, Prefs.tint(context))
        assertEquals(30, Prefs.dim(context))
        assertEquals(FrostTone.LIGHT, Prefs.tone(context))
        assertEquals(PanelMode.QUICK_SETTINGS, Prefs.panelMode(context))

        Prefs.reset(context)
        assertEquals(Prefs.DEFAULT_BLUR, Prefs.blur(context))
        assertEquals(Prefs.DEFAULT_TINT, Prefs.tint(context))
        assertEquals(Prefs.DEFAULT_DIM, Prefs.dim(context))
        assertEquals(FrostTone.DARK, Prefs.tone(context))
        // Panel mode stays preserved across appearance resets.
        assertEquals(PanelMode.QUICK_SETTINGS, Prefs.panelMode(context))
    }

    @Test
    fun `backdrop intent configures mode and preview flags`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val qsIntent = BackdropActivity.createIntent(
            context = context,
            mode = PanelMode.QUICK_SETTINGS,
            fromTile = true
        )
        assertEquals(BackdropActivity.ACTION_OPEN_BLUR_SHEET, qsIntent.action)
        assertEquals(PanelMode.QUICK_SETTINGS.key, qsIntent.getStringExtra(BackdropActivity.EXTRA_PANEL_MODE))
        assertTrue(qsIntent.getBooleanExtra(BackdropActivity.EXTRA_FROM_TILE, false))
        assertFalse(qsIntent.getBooleanExtra(BackdropActivity.EXTRA_PREVIEW, false))

        val previewIntent = BackdropActivity.createIntent(context = context, preview = true)
        assertTrue(previewIntent.getBooleanExtra(BackdropActivity.EXTRA_PREVIEW, false))
    }

    @Test
    fun `manifest declares no risky permissions or accessibility services`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager
        val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()

        val forbidden = setOf(
            "android.permission.SYSTEM_ALERT_WINDOW",
            "android.permission.WRITE_SECURE_SETTINGS",
            "android.permission.PACKAGE_USAGE_STATS",
            "android.permission.FOREGROUND_SERVICE",
            "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
            "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
            "android.permission.RECEIVE_BOOT_COMPLETED",
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.INTERNET"
        )
        forbidden.forEach { perm ->
            assertFalse("Risky permission should not be declared: $perm", perm in requested)
        }
        assertTrue(
            "Expected normal EXPAND_STATUS_BAR permission",
            "android.permission.EXPAND_STATUS_BAR" in requested
        )

        val a11yServices = pm.queryIntentServices(
            Intent("android.accessibilityservice.AccessibilityService").setPackage(context.packageName),
            0
        )
        assertTrue("App must not declare any AccessibilityService", a11yServices.isEmpty())
    }
}
