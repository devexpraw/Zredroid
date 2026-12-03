
package com.exprawdev.zredroid

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter

class RemoteCameraConsentActivity : Activity() {

    companion object {
        private const val REQUEST_CAMERA_PERMISSIONS = 4101
        private const val PREFS_NAME = "zredroid"
        private const val CONSENT_KEY = "remote_camera_consent"

        private const val API_URL =
            "https://zradroid-api.exprawdev.workers.dev/api/remote-camera/consent"

        private const val NAVY = 0xFF0B1020.toInt()
        private const val CARD = 0xFF151D32.toInt()
        private const val CYAN = 0xFF35D6E8.toInt()
        private const val WHITE = 0xFFF4F7FF.toInt()
        private const val MUTED = 0xFF9AA8C2.toInt()
    }

    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showConsentScreen()
    }

    private fun showConsentScreen() {
        window.statusBarColor = NAVY
        window.navigationBarColor = NAVY

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(35), dp(24), dp(30))
            setBackgroundColor(NAVY)
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(NAVY)
            addView(root)
        }

        setContentView(scroll)

        val title = TextView(this).apply {
            text = "REMOTE CAMERA"
            textSize = 25f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(WHITE)
            gravity = Gravity.CENTER
        }

        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "Initial permission setup"
            textSize = 14f
            setTextColor(CYAN)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(25))
        }

        root.addView(subtitle)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(22))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(CARD)
                cornerRadius = dp(18).toFloat()
            }
        }

        root.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addText(card, "Permission and consent", 20f, WHITE, true)

        addText(
            card,
            "This permission allows your linked Parent account to request a remote camera session.",
            14f,
            MUTED,
            false
        )

        addText(
            card,
            "When a session is active:",
            15f,
            WHITE,
            true
        )

        addText(
            card,
            "• Android camera and microphone indicators remain visible.\n\n" +
                "• Android displays an ongoing foreground-service notification.\n\n" +
                "• You can stop an active session from the notification.\n\n" +
                "• You can revoke this permission at any time.",
            14f,
            MUTED,
            false
        )

        statusText = addText(
            card,
            currentStatus(),
            14f,
            CYAN,
            false
        )

        val agreeButton = Button(this).apply {
            text = "Agree & Enable Remote Camera"
            isAllCaps = false
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(NAVY)
            setBackgroundColor(CYAN)

            setOnClickListener {
                requestCameraPermissions()
            }
        }

        card.addView(
            agreeButton,
            buttonParams().apply {
                topMargin = dp(20)
            }
        )

        val revokeButton = Button(this).apply {
            text = "Revoke Remote Camera Consent"
            isAllCaps = false
            textSize = 13f
            setTextColor(WHITE)
            setBackgroundColor(0xFF35415A.toInt())

            setOnClickListener {
                revokeConsent()
            }
        }

        card.addView(
            revokeButton,
            buttonParams().apply {
                topMargin = dp(10)
            }
        )
    }

    private fun requestCameraPermissions() {
        val permissions = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )

        val allGranted = permissions.all {
            checkSelfPermission(it) ==
                PackageManager.PERMISSION_GRANTED
        }

        if (allGranted) {
            saveConsent()
            return
        }

        requestPermissions(
            permissions,
            REQUEST_CAMERA_PERMISSIONS
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode != REQUEST_CAMERA_PERMISSIONS) {
            return
        }

        val allGranted =
            grantResults.isNotEmpty() &&
                grantResults.all {
                    it == PackageManager.PERMISSION_GRANTED
                }

        if (allGranted) {
            saveConsent()
        } else {
            statusText.text =
                "Camera and microphone permissions are required."

            statusText.setTextColor(0xFFFF7777.toInt())
        }
    }

    private fun saveConsent() {
        val prefs = getSharedPreferences(
            PREFS_NAME,
            MODE_PRIVATE
        )

        val deviceToken = prefs.getString(
            "device_token",
            null
        )

        if (deviceToken.isNullOrBlank()) {
            statusText.text =
                "Connect this device before enabling Remote Camera."

            statusText.setTextColor(0xFFFF7777.toInt())
            return
        }

        statusText.text = "Sending consent to server..."
        statusText.setTextColor(CYAN)

        sendConsentToServer(deviceToken, true) { success, message ->
            if (success) {
                prefs.edit()
                    .putBoolean(CONSENT_KEY, true)
                    .apply()

                RemoteCameraWorkScheduler.start(this)

                statusText.text =
                    "Remote Camera consent is enabled."

                statusText.setTextColor(CYAN)

                Toast.makeText(
                    this,
                    "Remote Camera permission enabled",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                statusText.text = message
                statusText.setTextColor(0xFFFF7777.toInt())
            }
        }
    }

    private fun revokeConsent() {
        val prefs = getSharedPreferences(
            PREFS_NAME,
            MODE_PRIVATE
        )

        // Disable local access immediately.
        prefs.edit()
            .putBoolean(CONSENT_KEY, false)
            .apply()

        RemoteCameraWorkScheduler.stop(this)

        stopService(
            Intent(this, RemoteCameraService::class.java)
        )

        statusText.text = "Local camera access disabled. Updating server..."
        statusText.setTextColor(CYAN)

        val deviceToken = prefs.getString(
            "device_token",
            null
        )

        if (deviceToken.isNullOrBlank()) {
            statusText.text =
                "Local access disabled, but server revocation could not be sent. Reconnect and retry."

            statusText.setTextColor(0xFFFF7777.toInt())
            return
        }

        sendConsentToServer(deviceToken, false) { success, message ->
            if (success) {
                statusText.text =
                    "Remote Camera consent has been revoked on this device and server."

                statusText.setTextColor(CYAN)

                Toast.makeText(
                    this,
                    "Remote Camera consent revoked",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                statusText.text =
                    "Local access disabled. Server revocation failed: $message. Retry when connected."

                statusText.setTextColor(0xFFFF7777.toInt())
            }
        }
    }

    private fun sendConsentToServer(
        deviceToken: String,
        enabled: Boolean,
        callback: (Boolean, String) -> Unit
    ) {
        Thread {
            var connection: HttpURLConnection? = null

            try {
                connection = URL(API_URL).openConnection()
                    as HttpURLConnection

                connection.requestMethod = "POST"
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.doOutput = true

                connection.setRequestProperty(
                    "Authorization",
                    "Bearer $deviceToken"
                )

                connection.setRequestProperty(
                    "Content-Type",
                    "application/json"
                )

                val body = JSONObject().apply {
                    put("enabled", enabled)
                }

                OutputStreamWriter(
                    connection.outputStream,
                    Charsets.UTF_8
                ).use {
                    it.write(body.toString())
                }

                val responseCode = connection.responseCode

                val responseStream =
                    if (responseCode in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }

                val responseText = responseStream
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    ?: ""

                val response = if (responseText.isNotBlank()) {
                    JSONObject(responseText)
                } else {
                    JSONObject()
                }

                val success =
                    responseCode in 200..299 &&
                        response.optBoolean("success", false) &&
                        response.optBoolean(
                            "consentEnabled",
                            !enabled
                        ) == enabled

                val message = response.optString(
                    "error",
                    "Server returned HTTP $responseCode."
                )

                runOnUiThread {
                    callback(
                        success,
                        if (success) "Success" else message
                    )
                }

            } catch (error: Exception) {
                runOnUiThread {
                    callback(
                        false,
                        error.message ?: "Network connection failed."
                    )
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private fun currentStatus(): String {
        val prefs = getSharedPreferences(
            PREFS_NAME,
            MODE_PRIVATE
        )

        val consent = prefs.getBoolean(
            CONSENT_KEY,
            false
        )

        val cameraGranted =
            checkSelfPermission(Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED

        val microphoneGranted =
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED

        return if (
            consent &&
            cameraGranted &&
            microphoneGranted
        ) {
            "Remote Camera consent is enabled."
        } else {
            "Remote Camera consent is not enabled."
        }
    }

    private fun addText(
        parent: LinearLayout,
        value: String,
        size: Float,
        color: Int,
        bold: Boolean
    ): TextView {
        val view = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            setPadding(0, dp(8), 0, dp(8))

            if (bold) {
                typeface = Typeface.DEFAULT_BOLD
            }
        }

        parent.addView(view)
        return view
    }

    private fun buttonParams() =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(52)
        )

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
