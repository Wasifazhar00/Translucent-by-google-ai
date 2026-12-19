package com.example

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.abs

/**
 * Optional top-edge swipe handle (user-controlled, OFF by default).
 * Uses zero AccessibilityService. Lets the user swipe down from the chosen top status-bar zone
 * to open FrostedShadeActivity directly.
 */
class EdgeHandleService : Service() {
    private lateinit var wm: WindowManager
    private var stripView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        promoteForeground()
        attachOrUpdateStrip()
        ShadeTriggerController.setEdgeRunning(true)
        EventLog.add("edge handle started (zone=${Prefs.edgeZone(this).name})")
        return START_STICKY
    }

    fun updateStripLayout() {
        attachOrUpdateStrip()
    }

    private fun promoteForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openApp = PendingIntent.getActivity(
            this,
            55,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.channel_edge_name),
                    NotificationManager.IMPORTANCE_MIN
                ).apply {
                    setShowBadge(false)
                }
            )
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(getString(R.string.edge_notif_title))
            .setContentText(getString(R.string.edge_notif_text))
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun attachOrUpdateStrip() {
        val density = resources.displayMetrics.density
        val screenWidth = resources.displayMetrics.widthPixels
        val widthPx = (screenWidth * Prefs.edgeWidthPct(this) / 100f).toInt().coerceAtLeast((48 * density).toInt())
        val heightPx = (Prefs.edgeHeightDp(this) * density).toInt().coerceAtLeast((14 * density).toInt())

        val horizontalGravity = when (Prefs.edgeZone(this)) {
            EdgeZone.LEFT -> Gravity.START
            EdgeZone.CENTER -> Gravity.CENTER_HORIZONTAL
            EdgeZone.RIGHT -> Gravity.END
        }

        val lp = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or horizontalGravity
        }

        val existing = stripView
        if (existing != null) {
            runCatching { wm.updateViewLayout(existing, lp) }
            return
        }

        val view = object : View(this) {
            private var downX = 0f
            private var downY = 0f
            private var fired = false
            private val triggerPx = 22f * density

            override fun onTouchEvent(event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        fired = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!fired) {
                            val dx = event.rawX - downX
                            val dy = event.rawY - downY
                            if (dy > triggerPx && dy > abs(dx) * 1.2f) {
                                fired = true
                                performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                EventLog.add("edge handle swipe -> open frosted shade")
                                FrostedShadeActivity.launch(this@EdgeHandleService)
                            }
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        fired = false
                        return true
                    }
                }
                return super.onTouchEvent(event)
            }
        }.apply {
            setBackgroundColor(Color.TRANSPARENT)
        }

        runCatching {
            wm.addView(view, lp)
            stripView = view
        }.onFailure {
            EventLog.add("edge handle attach failed: ${it.javaClass.simpleName}")
            stopSelf()
        }
    }

    override fun onDestroy() {
        stripView?.let { runCatching { wm.removeView(it) } }
        stripView = null
        if (instance === this) instance = null
        ShadeTriggerController.setEdgeRunning(false)
        EventLog.add("edge handle stopped")
        super.onDestroy()
    }

    companion object {
        @Volatile
        var instance: EdgeHandleService? = null
        private const val CHANNEL_ID = "edge_handle"
        private const val NOTIF_ID = 78
    }
}
