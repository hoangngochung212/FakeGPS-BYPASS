package com.mytool.fakegpsoffice.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mytool.fakegpsoffice.FakeGpsApp
import com.mytool.fakegpsoffice.R
import com.mytool.fakegpsoffice.data.Preferences
import com.mytool.fakegpsoffice.mock.LocationMockController
import com.mytool.fakegpsoffice.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FakeGpsService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var mockJob: Job? = null
    private lateinit var prefs: Preferences
    private lateinit var controller: LocationMockController

    override fun onCreate() {
        super.onCreate()
        prefs = Preferences(this)
        controller = LocationMockController(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopMockingAndSelf()
            return START_NOT_STICKY
        }

        val lat = intent?.getDoubleExtra(EXTRA_LAT, Double.NaN)
            ?.takeIf { !it.isNaN() } ?: prefs.activeLatitude
        val lng = intent?.getDoubleExtra(EXTRA_LNG, Double.NaN)
            ?.takeIf { !it.isNaN() } ?: prefs.activeLongitude
        val name = intent?.getStringExtra(EXTRA_NAME) ?: prefs.activeName

        if (lat == null || lng == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        prefs.saveActiveLocation(name, lat, lng)
        startInForeground(buildNotification(name, lat, lng))

        try {
            controller.enable()
        } catch (_: Exception) {
            prefs.isMockRunning = false
            notifyStateChanged(error = getString(R.string.error_mock_not_allowed))
            stopSelf()
            return START_NOT_STICKY
        }

        prefs.isMockRunning = true
        notifyStateChanged()
        startMockLoop(lat, lng)

        // Restart automatically if killed by the OS.
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Intentionally do not stop when user swipes the app away from recents.
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        mockJob?.cancel()
        controller.disable()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startMockLoop(lat: Double, lng: Double) {
        mockJob?.cancel()
        mockJob = scope.launch {
            while (isActive) {
                try {
                    controller.pushLocation(
                        latitude = lat,
                        longitude = lng,
                        altitude = prefs.altitudeMeters,
                        accuracy = prefs.accuracyMeters,
                        jitterEnabled = prefs.jitterEnabled
                    )
                } catch (_: SecurityException) {
                    prefs.isMockRunning = false
                    notifyStateChanged(error = getString(R.string.error_mock_not_allowed))
                    stopSelf()
                    return@launch
                } catch (_: Exception) {
                    // Ignore transient provider errors and retry on next tick.
                }
                delay(prefs.intervalSeconds * 1000L)
            }
        }
    }

    private fun stopMockingAndSelf() {
        prefs.isMockRunning = false
        mockJob?.cancel()
        controller.disable()
        notifyStateChanged()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startInForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(name: String?, lat: Double, lng: Double): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FakeGpsService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val label = name?.takeIf { it.isNotBlank() } ?: getString(R.string.unnamed_point)
        val coords = String.format("%.6f, %.6f", lat, lng)

        return NotificationCompat.Builder(this, FakeGpsApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_location_pin)
            .setContentTitle(getString(R.string.notification_title, label))
            .setContentText(coords)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(R.drawable.ic_stop, getString(R.string.action_stop), stopIntent)
            .build()
    }

    private fun notifyStateChanged(error: String? = null) {
        sendBroadcast(Intent(ACTION_STATE_CHANGED).apply {
            setPackage(packageName)
            putExtra(EXTRA_RUNNING, prefs.isMockRunning)
            if (error != null) putExtra(EXTRA_ERROR, error)
        })
    }

    companion object {
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.mytool.fakegpsoffice.action.START"
        const val ACTION_STOP = "com.mytool.fakegpsoffice.action.STOP"
        const val ACTION_STATE_CHANGED = "com.mytool.fakegpsoffice.action.STATE_CHANGED"

        const val EXTRA_LAT = "extra_lat"
        const val EXTRA_LNG = "extra_lng"
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_RUNNING = "extra_running"
        const val EXTRA_ERROR = "extra_error"

        fun start(context: Context, name: String?, lat: Double, lng: Double) {
            val intent = Intent(context, FakeGpsService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_NAME, name)
                putExtra(EXTRA_LAT, lat)
                putExtra(EXTRA_LNG, lng)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FakeGpsService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
