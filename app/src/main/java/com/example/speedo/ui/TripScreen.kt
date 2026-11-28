package com.example.speedo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.speedo.SpeedUnit
import com.example.speedo.Trip
import kotlinx.coroutines.delay

/** Trip tab: only numbers. Speed now, and distance and time since the app was started. */
@Composable
internal fun TripScreen(trip: Trip, speedMps: Double?, unit: SpeedUnit, onReset: () -> Unit) {
    var showConfirm by remember { mutableStateOf(false) }
    // Ticks once a second so the elapsed time keeps moving.
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val elapsedMs = (now - trip.startMs).coerceAtLeast(0L)

    Column(
        Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BigStat(
            label = "Distance since start",
            value = formatDistance(trip.distanceM, unit),
            unitLabel = distanceUnitLabel(unit),
            modifier = Modifier.weight(1f),
        )
        BigStat(
            label = "Speed",
            value = formatSpeed(speedMps, unit),
            unitLabel = unit.label,
            modifier = Modifier.weight(1f),
        )
        Text(
            "Time ${formatDuration(elapsedMs)}",
            style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Button(
            onClick = { showConfirm = true },
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("Reset trip", style = TextStyle(fontSize = 18.sp)) }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Reset trip?") },
            text = { Text("Distance, top speed and time will start again from zero.") },
            confirmButton = {
                TextButton(onClick = {
                    onReset()
                    showConfirm = false
                }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

/** Large stat: a small label above one big number and its unit. */
@Composable
private fun BigStat(label: String, value: String, unitLabel: String, modifier: Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                label,
                style = TextStyle(fontSize = 16.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    value,
                    style = TextStyle(
                        fontSize = 80.sp,
                        lineHeight = 80.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    unitLabel,
                    style = TextStyle(fontSize = 22.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }
        }
    }
}
