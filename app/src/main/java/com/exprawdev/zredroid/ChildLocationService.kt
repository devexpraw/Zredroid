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
import android.os.IBinder
import androidx.core.app.NotificationCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.concurrent.Executors

class ChildLocationService : Service() {

    companion object {
        private const val CHANNEL_ID = "zredroid_location"
        private const val NOTIFICATION_ID = 2101

        private const val API_URL =
            "https://zradroid-api.exprawdev.workers.dev/api/location"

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

    private val networkExecutor = Executors.newSingleThreadExecutor()

    private var locationListener: LocationListener? = null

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

    private fun startLocationUpdates() {
        if (!hasLocationPermission()) {
            stopSelf()
            return
        }

        locationListener = object : LocationListener {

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

        try {
            if (locationManager.isProviderEnabled(
                    LocationManager.GPS_PROVIDER
                )
            ) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    60_000L,
                    25f,
                    locationListener!!
                )
            }

            if (locationManager.isProviderEnabled(
                    LocationManager.NETWORK_PROVIDER
                )
            ) {
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    60_000L,
                    25f,
                    locationListener!!
                )
            }
        } catch (_: SecurityException) {
            stopSelf()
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

        networkExecutor.execute {
            var connection: HttpURLConnection? = null

            try {
                connection = URL(API_URL)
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
                    put("recordedAt", Instant.now().toString())
                }

                connection.outputStream.use { output ->
                    output.write(
                        body.toString().toByteArray(Charsets.UTF_8)
                    )
                }

                connection.responseCode

            } catch (_: Exception) {
                // The next GPS update will retry automatically.
            } finally {
                connection?.disconnect()
            }
        }
    }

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

    override fun onDestroy() {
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
