package com.exprawdev.zredroid

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class RemoteCameraWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val API_URL =
            "https://zradroid-api.exprawdev.workers.dev/api/remote-camera/pending-session"

        private const val PREFS_NAME = "zredroid"
        private const val CONSENT_KEY = "remote_camera_consent"

        private const val CHANNEL_ID = "remote_camera_requests"
        private const val NOTIFICATION_ID = 3001
    }

    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )

        if (!prefs.getBoolean(CONSENT_KEY, false)) {
            return Result.success()
        }

        val cameraGranted =
            applicationContext.checkSelfPermission(
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED

        val microphoneGranted =
            applicationContext.checkSelfPermission(
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

        if (!cameraGranted || !microphoneGranted) {
            return Result.success()
        }

        val deviceToken = prefs.getString("device_token", null)

        if (deviceToken.isNullOrBlank()) {
            return Result.success()
        }

        var connection: HttpURLConnection? = null

        return try {
            connection = URL(API_URL).openConnection()
                as HttpURLConnection

            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            connection.setRequestProperty(
                "Authorization",
                "Bearer $deviceToken"
            )

            val responseCode = connection.responseCode

            if (responseCode == 401 || responseCode == 403) {
                return Result.failure()
            }

            if (responseCode !in 200..299) {
                return Result.retry()
            }

            val responseText = connection.inputStream
                .bufferedReader()
                .use { it.readText() }

            val json = JSONObject(responseText)

            if (!json.optBoolean("success")) {
                return Result.retry()
            }

            val session = json.optJSONObject("session")
                ?: return Result.success()

            val sessionId = session.optString("id")
            val status = session.optString("status")

            if (sessionId.isBlank() || status != "active") {
                return Result.success()
            }

            val consentStillEnabled = prefs.getBoolean(
                CONSENT_KEY,
                false
            )

            if (!consentStillEnabled) {
                return Result.success()
            }

            val cameraStillGranted =
                applicationContext.checkSelfPermission(
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED

            val microphoneStillGranted =
                applicationContext.checkSelfPermission(
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED

            if (!cameraStillGranted || !microphoneStillGranted) {
                return Result.success()
            }

            val lastNotified = prefs.getString(
                "last_camera_notification_session",
                null
            )

            if (lastNotified != sessionId) {
                showAuthorizedSessionNotification()

                prefs.edit()
                    .putString(
                        "last_camera_notification_session",
                        sessionId
                    )
                    .apply()
            }

            Result.success()

        } catch (error: Exception) {
            Result.retry()
        } finally {
            connection?.disconnect()
        }
    }

    private fun showAuthorizedSessionNotification() {
        val manager = applicationContext.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Remote Camera Sessions",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description =
                    "Notifications for authorized remote camera sessions."
            }

            manager.createNotificationChannel(channel)
        }

        val openIntent = Intent(
            applicationContext,
            MainActivity::class.java
        ).apply {
            flags =
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            3002,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(
            applicationContext,
            CHANNEL_ID
        )
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("Remote Camera Authorized")
            .setContentText(
                "Consent is already enabled. Open Zredroid to start the visible camera session."
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(
            NOTIFICATION_ID,
            notification
        )
    }
}
