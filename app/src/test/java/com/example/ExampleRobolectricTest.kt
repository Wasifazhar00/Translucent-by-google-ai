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
        val appName = context.getString(R.string.app_name)
        assertEquals("Translucent Notify", appName)
    }

    @Test
    fun `frost color at zero progress is transparent`() {
        assertEquals(Color.TRANSPARENT, Frost.color(Color.BLUE, 128, 64, 0f))
    }

    @Test
    fun `edge handle defaults off and saves edge preferences`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(Prefs.edgeHandleEnabled(context))
        assertEquals(EdgeZone.CENTER, Prefs.edgeZone(context))

        Prefs.setEdgeZone(context, EdgeZone.RIGHT)
        Prefs.setEdgeWidthPct(context, 60)
        Prefs.setPersistentTriggerNotif(context, true)

        assertEquals(EdgeZone.RIGHT, Prefs.edgeZone(context))
        assertEquals(60, Prefs.edgeWidthPct(context))
        assertTrue(Prefs.persistentTriggerNotif(context))
    }
}
