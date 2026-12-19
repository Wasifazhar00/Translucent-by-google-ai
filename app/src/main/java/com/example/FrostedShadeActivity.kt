package com.example

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.format.DateFormat
import android.view.Choreographer
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusGood
import com.example.ui.theme.TranslucentNotifyTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.function.Consumer
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Ultra-Clean Frosted Glass Quick Shade.
 * Uses Android 12+ cross-window blur (FLAG_BLUR_BEHIND) + Choreographer fade + Frost tinting.
 * Zero AccessibilityService, zero Overlay permission, zero Foreground Service,
 * and zero NotificationListenerService.
 */
class FrostedShadeActivity : ComponentActivity() {
    private lateinit var choreographer: Choreographer
    private val frame = Choreographer.FrameCallback { step(it) }
    private val mainHandler = Handler(Looper.getMainLooper())

    private var progressState = mutableFloatStateOf(0f)
    private var qsExpandedState = mutableStateOf(false)
    private var blurSupportedState = mutableStateOf(false)

    private var progress = 0f
    private var running = false
    private var from = 0f
    private var to = 0f
    private var startNs = 0L
    private var durationNs = 1L
    private var closing = false

    private var blurOk = false
    private var blurFlagged = false
    private var blurListener: Consumer<Boolean>? = null
    private var wallpaperRead = false
    private var cachedWallpaperRgb: Int? = null

    private var rgb = AndroidColor.GRAY
    private var tintAlpha = 0
    private var dimAlpha = 0
    private var blurPx = 0
    private var activeNight = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        instance = this
        choreographer = Choreographer.getInstance()
        suppressTransition(isOpen = true)

        if (Build.VERSION.SDK_INT >= 30) {
            val a = window.attributes
            a.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            window.attributes = a
        }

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

        val previewMs = intent.getLongExtra(EXTRA_PREVIEW_MS, 0L)
        qsExpandedState.value = intent.getBooleanExtra(EXTRA_START_QS, false)
        EventLog.add("frosted shade opened (blurOk=$blurOk, previewMs=$previewMs)")

        applyParams(qs = qsExpandedState.value)
        animateTo(1f)

        if (previewMs > 0L) {
            mainHandler.postDelayed({ closeShade() }, previewMs)
        }

        val blurDp = Prefs.blur(this)
        val usingWallpaper = Prefs.wallpaperTint(this)

        setContent {
            TranslucentNotifyTheme(darkTheme = true) {
                val p by progressState
                val qsExpanded by qsExpandedState
                val blurSupported by blurSupportedState

                BackHandler { closeShade() }

                FrostedShadeScreen(
                    progress = p,
                    backdropArgb = Frost.color(rgb, effectiveTint(), dimAlpha, p),
                    blurSupported = blurSupported,
                    blurDp = blurDp,
                    isNightProfile = activeNight,
                    usingWallpaperTint = usingWallpaper,
                    qsExpanded = qsExpanded,
                    isPreview = previewMs > 0L,
                    onToggleQs = {
                        val next = !qsExpandedState.value
                        qsExpandedState.value = next
                        applyParams(qs = next)
                        render(progress)
                    },
                    onDismissShade = { closeShade() },
                    onOpenStudio = {
                        startActivity(
                            Intent(this, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        )
                        closeShade()
                    },
                    onOpenPanelAction = { actionIntent ->
                        runCatching { startActivity(actionIntent) }
                        closeShade()
                    }
                )
            }
        }
    }

    private fun nightProfile(): Boolean =
        Prefs.autoTheme(this) &&
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    private fun wallpaperRgb(night: Boolean): Int? {
        val bright = Prefs.bright(this, night)
        if (!wallpaperRead) {
            wallpaperRead = true
            cachedWallpaperRgb = Prefs.sampleWallpaperRgb(this, bright)
            return cachedWallpaperRgb
        }
        val cached = cachedWallpaperRgb ?: return null
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(cached, hsv)
        hsv[2] = bright / 100f
        return AndroidColor.HSVToColor(hsv)
    }

    private fun applyParams(qs: Boolean) {
        val night = nightProfile()
        activeNight = night
        val fromWallpaper = if (Prefs.wallpaperTint(this)) wallpaperRgb(night) else null
        rgb = fromWallpaper ?: Prefs.rgb(this, night)
        tintAlpha = 255 * Prefs.tint(this, night) / 100
        val extra = if (qs) Prefs.dimQs(this) else 0
        dimAlpha = (255 * (Prefs.dim(this, night) + extra) / 100).coerceAtMost(255 * 90 / 100)
        blurPx = (Prefs.blur(this) * resources.displayMetrics.density).toInt()
    }

