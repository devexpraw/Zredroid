
package com.exprawdev.zredroid

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.concurrent.Executors

class ChildLocationService : Service() {

    companion object {
        private const val TAG = "ZredroidLocation"
        private const val CHANNEL_ID = "zredroid_location"
        private const val NOTIFICATION_ID = 2101

        private const val API_BASE_URL =
            "https://zradroid-api.exprawdev.workers.dev"

        private const val LOCATION_API =
            "$API_BASE_URL/api/location"

        private const val HEARTBEAT_API =
            "$API_BASE_URL/api/device/heartbeat"

        private const val LOCATION_INTERVAL = 60_000L
        private const val LOCATION_DISTANCE = 25f
        private const val MAX_LAST_LOCATION_AGE = 5 * 60 * 1000L

        private const val HEARTBEAT_INTERVAL = 60_000L

        fun start(context: Context) {
            val intent = Intent(
                context,
                ChildLocationService::class.java
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(
                Intent(context, ChildLocationService::class.java)
            )
        }
    }

    private lateinit var locationManager: LocationManager

    private val networkExecutor =
        Executors.newSingleThreadExecutor()

    private val heartbeatHandler =
        Handler(Looper.getMainLooper())

    private var locationListener: LocationListener? = null

    private val heartbeatRunnable = object : Runnable {
        override fun run() {
            sendHeartbeat()

            heartbeatHandler.postDelayed(
                this,
                HEARTBEAT_INTERVAL
            )
        }
    }

    override fun onCreate() {
        super.onCreate()

        locationManager =
            getSystemService(LOCATION_SERVICE) as LocationManager

        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        val prefs = getSharedPreferences(
            "zredroid",
            MODE_PRIVATE
        )

        val deviceToken = prefs.getString(
            "device_token",
            null
        )

        if (deviceToken.isNullOrBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!hasLocationPermission()) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = createNotification()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(
                NOTIFICATION_ID,
                notification
            )
        }

        startHeartbeat()
        startLocationUpdates()

        return START_STICKY
    }

