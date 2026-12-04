
package com.exprawdev.zredroid

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
        private const val RED = 0xFFFF7777.toInt()

        private const val PREFS_NAME = "zredroid"
        private const val ENABLED_KEY = "location_sharing_enabled"
    }

    private lateinit var statusText: TextView
    private lateinit var actionButton: Button

    private val handler = Handler(Looper.getMainLooper())

    private val refreshRunnable = object : Runnable {
        override fun run() {
            if (!isFinishing && !isDestroyed) {
                refreshState()
                handler.postDelayed(this, 3000L)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        buildScreen()
        refreshState()
    }

    override fun onResume() {
        super.onResume()

        refreshState()

        handler.removeCallbacks(refreshRunnable)
        handler.postDelayed(refreshRunnable, 3000L)
    }

    override fun onPause() {
        handler.removeCallbacks(refreshRunnable)
        super.onPause()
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
            setTypeface(null, Typeface.BOLD)
        }

        root.addView(
            title,
            LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = 24
            }
        )

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 24)
            background = roundedBackground(CARD, 20)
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
            background = roundedBackground(CYAN, 14)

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
        if (isLocationServiceRunning()) {
            ChildLocationService.stop(this)

            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putBoolean(ENABLED_KEY, false)
                .apply()

            handler.postDelayed({
                refreshState()
            }, 500L)

            return
        }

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
                "Connect this device to Zradroid before sharing location."
            statusText.setTextColor(RED)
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

        val hasLocation = hasLocationPermission()

        if (hasLocation) {
            enableLocationSharing()
        } else {
            statusText.text =
                "Location permission is required to share GPS location."

            statusText.setTextColor(RED)
            refreshState()
        }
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

    private fun enableLocationSharing() {
        if (!hasLocationPermission()) {
            statusText.text =
                "Grant location permission before enabling sharing."
            statusText.setTextColor(RED)
            return
        }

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
                "Connect this device to Zradroid before sharing location."
            statusText.setTextColor(RED)
            return
        }

        try {
            ChildLocationService.start(this)

            statusText.text = "Starting location service..."
            statusText.setTextColor(MUTED)

            handler.postDelayed({
                refreshState()
            }, 1000L)

        } catch (e: Exception) {
            statusText.text =
                "Unable to start location service: ${e.localizedMessage}"
            statusText.setTextColor(RED)
        }
    }

    private fun isLocationServiceRunning(): Boolean {
        val manager = getSystemService(
            Context.ACTIVITY_SERVICE
        ) as ActivityManager

        @Suppress("DEPRECATION")
        val runningServices = manager.getRunningServices(
            Int.MAX_VALUE
        )

        return runningServices.any {
            it.service.className ==
                ChildLocationService::class.java.name
        }
    }

    private fun refreshState() {
        val prefs = getSharedPreferences(
            PREFS_NAME,
            MODE_PRIVATE
        )

        val serviceRunning = isLocationServiceRunning()
        val savedEnabled = prefs.getBoolean(
            ENABLED_KEY,
            false
        )

        val hasLocation = hasLocationPermission()

        if (!serviceRunning && savedEnabled) {
            prefs.edit()
                .putBoolean(ENABLED_KEY, false)
                .apply()
        }

        when {
            serviceRunning && hasLocation -> {
                statusText.text =
                    "Location sharing is active. GPS service is running."

                statusText.setTextColor(CYAN)
                actionButton.text = "Stop Location Sharing"
            }

            serviceRunning -> {
                statusText.text =
                    "Location service is running, but location permission is missing."

                statusText.setTextColor(RED)
                actionButton.text = "Stop Location Sharing"
            }

            !hasLocation -> {
                statusText.text =
                    "Location sharing is disabled. Location permission is not granted."

                statusText.setTextColor(MUTED)
                actionButton.text = "Enable Location Sharing"
            }

            else -> {
                statusText.text =
                    "Location sharing is currently stopped."

                statusText.setTextColor(MUTED)
                actionButton.text = "Enable Location Sharing"
            }
        }
    }

    private fun roundedBackground(
        color: Int,
        radius: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat() *
                resources.displayMetrics.density
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(refreshRunnable)
        super.onDestroy()
    }
}
