package com.example.speedo

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Keeps GPS running while the screen is locked or the app is in the background.
 * It is a foreground service of type location, so Android allows it without the
 * background-location permission. It stops when the app is closed, or when the
 * user swipes the app away from recents. Only the speed numbers are kept.
 */
class SpeedService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Speedometer is measuring speed")
            .setContentText("GPS stays on until you close the app.")
            .setOngoing(true)
            .setSilent(true)
            .build()
        startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        (application as SpeedoApplication).tracker.start()
        return START_NOT_STICKY
    }

    /** The app was swiped away from recents: nothing is showing, so stop measuring. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        stopSelf()
    }

    override fun onDestroy() {
        (application as SpeedoApplication).tracker.stop()
        super.onDestroy()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Speed measurement", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    companion object {
        private const val CHANNEL_ID = "speed_measurement"
        private const val NOTIFICATION_ID = 1

        /** Starts the location service. Call only while the app is visible. */
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, SpeedService::class.java))
        }

        /** Stops GPS and the service. */
        fun stop(context: Context) {
            (context.applicationContext as SpeedoApplication).tracker.stop()
            context.stopService(Intent(context, SpeedService::class.java))
        }
    }
}
