package com.exprawdev.zredroid

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class LocationSharingActivity : Activity() {

    companion object {
        private const val REQUEST_LOCATION = 3001

        private const val NAVY = 0xFF0B1020.toInt()
        private const val CARD = 0xFF151D32.toInt()
        private const val CYAN = 0xFF35D6E8.toInt()
        private const val WHITE = 0xFFF4F7FF.toInt()
        private const val MUTED = 0xFF9AA8C2.toInt()
    }

    private lateinit var statusText: TextView
    private lateinit var actionButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        buildScreen()
        refreshState()
    }

    private fun buildScreen() {
        window.statusBarColor = NAVY
        window.navigationBarColor = NAVY

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
            setBackgroundColor(NAVY)
        }

        val title = TextView(this).apply {
            text = "LOCATION SHARING"
            textSize = 23f
            setTextColor(WHITE)
            gravity = Gravity.CENTER
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        root.addView(
            title,
            LinearLayout.LayoutParams(
                -1,
                -2
            ).apply {
                bottomMargin = 24
            }
        )

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 24)
            setBackgroundColor(CARD)
        }

        val explanation = TextView(this).apply {
            text = "When enabled, this device shares its GPS location with your connected Zradroid Parent device.\n\nLocation sharing runs with a visible notification while active. You can stop sharing at any time."
            textSize = 15f
            setTextColor(WHITE)
            setLineSpacing(8f, 1f)
        }

        card.addView(
            explanation,
            LinearLayout.LayoutParams(-1, -2)
        )

        statusText = TextView(this).apply {
            textSize = 14f
            setTextColor(MUTED)
            setPadding(0, 24, 0, 20)
        }

        card.addView(
            statusText,
            LinearLayout.LayoutParams(-1, -2)
        )

        actionButton = Button(this).apply {
            text = "Enable Location Sharing"
            isAllCaps = false
            setTextColor(NAVY)
            setBackgroundColor(CYAN)

            setOnClickListener {
                toggleLocationSharing()
            }
        }

        card.addView(
            actionButton,
            LinearLayout.LayoutParams(-1, 54)
        )

        root.addView(
            card,
            LinearLayout.LayoutParams(-1, -2)
        )

        setContentView(root)
    }

    private fun toggleLocationSharing() {
        val prefs = getSharedPreferences(
            "zredroid",
            MODE_PRIVATE
        )

        val enabled = prefs.getBoolean(
            "location_sharing_enabled",
            false
        )

        if (enabled) {
            ChildLocationService.stop(this)

            prefs.edit()
                .putBoolean(
                    "location_sharing_enabled",
                    false
                )
                .apply()

            refreshState()
            return
        }

        val deviceToken = prefs.getString(
            "device_token",
            null
        )

        if (deviceToken.isNullOrBlank()) {
            statusText.text =
                "Connect this device to Zradroid before sharing location."
            return
        }

        requestLocationPermissions()
    }

    private fun requestLocationPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (
            Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissions.add(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }

        val missing = permissions.filter {
            checkSelfPermission(it) !=
                PackageManager.PERMISSION_GRANTED
        }

        if (missing.isEmpty()) {
            enableLocationSharing()
        } else {
            requestPermissions(
                missing.toTypedArray(),
                REQUEST_LOCATION
            )
        }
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

        if (requestCode != REQUEST_LOCATION) return

        val hasLocation =
            checkSelfPermission(
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        val hasNotification =
            Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

        if (hasLocation && hasNotification) {
            enableLocationSharing()
        } else {
            statusText.text =
                "Location and notification permissions are required to enable sharing."
        }
    }

    private fun enableLocationSharing() {
        val prefs = getSharedPreferences(
            "zredroid",
            MODE_PRIVATE
        )

        prefs.edit()
            .putBoolean(
                "location_sharing_enabled",
                true
            )
            .apply()

        ChildLocationService.start(this)

        refreshState()
    }

    private fun refreshState() {
        val prefs = getSharedPreferences(
            "zredroid",
            MODE_PRIVATE
        )

        val enabled = prefs.getBoolean(
            "location_sharing_enabled",
            false
        )

        statusText.text = if (enabled) {
            "Location sharing is enabled."
        } else {
            "Location sharing is currently disabled."
        }

        statusText.setTextColor(
            if (enabled) CYAN else MUTED
        )

        actionButton.text = if (enabled) {
            "Stop Location Sharing"
        } else {
            "Enable Location Sharing"
        }
    }
}
