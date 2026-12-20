package com.example

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.service.quicksettings.TileService
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo

/**
 * Core on-demand detector: shows a pure non-touchable BackdropActivity blur layer ONLY while
 * the real system notification shade or Control Center is open. Auto-pauses itself when an
 * auto-detected banking/wallet app opens, and hands off to BankResumeService when ADB
 * auto-resume permissions are granted.
 */
class ShadeBlurService : AccessibilityService() {
    private enum class Sys { NONE, SHADE, OTHER }

    private lateinit var wm: WindowManager
    private lateinit var power: PowerManager
    private lateinit var keyguard: KeyguardManager
    private val main = Handler(Looper.getMainLooper())
    private var anchor: View? = null
    private var previewUntil = 0L
    private var lastLaunch = 0L
    private var resumedAt = 0L
    private var unlockedAt = 0L
    private var otherSince = 0L
    private var awaitingReopenUntil = 0L
    private var wasLocked = false
    private var reopenPending = false
    private var sysUiPresent = false
    private var pausingForBank = false
    private var lastSysUiClass: String? = null
    private var bankLabels: Map<String, String> = emptyMap()

    private val check = Runnable { evaluate() }
    private val clearPending = Runnable { reopenPending = false }
    private val dropAnchor = Runnable { removeAnchor() }