    private fun hasLocationPermission(): Boolean {
        val fine = checkSelfPermission(
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarse = checkSelfPermission(
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        return fine || coarse
    }

    // ==========================================
    // DEVICE HEARTBEAT
    // ==========================================

    private fun startHeartbeat() {
        heartbeatHandler.removeCallbacks(heartbeatRunnable)

        // Send immediately when the service starts.
        sendHeartbeat()

        // Continue sending every 60 seconds.
        heartbeatHandler.postDelayed(
            heartbeatRunnable,
            HEARTBEAT_INTERVAL
        )
    }

    private fun sendHeartbeat() {
        val prefs = getSharedPreferences(
            "zredroid",
            MODE_PRIVATE
        )

        val deviceToken = prefs.getString(
            "device_token",
            null
        ) ?: return

        if (deviceToken.isBlank()) return

        networkExecutor.execute {
            var connection: HttpURLConnection? = null

            try {
                connection = URL(HEARTBEAT_API)
                    .openConnection() as HttpURLConnection

                connection.requestMethod = "POST"
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.doOutput = false

                connection.setRequestProperty(
                    "Authorization",
                    "Bearer $deviceToken"
                )

                connection.setRequestProperty(
                    "Accept",
                    "application/json"
                )

                val responseCode = connection.responseCode

                if (responseCode in 200..299) {
                    connection.inputStream?.use {
                        it.readBytes()
                    }

                    Log.d(
                        TAG,
                        "Heartbeat successfully sent. HTTP $responseCode"
                    )
                } else {
                    connection.errorStream?.use {
                        it.readBytes()
                    }

                    Log.w(
                        TAG,
                        "Heartbeat rejected. HTTP $responseCode"
                    )
                }

            } catch (error: Exception) {
                Log.e(
                    TAG,
                    "Failed to send heartbeat.",
                    error
                )
            } finally {
                connection?.disconnect()
            }
        }
    }

    // ==========================================
    // LOCATION TRACKING
    // ==========================================

    private fun startLocationUpdates() {
        if (!hasLocationPermission()) {
            stopSelf()
            return
        }

        try {
            sendRecentLastKnownLocation()

            val listener = object : LocationListener {

                override fun onLocationChanged(location: Location) {
                    sendLocation(location)
                }

                @Deprecated("Deprecated by Android")
                override fun onStatusChanged(
                    provider: String?,
                    status: Int,
                    extras: Bundle?
                ) {
                }

                override fun onProviderEnabled(provider: String) {
                }

                override fun onProviderDisabled(provider: String) {
                }
            }

            locationListener = listener

            var providerAvailable = false

            if (locationManager.isProviderEnabled(
                    LocationManager.GPS_PROVIDER
                )
            ) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    LOCATION_INTERVAL,
                    LOCATION_DISTANCE,
                    listener
                )

                providerAvailable = true
            }

            if (locationManager.isProviderEnabled(
                    LocationManager.NETWORK_PROVIDER
                )
            ) {
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    LOCATION_INTERVAL,
                    LOCATION_DISTANCE,
                    listener
                )

                providerAvailable = true
            }

            if (!providerAvailable) {
                Log.w(TAG, "No location provider is enabled.")
            }

        } catch (error: SecurityException) {
            Log.e(TAG, "Location permission error.", error)
            stopSelf()
        } catch (error: Exception) {
            Log.e(TAG, "Unable to start location updates.", error)
            stopSelf()
        }
    }

    private fun sendRecentLastKnownLocation() {
        if (!hasLocationPermission()) return

        try {
            val now = System.currentTimeMillis()

            val locations = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER
            ).mapNotNull { provider ->
                try {
                    locationManager.getLastKnownLocation(provider)
                } catch (_: Exception) {
                    null
                }
            }

            val recentLocation = locations
                .filter {
                    it.time > 0 &&
                    now - it.time <= MAX_LAST_LOCATION_AGE &&
                    it.time <= now + 60_000L
                }
                .maxByOrNull { it.time }

            if (recentLocation != null) {
                sendLocation(recentLocation)
            }

        } catch (error: Exception) {
            Log.w(TAG, "Could not get last known location.", error)
        }
    }

    private fun sendLocation(location: Location) {
        val prefs = getSharedPreferences(
            "zredroid",
            MODE_PRIVATE
        )

        val deviceToken = prefs.getString(
            "device_token",
            null
        ) ?: return

        if (deviceToken.isBlank()) return

        val recordedAt = try {
            Instant.ofEpochMilli(location.time).toString()
        } catch (_: Exception) {
            Instant.now().toString()
        }

        networkExecutor.execute {
            var connection: HttpURLConnection? = null

            try {
                connection = URL(LOCATION_API)
                    .openConnection() as HttpURLConnection

                connection.requestMethod = "POST"
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.doOutput = true

                connection.setRequestProperty(
                    "Content-Type",
                    "application/json"
                )

                connection.setRequestProperty(
                    "Authorization",
                    "Bearer $deviceToken"
                )

                val body = JSONObject().apply {
                    put("latitude", location.latitude)
                    put("longitude", location.longitude)
                    put("accuracy", location.accuracy.toDouble())
                    put("recordedAt", recordedAt)
                }

                connection.outputStream.use { output ->
                    output.write(
                        body.toString().toByteArray(Charsets.UTF_8)
                    )
                    output.flush()
                }

                val responseCode = connection.responseCode

                if (responseCode in 200..299) {
                    connection.inputStream?.use {
                        it.readBytes()
                    }

                    Log.d(
                        TAG,
                        "Location successfully sent. HTTP $responseCode"
                    )
                } else {
                    connection.errorStream?.use {
                        it.readBytes()
                    }

                    Log.w(
                        TAG,
                        "Location rejected by server. HTTP $responseCode"
                    )
                }

            } catch (error: Exception) {
                Log.e(TAG, "Failed to send location.", error)
            } finally {
                connection?.disconnect()
            }
        }
    }

    // ==========================================
    // NOTIFICATION
    // ==========================================

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Zredroid Location Tracking",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description =
                    "Shows when this device is sharing its location with Zradroid."
            }

            val manager = getSystemService(
                NotificationManager::class.java
            )

            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(
            this,
            CHANNEL_ID
        )
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Zredroid location is active")
            .setContentText(
                "This device is sharing its location with Zradroid."
            )
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    // ==========================================
    // SERVICE LIFECYCLE
    // ==========================================

    override fun onDestroy() {
        heartbeatHandler.removeCallbacks(heartbeatRunnable)

        locationListener?.let {
            locationManager.removeUpdates(it)
        }

        networkExecutor.shutdownNow()

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