    private fun setBlurSupported(on: Boolean) {
        blurOk = on && Build.VERSION.SDK_INT >= 31
        blurSupportedState.value = blurOk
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

    private fun closeShade() {
        if (closing || isFinishing || isDestroyed) return
        closing = true
        EventLog.add("frosted shade closing")
        animateTo(0f)
    }

    private fun animateTo(target: Float) {
        if (running && to == target) return
        stopAnim()
        val distance = abs(target - progress)
        val ms = Prefs.animMs(this)
        if (ms == 0 || distance == 0f) {
            render(target)
            if (target == 0f && closing) finish()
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
            if (to == 0f && closing) finish()
        }
    }

    private fun stopAnim() {
        if (running) {
            choreographer.removeFrameCallback(frame)
            running = false
        }
    }

    private fun render(p: Float) {
        progress = p
        progressState.floatValue = p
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
        mainHandler.removeCallbacksAndMessages(null)
        if (instance === this) instance = null
        super.finish()
        suppressTransition(isOpen = false)
    }

    override fun onDestroy() {
        stopAnim()
        mainHandler.removeCallbacksAndMessages(null)
        val listener = blurListener
        if (listener != null && Build.VERSION.SDK_INT >= 31) {
            windowManager.removeCrossWindowBlurEnabledListener(listener)
        }
        blurListener = null
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        var instance: FrostedShadeActivity? = null

        const val EXTRA_PREVIEW_MS = "preview_ms"
        const val EXTRA_START_QS = "start_qs"

        fun launch(context: Context, previewMs: Long = 0L, startQs: Boolean = false) {
            val intent = Intent(context, FrostedShadeActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
                putExtra(EXTRA_PREVIEW_MS, previewMs)
                putExtra(EXTRA_START_QS, startQs)
            }
            context.startActivity(intent)
        }
    }
}

@Composable
private fun FrostedShadeScreen(
    progress: Float,
    backdropArgb: Int,
    blurSupported: Boolean,
    blurDp: Int,
    isNightProfile: Boolean,
    usingWallpaperTint: Boolean,
    qsExpanded: Boolean,
    isPreview: Boolean,
    onToggleQs: () -> Unit,
    onDismissShade: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenPanelAction: (Intent) -> Unit
) {
    val context = LocalContext.current
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val batteryPct = remember(nowMs) {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
    }
    val timeText = remember(nowMs) {
        DateFormat.getTimeFormat(context).format(Date(nowMs))
    }
    val dateText = remember(nowMs) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(nowMs))
    }

    val contentAlpha by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 80),
        label = "shadeAlpha"
    )

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(backdropArgb))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismissShade
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragOffsetY < -140f) {
                            onDismissShade()
                        } else {
                            dragOffsetY = 0f
                        }
                    },
                    onDragCancel = { dragOffsetY = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        val next = (dragOffsetY + dragAmount).coerceAtMost(0f)
                        dragOffsetY = next
                    }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .offset { IntOffset(0, dragOffsetY.roundToInt()) }
                .graphicsLayer { alpha = contentAlpha }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Status Bar Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "$batteryPct%",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onToggleQs) {
                        Icon(
                            imageVector = if (qsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (qsExpanded) "Collapse quick controls" else "Expand quick controls",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = onOpenStudio) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Open Translucent Notify Studio",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = onDismissShade) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close shade",
                            tint = Color.White
                        )
                    }
                }
            }

            if (isPreview) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "5-second glass preview (${if (blurSupported) "Cross-window blur active" else "Tint fallback active"})",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Primary Quick Controls Strip
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                QuickControlPill(
                    icon = Icons.Rounded.Wifi,
                    label = "Internet",
                    onClick = {
                        val intent = if (Build.VERSION.SDK_INT >= 29) {
                            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                        } else {
                            Intent(Settings.ACTION_WIFI_SETTINGS)
                        }
                        onOpenPanelAction(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    },
                    modifier = Modifier.weight(1f)
                )
                QuickControlPill(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    label = "Volume",
                    onClick = {
                        val intent = if (Build.VERSION.SDK_INT >= 29) {
                            Intent(Settings.Panel.ACTION_VOLUME)
                        } else {
                            Intent(Settings.ACTION_SOUND_SETTINGS)
                        }
                        onOpenPanelAction(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            AnimatedVisibility(visible = qsExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        QuickControlPill(
                            icon = Icons.Rounded.Bluetooth,
                            label = "Bluetooth",
                            onClick = {
                                onOpenPanelAction(
                                    Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                        QuickControlPill(
                            icon = Icons.Rounded.Brightness6,
                            label = "Display",
                            onClick = {
                                onOpenPanelAction(
                                    Intent(Settings.ACTION_DISPLAY_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        QuickControlPill(
                            icon = Icons.Rounded.LocationOn,
                            label = "Location",
                            onClick = {
                                onOpenPanelAction(
                                    Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                        QuickControlPill(
                            icon = Icons.Rounded.Nfc,
                            label = "NFC",
                            onClick = {
                                onOpenPanelAction(
                                    Intent(Settings.ACTION_NFC_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                        QuickControlPill(
                            icon = Icons.Rounded.Settings,
                            label = "Settings",
                            onClick = {
                                onOpenPanelAction(
                                    Intent(Settings.ACTION_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Ultra-Clean Glass Profile Info Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xBD141D2E),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = StatusGood,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Ultra-Clean Mode Active",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                    }
                    Text(
                        text = "No Accessibility, no Overlay, no Foreground Service, and no Notification Listener permissions—safe with banking and system apps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ShadeStatusBadge(
                            icon = Icons.Rounded.BlurOn,
                            label = if (blurSupported) "${blurDp}dp blur" else "Tint fallback",
                            modifier = Modifier.weight(1f)
                        )
                        ShadeStatusBadge(
                            icon = if (isNightProfile) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            label = if (isNightProfile) "Night profile" else "Day profile",
                            modifier = Modifier.weight(1f)
                        )
                        if (usingWallpaperTint) {
                            ShadeStatusBadge(
                                icon = Icons.Rounded.Wallpaper,
                                label = "Wallpaper",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Button(
                        onClick = onOpenStudio,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tune Glass Look")
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f, fill = true))

            Text(
                text = "Swipe up or tap outside to close",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun ShadeStatusBadge(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.1f),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickControlPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xB8182338),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
