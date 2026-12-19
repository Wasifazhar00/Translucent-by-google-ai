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
    fun `quick trigger notification preference persists`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(Prefs.persistentTriggerNotif(context))
        Prefs.setPersistentTriggerNotif(context, true)
        assertTrue(Prefs.persistentTriggerNotif(context))
    }
}
