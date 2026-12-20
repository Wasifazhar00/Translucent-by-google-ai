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
import org.json.JSONArray
import org.json.JSONObject

/**
 * On-demand blur window strictly behind the real notification shade / control center.
 * Idle = nothing: no window, no overlay, no foreground service.
 * Includes OxygenOS/ColorOS Control Center detection hints and width guard so sidebars/volume
 * panels never trigger the blur backdrop.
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
    private var lastEventAt = 0L
    private var awaitingReopenUntil = 0L
    private var wasLocked = false
    private var reopenPending = false
    private var sysUiPresent = false
    private var qsOpen = false
    private var whyIgnored = ""
    private var cachedLauncherPkg: String? = null
    private var lastState: Sys? = null
    private var lastIgnored = false
    private var lastIgnoreReason = ""
    private var lastSysUiClass: String? = null
    private val check = Runnable { evaluate() }
    private val clearPending = Runnable { reopenPending = false }
    private val dropAnchor = Runnable { removeAnchor() }

    @Volatile var active = false
        private set

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        power = getSystemService(Context.POWER_SERVICE) as PowerManager
        keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        cachedLauncherPkg = AppFilter.resolveDefaultLauncher(this)
        refreshWatched()
        Detector.clearNotice(this)
        Detector.setServiceRunning(true)
        announceState()
        EventLog.add("detector connected (launcher=${cachedLauncherPkg ?: "unknown"})")
    }

    fun refreshWatched() {
        cachedLauncherPkg = AppFilter.resolveDefaultLauncher(this)
        val info = serviceInfo ?: return
        info.packageNames = (listOf(SYSTEMUI) + Prefs.protectedApps(this)).toTypedArray()
        serviceInfo = info
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        lastEventAt = SystemClock.uptimeMillis()
        val pkg = event.packageName?.toString()
        if (pkg != null && pkg != SYSTEMUI) {
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                Prefs.autoOff(this) && pkg in Prefs.protectedApps(this)
            ) {
                EventLog.add("protected app opened: $pkg -> detector off")
                Detector.turnOff(this, "Switched off for a protected app")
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
        EventLog.add("detector stopped")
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
        runCatching { GlassWidget.refresh(applicationContext) }
        runCatching {
            TileService.requestListeningState(
                applicationContext, ComponentName(applicationContext, DetectorTile::class.java)
            )
        }
    }

    private fun evaluate() {
        val now = SystemClock.uptimeMillis()
        if (now < previewUntil) return
        val ignored = suppressed(now)
        val rawState = if (ignored) Sys.OTHER else classify()

        val filterReason = if (!ignored && rawState == Sys.SHADE) {
            val fg = topAppPackage()
            AppFilter.suppressionReason(this, fg, cachedLauncherPkg)
        } else {
            null
        }

        val effectiveIgnored = ignored || filterReason != null
        val effectiveReason = if (ignored) whyIgnored else filterReason.orEmpty()
        val state = if (filterReason != null) Sys.OTHER else rawState

        if (state != lastState || effectiveIgnored != lastIgnored || effectiveReason != lastIgnoreReason) {
            lastState = state
            lastIgnored = effectiveIgnored
            lastIgnoreReason = effectiveReason
            EventLog.add(
                "state=$state" + (if (effectiveIgnored) " (ignored: $effectiveReason)" else "") +
                    " qs=$qsOpen backdrop=${BackdropActivity.instance != null}"
            )
        }

        when {
            state == Sys.SHADE -> {
                awaitingReopenUntil = 0L
                active = true
                val backdrop = BackdropActivity.instance
                if (backdrop != null) {
                    backdrop.setActive(true, qsOpen)
                    if (reopenPending && resumedAt > lastLaunch && now - resumedAt > SURVIVE_MS) {
                        reopenPending = false
                        EventLog.add("shade survived the launch (no reopen)")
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
                EventLog.add("shade collapsed after launch -> reopening it")
                performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            }
            state == Sys.NONE && now < awaitingReopenUntil -> Unit
            else -> {
                reopenPending = false
                awaitingReopenUntil = 0L
                release()
            }
        }

        if (state == Sys.OTHER && !effectiveIgnored && sysUiPresent) {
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

    private fun topAppPackage(): String? {
        return windows
            .asSequence()
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .sortedByDescending { it.layer }
            .mapNotNull { it.root?.packageName?.toString() }
            .firstOrNull { pkg ->
                pkg != SYSTEMUI && !(pkg == packageName && BackdropActivity.instance != null)
            }
    }

    private fun release() {
        active = false
        val backdrop = BackdropActivity.instance ?: return
        EventLog.add("release: glass fading out")
        backdrop.hideAndFinish()
    }

    fun onBackdropResumed() {
        resumedAt = SystemClock.uptimeMillis()
        EventLog.add("glass window ready ${resumedAt - lastLaunch} ms after launch")
        removeAnchor()
    }

    private fun suppressed(now: Long): Boolean {
        if (!power.isInteractive) {
            whyIgnored = "screen off"
            return true
        }
        if (keyguard.isKeyguardLocked) {
            wasLocked = true
            whyIgnored = "locked"
            return true
        }
        if (wasLocked) {
            wasLocked = false
            unlockedAt = now
        }
        if (now - unlockedAt < UNLOCK_GUARD_MS) {
            whyIgnored = "unlock grace"
            return true
        }
        whyIgnored = ""
        return false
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
        qsOpen = false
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
        if (!shade) return Sys.OTHER
        qsOpen = titles.any { t -> QS_HINTS.any { t.contains(it) } } || QS_HINTS.any { cls.contains(it) }
        return Sys.SHADE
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
        val now = SystemClock.uptimeMillis()
        val sincePrev = now - lastLaunch
        lastLaunch = now
        addAnchor()
        val ok = runCatching {
            startActivity(
                Intent(this, BackdropActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
            )
        }
        EventLog.add(
            "launch glass (anchor=${anchor != null}, ${sincePrev} ms since previous launch)" +
                (if (ok.isFailure) " FAILED: ${ok.exceptionOrNull()?.javaClass?.simpleName}" else "")
        )
        main.postDelayed(dropAnchor, ANCHOR_TIMEOUT_MS)
    }

    fun preview(qs: Boolean = false) {
        previewUntil = SystemClock.uptimeMillis() + 5000
        if (BackdropActivity.instance == null) launchBackdrop()
        active = true
        main.postDelayed({ BackdropActivity.instance?.setActive(true, qs) }, 500)
        main.postDelayed({
            previewUntil = 0L
            release()
        }, 5000)
    }

    fun dumpWindows(): String {
        val r = Rect()
        val now = SystemClock.uptimeMillis()
        val screen = resources.displayMetrics
        val fg = topAppPackage()
        val sb = StringBuilder(
            "class=${classify()} qs=$qsOpen sysUiClass=$lastSysUiClass backdrop=${BackdropActivity.instance != null} " +
                "locked=${keyguard.isKeyguardLocked} reopenPending=$reopenPending animMs=${Prefs.animMs(this)} " +
                "fgApp=${fg ?: "none"} launcher=${cachedLauncherPkg ?: "none"} " +
                "homeOnly=${AppFilter.homeOnly(this)} skipCount=${AppFilter.skipApps(this).size} " +
                "lastEventAgoMs=${now - lastEventAt} sinceLaunchMs=${now - lastLaunch} " +
                "screen=${screen.widthPixels}x${screen.heightPixels}\n"
        )
        windows.sortedByDescending { it.layer }.forEach { w ->
            w.getBoundsInScreen(r)
            sb.append("L${w.layer} type=${w.type} pkg=${w.root?.packageName} title=${w.title} ")
                .append("act=${w.isActive} foc=${w.isFocused} ")
                .append("w=${r.width()} h=${r.height()} x=${r.left} y=${r.top}\n")
        }
        sb.append("\n--- flight recorder (newest last) ---\n").append(EventLog.dump())
        return sb.toString()
    }

    fun captureJson(): String {
        val now = SystemClock.uptimeMillis()
        val screen = resources.displayMetrics
        val root = JSONObject()
        root.put("classification", classify().name)
        root.put("qsOpen", qsOpen)
        root.put("sysUiClass", lastSysUiClass ?: JSONObject.NULL)
        root.put("backdrop", BackdropActivity.instance != null)
        root.put("locked", keyguard.isKeyguardLocked)
        root.put("reopenPending", reopenPending)
        root.put("animMs", Prefs.animMs(this))
        root.put("foregroundApp", topAppPackage() ?: JSONObject.NULL)
        root.put("defaultLauncher", cachedLauncherPkg ?: JSONObject.NULL)
        root.put("homeOnly", AppFilter.homeOnly(this))
        root.put("skipAppsCount", AppFilter.skipApps(this).size)
        root.put("lastEventAgoMs", now - lastEventAt)
        root.put("sinceLaunchMs", now - lastLaunch)
        root.put("screenWidth", screen.widthPixels)
        root.put("screenHeight", screen.heightPixels)

        val r = Rect()
        val list = JSONArray()
        for (w in windows) {
            w.getBoundsInScreen(r)
            val item = JSONObject()
            item.put("layer", w.layer)
            item.put("type", w.type)
            item.put("title", w.title?.toString() ?: JSONObject.NULL)
            item.put("package", w.root?.packageName?.toString() ?: JSONObject.NULL)
            item.put("active", w.isActive)
            item.put("focused", w.isFocused)
            item.put("left", r.left)
            item.put("top", r.top)
            item.put("right", r.right)
            item.put("bottom", r.bottom)
            list.put(item)
        }
        root.put("windows", list)

        val recorder = JSONArray()
        for (line in EventLog.dump().lines()) {
            if (line.isNotBlank()) recorder.put(line.trim())
        }
        root.put("recorder", recorder)
        return root.toString(2)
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
        private val QS_HINTS = listOf(
            "quick settings",
            "quicksettings",
            "qspanel",
            "qs_panel",
            "control center",
            "controlcenter"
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
