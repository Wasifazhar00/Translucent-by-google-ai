package com.wasif.translucentnotify

import android.app.Activity
import android.app.WallpaperManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Choreographer
import android.view.View
import android.view.WindowManager
import java.util.function.Consumer
import kotlin.math.abs

/**
 * Translucent, non-touchable, non-focusable NORMAL activity window that exists only while the shade is
 * open. App windows are always drawn below System UI, so the shade stays sharp. Blur radius, tint colour
 * and darkening fade together over the user-set duration.
 *
 * The fade is driven by Choreographer (own timer), so it does NOT depend on the system's animator
 * duration scale and the speed setting always applies.
 *
 * Blur can be switched off by the system while the glass is up (Battery Saver, thermal limits, a developer
 * option). A cross-window-blur listener notices and the tint is strengthened so the glass still reads as
 * glass; when blur comes back the real blur returns.
 */
class BackdropActivity : Activity() {
    private lateinit var content: View
    private lateinit var choreographer: Choreographer
    private val frame = Choreographer.FrameCallback { step(it) }

    private var progress = 0f          // 0 = off, 1 = fully frosted
    private var running = false
    private var from = 0f
    private var to = 0f
    private var startNs = 0L
    private var durationNs = 1L
    private var finishWhenHidden = false

    private var blurOk = false         // system blur currently available
    private var blurFlagged = false    // FLAG_BLUR_BEHIND already set on our window
    private var blurListener: Consumer<Boolean>? = null
    private var wallpaperRead = false
    private var wallpaperHsv: FloatArray? = null

    private var paramsKey = 0
    private var rgb = Color.GRAY       // tint colour
    private var tintAlpha = 0          // 0..255 at full progress
    private var dimAlpha = 0           // 0..255 at full progress
    private var blurPx = 0             // at full progress

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        instance = this
        choreographer = Choreographer.getInstance()

        window.addFlags(
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )
        if (Build.VERSION.SDK_INT >= 30) {
            val a = window.attributes
            a.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            window.attributes = a
        }

        content = View(this)
        content.setBackgroundColor(Color.TRANSPARENT)
        setContentView(content)
        overridePendingTransition(0, 0)

        // Blur state: start from what the system says now, then follow changes while we are alive.
        if (Build.VERSION.SDK_INT >= 31) {
            setBlurSupported(windowManager.isCrossWindowBlurEnabled)
            val listener = Consumer<Boolean> { enabled ->
                runOnUiThread {
                    if (!isDestroyed) setBlurSupported(enabled)
                }
            }
            blurListener = listener
            windowManager.addCrossWindowBlurEnabledListener(mainExecutor, listener)
        }

