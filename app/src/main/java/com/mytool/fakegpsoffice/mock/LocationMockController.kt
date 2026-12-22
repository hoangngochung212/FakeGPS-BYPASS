package com.mytool.fakegpsoffice.mock

import android.app.AppOpsManager
import android.content.Context
import android.location.Criteria
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build
import android.os.Process
import android.os.SystemClock
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class LocationMockController(private val context: Context) {

    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER
    )

    private val activeProviders = mutableSetOf<String>()

    /**
     * Registers test providers. Throws SecurityException if this app is not
     * selected as the mock location app in Developer options.
     */
    fun enable() {
        for (provider in providers) {
            try {
                registerProvider(provider)
                locationManager.setTestProviderEnabled(provider, true)
                activeProviders.add(provider)
            } catch (e: SecurityException) {
                disable()
                throw e
            } catch (_: IllegalArgumentException) {
                // Provider may not exist on this device; continue with remaining providers.
            }
        }
        if (activeProviders.isEmpty()) {
            throw IllegalStateException("No mock location providers could be registered")
        }
    }

    fun pushLocation(
        latitude: Double,
        longitude: Double,
        altitude: Double,
        accuracy: Float,
        jitterEnabled: Boolean
    ) {
        val (lat, lng) = if (jitterEnabled) {
            applyJitter(latitude, longitude, MAX_JITTER_METERS)
        } else {
            latitude to longitude
        }
        val nowMs = System.currentTimeMillis()
        val elapsedNanos = SystemClock.elapsedRealtimeNanos()

        for (provider in activeProviders) {
            val location = Location(provider).apply {
                this.latitude = lat
                this.longitude = lng
                this.altitude = altitude
                this.accuracy = accuracy
                this.time = nowMs
                this.elapsedRealtimeNanos = elapsedNanos
                this.speed = 0f
                this.bearing = 0f
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    verticalAccuracyMeters = 1f
                    speedAccuracyMetersPerSecond = 0.1f
                    bearingAccuracyDegrees = 1f
                }
            }
            locationManager.setTestProviderLocation(provider, location)
        }
    }

    fun disable() {
        for (provider in providers) {
            runCatching { locationManager.setTestProviderEnabled(provider, false) }
            runCatching { locationManager.removeTestProvider(provider) }
        }
        activeProviders.clear()
    }

    private fun registerProvider(provider: String) {
        // Clear any stale provider left behind after a process kill.
        runCatching { locationManager.removeTestProvider(provider) }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val properties = ProviderProperties.Builder()
                .setHasAltitudeSupport(true)
                .setPowerUsage(ProviderProperties.POWER_USAGE_LOW)
                .setAccuracy(ProviderProperties.ACCURACY_FINE)
                .build()
            locationManager.addTestProvider(provider, properties)
        } else {
            @Suppress("DEPRECATION")
            locationManager.addTestProvider(
                provider,
                false,
                false,
                false,
                false,
                false,
                true,
                false,
                Criteria.POWER_LOW,
                Criteria.ACCURACY_FINE
            )
        }
    }

    private fun applyJitter(lat: Double, lng: Double, maxRadiusMeters: Double): Pair<Double, Double> {
        val distance = sqrt(Random.nextDouble()) * maxRadiusMeters
        val angle = Random.nextDouble() * 2.0 * PI
        val dLat = (distance * cos(angle)) / METERS_PER_DEGREE_LAT
        val metersPerDegreeLng = METERS_PER_DEGREE_LAT * cos(Math.toRadians(lat)).coerceAtLeast(0.01)
        val dLng = (distance * sin(angle)) / metersPerDegreeLng
        return (lat + dLat) to (lng + dLng)
    }

    companion object {
        private const val MAX_JITTER_METERS = 10.0
        private const val METERS_PER_DEGREE_LAT = 111_320.0

        fun isMockLocationSelected(context: Context): Boolean {
            return runCatching {
                val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    appOps.unsafeCheckOpNoThrow(
                        AppOpsManager.OPSTR_MOCK_LOCATION,
                        Process.myUid(),
                        context.packageName
                    )
                } else {
                    @Suppress("DEPRECATION")
                    appOps.checkOpNoThrow(
                        AppOpsManager.OPSTR_MOCK_LOCATION,
                        Process.myUid(),
                        context.packageName
                    )
                }
                mode == AppOpsManager.MODE_ALLOWED
            }.getOrDefault(false)
        }
    }
}
