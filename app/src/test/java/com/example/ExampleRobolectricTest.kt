package com.example

import android.content.Context
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
    fun `app filter enforces skipApps and homeOnly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppFilter.setSkipApps(context, setOf("com.game.app"))
        AppFilter.setHomeOnly(context, false)

        assertNotNull(AppFilter.suppressionReason(context, "com.game.app", "com.launcher"))
        assertNull(AppFilter.suppressionReason(context, "com.other.app", "com.launcher"))

        AppFilter.setHomeOnly(context, true)
        assertNull(AppFilter.suppressionReason(context, "com.launcher", "com.launcher"))
        assertNotNull(AppFilter.suppressionReason(context, "com.other.app", "com.launcher"))
    }
}