        if (ShadeBlurService.instance?.active == true) setActive(true)
    }

    override fun onResume() {
        super.onResume()
        ShadeBlurService.instance?.onBackdropResumed()
    }

    private fun nightProfile(): Boolean =
        Prefs.autoTheme(this) &&
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    /** Hue / strength from the wallpaper, lightness from the slider. Read once per glass window. */
    private fun wallpaperRgb(night: Boolean): Int? {
        if (!wallpaperRead) {
            wallpaperRead = true
            wallpaperHsv = try {
                val colors = WallpaperManager.getInstance(this).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                if (colors == null) {
                    null
                } else {
                    val hsv = FloatArray(3)
                    Color.colorToHSV(colors.primaryColor.toArgb(), hsv)
                    hsv
                }
            } catch (e: Exception) {
                null
            }
        }
        val base = wallpaperHsv ?: return null
        val hsv = floatArrayOf(base[0], base[1].coerceAtMost(0.6f), Prefs.bright(this, night) / 100f)
        return Color.HSVToColor(hsv)
    }

    /**
     * Fade the frosted look in (true) or out (false). Cancels a pending finish.
     * [qs] = Quick Settings is showing: adds the extra Quick Settings darkness.
     */
    fun setActive(on: Boolean, qs: Boolean = false) {
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            finishWhenHidden = false
            if (on) {
                val night = nightProfile()
                val fromWallpaper = if (Prefs.wallpaperTint(this)) wallpaperRgb(night) else null
                val newRgb = fromWallpaper ?: Prefs.rgb(this, night)
                val newTint = 255 * Prefs.tint(this, night) / 100
                val extra = if (qs) Prefs.dimQs(this) else 0
                val newDim = (255 * (Prefs.dim(this, night) + extra) / 100).coerceAtMost(255 * 90 / 100)
                val newBlur = (Prefs.blur(this) * resources.displayMetrics.density).toInt()
                val key = listOf(newRgb, newTint, newDim, newBlur).hashCode()
                if (key == paramsKey && !running && progress == 1f) return@runOnUiThread  // nothing changed
                paramsKey = key
                rgb = newRgb
                tintAlpha = newTint
                dimAlpha = newDim
                blurPx = newBlur
            }
            animateTo(if (on) 1f else 0f)
        }
    }

    /** Fade out, then finish so nothing is left behind. Safe to call repeatedly. */
    fun hideAndFinish() {
        runOnUiThread {
            if (isFinishing || isDestroyed || finishWhenHidden) return@runOnUiThread
            finishWhenHidden = true
            animateTo(0f)
        }
    }

    // ---------- blur availability ----------

    private fun setBlurSupported(on: Boolean) {
        blurOk = on && Build.VERSION.SDK_INT >= 31
        if (blurOk && !blurFlagged) {
            val a = window.attributes
            a.flags = a.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            a.blurBehindRadius = 0
            window.attributes = a
            blurFlagged = true
        }
        render(progress)
    }

    /** Without real blur the tint is strengthened (x1.5) so the glass still separates the shade from the app. */
    private fun effectiveTint(): Int =
        if (blurOk) tintAlpha else (tintAlpha * 3 / 2).coerceAtMost(255)

    // ---------- own fade timer ----------

    private fun animateTo(target: Float) {
        if (running && to == target) return          // already heading there: don't restart
        stopAnim()
        val distance = abs(target - progress)
        val ms = Prefs.animMs(this)
        if (ms == 0 || distance == 0f) {
            render(target)
            settled(target)
            return
        }
        from = progress
        to = target
        startNs = 0L
        durationNs = (ms * distance * 1_000_000f).toLong().coerceAtLeast(1L)
        running = true
        choreographer.postFrameCallback(frame)
    }

    private fun step(frameTimeNanos: Long) {
        if (!running) return
        if (startNs == 0L) startNs = frameTimeNanos
        val t = ((frameTimeNanos - startNs).toFloat() / durationNs).coerceIn(0f, 1f)
        val eased = t * t * (3f - 2f * t)            // smoothstep: same style in and out
        render(from + (to - from) * eased)
        if (t < 1f) {
            choreographer.postFrameCallback(frame)
        } else {
            running = false
            settled(to)
        }
    }

    private fun stopAnim() {
        if (running) {
            choreographer.removeFrameCallback(frame)
            running = false
        }
    }

    private fun settled(target: Float) {
        if (target == 0f && finishWhenHidden) finish()
    }

    private fun render(p: Float) {
        progress = p
        content.setBackgroundColor(Frost.color(rgb, effectiveTint(), dimAlpha, p))
        if (blurFlagged) {
            val radius = if (blurOk) (blurPx * p).toInt() else 0
            val a = window.attributes
            if (a.blurBehindRadius != radius) {
                a.blurBehindRadius = radius
                window.attributes = a
            }
        }
    }

    override fun finish() {
        stopAnim()
        // Let the service see "no backdrop" at once, so a quick re-open gets a fresh window
        // instead of finding this half-finished one.
        if (instance === this) instance = null
        super.finish()
        overridePendingTransition(0, 0)
    }

    override fun onDestroy() {
        stopAnim()
        val listener = blurListener
        if (listener != null && Build.VERSION.SDK_INT >= 31) {
            windowManager.removeCrossWindowBlurEnabledListener(listener)
        }
        blurListener = null
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile var instance: BackdropActivity? = null
    }
}
