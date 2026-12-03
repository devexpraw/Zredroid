
package com.exprawdev.zredroid

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class PermissionSetupActivity : Activity() {

    companion object {
        private const val REQUEST_LOCATION = 5101
        private const val REQUEST_CAMERA_MICROPHONE = 5102
        private const val REQUEST_NOTIFICATION = 5103

        private const val PREFS_NAME = "zredroid"
        private const val SETUP_KEY = "permission_setup_completed"

        private const val NAVY = 0xFF0B1020.toInt()
        private const val CARD = 0xFF151D32.toInt()
        private const val CYAN = 0xFF35D6E8.toInt()
        private const val WHITE = 0xFFF4F7FF.toInt()
        private const val MUTED = 0xFF9AA8C2.toInt()
    }

    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        showScreen()
        requestLocationPermission()
    }

    private fun showScreen() {
        window.statusBarColor = NAVY
        window.navigationBarColor = NAVY

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(26, 35, 26, 35)
            setBackgroundColor(NAVY)
        }

        val title = TextView(this).apply {
            text = "DEVICE PERMISSIONS"
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(WHITE)
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        root.addView(title)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 24)
            background =
                android.graphics.drawable.GradientDrawable().apply {
                    setColor(CARD)
                    cornerRadius = 22f
                }
        }

        root.addView(
            card,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = 28
            }
        )

        val description = TextView(this).apply {
            text = "Zredroid needs the following permissions to work with your linked Zradroid Parent app."
            textSize = 15f
            setTextColor(MUTED)
        }

        card.addView(description)

        val permissionList = TextView(this).apply {
            text = "\nLOCATION\nShare this device's location with Zradroid.\n\n" +
                "CAMERA\nAllow an authorized Remote Camera session.\n\n" +
                "MICROPHONE\nAllow audio during an authorized camera session.\n\n" +
                "NOTIFICATIONS\nShow important service and camera session status."
            textSize = 14f
            setTextColor(WHITE)
        }

        card.addView(permissionList)

        statusText = TextView(this).apply {
            text = "Checking permissions..."
            textSize = 14f
            setTextColor(CYAN)
            gravity = Gravity.CENTER
        }

        card.addView(
            statusText,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = 24
            }
        )

        val continueButton = Button(this).apply {
            text = "Continue"
            isAllCaps = false
            setTextColor(NAVY)
            setBackgroundColor(CYAN)

            setOnClickListener {
                requestLocationPermission()
            }
        }

        card.addView(
            continueButton,
            LinearLayout.LayoutParams(-1, 52).apply {
                topMargin = 20
            }
        )

        setContentView(root)
    }

    private fun requestLocationPermission() {
        val permissions = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        val missing = permissions.filter {
            checkSelfPermission(it) !=
                PackageManager.PERMISSION_GRANTED
        }

        if (missing.isEmpty()) {
            requestCameraAndMicrophone()
        } else {
            statusText.text = "Requesting location permission..."

            requestPermissions(
                missing.toTypedArray(),
                REQUEST_LOCATION
            )
        }
    }

    private fun requestCameraAndMicrophone() {
        val permissions = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )

        val missing = permissions.filter {
            checkSelfPermission(it) !=
                PackageManager.PERMISSION_GRANTED
        }

        if (missing.isEmpty()) {
            requestNotificationPermission()
        } else {
            statusText.text =
                "Requesting camera and microphone permissions..."

            requestPermissions(
                missing.toTypedArray(),
                REQUEST_CAMERA_MICROPHONE
            )
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) {
            finishSetup()
            return
        }

        if (
            checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            finishSetup()
            return
        }

        statusText.text = "Requesting notification permission..."

        requestPermissions(
            arrayOf(Manifest.permission.POST_NOTIFICATIONS),
            REQUEST_NOTIFICATION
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

        when (requestCode) {
            REQUEST_LOCATION -> {
                requestCameraAndMicrophone()
            }

            REQUEST_CAMERA_MICROPHONE -> {
                requestNotificationPermission()
            }

            REQUEST_NOTIFICATION -> {
                finishSetup()
            }
        }
    }

    private fun finishSetup() {
        val prefs = getSharedPreferences(
            PREFS_NAME,
            MODE_PRIVATE
        )

        prefs.edit()
            .putBoolean(SETUP_KEY, true)
            .apply()

        statusText.text = "Permission setup completed."
        statusText.setTextColor(CYAN)

        setResult(RESULT_OK)
        finish()
    }
}
