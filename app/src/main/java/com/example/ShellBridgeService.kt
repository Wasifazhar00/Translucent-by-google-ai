package com.example

import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

/**
 * Shizuku UserService running with shell (uid=2000) privileges — no root required.
 * Handles:
 *  1. Applying/reading native SystemUI Gaussian blur flags on OxygenOS / ColorOS / Realme UI.
 *  2. Toggling ONLY our ShadeAutoService component in `enabled_accessibility_services`.
 *  3. Watching for exit from a paused banking app and automatically re-enabling ShadeAutoService
 *     without requiring FOREGROUND_SERVICE, PACKAGE_USAGE_STATS, or WRITE_SECURE_SETTINGS.
 */
class ShellBridgeService : IShellBridge.Stub() {
    private val watching = AtomicBoolean(false)
    @Volatile
    private var watchThread: Thread? = null

    override fun destroy() {
        cancelWatch()
        exitProcess(0)
    }

    override fun getProp(name: String?): String {
        val safeName = name?.trim().orEmpty()
        if (!PROP_REGEX.matches(safeName)) return ""
        return runShell("getprop ${shellQuote(safeName)}").trim()
    }

    override fun applyNativeBlur(level: Int): String {
        val cmd = when (level) {
            NativeBlurMode.LIVE_GLASS.level,
            NativeBlurMode.FROSTED.level ->
                "settings put system system_material_blur_enable 1 && " +
                    "setprop debug.systemui.gaussblur_level $level && " +
                    "am crash com.android.systemui"
            NativeBlurMode.SOLID_DARK.level ->
                "setprop debug.systemui.gaussblur_level 3 && " +
                    "am crash com.android.systemui"
            else ->
                "setprop debug.systemui.gaussblur_level -1 && " +
                    "settings put system system_material_blur_enable 0 && " +
                    "am crash com.android.systemui"
        }
        runShell(cmd)
        val readBack = getProp("debug.systemui.gaussblur_level")
        return readBack.ifBlank { level.toString() }
    }

    override fun setAccessibilityComponent(component: String?, enabled: Boolean): Boolean {
        val target = component?.trim().orEmpty()
        if (!COMPONENT_REGEX.matches(target)) return false
        return runCatching {
            val current = runShell("settings get secure enabled_accessibility_services").trim()
            val cleaned = if (current == "null" || current.isBlank()) {
                mutableListOf()
            } else {
                current.split(':')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !sameComponent(it, target) }
                    .toMutableList()
            }
            if (enabled) {
                cleaned.add(target)
            }
            val updated = cleaned.joinToString(":")
            val writeCmd = if (updated.isEmpty()) {
                "settings delete secure enabled_accessibility_services"
            } else {
                "settings put secure enabled_accessibility_services ${shellQuote(updated)}"
            }
            runShell(writeCmd)
            if (enabled) {
                runShell("settings put secure accessibility_enabled 1")
            }
            true
        }.getOrDefault(false)
    }

    override fun watchAndResumeAccessibility(
        component: String?,
        pausedPkg: String?,
        protectedCsv: String?
    ) {
        val target = component?.trim().orEmpty()
        if (!COMPONENT_REGEX.matches(target)) return

        cancelWatch()

        val protectedSet = protectedCsv.orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { ProtectedApps.isValidPackageName(it) }
            .toMutableSet()
        if (!pausedPkg.isNullOrBlank() && ProtectedApps.isValidPackageName(pausedPkg)) {
            protectedSet.add(pausedPkg.trim())
        }

        // Disable our AccessibilityService cleanly right away so banking apps see it OFF.
        setAccessibilityComponent(target, false)

        watching.set(true)
        val thread = Thread {
            val startedAt = System.currentTimeMillis()
            var nonProtectedStreak = 0
            try {
                // Brief initial delay so the protected app finishes opening.
                Thread.sleep(INITIAL_WATCH_DELAY_MS)
                while (watching.get() && System.currentTimeMillis() - startedAt < MAX_WATCH_DURATION_MS) {
                    val dump = runShell(
                        "dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity|ResumedActivity' | head -n 5"
                    )
                    val fg = ProtectedApps.extractForegroundPackage(dump)
                        ?: run {
                            val winDump = runShell("dumpsys window windows | grep mCurrentFocus | head -n 3")
                            ProtectedApps.extractForegroundPackage(winDump)
                        }

                    when {
                        fg == null || fg in ProtectedApps.TRANSIENT_SYSTEM_PACKAGES -> Unit
                        fg in protectedSet -> nonProtectedStreak = 0
                        else -> {
                            nonProtectedStreak++
                            if (nonProtectedStreak >= EXIT_CONFIRM_TICKS) {
                                setAccessibilityComponent(target, true)
                                break
                            }
                        }
                    }
                    Thread.sleep(WATCH_POLL_MS)
                }
            } catch (_: InterruptedException) {
                // Cancelled cleanly.
            } finally {
                watching.set(false)
            }
        }.apply {
            name = "TranslucentWatchThread"
            isDaemon = true
        }
        watchThread = thread
        thread.start()
    }

    override fun cancelWatch() {
        watching.set(false)
        watchThread?.interrupt()
        watchThread = null
    }

    private fun runShell(command: String): String {
        return runCatching {
            val process = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            val out = StringBuilder()
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    if (out.length < MAX_OUTPUT_CHARS) {
                        out.append(line).append('\n')
                    }
                }
            }
            process.waitFor(SHELL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            if (process.isAlive) process.destroyForcibly()
            out.toString()
        }.getOrDefault("")
    }

    private fun sameComponent(a: String, b: String): Boolean {
        if (a == b) return true
        // Normalize shorthand pkg/.Class vs pkg/pkg.Class
        val na = normalizeComponent(a)
        val nb = normalizeComponent(b)
        return na == nb
    }

    private fun normalizeComponent(raw: String): String {
        val parts = raw.split('/')
        if (parts.size != 2) return raw
        val pkg = parts[0]
        val cls = parts[1]
        val fullCls = if (cls.startsWith(".")) "$pkg$cls" else cls
        return "$pkg/$fullCls"
    }

    private fun shellQuote(value: String): String =
        "'" + value.replace("'", "'\"'\"'") + "'"

    companion object {
        private const val SHELL_TIMEOUT_SECONDS = 8L
        private const val MAX_OUTPUT_CHARS = 8192
        private const val INITIAL_WATCH_DELAY_MS = 1800L
        private const val WATCH_POLL_MS = 1500L
        private const val EXIT_CONFIRM_TICKS = 2
        private const val MAX_WATCH_DURATION_MS = 20L * 60L * 1000L

        private val PROP_REGEX = Regex("^[a-zA-Z0-9._-]+$")
        private val COMPONENT_REGEX = Regex("^[A-Za-z][A-Za-z0-9_.]*/[A-Za-z0-9_.$]+$")
    }
}
