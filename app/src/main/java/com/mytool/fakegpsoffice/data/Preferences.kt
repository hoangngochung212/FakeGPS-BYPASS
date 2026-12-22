package com.mytool.fakegpsoffice.data

import android.content.Context

class Preferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var accuracyMeters: Float
        get() = prefs.getFloat(KEY_ACCURACY, 5f)
        set(value) = prefs.edit().putFloat(KEY_ACCURACY, value.coerceAtLeast(1f)).apply()

    var altitudeMeters: Double
        get() = java.lang.Double.longBitsToDouble(
            prefs.getLong(KEY_ALTITUDE, java.lang.Double.doubleToRawLongBits(10.0))
        )
        set(value) = prefs.edit()
            .putLong(KEY_ALTITUDE, java.lang.Double.doubleToRawLongBits(value))
            .apply()

    var intervalSeconds: Int
        get() = prefs.getInt(KEY_INTERVAL, 2)
        set(value) = prefs.edit().putInt(KEY_INTERVAL, value.coerceIn(1, 60)).apply()

    var jitterEnabled: Boolean
        get() = prefs.getBoolean(KEY_JITTER, true)
        set(value) = prefs.edit().putBoolean(KEY_JITTER, value).apply()

    var isMockRunning: Boolean
        get() = prefs.getBoolean(KEY_MOCK_RUNNING, false)
        set(value) = prefs.edit().putBoolean(KEY_MOCK_RUNNING, value).apply()

    var selectedPointId: String?
        get() = prefs.getString(KEY_SELECTED_ID, null)
        set(value) = prefs.edit().putString(KEY_SELECTED_ID, value).apply()

    var activeLatitude: Double?
        get() = if (prefs.contains(KEY_ACTIVE_LAT)) {
            java.lang.Double.longBitsToDouble(prefs.getLong(KEY_ACTIVE_LAT, 0L))
        } else null
        set(value) {
            prefs.edit().apply {
                if (value == null) remove(KEY_ACTIVE_LAT)
                else putLong(KEY_ACTIVE_LAT, java.lang.Double.doubleToRawLongBits(value))
            }.apply()
        }

    var activeLongitude: Double?
        get() = if (prefs.contains(KEY_ACTIVE_LNG)) {
            java.lang.Double.longBitsToDouble(prefs.getLong(KEY_ACTIVE_LNG, 0L))
        } else null
        set(value) {
            prefs.edit().apply {
                if (value == null) remove(KEY_ACTIVE_LNG)
                else putLong(KEY_ACTIVE_LNG, java.lang.Double.doubleToRawLongBits(value))
            }.apply()
        }

    var activeName: String?
        get() = prefs.getString(KEY_ACTIVE_NAME, null)
        set(value) = prefs.edit().putString(KEY_ACTIVE_NAME, value).apply()

    fun saveActiveLocation(name: String?, lat: Double, lng: Double) {
        prefs.edit()
            .putString(KEY_ACTIVE_NAME, name)
            .putLong(KEY_ACTIVE_LAT, java.lang.Double.doubleToRawLongBits(lat))
            .putLong(KEY_ACTIVE_LNG, java.lang.Double.doubleToRawLongBits(lng))
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "fakegps_prefs"
        private const val KEY_ACCURACY = "accuracy_m"
        private const val KEY_ALTITUDE = "altitude_m"
        private const val KEY_INTERVAL = "interval_s"
        private const val KEY_JITTER = "jitter_enabled"
        private const val KEY_MOCK_RUNNING = "mock_running"
        private const val KEY_SELECTED_ID = "selected_point_id"
        private const val KEY_ACTIVE_LAT = "active_lat"
        private const val KEY_ACTIVE_LNG = "active_lng"
        private const val KEY_ACTIVE_NAME = "active_name"
    }
}
