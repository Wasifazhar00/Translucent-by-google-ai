package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** Which apps the glass should leave completely alone. */
object AppFilter {
    private fun sp(c: Context) = c.getSharedPreferences("shade", Context.MODE_PRIVATE)

    /** Apps over which the glass is never started. */
    fun skipApps(c: Context): Set<String> = sp(c).getStringSet("skip", emptySet()) ?: emptySet()

    fun setSkipApps(c: Context, s: Set<String>) =
        sp(c).edit().putStringSet("skip", HashSet(s)).apply()

    /** true = glass only over the home screen; every other app is never touched. */
    fun homeOnly(c: Context): Boolean = sp(c).getBoolean("homeOnly", false)

    fun setHomeOnly(c: Context, v: Boolean) = sp(c).edit().putBoolean("homeOnly", v).apply()

    /** Resolve the device's current default launcher package name, or null if unresolved. */
    fun resolveDefaultLauncher(c: Context): String? {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolveInfo = c.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        val pkg = resolveInfo?.activityInfo?.packageName
        return if (pkg.isNullOrBlank() || pkg == "android") null else pkg
    }

    /**
     * Returns a short reason string if the glass should NOT appear over [foregroundPkg],
     * or null when the glass is allowed.
     */
    fun suppressionReason(c: Context, foregroundPkg: String?, launcherPkg: String?): String? {
        if (foregroundPkg.isNullOrBlank()) return null
        if (foregroundPkg in skipApps(c)) {
            return "excluded app ($foregroundPkg)"
        }
        if (homeOnly(c) && launcherPkg != null && foregroundPkg != launcherPkg) {
            return "home-only ($foregroundPkg)"
        }
        return null
    }
}
