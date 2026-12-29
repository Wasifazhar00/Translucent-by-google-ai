package com.example

data class ProtectedAppPreset(
    val pkg: String,
    val label: String
)

/**
 * Built-in banking/wallet presets and helpers so users get automatic pause/resume protection
 * with ZERO broad app-scanning (<queries> / QUERY_ALL_PACKAGES) permissions.
 */
object ProtectedApps {
    val PRESETS: List<ProtectedAppPreset> = listOf(
        ProtectedAppPreset("invo8.meezan.mb", "Meezan Bank"),
        ProtectedAppPreset("pk.com.telenor.phoenix", "EasyPaisa"),
        ProtectedAppPreset("com.techlogix.mobilinkcustomer", "JazzCash"),
        ProtectedAppPreset("com.sadapay.app", "SadaPay"),
        ProtectedAppPreset("com.nayapay.app", "NayaPay"),
        ProtectedAppPreset("com.hbl.android.hblmobilebanking", "HBL Mobile"),
        ProtectedAppPreset("app.com.brd", "UBL Digital"),
        ProtectedAppPreset("com.base.bankalfalah", "Alfa (Alfalah)"),
        ProtectedAppPreset("com.mcb.mcblive", "MCB Live"),
        ProtectedAppPreset("com.abl.allieddirect", "myABL"),
        ProtectedAppPreset("com.bop.digibop", "digiBOP")
    )

    val DEFAULT_PACKAGES: Set<String> = PRESETS.map { it.pkg }.toSet()

    val TRANSIENT_SYSTEM_PACKAGES: Set<String> = setOf(
        "android",
        "com.android.systemui",
        "com.google.android.gms",
        "com.android.permissioncontroller",
        "com.oplus.securitypermission",
        "com.coloros.securitypermission",
        "com.oplus.safecenter",
        "com.coloros.safecenter"
    )

    fun labelFor(pkg: String): String =
        PRESETS.firstOrNull { it.pkg == pkg }?.label ?: pkg.substringAfterLast('.')

    fun isValidPackageName(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.length < 3 || trimmed.length > 150) return false
        return PACKAGE_REGEX.matches(trimmed)
    }

    /**
     * Parses a foreground package name from `dumpsys activity activities` or `dumpsys window`
     * lines such as:
     *   `topResumedActivity=ActivityRecord{... u0 invo8.meezan.mb/.MainActivity t12}`
     *   `mCurrentFocus=Window{... u0 com.android.launcher/.Launcher}`
     */
    fun extractForegroundPackage(dumpsysOutput: String): String? {
        for (line in dumpsysOutput.lineSequence()) {
            val match = FOREGROUND_PKG_REGEX.find(line) ?: continue
            val pkg = match.groupValues[1]
            if (isValidPackageName(pkg)) return pkg
        }
        return null
    }

    private val PACKAGE_REGEX = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")
    private val FOREGROUND_PKG_REGEX =
        Regex("(?:topResumedActivity|mResumedActivity|ResumedActivity|mCurrentFocus).*?\\s+([A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+)/")
}
