package com.example.speedo.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * Opens the system share sheet with the diagnostics log. The user picks where it goes
 * (or cancels). The app itself sends nothing and needs no extra permission.
 */
internal fun shareDiagnostics(context: Context, log: String) {
    val version = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    } catch (_: PackageManager.NameNotFoundException) {
        "unknown"
    }
    val header = buildString {
        appendLine("Speedometer diagnostics")
        appendLine("App version: $version")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
        appendLine("No positions are included.")
        appendLine("----")
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Speedometer diagnostics")
        putExtra(Intent.EXTRA_TEXT, header + log.ifBlank { "(no readings yet)" })
    }
    context.startActivity(Intent.createChooser(send, "Share diagnostics"))
}
