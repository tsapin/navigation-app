package com.example.speedo.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.speedo.SpeedUnit

/** Big speed number that fits the screen width, with the unit below it. */
@Composable
internal fun SpeedScreen(
    speedMps: Double?,
    unit: SpeedUnit,
    granted: Boolean,
    permanentlyDenied: Boolean = false,
    gpsEnabled: Boolean = true,
    avg5sMps: Double? = null,
    lastReadingMs: Long? = null,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit = {},
    onCopyDiagnostics: () -> Unit = {},
) {
    BoxWithConstraints(
        Modifier.fillMaxSize().padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val speedText = formatSpeed(speedMps, unit)
        // Estimate text width in em (digits ~0.6, dot ~0.3) and fit it to the screen width.
        val em = speedText.sumOf { if (it == '.') 0.3 else 0.6 }
        val fontSize = (maxWidth.value * 0.92f / em.toFloat()).sp

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (!granted) {
                Text(
                    "Location permission is needed to measure speed.",
                    style = TextStyle(fontSize = 18.sp, textAlign = TextAlign.Center),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(16.dp))
                if (permanentlyDenied) {
                    Text(
                        "Location was turned off for this app. Turn it on in app settings.",
                        style = TextStyle(fontSize = 16.sp, textAlign = TextAlign.Center),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onOpenAppSettings) { Text("Open app settings") }
                } else {
                    Button(onClick = onRequestPermission) { Text("Allow location") }
                    TextButton(onClick = onOpenAppSettings) { Text("Open app settings") }
                }
            } else {
                Text(
                    text = speedText,
                    style = TextStyle(
                        fontSize = fontSize,
                        lineHeight = fontSize,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                )
                Text(
                    unit.label,
                    style = TextStyle(fontSize = 28.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (avg5sMps != null) {
                    Text(
                        "5 s average: ${formatSpeed(avg5sMps, unit)} ${unit.label}",
                        style = TextStyle(fontSize = 18.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (lastReadingMs != null) {
                    Text(
                        "Last reading ${formatClock(lastReadingMs)}",
                        style = TextStyle(fontSize = 16.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(12.dp))
                if (speedMps == null) {
                    Text(
                        "Waiting for GPS",
                        style = TextStyle(fontSize = 16.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!gpsEnabled) {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Location is turned off. Turn it on to see your speed.",
                            style = TextStyle(fontSize = 16.sp, textAlign = TextAlign.Center),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = onOpenLocationSettings) { Text("Open location settings") }
                    }
                }
                Spacer(Modifier.height(24.dp))
                // For reporting a problem: copies the diagnostics log to the clipboard.
                TextButton(onClick = onCopyDiagnostics) { Text("Copy diagnostics") }
            }
        }
    }
}

/** Opens the phone's location settings, where GPS is switched on or off. */
internal fun openLocationSettings(context: Context) {
    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
}

/** Opens this app's page in system settings (the only place to revoke or re-grant location). */
internal fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        )
    )
}
