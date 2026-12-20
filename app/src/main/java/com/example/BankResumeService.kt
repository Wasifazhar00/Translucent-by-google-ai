package com.example

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.content.ContextCompat

/**
 * Temporary foreground watcher started ONLY while Accessibility is paused inside a banking app.
 * Prevents OxygenOS/ColorOS from killing the app before you exit the bank, monitors foreground
 * transitions via UsageStatsManager, re-enables ShadeBlurService automatically via
 * WRITE_SECURE_SETTINGS once you leave banking apps, and stops itself immediately.
 */
class BankResumeService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var usageStats: UsageStatsManager
    private lateinit var power: PowerManager

    private var pausedPkg: String = ""
    private var pausedLabel: String = "banking app"
    private var bankPackages: Set<String> = emptySet()
    private var lastEventQueryTime: Long = 0L
    private var nonBankForegroundSince: Long = 0L
    private var lastObservedForeground: String? = null
    private var screenReceiverRegistered = false

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!power.isInteractive) return
            checkForeground()
            main.postDelayed(this, POLL_INTERVAL_MS)
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    main.removeCallbacks(pollRunnable)
                    main.post(pollRunnable)
                }
                Intent.ACTION_SCREEN_OFF -> {
                    main.removeCallbacks(pollRunnable)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        usageStats = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        power = getSystemService(Context.POWER_SERVICE) as PowerManager
        bankPackages = BankDetector.scan(this).map { it.pkg }.toSet()
        registerScreenReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_RESUME_NOW) {
            resumeAndStop()
            return START_NOT_STICKY
        }

        val pkg = intent?.getStringExtra(EXTRA_BANK_PKG) ?: Prefs.pausedBankPkg(this)
        val label = intent?.getStringExtra(EXTRA_BANK_LABEL) ?: Prefs.pausedBankLabel(this) ?: "Banking app"
        if (pkg.isNullOrBlank() || !Detector.canFullAutoResume(this)) {
            stopSelfSafely()
            return START_NOT_STICKY
        }

        pausedPkg = pkg
        pausedLabel = label
        Prefs.setPausedBank(this, pkg, label)
        bankPackages = bankPackages + pkg
        lastEventQueryTime = System.currentTimeMillis() - INITIAL_LOOKBACK_MS
        nonBankForegroundSince = 0L
        lastObservedForeground = pkg

        startInForeground(label)
        main.removeCallbacks(pollRunnable)
        if (power.isInteractive) {
            main.postDelayed(pollRunnable, INITIAL_DELAY_MS)
        }
        return START_STICKY
    }

    private fun startInForeground(bankLabel: String) {
        val notification = buildNotification(bankLabel)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun checkForeground() {
        if (!Detector.canFullAutoResume(this)) {
            stopSelfSafely()
            return
        }
        if (Detector.isEnabled(this)) {
            // User already re-enabled manually.
            Prefs.clearPausedBank(this)
            stopSelfSafely()
            return
        }

        val now = System.currentTimeMillis()
        val start = lastEventQueryTime.coerceAtLeast(now - MAX_LOOKBACK_MS)
        val events = runCatching { usageStats.queryEvents(start, now) }.getOrNull() ?: return
        val event = UsageEvents.Event()
        var newestPkg: String? = null
        var newestTs = 0L

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val isResume = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            if (isResume && event.timeStamp >= newestTs && !event.packageName.isNullOrBlank()) {
                newestTs = event.timeStamp
                newestPkg = event.packageName
            }
        }
        lastEventQueryTime = (now - QUERY_OVERLAP_MS).coerceAtLeast(start)

        if (newestPkg != null) {
            lastObservedForeground = newestPkg
        }

        val fg = lastObservedForeground ?: return
        when {
            fg in TRANSIENT_SYSTEM_PACKAGES -> Unit
            fg == pausedPkg -> {
                nonBankForegroundSince = 0L
            }
            fg in bankPackages -> {
                // Switched directly to another banking app: stay paused and update notification.
                pausedPkg = fg
                val newLabel = runCatching {
                    val info = packageManager.getApplicationInfo(fg, 0)
                    packageManager.getApplicationLabel(info).toString()
                }.getOrDefault("banking app")
                if (newLabel != pausedLabel) {
                    pausedLabel = newLabel
                    Prefs.setPausedBank(this, fg, newLabel)
                    updateNotification(newLabel)
                }
                nonBankForegroundSince = 0L
            }
            else -> {
                if (nonBankForegroundSince == 0L) {
                    nonBankForegroundSince = now
                } else if (now - nonBankForegroundSince >= EXIT_DEBOUNCE_MS) {
                    resumeAndStop()
                }
            }
        }
    }

    private fun resumeAndStop() {
        Prefs.clearPausedBank(this)
        Detector.clearNotice(this)
        Detector.setEnabledViaSecureSettings(this, true)
        stopSelfSafely()
    }

    private fun stopSelfSafely() {
        main.removeCallbacksAndMessages(null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun buildNotification(bankLabel: String): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.auto_resume_channel_name),
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }
            nm.createNotificationChannel(channel)
        }

        val resumeIntent = Intent(this, BankResumeService::class.java).setAction(ACTION_RESUME_NOW)
        val resumePending = PendingIntent.getService(
            this,
            10,
            resumeIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openAppIntent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val openPending = PendingIntent.getActivity(
            this,
            11,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(getString(R.string.auto_resume_title, bankLabel))
            .setContentText(getString(R.string.auto_resume_text))
            .setContentIntent(openPending)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    null,
                    getString(R.string.auto_resume_action),
                    resumePending
                ).build()
            )
            .build()
    }

    private fun updateNotification(bankLabel: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(bankLabel))
    }

    private fun registerScreenReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        screenReceiverRegistered = true
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        if (screenReceiverRegistered) {
            runCatching { unregisterReceiver(screenReceiver) }
            screenReceiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "bank_auto_resume"
        private const val NOTIFICATION_ID = 77
        private const val ACTION_RESUME_NOW = "com.example.ACTION_RESUME_NOW"
        private const val EXTRA_BANK_PKG = "bank_pkg"
        private const val EXTRA_BANK_LABEL = "bank_label"

        private const val POLL_INTERVAL_MS = 700L
        private const val INITIAL_DELAY_MS = 1000L
        private const val EXIT_DEBOUNCE_MS = 1100L
        private const val INITIAL_LOOKBACK_MS = 10_000L
        private const val MAX_LOOKBACK_MS = 60_000L
        private const val QUERY_OVERLAP_MS = 2_000L

        private val TRANSIENT_SYSTEM_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.google.android.gms",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.oplus.securitypermission",
            "com.coloros.securitypermission",
            "com.oplus.safecenter",
            "com.coloros.safecenter"
        )

        fun start(context: Context, bankPkg: String, bankLabel: String) {
            val intent = Intent(context, BankResumeService::class.java)
                .putExtra(EXTRA_BANK_PKG, bankPkg)
                .putExtra(EXTRA_BANK_LABEL, bankLabel)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, BankResumeService::class.java)) }
        }
    }
}
