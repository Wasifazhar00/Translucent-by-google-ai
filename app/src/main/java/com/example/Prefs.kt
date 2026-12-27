package com.example

import android.content.Context
import android.graphics.Color
import kotlin.math.roundToInt

enum class FrostTone(val key: String, val label: String, val rgb: Int) {
    DARK("dark", "Dark frost", Color.rgb(16, 22, 34)),
    NEUTRAL("neutral", "Neutral", Color.rgb(112, 120, 136)),
    LIGHT("light", "Light frost", Color.rgb(232, 238, 248));

    companion object {
        fun fromKey(key: String?): FrostTone =
            entries.firstOrNull { it.key == key } ?: DARK
    }
}

enum class PanelMode(val key: String, val label: String) {
    NOTIFICATIONS("notifications", "Notifications"),
    QUICK_SETTINGS("quick_settings", "Control Center"),
    MANUAL("manual", "Manual swipe");

    companion object {
        fun fromKey(key: String?): PanelMode =
            entries.firstOrNull { it.key == key } ?: NOTIFICATIONS
    }
}

object Prefs {
    const val DEFAULT_BLUR = 50
    const val DEFAULT_TINT = 42
    const val DEFAULT_DIM = 32
    const val ANIM_MS = 140

    private const val FILE = "shade"
    private const val KEY_BLUR = "blur"
    private const val KEY_TINT = "tint"
    private const val KEY_DIM = "dim"
    private const val KEY_TONE = "tone"
    private const val KEY_PANEL_MODE = "panelMode"

    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun blur(c: Context): Int = sp(c).getInt(KEY_BLUR, DEFAULT_BLUR).coerceIn(0, 100)
    fun setBlur(c: Context, v: Int) = sp(c).edit().putInt(KEY_BLUR, v.coerceIn(0, 100)).apply()

    fun tint(c: Context): Int = sp(c).getInt(KEY_TINT, DEFAULT_TINT).coerceIn(0, 80)
    fun setTint(c: Context, v: Int) = sp(c).edit().putInt(KEY_TINT, v.coerceIn(0, 80)).apply()

    fun dim(c: Context): Int = sp(c).getInt(KEY_DIM, DEFAULT_DIM).coerceIn(0, 70)
    fun setDim(c: Context, v: Int) = sp(c).edit().putInt(KEY_DIM, v.coerceIn(0, 70)).apply()

    fun tone(c: Context): FrostTone = FrostTone.fromKey(sp(c).getString(KEY_TONE, FrostTone.DARK.key))
    fun setTone(c: Context, tone: FrostTone) = sp(c).edit().putString(KEY_TONE, tone.key).apply()

    fun panelMode(c: Context): PanelMode =
        PanelMode.fromKey(sp(c).getString(KEY_PANEL_MODE, PanelMode.NOTIFICATIONS.key))

    fun setPanelMode(c: Context, mode: PanelMode) =
        sp(c).edit().putString(KEY_PANEL_MODE, mode.key).apply()

    fun reset(c: Context) {
        sp(c).edit()
            .putInt(KEY_BLUR, DEFAULT_BLUR)
            .putInt(KEY_TINT, DEFAULT_TINT)
            .putInt(KEY_DIM, DEFAULT_DIM)
            .putString(KEY_TONE, FrostTone.DARK.key)
            .apply()
    }
}

/** Shared tint + dim compositing math for both BackdropActivity and the in-app live preview. */
object Frost {
    fun effectiveTintAlpha(tintPercent: Int, blurActive: Boolean): Int {
        val base = (255f * tintPercent.coerceIn(0, 100) / 100f).roundToInt()
        return if (blurActive) base.coerceIn(0, 255) else (base * 1.45f).roundToInt().coerceIn(0, 225)
    }

    fun effectiveDimAlpha(dimPercent: Int, blurActive: Boolean): Int {
        val base = (255f * dimPercent.coerceIn(0, 90) / 100f).roundToInt()
        return if (blurActive) base.coerceIn(0, 230) else (base * 1.25f).roundToInt().coerceIn(0, 220)
    }

    fun color(rgb: Int, tintAlpha: Int, dimAlpha: Int, p: Float): Int {
        val clampedP = p.coerceIn(0f, 1f)
        val at = tintAlpha / 255f * clampedP
        val ad = dimAlpha / 255f * clampedP
        val a = 1f - (1f - at) * (1f - ad)
        if (a <= 0.001f) return Color.TRANSPARENT
        val k = at * (1f - ad) / a
        return Color.argb(
            (a * 255f).roundToInt().coerceIn(0, 255),
            (Color.red(rgb) * k).roundToInt().coerceIn(0, 255),
            (Color.green(rgb) * k).roundToInt().coerceIn(0, 255),
            (Color.blue(rgb) * k).roundToInt().coerceIn(0, 255)
        )
    }
}
