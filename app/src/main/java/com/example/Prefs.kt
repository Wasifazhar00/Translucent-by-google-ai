package com.example

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Color
import android.os.Build

enum class EdgeZone(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("shade", Context.MODE_PRIVATE)
    private fun key(base: String, night: Boolean) = if (night) "${base}_n" else base

    // ---- glass look: one profile for day, one for night (used when auto theme is on) ----

    fun tint(c: Context, night: Boolean = false): Int =
        sp(c).getInt(key("tint", night), if (night) 40 else 35).coerceIn(0, 80)

    fun setTint(c: Context, v: Int, night: Boolean = false) =
        sp(c).edit().putInt(key("tint", night), v.coerceIn(0, 80)).apply()

    fun dim(c: Context, night: Boolean = false): Int =
        sp(c).getInt(key("dim", night), if (night) 10 else 0).coerceIn(0, 70)

    fun setDim(c: Context, v: Int, night: Boolean = false) =
        sp(c).edit().putInt(key("dim", night), v.coerceIn(0, 70)).apply()

    fun hue(c: Context, night: Boolean = false): Int =
        sp(c).getInt(key("hue", night), 0).coerceIn(0, 360)

    fun setHue(c: Context, v: Int, night: Boolean = false) =
        sp(c).edit().putInt(key("hue", night), v.coerceIn(0, 360)).apply()

    fun sat(c: Context, night: Boolean = false): Int =
        sp(c).getInt(key("sat", night), 0).coerceIn(0, 100)

    fun setSat(c: Context, v: Int, night: Boolean = false) =
        sp(c).edit().putInt(key("sat", night), v.coerceIn(0, 100)).apply()

    fun bright(c: Context, night: Boolean = false): Int =
        sp(c).getInt(key("bright", night), if (night) 10 else 50).coerceIn(0, 100)

    fun setBright(c: Context, v: Int, night: Boolean = false) =
        sp(c).edit().putInt(key("bright", night), v.coerceIn(0, 100)).apply()

    fun rgb(c: Context, night: Boolean = false): Int = Color.HSVToColor(
        floatArrayOf(hue(c, night).toFloat(), sat(c, night) / 100f, bright(c, night) / 100f)
    )

    fun resetProfile(c: Context, night: Boolean) {
        setHue(c, 0, night)
        setSat(c, 0, night)
        setBright(c, if (night) 10 else 50, night)
        setTint(c, if (night) 40 else 35, night)
        setDim(c, if (night) 10 else 0, night)
    }

    // ---- shared ----

    fun blur(c: Context): Int = sp(c).getInt("blur", 40).coerceIn(0, 100)
    fun setBlur(c: Context, v: Int) = sp(c).edit().putInt("blur", v.coerceIn(0, 100)).apply()

    fun animMs(c: Context): Int = sp(c).getInt("animMs", 160).coerceIn(0, 600)
    fun setAnimMs(c: Context, v: Int) = sp(c).edit().putInt("animMs", v.coerceIn(0, 600)).apply()

    fun autoTheme(c: Context): Boolean = sp(c).getBoolean("autoTheme", false)
    fun setAutoTheme(c: Context, v: Boolean) = sp(c).edit().putBoolean("autoTheme", v).apply()

    fun wallpaperTint(c: Context): Boolean = sp(c).getBoolean("wallpaperTint", false)
    fun setWallpaperTint(c: Context, v: Boolean) = sp(c).edit().putBoolean("wallpaperTint", v).apply()

    fun dimQs(c: Context): Int = sp(c).getInt("dimQs", 0).coerceIn(0, 50)
    fun setDimQs(c: Context, v: Int) = sp(c).edit().putInt("dimQs", v.coerceIn(0, 50)).apply()

    // ---- zero-accessibility triggers ----

    /** Optional top-edge swipe handle (OFF by default for zero-overlay compatibility). */
    fun edgeHandleEnabled(c: Context): Boolean = sp(c).getBoolean("edgeHandle", false)
    fun setEdgeHandleEnabled(c: Context, v: Boolean) = sp(c).edit().putBoolean("edgeHandle", v).apply()

    fun edgeZone(c: Context): EdgeZone {
        val raw = sp(c).getString("edgeZone", EdgeZone.CENTER.name)
        return EdgeZone.entries.firstOrNull { it.name == raw } ?: EdgeZone.CENTER
    }

    fun setEdgeZone(c: Context, zone: EdgeZone) =
        sp(c).edit().putString("edgeZone", zone.name).apply()

    fun edgeWidthPct(c: Context): Int = sp(c).getInt("edgeWidthPct", 40).coerceIn(20, 100)
    fun setEdgeWidthPct(c: Context, v: Int) =
        sp(c).edit().putInt("edgeWidthPct", v.coerceIn(20, 100)).apply()

    fun edgeHeightDp(c: Context): Int = sp(c).getInt("edgeHeightDp", 24).coerceIn(14, 44)
    fun setEdgeHeightDp(c: Context, v: Int) =
        sp(c).edit().putInt("edgeHeightDp", v.coerceIn(14, 44)).apply()

    /** Optional persistent silent notification that opens Frosted Shade when tapped. */
    fun persistentTriggerNotif(c: Context): Boolean = sp(c).getBoolean("persistentTrigger", false)
    fun setPersistentTriggerNotif(c: Context, v: Boolean) =
        sp(c).edit().putBoolean("persistentTrigger", v).apply()

    /** Sample the system wallpaper's primary colour with lightness controlled by [brightPct]. */
    fun sampleWallpaperRgb(c: Context, brightPct: Int): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return null
        return try {
            val colors = WallpaperManager.getInstance(c)
                .getWallpaperColors(WallpaperManager.FLAG_SYSTEM) ?: return null
            val hsv = FloatArray(3)
            Color.colorToHSV(colors.primaryColor.toArgb(), hsv)
            hsv[1] = hsv[1].coerceAtMost(0.6f)
            hsv[2] = brightPct.coerceIn(0, 100) / 100f
            Color.HSVToColor(hsv)
        } catch (_: Exception) {
            null
        }
    }
}

/** Colour maths shared by the real frosted shade and the preview. */
object Frost {
    fun color(rgb: Int, tintAlpha: Int, dimAlpha: Int, p: Float): Int {
        val at = tintAlpha / 255f * p
        val ad = dimAlpha / 255f * p
        val a = 1f - (1f - at) * (1f - ad)
        if (a <= 0.001f) return Color.TRANSPARENT
        val k = at * (1f - ad) / a
        return Color.argb(
            (a * 255f).toInt().coerceIn(0, 255),
            (Color.red(rgb) * k).toInt().coerceIn(0, 255),
            (Color.green(rgb) * k).toInt().coerceIn(0, 255),
            (Color.blue(rgb) * k).toInt().coerceIn(0, 255)
        )
    }
}
