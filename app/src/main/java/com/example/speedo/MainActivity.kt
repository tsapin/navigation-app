package com.example.speedo

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SpeedoColors = darkColorScheme(
    background = Color.Black,
    surface = Color(0xFF111111),
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFFB0B0B0),
    primary = Color(0xFF4FC3F7),
    onPrimary = Color.Black,
    secondaryContainer = Color(0xFF1E3A44),
    onSecondaryContainer = Color.White,
)

private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
)

/** GPS reporting rate choices, in milliseconds. The default is 1 s. */
private val GPS_INTERVAL_OPTIONS = listOf(
    500L to "0.5 s",
    1000L to "1 s",
    2000L to "2 s",
    5000L to "5 s",
)

class MainActivity : ComponentActivity() {
    private lateinit var tracker: SpeedTracker
    private lateinit var prefs: AppPrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        prefs = AppPrefs(applicationContext)
        tracker = SpeedTracker(applicationContext, prefs.gpsIntervalMs())
        setContent {
            MaterialTheme(colorScheme = SpeedoColors) {
                SpeedoApp(
                    tracker = tracker,
                    prefs = prefs,
                    onClose = { finishAndRemoveTask() },
                )
            }
        }
    }
}

private data class NavTab(val label: String, val icon: ImageVector)

private val NAV_TABS = listOf(
    NavTab("Speed", Icons.Filled.Speed),
    NavTab("Trip", Icons.Filled.LocationOn),
    NavTab("Settings", Icons.Filled.Settings),
)

/** Walks up ContextWrapper layers to the hosting Activity; null if there is none. */
private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

private fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

@Composable
fun SpeedoApp(tracker: SpeedTracker, prefs: AppPrefs, onClose: () -> Unit) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val lifecycleOwner = LocalLifecycleOwner.current

    var granted by remember { mutableStateOf(hasLocationPermission(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result -> granted = result.values.any { it } }

    var unit by remember { mutableStateOf(prefs.unit()) }
    var keepOn by remember { mutableStateOf(prefs.keepScreenOn()) }
    var intervalMs by remember { mutableStateOf(prefs.gpsIntervalMs()) }
    var tab by remember { mutableIntStateOf(0) }

    val speedMps by tracker.speedMps.collectAsState()
    val trip by tracker.trip.collectAsState()

    // Ask once on first launch.
    LaunchedEffect(Unit) {
        if (!granted) permissionLauncher.launch(LOCATION_PERMISSIONS)
    }

    // Start GPS only while the app is visible; stop it when hidden or closed.
    DisposableEffect(granted, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (granted) tracker.start()
                Lifecycle.Event.ON_STOP -> tracker.stop()
                Lifecycle.Event.ON_RESUME -> granted = hasLocationPermission(context)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (granted && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            tracker.start()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            tracker.stop()
        }
    }

    DisposableEffect(keepOn, activity) {
        val window = activity?.window
        if (keepOn) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Back: go to Speed tab first, then close the app.
    BackHandler {
        if (tab != 0) tab = 0 else onClose()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // Insets are handled by the top bar and the navigation bar themselves.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopBar(gpsFix = speedMps != null, onClose = onClose)
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NAV_TABS.forEachIndexed { index, navTab ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(navTab.icon, contentDescription = navTab.label) },
                        label = { Text(navTab.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                0 -> SpeedScreen(
                    speedMps = speedMps,
                    unit = unit,
                    granted = granted,
                    onRequestPermission = { permissionLauncher.launch(LOCATION_PERMISSIONS) },
                )
                1 -> TripScreen(
                    trip = trip,
                    speedMps = speedMps,
                    unit = unit,
                    onReset = { tracker.resetTrip() },
                )
                2 -> SettingsScreen(
                    unit = unit,
                    onUnitChange = {
                        unit = it
                        prefs.setUnit(it)
                    },
                    keepOn = keepOn,
                    onKeepOnChange = {
                        keepOn = it
                        prefs.setKeepScreenOn(it)
                    },
                    intervalMs = intervalMs,
                    onIntervalChange = {
                        intervalMs = it
                        prefs.setGpsIntervalMs(it)
                        tracker.setIntervalMs(it)
                    },
                )
            }
        }
    }
}

@Composable
private fun TopBar(gpsFix: Boolean, onClose: () -> Unit) {
    val time by produceState(LocalTime.now()) {
        while (true) {
            value = LocalTime.now()
            delay(1000L)
        }
    }
    val timeText = time.format(DateTimeFormatter.ofPattern("HH:mm"))

    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = timeText,
            style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = if (gpsFix) "GPS" else "No GPS",
            style = TextStyle(fontSize = 14.sp),
            color = if (gpsFix) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        // Large, easy-to-hit close button (48 dp min touch target).
        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Close app",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(36.dp),
            )
        }
    }
}

@Composable
private fun SpeedScreen(
    speedMps: Double?,
    unit: SpeedUnit,
    granted: Boolean,
    onRequestPermission: () -> Unit,
) {
    val context = LocalContext.current
    BoxWithConstraints(
        Modifier.fillMaxSize().padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val speedText = speedMps?.let { String.format(Locale.US, "%.2f", unit.convert(it)) } ?: "--"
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
                Button(onClick = onRequestPermission) { Text("Allow location") }
                TextButton(onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        )
                    )
                }) { Text("Open app settings") }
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
                Spacer(Modifier.height(12.dp))
                if (speedMps == null) {
                    Text(
                        "Waiting for GPS",
                        style = TextStyle(fontSize = 16.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Trip tab: only numbers. Speed now, and distance and time since the app was started. */
@Composable
private fun TripScreen(trip: Trip, speedMps: Double?, unit: SpeedUnit, onReset: () -> Unit) {
    var showConfirm by remember { mutableStateOf(false) }
    // Ticks once a second so the elapsed time keeps moving.
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val elapsedMs = (now - trip.startMs).coerceAtLeast(0L)
    val speedText = speedMps?.let { String.format(Locale.US, "%.2f", unit.convert(it)) } ?: "--"

    Column(
        Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BigStat(
            label = "Distance since start",
            value = String.format(Locale.US, "%.2f", distanceIn(trip.distanceM, unit)),
            unitLabel = distanceUnitLabel(unit),
            modifier = Modifier.weight(1f),
        )
        BigStat(
            label = "Speed",
            value = speedText,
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

@Composable
private fun SettingsScreen(
    unit: SpeedUnit,
    onUnitChange: (SpeedUnit) -> Unit,
    keepOn: Boolean,
    onKeepOnChange: (Boolean) -> Unit,
    intervalMs: Long,
    onIntervalChange: (Long) -> Unit,
) {
    Column(
        Modifier.fillMaxSize().padding(20.dp),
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
        Spacer(Modifier.weight(1f))
        Text(
            "GPS speed is approximate and is not a certified speedometer.",
            style = TextStyle(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Distance in the unit the user picked: km, mi, or nautical miles for knots. */
private fun distanceIn(meters: Double, unit: SpeedUnit): Double = when (unit) {
    SpeedUnit.KMH -> meters / 1000.0
    SpeedUnit.MPH -> meters / 1609.344
    SpeedUnit.KNOTS -> meters / 1852.0
}

private fun distanceUnitLabel(unit: SpeedUnit): String = when (unit) {
    SpeedUnit.KMH -> "km"
    SpeedUnit.MPH -> "mi"
    SpeedUnit.KNOTS -> "nmi"
}

private fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
}
