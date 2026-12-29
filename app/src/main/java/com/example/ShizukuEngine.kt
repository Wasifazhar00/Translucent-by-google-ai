package com.example

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import rikka.shizuku.Shizuku
import kotlin.coroutines.resume

enum class ShizukuStatus {
    NOT_RUNNING,
    NEEDS_PERMISSION,
    READY
}

/**
 * Coordinates Shizuku binder status, UserService binding, native SystemUI blur switching,
 * and shell-backed auto-pause/resume of ShadeAutoService when banking apps open.
 */
object ShizukuEngine {
    const val REQUEST_CODE_SHIZUKU = 4102

    private val _status = MutableStateFlow(ShizukuStatus.NOT_RUNNING)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    @Volatile
    private var bridge: IShellBridge? = null
    private var listenersRegistered = false
    private var boundConnection: ServiceConnection? = null

    private val binderListener = Shizuku.OnBinderReceivedListener { refreshStatus() }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        bridge = null
        boundConnection = null
        _status.value = ShizukuStatus.NOT_RUNNING
    }
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, _ ->
        refreshStatus()
    }

    fun init() {
        if (!listenersRegistered) {
            runCatching {
                Shizuku.addBinderReceivedListenerSticky(binderListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permissionListener)
                listenersRegistered = true
            }
        }
        refreshStatus()
    }

    fun refreshStatus(): ShizukuStatus {
        val state = runCatching {
            when {
                !Shizuku.pingBinder() -> ShizukuStatus.NOT_RUNNING
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED ->
                    ShizukuStatus.NEEDS_PERMISSION
                else -> ShizukuStatus.READY
            }
        }.getOrDefault(ShizukuStatus.NOT_RUNNING)
        _status.value = state
        return state
    }

    fun requestPermission(): Boolean {
        return runCatching {
            if (!Shizuku.pingBinder()) return false
            Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            true
        }.getOrDefault(false)
    }

    fun isReady(): Boolean = refreshStatus() == ShizukuStatus.READY

    fun adbCommandFor(mode: NativeBlurMode): String = when (mode) {
        NativeBlurMode.LIVE_GLASS ->
            "adb shell \"settings put system system_material_blur_enable 1 && " +
                "setprop debug.systemui.gaussblur_level 1 && am crash com.android.systemui\""
        NativeBlurMode.FROSTED ->
            "adb shell \"settings put system system_material_blur_enable 1 && " +
                "setprop debug.systemui.gaussblur_level 2 && am crash com.android.systemui\""
        NativeBlurMode.SOLID_DARK ->
            "adb shell \"setprop debug.systemui.gaussblur_level 3 && am crash com.android.systemui\""
        NativeBlurMode.STOCK ->
            "adb shell \"setprop debug.systemui.gaussblur_level -1 && " +
                "settings put system system_material_blur_enable 0 && am crash com.android.systemui\""
    }

    private fun userServiceArgs(context: Context): Shizuku.UserServiceArgs =
        Shizuku.UserServiceArgs(ComponentName(context, ShellBridgeService::class.java))
            .daemon(true)
            .processNameSuffix("shellbridge")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)

    suspend fun getOrBindBridge(context: Context): IShellBridge? {
        if (!isReady()) return null
        val existing = bridge
        if (existing != null && runCatching { existing.asBinder().pingBinder() }.getOrDefault(false)) {
            return existing
        }
        return suspendCancellableCoroutine { cont ->
            val args = userServiceArgs(context.applicationContext)
            val conn = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                    val stub = IShellBridge.Stub.asInterface(service)
                    bridge = stub
                    if (cont.isActive) cont.resume(stub)
                }

                override fun onServiceDisconnected(name: ComponentName?) {
                    bridge = null
                    boundConnection = null
                    if (cont.isActive) cont.resume(null)
                }
            }
            boundConnection = conn
            val ok = runCatching { Shizuku.bindUserService(args, conn) }.isSuccess
            if (!ok && cont.isActive) {
                boundConnection = null
                cont.resume(null)
            }
        }
    }

    suspend fun readGaussBlurLevel(context: Context): String? {
        val svc = getOrBindBridge(context) ?: return null
        return runCatching { svc.getProp("debug.systemui.gaussblur_level").trim() }.getOrNull()
    }

    suspend fun applyNativeBlur(context: Context, mode: NativeBlurMode): Result<String> {
        val svc = getOrBindBridge(context)
            ?: return Result.failure(IllegalStateException("Shizuku is not running or authorized."))
        return runCatching {
            Prefs.setNativeBlurMode(context, mode)
            svc.applyNativeBlur(mode.level)
        }
    }

    suspend fun setShadeAutoEnabled(context: Context, enabled: Boolean): Boolean {
        val svc = getOrBindBridge(context) ?: return false
        val component = ComponentName(context, ShadeAutoService::class.java).flattenToString()
        return runCatching {
            if (enabled) {
                svc.cancelWatch()
                Prefs.clearPausedApp(context)
            }
            svc.setAccessibilityComponent(component, enabled)
        }.getOrDefault(false)
    }

    /**
     * Used by ShadeAutoService when a protected banking app opens:
     * hands off to ShellBridgeService to disable our AccessibilityService and poll until exit.
     */
    fun pauseAndWatchForExit(
        context: Context,
        pausedPkg: String,
        protectedPackages: Set<String>
    ): Boolean {
        if (!isReady()) return false
        val appCtx = context.applicationContext
        val component = ComponentName(appCtx, ShadeAutoService::class.java).flattenToString()
        val csv = protectedPackages.joinToString(",")
        return runCatching {
            val existing = bridge
            if (existing != null && runCatching { existing.asBinder().pingBinder() }.getOrDefault(false)) {
                existing.watchAndResumeAccessibility(component, pausedPkg, csv)
                return true
            }
            val args = userServiceArgs(appCtx)
            val conn = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                    val stub = IShellBridge.Stub.asInterface(service)
                    bridge = stub
                    runCatching {
                        stub.watchAndResumeAccessibility(component, pausedPkg, csv)
                    }
                }

                override fun onServiceDisconnected(name: ComponentName?) {
                    bridge = null
                    boundConnection = null
                }
            }
            boundConnection = conn
            Shizuku.bindUserService(args, conn)
            true
        }.getOrDefault(false)
    }

    fun cancelWatch() {
        runCatching { bridge?.cancelWatch() }
    }
}
