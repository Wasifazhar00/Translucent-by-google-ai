package com.example

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun `prefs stores native blur mode and protected apps`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Prefs.setNativeBlurMode(context, NativeBlurMode.SOLID_DARK)
        assertEquals(NativeBlurMode.SOLID_DARK, Prefs.nativeBlurMode(context))

        Prefs.setAutoPauseEnabled(context, false)
        assertFalse(Prefs.autoPauseEnabled(context))
        Prefs.setAutoPauseEnabled(context, true)
        assertTrue(Prefs.autoPauseEnabled(context))

        Prefs.setProtectedPackages(context, setOf("invo8.meezan.mb", "com.example.custombank"))
        assertEquals(setOf("invo8.meezan.mb", "com.example.custombank"), Prefs.protectedPackages(context))

        Prefs.setPausedApp(context, "invo8.meezan.mb", "Meezan Bank")
        assertEquals("invo8.meezan.mb", Prefs.pausedAppPkg(context))
        assertEquals("Meezan Bank", Prefs.pausedAppLabel(context))
        Prefs.clearPausedApp(context)
        assertNull(Prefs.pausedAppPkg(context))
    }

    @Test
    fun `protected apps parses dumpsys foreground package and validates names`() {
        assertTrue(ProtectedApps.isValidPackageName("invo8.meezan.mb"))
        assertFalse(ProtectedApps.isValidPackageName("bad;rm -rf /"))
        assertFalse(ProtectedApps.isValidPackageName("singleword"))

        val activityDump = """
            topResumedActivity=ActivityRecord{12ab34 u0 invo8.meezan.mb/.ui.SplashActivity t42}
        """.trimIndent()
        assertEquals("invo8.meezan.mb", ProtectedApps.extractForegroundPackage(activityDump))

        val windowDump = """
            mCurrentFocus=Window{a1b2c3 u0 com.android.launcher/.Launcher}
        """.trimIndent()
        assertEquals("com.android.launcher", ProtectedApps.extractForegroundPackage(windowDump))
        assertNull(ProtectedApps.extractForegroundPackage("no focus info here"))
    }

    @Test
    fun `shade classifier distinguishes shade from non-shade system ui windows`() {
        assertEquals(
            ShadeAutoService.Companion.PanelEvent.SHADE,
            ShadeAutoService.classifySystemUiEvent("com.android.systemui.shade.NotificationShadeWindowView", "")
        )
        assertEquals(
            ShadeAutoService.Companion.PanelEvent.SHADE,
            ShadeAutoService.classifySystemUiEvent("android.widget.FrameLayout", "Control Center")
        )
        assertEquals(
            ShadeAutoService.Companion.PanelEvent.NOT_SHADE,
            ShadeAutoService.classifySystemUiEvent("com.android.systemui.volume.VolumeDialogImpl", "")
        )
        assertEquals(
            ShadeAutoService.Companion.PanelEvent.NOT_SHADE,
            ShadeAutoService.classifySystemUiEvent("com.android.systemui.keyguard.KeyguardBouncer", "")
        )
        assertEquals(
            ShadeAutoService.Companion.PanelEvent.NOT_SHADE,
            ShadeAutoService.classifySystemUiEvent("com.android.systemui.biometrics.AuthContainerView", "")
        )
    }

    @Test
    fun `shizuku adb commands match native blur levels`() {
        assertTrue(ShizukuEngine.adbCommandFor(NativeBlurMode.LIVE_GLASS).contains("gaussblur_level 1"))
        assertTrue(ShizukuEngine.adbCommandFor(NativeBlurMode.FROSTED).contains("gaussblur_level 2"))
        assertTrue(ShizukuEngine.adbCommandFor(NativeBlurMode.SOLID_DARK).contains("gaussblur_level 3"))
        assertTrue(ShizukuEngine.adbCommandFor(NativeBlurMode.STOCK).contains("gaussblur_level -1"))
    }

    @Test
    fun `backdrop intent configures auto mode and preview flags`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val autoIntent = BackdropActivity.createIntent(context = context, autoMode = true)
        assertTrue(autoIntent.getBooleanExtra(BackdropActivity.EXTRA_AUTO_MODE, false))
        assertFalse(autoIntent.getBooleanExtra(BackdropActivity.EXTRA_PREVIEW, false))
    }

    @Test
    fun `manifest keeps minimal permission footprint`() {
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
            assertFalse("Risky permission must not be declared: $perm", perm in requested)
        }
        assertTrue(
            "Expected normal EXPAND_STATUS_BAR permission",
            "android.permission.EXPAND_STATUS_BAR" in requested
        )
    }
}
