package com.mytool.fakegpsoffice.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mytool.fakegpsoffice.data.Preferences
import com.mytool.fakegpsoffice.service.FakeGpsService

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return

        val prefs = Preferences(context)
        if (!prefs.isMockRunning) return

        val lat = prefs.activeLatitude ?: return
        val lng = prefs.activeLongitude ?: return

        // Android 14/15 or HyperOS may reject background location FGS starts if restrictions apply.
        runCatching {
            FakeGpsService.start(context, prefs.activeName, lat, lng)
        }
    }
}
