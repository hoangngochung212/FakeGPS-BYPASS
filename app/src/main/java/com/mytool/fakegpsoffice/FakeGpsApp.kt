package com.mytool.fakegpsoffice

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import org.osmdroid.config.Configuration

class FakeGpsApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // osmdroid requires a non-default User-Agent to fetch OSM tiles reliably.
        Configuration.getInstance().apply {
            load(this@FakeGpsApp, getSharedPreferences("osmdroid", MODE_PRIVATE))
            userAgentValue = "$packageName/1.0"
        }
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "fake_gps_service_channel"
    }
}
