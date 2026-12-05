package com.example.speedo.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.speedo.SpeedoViewModel

private val LOCATION_PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

private data class NavTab(val label: String, val icon: ImageVector)

private val NAV_TABS = listOf(
    NavTab("Speed", Icons.Filled.Speed),
    NavTab("Trip", Icons.Filled.LocationOn),
    NavTab("Settings", Icons.Filled.Settings),
)

/** Root screen: permission, GPS lifecycle, keep-screen-on, back handling, and navigation. */
@Composable
internal fun SpeedoApp(onClose: () -> Unit, vm: SpeedoViewModel = viewModel()) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val lifecycleOwner = LocalLifecycleOwner.current

    var granted by remember { mutableStateOf(hasLocationPermission(context)) }
    var permanentlyDenied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        granted = result.values.any { it }
        // After "Don't ask again", Android stops showing the prompt. Send the user to settings instead.
        if (!granted) {
            permanentlyDenied = activity?.shouldShowRequestPermissionRationale(
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == false
        }
    }

    val unit by vm.unit.collectAsStateWithLifecycle()
    val keepOn by vm.keepOn.collectAsStateWithLifecycle()
    val intervalMs by vm.intervalMs.collectAsStateWithLifecycle()
    val speedMps by vm.tracker.speedMps.collectAsStateWithLifecycle()
    val avg5sMps by vm.tracker.avg5sMps.collectAsStateWithLifecycle()
    val lastReadingMs by vm.tracker.lastReadingMs.collectAsStateWithLifecycle()
    val trip by vm.tracker.trip.collectAsStateWithLifecycle()
    val gpsEnabled by vm.tracker.gpsEnabled.collectAsStateWithLifecycle()
    val lastReading by vm.tracker.lastReading.collectAsStateWithLifecycle()
    val readingCount by vm.tracker.readingCount.collectAsStateWithLifecycle()
    // Rebuilt whenever a reading arrives, so the on-screen log stays current.
    val appVersion = remember { appVersionName(context) }
    val diagnosticsText = remember(readingCount) {
        diagnosticsReport(vm.tracker.diagnostics.dump(), appVersion)
    }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // Shown when the app opens and location is switched off.
    var showGpsPrompt by remember { mutableStateOf(false) }

    if (showGpsPrompt) {
        AlertDialog(
            onDismissRequest = { showGpsPrompt = false },
            title = { Text("Turn on GPS?") },
            text = { Text("Speedometer needs GPS to measure speed. Turn on location to see your speed.") },
            confirmButton = {
                TextButton(onClick = {
                    showGpsPrompt = false
                    openLocationSettings(context)
                }) { Text("Open location settings") }
            },
            dismissButton = {
                TextButton(onClick = { showGpsPrompt = false }) { Text("Not now") }
            },
        )
    }

    // Ask once on first launch.
    LaunchedEffect(Unit) {
        if (!granted) permissionLauncher.launch(LOCATION_PERMISSIONS)
    }

    // GPS starts when the app is shown. It keeps running when the screen locks or the app is
    // hidden (through the location service); it stops only when the app is closed.
    DisposableEffect(granted, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (granted) {
                    vm.tracker.logEvent("app shown")
                    vm.startGps()
                    showGpsPrompt = !vm.tracker.gpsEnabled.value
                }
                Lifecycle.Event.ON_STOP -> vm.tracker.logEvent("app hidden")
                Lifecycle.Event.ON_RESUME -> granted = hasLocationPermission(context)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (granted && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            vm.startGps()
            showGpsPrompt = !vm.tracker.gpsEnabled.value
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(keepOn, activity) {
        val window = activity?.window
        if (keepOn) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Back: go to the Speed tab first, then close the app.
    BackHandler {
        if (tab != 0) tab = 0 else onClose()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // Insets are handled by the top bar and the navigation bar themselves.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { TopBar(gpsFix = speedMps != null, onClose = onClose) },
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
                    permanentlyDenied = permanentlyDenied,
                    gpsEnabled = gpsEnabled,
                    avg5sMps = avg5sMps,
                    lastReadingMs = lastReadingMs,
                    onRequestPermission = { permissionLauncher.launch(LOCATION_PERMISSIONS) },
                    onOpenAppSettings = { openAppSettings(context) },
                    onOpenLocationSettings = { openLocationSettings(context) },
                    onCopyDiagnostics = {
                        copyToClipboard(context, diagnosticsText)
                        Toast.makeText(context, "Diagnostics copied", Toast.LENGTH_SHORT).show()
                    },
                )
                1 -> TripScreen(
                    trip = trip,
                    speedMps = speedMps,
                    unit = unit,
                    onReset = vm::resetTrip,
                )
                2 -> SettingsScreen(
                    unit = unit,
                    onUnitChange = vm::setUnit,
                    keepOn = keepOn,
                    onKeepOnChange = vm::setKeepOn,
                    intervalMs = intervalMs,
                    onIntervalChange = vm::setIntervalMs,
                    lastReading = lastReading,
                    readingCount = readingCount,
                    diagnosticsText = diagnosticsText,
                    onStopGps = vm::stopGps,
                    appVersion = appVersion,
                    onCopyDiagnostics = {
                        copyToClipboard(context, diagnosticsText)
                        Toast.makeText(context, "Diagnostics copied", Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
    }
}

private fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

/** Walks up ContextWrapper layers to the hosting Activity; null if there is none. */
private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
