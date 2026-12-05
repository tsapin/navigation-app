package com.example.speedo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.speedo.GpsReading
import com.example.speedo.SpeedUnit

/** GPS reporting rate choices, in milliseconds. Default is 1 s. */
private val GPS_INTERVAL_OPTIONS = listOf(
    500L to "0.5 s",
    1000L to "1 s",
    2000L to "2 s",
    5000L to "5 s",
)

@Composable
internal fun SettingsScreen(
    unit: SpeedUnit,
    onUnitChange: (SpeedUnit) -> Unit,
    keepOn: Boolean,
    onKeepOnChange: (Boolean) -> Unit,
    intervalMs: Long,
    onIntervalChange: (Long) -> Unit,
    lastReading: GpsReading? = null,
    readingCount: Int = 0,
    diagnosticsText: String = "",
    onCopyDiagnostics: () -> Unit = {},
    onStopGps: () -> Unit = {},
    appVersion: String = "",
) {
    var showLog by rememberSaveable { mutableStateOf(false) }

    Column(
        // Scrolls so the lower sections (Stop GPS, diagnostics) stay reachable on small screens.
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "Units",
            style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SpeedUnit.entries.forEach { u ->
                FilterChip(
                    selected = unit == u,
                    onClick = { onUnitChange(u) },
                    label = { Text(u.label, style = TextStyle(fontSize = 18.sp)) },
                    modifier = Modifier.height(56.dp),
                )
            }
        }
        HorizontalDivider()
        Text(
            "GPS update rate",
            style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            "How often a new position is read. Default is 1 s. Faster uses more battery.",
            style = TextStyle(fontSize = 14.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GPS_INTERVAL_OPTIONS.forEach { (ms, label) ->
                FilterChip(
                    selected = intervalMs == ms,
                    onClick = { onIntervalChange(ms) },
                    label = { Text(label, style = TextStyle(fontSize = 16.sp)) },
                    modifier = Modifier.height(56.dp),
                )
            }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Keep screen on",
                    style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    "Stops the screen from turning off while the app is open",
                    style = TextStyle(fontSize = 14.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = keepOn, onCheckedChange = onKeepOnChange)
        }
        HorizontalDivider()
        Text(
            "Location",
            style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            "GPS keeps running after the app is closed, so speed is ready when you open it again.",
            style = TextStyle(fontSize = 14.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onStopGps) { Text("Stop GPS") }
        HorizontalDivider()
        Text(
            "Diagnostics",
            style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            "Version: $appVersion",
            style = TextStyle(fontSize = 14.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Readings received: $readingCount",
            style = TextStyle(fontSize = 14.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Last reading: ${formatReading(lastReading)}",
            style = TextStyle(fontSize = 14.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Copy the log, or show it here, if something looks wrong. The log has no positions.",
            style = TextStyle(fontSize = 14.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onCopyDiagnostics) { Text("Copy diagnostics") }
            OutlinedButton(onClick = { showLog = !showLog }) {
                Text(if (showLog) "Hide log" else "Show log")
            }
        }
        if (showLog) {
            SelectionContainer {
                Text(
                    diagnosticsText,
                    style = TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .verticalScroll(rememberScrollState()),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            "GPS speed is approximate and is not a certified speedometer.",
            style = TextStyle(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
