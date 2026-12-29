package com.example

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.service.quicksettings.TileService
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Minimal, single-permission automatic shade detector:
 *  - NO SYSTEM_ALERT_WINDOW (uses AccessibilityService BAL exemption directly)
 *  - NO canRetrieveWindowContent (cannot read screen text, passwords, or notifications)
 *  - NO PACKAGE_USAGE_STATS, NO WRITE_SECURE_SETTINGS, NO FOREGROUND_SERVICE
 *
 * Watches ONLY `com.android.systemui` plus the user's protected banking/wallet packages.
 * When a protected app opens, immediately hides the blur sheet and disables itself.
 * When Shizuku is running and auto-resume is enabled, hands off to ShellBridgeService
 * to re-enable itself automatically once the user exits the protected app.
 */
class ShadeAutoService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var power: PowerManager
    private lateinit var keyguard: KeyguardManager

    private var protectedPackages: Set<String> = emptySet()
    private var pausingForApp = false
    private var wasLocked = false
    private var unlockedAt = 0L
    private var lastAutoLaunchAt = 0L
    private var lastDismissAt = 0L
    private var reopenAttempts = 0

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        pausingForApp = false
        power = getSystemService(Context.POWER_SERVICE) as PowerManager
        keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        ShizukuEngine.init()
        ShizukuEngine.cancelWatch()
        Prefs.clearPausedApp(this)
        refreshWatchedPackages()
        _running.value = true
        notifyTile()
    }

    fun refreshWatchedPackages() {
        val enabled = Prefs.autoPauseEnabled(this)
        protectedPackages = if (enabled) Prefs.protectedPackages(this) else emptySet()
        val info = serviceInfo ?: return
        info.packageNames = (listOf(SYSTEMUI) + protectedPackages).toTypedArray()
        serviceInfo = info
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || pausingForApp) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val pkg = event.packageName?.toString() ?: return
        val now = SystemClock.uptimeMillis()

        // 1. Protected banking/wallet app opened -> hide sheet & pause immediately.
        if (pkg != SYSTEMUI) {
            if (Prefs.autoPauseEnabled(this) && pkg in protectedPackages) {
                pauseForProtectedApp(pkg)
            } else if (BackdropActivity.isAutoModeOpen) {
                dismissSheet(now)
            }
            return
        }

        // 2. System UI event -> check screen/lock state first.
        if (!power.isInteractive) {
            if (BackdropActivity.isAutoModeOpen) dismissSheet(now)
            return
        }
        if (keyguard.isKeyguardLocked) {
            wasLocked = true
            if (BackdropActivity.isAutoModeOpen) dismissSheet(now)
            return
        }
        if (wasLocked) {
            wasLocked = false
            unlockedAt = now
        }
        if (now - unlockedAt < UNLOCK_GUARD_MS) return

        val cls = event.className?.toString().orEmpty()
        val text = event.text.joinToString(" ")
        val contentDesc = event.contentDescription?.toString().orEmpty()
        val classification = classifySystemUiEvent(cls, "$text $contentDesc")

        when (classification) {
            PanelEvent.SHADE -> {
                if (now - lastDismissAt < DISMISS_COOLDOWN_MS) return
                if (!BackdropActivity.isOpen && now - lastAutoLaunchAt > LAUNCH_GAP_MS) {
                    lastAutoLaunchAt = now
                    reopenAttempts = 0
                    launchAutoBackdrop()
                }
            }
            PanelEvent.NOT_SHADE -> {
                if (BackdropActivity.isAutoModeOpen) {
                    dismissSheet(now)
                }
            }
            PanelEvent.UNKNOWN -> Unit
        }
    }

    private fun pauseForProtectedApp(pkg: String) {
        pausingForApp = true
        BackdropActivity.dismissNow()
        val label = ProtectedApps.labelFor(pkg)
        Prefs.setPausedApp(this, pkg, label)

        val handedOff = Prefs.shizukuAutoResume(this) &&
            ShizukuEngine.pauseAndWatchForExit(this, pkg, protectedPackages)

        if (!handedOff) {
            disableSelf()
        } else {
            // Safety fallback: if Shizuku didn't disable us within 400ms, call disableSelf().
            main.postDelayed({
                if (instance === this) {
                    disableSelf()
                }
            }, DISABLE_FALLBACK_MS)
        }
    }

    private fun launchAutoBackdrop() {
        runCatching {
            val intent = BackdropActivity.createIntent(
                context = this,
                autoMode = true
            )
            startActivity(intent)
        }
    }

    fun onBackdropCollapsedShade() {
        if (pausingForApp || reopenAttempts >= 1) return
        reopenAttempts++
        val mode = Prefs.panelMode(this)
        val action = if (mode == PanelMode.QUICK_SETTINGS) {
            GLOBAL_ACTION_QUICK_SETTINGS
        } else {
            GLOBAL_ACTION_NOTIFICATIONS
        }
        performGlobalAction(action)
    }

    fun onBackdropUserClosed() {
        lastDismissAt = SystemClock.uptimeMillis()
    }

    private fun dismissSheet(now: Long) {
        lastDismissAt = now
        BackdropActivity.dismissNow()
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
        if (BackdropActivity.isAutoModeOpen) {
            BackdropActivity.dismissNow()
        }
        if (instance === this) instance = null
        _running.value = false
        notifyTile()
    }

    private fun notifyTile() {
        runCatching {
            TileService.requestListeningState(
                applicationContext,
                ComponentName(applicationContext, BlurSheetTile::class.java)
            )
        }
    }

    companion object {
        private const val SYSTEMUI = "com.android.systemui"
        private const val UNLOCK_GUARD_MS = 1000L
        private const val LAUNCH_GAP_MS = 550L
        private const val DISMISS_COOLDOWN_MS = 500L
        private const val DISABLE_FALLBACK_MS = 450L

        @Volatile
        var instance: ShadeAutoService? = null
            private set

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()

        enum class PanelEvent { SHADE, NOT_SHADE, UNKNOWN }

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
            "screenshot",
            "powermenu",
            "globalactions",
            "pip",
            "toast",
            "edgepanel",
            "smartsidebar"
        )

        private val SHADE_HINTS = listOf(
            "notificationshade",
            "notification shade",
            "notificationpanel",
            "notification panel",
            "quicksettings",
            "quick settings",
            "controlcenter",
            "control center",
            "panelview",
            "shade",
            "notifications",
            "statusbarwindow",
            "qs"
        )

        fun classifySystemUiEvent(className: String, labelText: String): PanelEvent {
            val combined = "$className $labelText".lowercase()
            if (combined.isBlank()) return PanelEvent.UNKNOWN
            if (NOT_SHADE_HINTS.any { combined.contains(it) }) return PanelEvent.NOT_SHADE
            if (SHADE_HINTS.any { combined.contains(it) }) return PanelEvent.SHADE
            return PanelEvent.UNKNOWN
        }

        fun openAccessibilitySettings(context: Context) {
            val newTask = Intent.FLAG_ACTIVITY_NEW_TASK
            val comp = ComponentName(context, ShadeAutoService::class.java)
            if (Build.VERSION.SDK_INT >= 31) {
                val opened = runCatching {
                    val details = Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
                        .putExtra(Intent.EXTRA_COMPONENT_NAME, comp)
                        .addFlags(newTask)
                    context.startActivity(details)
                }.isSuccess
                if (opened) return
            }
            runCatching {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(newTask))
            }
        }
    }
}
