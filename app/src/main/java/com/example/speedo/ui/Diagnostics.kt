package com.example.speedo.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** The text the user copies: a short header (app version, phone model) and the log. */
internal fun diagnosticsReport(log: String, appVersion: String): String = buildString {
    appendLine("Speedometer diagnostics")
    appendLine("App version: $appVersion")
    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
    appendLine("No positions are included.")
    appendLine("----")
    append(log.ifBlank { "(no readings yet)" })
}

internal fun appVersionName(context: Context): String = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
} catch (_: PackageManager.NameNotFoundException) {
    "unknown"
}

/** Puts [text] on the clipboard. The user pastes it wherever they want. */
internal fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard.setPrimaryClip(ClipData.newPlainText("Speedometer diagnostics", text))
}
