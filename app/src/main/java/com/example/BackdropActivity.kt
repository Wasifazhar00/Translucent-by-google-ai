package com.example

import android.app.Activity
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
 * Pure non-touchable, non-focusable, non-functional translucent Activity window that exists ONLY
 * while the notification shade / control center is open. Because it is a normal app window, it
 * always renders BELOW System UI so the real panel stays crisp and interactive.
 */
class BackdropActivity : Activity() {
    private lateinit var content: View
    private lateinit var choreographer: Choreographer
    private val frame = Choreographer.FrameCallback { step(it) }

    private var progress = 0f
    private var running = false
    private var from = 0f
    private var to = 0f
    private var startNs = 0L
    private var durationNs = 1L
    private var finishWhenHidden = false

    private var blurOk = false
    private var blurFlagged = false
    private var blurListener: Consumer<Boolean>? = null
    private var wallpaperRead = false
    private var cachedWallpaperBaseRgb: Int? = null

    private var paramsKey = 0
    private var rgb = Color.GRAY
    private var tintAlpha = 0
    private var dimAlpha = 0
    private var blurPx = 0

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
        suppressTransition(isOpen = true)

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

    private fun wallpaperRgb(night: Boolean): Int? {
        val bright = Prefs.bright(this, night)
        if (!wallpaperRead) {
            wallpaperRead = true
            cachedWallpaperBaseRgb = Prefs.sampleWallpaperRgb(this, bright)
            return cachedWallpaperBaseRgb
        }
        val cached = cachedWallpaperBaseRgb ?: return null
        val hsv = FloatArray(3)
        Color.colorToHSV(cached, hsv)
        hsv[2] = bright / 100f
        return Color.HSVToColor(hsv)
    }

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
                if (key == paramsKey && !running && progress == 1f) return@runOnUiThread
                paramsKey = key
                rgb = newRgb
                tintAlpha = newTint
                dimAlpha = newDim
                blurPx = newBlur
            }
            animateTo(if (on) 1f else 0f)
        }
    }

    fun hideAndFinish() {
        runOnUiThread {
            if (isFinishing || isDestroyed || finishWhenHidden) return@runOnUiThread
            finishWhenHidden = true
            animateTo(0f)
        }
    }

    private fun setBlurSupported(on: Boolean) {
        blurOk = on && Build.VERSION.SDK_INT >= 31
        if (blurOk && !blurFlagged && Build.VERSION.SDK_INT >= 31) {
            val a = window.attributes
            a.flags = a.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            a.blurBehindRadius = 0
            window.attributes = a
            blurFlagged = true
        }
        render(progress)
    }

    private fun effectiveTint(): Int =
        if (blurOk && blurPx > 0) tintAlpha else (tintAlpha * 3 / 2).coerceAtMost(255)

    private fun animateTo(target: Float) {
        if (running && to == target) return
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
        val eased = t * t * (3f - 2f * t)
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
        if (blurFlagged && Build.VERSION.SDK_INT >= 31) {
            val radius = if (blurOk) (blurPx * p).toInt() else 0
            val a = window.attributes
            if (a.blurBehindRadius != radius) {
                a.blurBehindRadius = radius
                window.attributes = a
            }
        }
    }

    private fun suppressTransition(isOpen: Boolean) {
        if (Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(
                if (isOpen) OVERRIDE_TRANSITION_OPEN else OVERRIDE_TRANSITION_CLOSE,
                0,
                0
            )
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    override fun finish() {
        stopAnim()
        if (instance === this) instance = null
        super.finish()
        suppressTransition(isOpen = false)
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