    @Volatile var active = false
        private set

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        pausingForBank = false
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        power = getSystemService(Context.POWER_SERVICE) as PowerManager
        keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        Prefs.clearPausedBank(this)
        BankResumeService.stop(this)
        refreshWatched()
        Detector.clearNotice(this)
        Detector.setServiceRunning(true)
        announceState()
    }

    fun refreshWatched() {
        val detected = if (Prefs.autoOffBanks(this)) BankDetector.scan(this) else emptyList()
        bankLabels = detected.associate { it.pkg to it.label }
        val info = serviceInfo ?: return
        info.packageNames = (listOf(SYSTEMUI) + bankLabels.keys).toTypedArray()
        serviceInfo = info
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || pausingForBank) return
        val pkg = event.packageName?.toString()
        if (pkg != null && pkg != SYSTEMUI) {
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                Prefs.autoOffBanks(this) &&
                pkg in bankLabels
            ) {
                val label = bankLabels[pkg] ?: "Banking app"
                pauseForBank(pkg, label)
            }
            return
        }
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            lastSysUiClass = event.className?.toString()
        }
        main.removeCallbacks(check)
        main.post(check)
        main.postDelayed(check, FOLLOW_UP_MS)
    }

    private fun pauseForBank(pkg: String, label: String) {
        pausingForBank = true
        release()
        removeAnchor()
        if (Detector.canFullAutoResume(this)) {
            Prefs.setPausedBank(this, pkg, label)
            runCatching { BankResumeService.start(this, pkg, label) }
            main.postDelayed({
                val turnedOff = Detector.setEnabledViaSecureSettings(this, false)
                if (!turnedOff) disableSelf()
            }, FGS_HANDOFF_DELAY_MS)
        } else {
            Detector.turnOff(this, "$label opened — paused automatically")
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        main.removeCallbacksAndMessages(null)
        active = false
        reopenPending = false
        BackdropActivity.instance?.finish()
        removeAnchor()
        Detector.setServiceRunning(false)
        if (instance === this) instance = null
        announceState()
    }

    private fun announceState() {
        runCatching {
            TileService.requestListeningState(
                applicationContext, ComponentName(applicationContext, DetectorTile::class.java)
            )
        }
    }

    private fun evaluate() {
        if (pausingForBank) return
        val now = SystemClock.uptimeMillis()
        if (now < previewUntil) return
        val ignored = suppressed(now)
        val state = if (ignored) Sys.OTHER else classify()

        when {
            state == Sys.SHADE -> {
                awaitingReopenUntil = 0L
                active = true
                val backdrop = BackdropActivity.instance
                if (backdrop != null) {
                    backdrop.setActive(true)
                    if (reopenPending && resumedAt > lastLaunch && now - resumedAt > SURVIVE_MS) {
                        reopenPending = false
                    }
                } else if (now - lastLaunch > LAUNCH_GAP_MS) {
                    reopenPending = true
                    main.removeCallbacks(clearPending)
                    main.postDelayed(clearPending, PENDING_TIMEOUT_MS)
                    launchBackdrop()
                }
            }
            state == Sys.NONE && reopenPending -> {
                reopenPending = false
                awaitingReopenUntil = now + REOPEN_WAIT_MS
                performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            }
            state == Sys.NONE && now < awaitingReopenUntil -> Unit
            else -> {
                reopenPending = false
                awaitingReopenUntil = 0L
                release()
            }
        }

        if (state == Sys.OTHER && !ignored && sysUiPresent) {
            if (otherSince == 0L) otherSince = now
        } else {
            otherSince = 0L
        }

        val unlockGrace = ignored && power.isInteractive && !keyguard.isKeyguardLocked
        val keepChecking = BackdropActivity.instance != null ||
            reopenPending ||
            now < awaitingReopenUntil ||
            state == Sys.SHADE ||
            unlockGrace ||
            (otherSince != 0L && now - otherSince < OTHER_RECHECK_MS)
        if (keepChecking) {
            main.removeCallbacks(check)
            main.postDelayed(check, POLL_MS)
        }
    }

    private fun release() {
        active = false
        BackdropActivity.instance?.hideAndFinish()
    }

    fun onBackdropResumed() {
        resumedAt = SystemClock.uptimeMillis()
        removeAnchor()
    }

    private fun suppressed(now: Long): Boolean {
        if (!power.isInteractive) return true
        if (keyguard.isKeyguardLocked) {
            wasLocked = true
            return true
        }
        if (wasLocked) {
            wasLocked = false
            unlockedAt = now
        }
        return now - unlockedAt < UNLOCK_GUARD_MS
    }

    private fun sysUiBigWindows(): List<AccessibilityWindowInfo> {
        val dm = resources.displayMetrics
        val h = dm.heightPixels
        val w = dm.widthPixels
        val r = Rect()
        return windows.filter { win ->
            if (win.type != AccessibilityWindowInfo.TYPE_SYSTEM) return@filter false
            win.getBoundsInScreen(r)
            r.height() >= h * 0.3f &&
                r.width() >= w * 0.65f &&
                win.root?.packageName?.toString() == SYSTEMUI
        }
    }

    private fun classify(): Sys {
        val c = sysUiBigWindows()
        sysUiPresent = c.isNotEmpty()
        if (c.isEmpty()) {
            lastSysUiClass = null
            return Sys.NONE
        }
        val cls = lastSysUiClass?.lowercase().orEmpty()
        val titles = c.mapNotNull { it.title?.toString()?.lowercase() }.filter { it.isNotBlank() }

        if (titles.any { t -> NOT_SHADE_HINTS.any { t.contains(it) } }) return Sys.OTHER
        val shade = when {
            titles.any { t -> SHADE_HINTS.any { t.contains(it) } } -> true
            titles.isNotEmpty() -> false
            NOT_SHADE_HINTS.any { cls.contains(it) } -> false
            SHADE_HINTS.any { cls.contains(it) } -> true
            else -> c.any { it.isActive || it.isFocused }
        }
        return if (shade) Sys.SHADE else Sys.OTHER
    }

    private fun addAnchor() {
        if (anchor != null || !Settings.canDrawOverlays(this)) return
        val v = View(this)
        val lp = WindowManager.LayoutParams(
            1, 1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        runCatching {
            wm.addView(v, lp)
            anchor = v
        }
    }

    private fun removeAnchor() {
        main.removeCallbacks(dropAnchor)
        anchor?.let { runCatching { wm.removeView(it) } }
        anchor = null
    }

    private fun launchBackdrop() {
        lastLaunch = SystemClock.uptimeMillis()
        addAnchor()
        runCatching {
            startActivity(
                Intent(this, BackdropActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
            )
        }
        main.postDelayed(dropAnchor, ANCHOR_TIMEOUT_MS)
    }

    fun preview() {
        previewUntil = SystemClock.uptimeMillis() + 5000
        if (BackdropActivity.instance == null) launchBackdrop()
        active = true
        main.postDelayed({ BackdropActivity.instance?.setActive(true) }, 500)
        main.postDelayed({
            previewUntil = 0L
            release()
        }, 5000)
    }

    companion object {
        @Volatile var instance: ShadeBlurService? = null
        private const val SYSTEMUI = "com.android.systemui"
        private const val POLL_MS = 80L
        private const val FOLLOW_UP_MS = 150L
        private const val OTHER_RECHECK_MS = 1500L
        private const val SURVIVE_MS = 300L
        private const val LAUNCH_GAP_MS = 600L
        private const val PENDING_TIMEOUT_MS = 1500L
        private const val REOPEN_WAIT_MS = 700L
        private const val ANCHOR_TIMEOUT_MS = 1500L
        private const val UNLOCK_GUARD_MS = 1200L
        private const val FGS_HANDOFF_DELAY_MS = 150L
        private val SHADE_HINTS = listOf(
            "shade",
            "quick settings",
            "quicksettings",
            "notification panel",
            "notificationpanel",
            "control center",
            "controlcenter",
            "notifications"
        )
        private val NOT_SHADE_HINTS = listOf(
            "biometric",
            "authcontainer",
            "fingerprint",
            "faceunlock",
            "udfps",
            "keyguard",
            "lockscreen",
            "bouncer",
            "volume",
            "screenshot"
        )
    }
}
