package com.example.speedo

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowService
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** The location service: GPS runs while it is alive, and stops when it is stopped. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SpeedServiceTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val lm = app.getSystemService(LocationManager::class.java)
    private val tracker get() = (app as SpeedoApplication).tracker

    private fun grant() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
    }

    private fun deliver(speedMps: Float) {
        ShadowSystemClock.advanceBy(Duration.ofSeconds(2))
        shadowOf(lm).simulateLocation(
            Location(LocationManager.GPS_PROVIDER).apply {
                latitude = 52.0
                longitude = 13.0
                accuracy = 5f
                speed = speedMps
                time = System.currentTimeMillis()
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            }
        )
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun runningServiceStartsGpsAndCreatesItsNotificationChannel() {
        grant()
        val controller = Robolectric.buildService(SpeedService::class.java).create()
        controller.startCommand(0, 1)
        deliver(6f)
        assertEquals(6.0, tracker.speedMps.value!!, 0.001)

        val channel = app.getSystemService(NotificationManager::class.java)
            .getNotificationChannel("speed_measurement")
        assertNotNull("notification channel is created", channel)
        controller.destroy()
    }

    /** Stopping the service ends GPS, so the locked phone does not keep reading location. */
    @Test
    fun destroyingTheServiceStopsGps() {
        grant()
        val controller = Robolectric.buildService(SpeedService::class.java).create()
        controller.startCommand(0, 1)
        deliver(6f)
        controller.destroy()
        deliver(8f)
        assertNull("no speed after the service stops", tracker.speedMps.value)
    }

    @Test
    fun swipingTheAppAwayKeepsTheServiceAndGps() {
        grant()
        val controller = Robolectric.buildService(SpeedService::class.java).create()
        controller.startCommand(0, 1)
        controller.get().onTaskRemoved(null)
        assertFalse("service does not stop itself", shadowOf(controller.get()).isStoppedBySelf)
        deliver(6f)
        assertEquals("GPS still running after the app is swiped away", 6.0, tracker.speedMps.value!!, 0.001)
        controller.destroy()
    }

    @Test
    fun stopHelperStopsGpsFromAnywhere() {
        grant()
        tracker.start()
        deliver(4f)
        SpeedService.stop(app)
        deliver(5f)
        assertNull(tracker.speedMps.value)
    }

    @Test
    fun startHelperStartsGpsWhenTheAppIsShown() {
        grant()
        SpeedService.start(app)
        tracker.start()
        deliver(3f)
        assertEquals(3.0, tracker.speedMps.value!!, 0.001)
        SpeedService.stop(app)
    }

    @Test
    fun serviceIsNotExportedAndHasTheLocationType() {
        val info = app.packageManager.getServiceInfo(
            android.content.ComponentName(app, SpeedService::class.java), 0
        )
        assertEquals("service must not be exported", false, info.exported)
        assertEquals(
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            info.foregroundServiceType and android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        )
    }
}
