package com.example

import android.content.Context
import android.graphics.Color

object Prefs {
    const val DEFAULT_BLUR = 40
    const val DEFAULT_TINT = 30
    const val DEFAULT_DIM = 15
    const val ANIM_MS = 160

    private fun sp(c: Context) = c.getSharedPreferences("shade", Context.MODE_PRIVATE)

    fun blur(c: Context): Int = sp(c).getInt("blur", DEFAULT_BLUR).coerceIn(0, 100)
    fun setBlur(c: Context, v: Int) = sp(c).edit().putInt("blur", v.coerceIn(0, 100)).apply()

    fun tint(c: Context): Int = sp(c).getInt("tint", DEFAULT_TINT).coerceIn(0, 80)
    fun setTint(c: Context, v: Int) = sp(c).edit().putInt("tint", v.coerceIn(0, 80)).apply()

    fun dim(c: Context): Int = sp(c).getInt("dim", DEFAULT_DIM).coerceIn(0, 70)
    fun setDim(c: Context, v: Int) = sp(c).edit().putInt("dim", v.coerceIn(0, 70)).apply()

    fun autoOffBanks(c: Context): Boolean = sp(c).getBoolean("autoOffBanks", true)
    fun setAutoOffBanks(c: Context, v: Boolean) =
        sp(c).edit().putBoolean("autoOffBanks", v).apply()

    fun pausedBankPkg(c: Context): String? = sp(c).getString("pausedBankPkg", null)
    fun pausedBankLabel(c: Context): String? = sp(c).getString("pausedBankLabel", null)

    fun setPausedBank(c: Context, pkg: String, label: String) {
        sp(c).edit()
            .putString("pausedBankPkg", pkg)
            .putString("pausedBankLabel", label)
            .commit()
    }

    fun clearPausedBank(c: Context) {
        sp(c).edit()
            .remove("pausedBankPkg")
            .remove("pausedBankLabel")
            .commit()
    }

    fun reset(c: Context) {
        sp(c).edit()
            .putInt("blur", DEFAULT_BLUR)
            .putInt("tint", DEFAULT_TINT)
            .putInt("dim", DEFAULT_DIM)
            .apply()
    }
}

/** Shared tint + dim compositing math for the non-touchable blur layer. */
object Frost {
    val BASE_RGB: Int = Color.rgb(128, 134, 148)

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
