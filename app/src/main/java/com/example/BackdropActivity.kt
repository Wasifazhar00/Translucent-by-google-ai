package com.example

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.TileService
import android.util.TypedValue
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.view.WindowCompat
import java.util.function.Consumer
import kotlin.math.abs

/**
 * Pure translucent frosted-glass Activity window that sits strictly below System UI so the real
 * notification panel and Control Center stay crisp, readable, and interactive.
 *
 * Uses zero risky permissions: no AccessibilityService, no SYSTEM_ALERT_WINDOW, no Usage Access.
 * When launched from a shortcut, widget, Quick Settings tile, or the app button, it renders the
 * frosted sheet, asks the system to expand the shade over it (using normal EXPAND_STATUS_BAR),
 * and closes automatically as soon as the panel is dismissed or another app opens.
 */
class BackdropActivity : Activity() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var root: FrameLayout
    private lateinit var backdrop: View
    private lateinit var hintPill: TextView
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

    private var tone: FrostTone = FrostTone.DARK
    private var tintPercent = Prefs.DEFAULT_TINT
    private var dimPercent = Prefs.DEFAULT_DIM
    private var blurPx = 0

    private var isPreview = false
    private var shadeWasOpened = false
    private var currentMode: PanelMode = PanelMode.NOTIFICATIONS
    private var expandedAttempted = false
    private var fromTile = false

    private val autoDismissPreview = Runnable { hideAndFinish() }
    private val expandShadeRunnable = Runnable {
        if (!isFinishing && !isDestroyed && !isPreview) {
            expandedAttempted = true
            ShadePanel.expand(this, currentMode)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isOpen = true
        notifyTile()
        choreographer = Choreographer.getInstance()

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )
        if (Build.VERSION.SDK_INT >= 30) {
            val a = window.attributes
            a.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            window.attributes = a
        }

        root = FrameLayout(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { hideAndFinish() }
        }
        backdrop = View(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
        }
        root.addView(
            backdrop,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        hintPill = buildHintPill()
        root.addView(
            hintPill,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply {
                bottomMargin = dp(40)
            }
        )

        setContentView(root)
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

        applyIntent(intent)
        animateTo(1f)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent == null) return
        applyIntent(intent)
        animateTo(1f)
    }

    private fun applyIntent(intent: Intent) {
        main.removeCallbacks(autoDismissPreview)
        main.removeCallbacks(expandShadeRunnable)
        shadeWasOpened = false
        expandedAttempted = false
        finishWhenHidden = false

        loadPrefs()
        isPreview = intent.getBooleanExtra(EXTRA_PREVIEW, false)
        fromTile = intent.getBooleanExtra(EXTRA_FROM_TILE, false)
        val rawMode = intent.getStringExtra(EXTRA_PANEL_MODE)
        currentMode = if (rawMode != null) PanelMode.fromKey(rawMode) else Prefs.panelMode(this)

        hintPill.text = getString(
            if (isPreview) R.string.sheet_hint_preview else R.string.sheet_hint_swipe
        )
        hintPill.alpha = 1f
        hintPill.visibility = View.VISIBLE

        if (isPreview) {
            main.postDelayed(autoDismissPreview, PREVIEW_DURATION_MS)
        } else if (currentMode != PanelMode.MANUAL) {
            // Give the translucent blur window time to render its first frame (and let the
            // Quick Settings tile collapse transition settle) before expanding the panel over it.
            val delay = if (fromTile) TILE_EXPAND_DELAY_MS else EXPAND_DELAY_MS
            main.postDelayed(expandShadeRunnable, delay)
        }
    }

    private fun loadPrefs() {
        tone = Prefs.tone(this)
        tintPercent = Prefs.tint(this)
        dimPercent = Prefs.dim(this)
        blurPx = (Prefs.blur(this) * resources.displayMetrics.density).toInt()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (isFinishing || isDestroyed || finishWhenHidden) return
        if (!hasFocus) {
            // System notification panel / Control Center is now covering this sheet.
            shadeWasOpened = true
            hintPill.animate().alpha(0f).setDuration(120).withEndAction {
                hintPill.visibility = View.GONE
            }.start()
        } else if (shadeWasOpened && !isPreview) {
            // User dismissed the panel — smoothly remove the frosted sheet behind it.
            hideAndFinish()
        }
    }

    override fun onStop() {
        super.onStop()
        // Never leave the translucent sheet lingering if the user launches an app from a notification.
        if (!isChangingConfigurations && !isFinishing) {
            finish()
        }
    }

    private fun buildHintPill(): TextView {
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(24).toFloat()
            setColor(Color.argb(175, 14, 22, 38))
            setStroke(dp(1), Color.argb(90, 132, 197, 255))
        }
        return TextView(this).apply {
            background = bg
            setTextColor(Color.argb(235, 239, 244, 255))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            isSingleLine = true
            setOnClickListener { hideAndFinish() }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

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

    private fun animateTo(target: Float) {
        if (running && to == target) return
        stopAnim()
        val distance = abs(target - progress)
        if (distance == 0f) {
            render(target)
            settled(target)
            return
        }
        from = progress
        to = target
        startNs = 0L
        durationNs = (Prefs.ANIM_MS * distance * 1_000_000f).toLong().coerceAtLeast(1L)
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

    private fun hideAndFinish() {
        if (isFinishing || isDestroyed || finishWhenHidden) return
        main.removeCallbacks(autoDismissPreview)
        main.removeCallbacks(expandShadeRunnable)
        finishWhenHidden = true
        hintPill.animate().alpha(0f).setDuration(90).start()
        animateTo(0f)
    }

    private fun settled(target: Float) {
        if (target == 0f && finishWhenHidden) finish()
    }

    private fun render(p: Float) {
        progress = p
        val blurActive = blurOk && blurPx > 0
        val tintAlpha = Frost.effectiveTintAlpha(tintPercent, blurActive)
        val dimAlpha = Frost.effectiveDimAlpha(dimPercent, blurActive)
        backdrop.setBackgroundColor(Frost.color(tone.rgb, tintAlpha, dimAlpha, p))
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

    private fun notifyTile() {
        runCatching {
            TileService.requestListeningState(
                applicationContext,
                ComponentName(applicationContext, BlurSheetTile::class.java)
            )
        }
    }

    override fun finish() {
        stopAnim()
        main.removeCallbacksAndMessages(null)
        if (isOpen) {
            isOpen = false
            notifyTile()
        }
        super.finish()
        suppressTransition(isOpen = false)
    }

    override fun onDestroy() {
        stopAnim()
        main.removeCallbacksAndMessages(null)
        val listener = blurListener
        if (listener != null && Build.VERSION.SDK_INT >= 31) {
            windowManager.removeCrossWindowBlurEnabledListener(listener)
        }
        blurListener = null
        if (isOpen) {
            isOpen = false
            notifyTile()
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_OPEN_BLUR_SHEET = "com.example.ACTION_OPEN_BLUR_SHEET"
        const val EXTRA_PANEL_MODE = "panel_mode"
        const val EXTRA_PREVIEW = "preview"
        const val EXTRA_FROM_TILE = "from_tile"

        private const val EXPAND_DELAY_MS = 100L
        private const val TILE_EXPAND_DELAY_MS = 220L
        private const val PREVIEW_DURATION_MS = 5000L

        @Volatile
        var isOpen: Boolean = false
            private set

        fun createIntent(
            context: Context,
            mode: PanelMode? = null,
            preview: Boolean = false,
            fromTile: Boolean = false
        ): Intent = Intent(context, BackdropActivity::class.java).apply {
            action = ACTION_OPEN_BLUR_SHEET
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
            if (mode != null) putExtra(EXTRA_PANEL_MODE, mode.key)
            if (preview) putExtra(EXTRA_PREVIEW, true)
            if (fromTile) putExtra(EXTRA_FROM_TILE, true)
        }
    }
}
