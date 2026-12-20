package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

data class DetectedBank(
    val pkg: String,
    val label: String
)

/**
 * Automatically identifies installed banking and wallet apps on-device
 * so the detector can turn itself off via disableSelf() with no manual setup.
 */
object BankDetector {
    private val KEYWORDS = listOf(
        "bank", "wallet", "paisa", "easypaisa", "jazzcash", "jazz cash", "sadapay", "nayapay",
        "raast", "meezan", "hbl", "ubl", "alfalah", "allied", "faysal", "nbp", "mcb", "bop",
        "askari", "habib", "soneri", "silkbank", "jsbank", "mashreq", "scb", "konnect", "zindigi",
        "paypak", "upaisa", "remit", "finance", "money", "credit", "payment"
    )

    fun looksFinancial(pkg: String, label: String): Boolean {
        val text = "$pkg $label".lowercase()
        return KEYWORDS.any { text.contains(it) }
    }

    fun scan(context: Context): List<DetectedBank> {
        val pm: PackageManager = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return runCatching {
            pm.queryIntentActivities(intent, 0)
                .map { info ->
                    val pkg = info.activityInfo.packageName
                    val label = info.loadLabel(pm).toString()
                    DetectedBank(pkg = pkg, label = label)
                }
                .filter { it.pkg != context.packageName && looksFinancial(it.pkg, it.label) }
                .distinctBy { it.pkg }
                .sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }
}
