package com.example

import android.content.Context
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
        assertEquals(Color.TRANSPARENT, Frost.color(Frost.BASE_RGB, 128, 64, 0f))
    }

    @Test
    fun `bank detector identifies banking and wallet apps`() {
        assertTrue(BankDetector.looksFinancial("com.meezan.mobile", "Meezan Bank"))
        assertTrue(BankDetector.looksFinancial("pk.com.telenor.phoenix", "EasyPaisa"))
        assertTrue(BankDetector.looksFinancial("com.techlogix.mobilinkcustomer", "JazzCash"))
        assertTrue(BankDetector.looksFinancial("com.sadapay.app", "SadaPay"))
        assertFalse(BankDetector.looksFinancial("com.android.chrome", "Chrome"))
        assertFalse(BankDetector.looksFinancial("com.whatsapp", "WhatsApp"))
    }

    @Test
    fun `prefs stores and resets core blur settings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Prefs.setBlur(context, 75)
        Prefs.setTint(context, 50)
        Prefs.setDim(context, 30)
        assertEquals(75, Prefs.blur(context))
        assertEquals(50, Prefs.tint(context))
        assertEquals(30, Prefs.dim(context))

        Prefs.reset(context)
        assertEquals(Prefs.DEFAULT_BLUR, Prefs.blur(context))
        assertEquals(Prefs.DEFAULT_TINT, Prefs.tint(context))
        assertEquals(Prefs.DEFAULT_DIM, Prefs.dim(context))
        assertTrue(Prefs.autoOffBanks(context))

        Prefs.setPausedBank(context, "com.meezan.mobile", "Meezan Bank")
        assertEquals("com.meezan.mobile", Prefs.pausedBankPkg(context))
        assertEquals("Meezan Bank", Prefs.pausedBankLabel(context))
        Prefs.clearPausedBank(context)
        assertEquals(null, Prefs.pausedBankPkg(context))
    }
}
