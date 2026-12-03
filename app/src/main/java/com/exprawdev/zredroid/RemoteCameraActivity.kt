package com.exprawdev.zredroid

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat

class RemoteCameraActivity : ComponentActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var statusText: TextView

    private var cameraProvider: ProcessCameraProvider? = null
    private var serviceStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences(
            "zredroid",
            MODE_PRIVATE
        )

        val consentEnabled = prefs.getBoolean(
            "remote_camera_consent",
            false
        )

        val cameraGranted =
            checkSelfPermission(Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED

        if (!consentEnabled || !cameraGranted) {
            finish()
            return
        }

        createCameraScreen()
    }

    private fun createCameraScreen() {
        window.statusBarColor = Color.rgb(11, 16, 32)
        window.navigationBarColor = Color.rgb(11, 16, 32)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(11, 16, 32))
            setPadding(18, 24, 18, 20)
        }

        val title = TextView(this).apply {
            text = "REMOTE CAMERA"
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 12)
        }

        root.addView(title)

        statusText = TextView(this).apply {
            text = "Starting camera..."
            textSize = 14f
            setTextColor(Color.rgb(53, 214, 232))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 16)
        }

        root.addView(statusText)

        previewView = PreviewView(this).apply {
            implementationMode =
                PreviewView.ImplementationMode.COMPATIBLE

            scaleType =
                PreviewView.ScaleType.FILL_CENTER
        }

        root.addView(
            previewView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val stopButton = Button(this).apply {
            text = "STOP CAMERA SESSION"
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(190, 55, 65))

            setOnClickListener {
                stopCameraSession()
            }
        }

        root.addView(
            stopButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                54
            ).apply {
                topMargin = 18
            }
        )

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()

        if (!::previewView.isInitialized) {
            return
        }

        startVisibleCameraSession()
        openCamera()
    }

    private fun startVisibleCameraSession() {
        if (serviceStarted) {
            return
        }

        val prefs = getSharedPreferences(
            "zredroid",
            MODE_PRIVATE
        )

        if (!prefs.getBoolean("remote_camera_consent", false)) {
            finish()
            return
        }

        val serviceIntent = Intent(
            this,
            RemoteCameraService::class.java
        ).apply {
            action = RemoteCameraService.ACTION_START
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(
                    this,
                    serviceIntent
                )
            } else {
                startService(serviceIntent)
            }

            serviceStarted = true

        } catch (error: Exception) {
            statusText.text =
                "Unable to start camera notification: ${error.message}"

            statusText.setTextColor(Color.RED)
        }
    }

    private fun openCamera() {
        if (
            checkSelfPermission(Manifest.permission.CAMERA) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            statusText.text = "Camera permission is not granted."
            return
        }

        statusText.text = "Opening camera..."

        val providerFuture =
            ProcessCameraProvider.getInstance(this)

        providerFuture.addListener({

            try {
                val provider = providerFuture.get()
                cameraProvider = provider

                val preview = Preview.Builder()
                    .build()
                    .also {
                        it.surfaceProvider =
                            previewView.surfaceProvider
                    }

                provider.unbindAll()

                provider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview
                )

                statusText.text =
                    "Camera is running. This session is visible on this device."

                statusText.setTextColor(
                    Color.rgb(53, 214, 232)
                )

            } catch (error: Exception) {
                statusText.text =
                    "Camera error: ${error.localizedMessage}"

                statusText.setTextColor(Color.RED)
            }

        }, ContextCompat.getMainExecutor(this))
    }

    private fun stopCameraSession() {
        cameraProvider?.unbindAll()
        cameraProvider = null

        stopService(
            Intent(this, RemoteCameraService::class.java)
        )

        serviceStarted = false
        finish()
    }

    override fun onDestroy() {
        cameraProvider?.unbindAll()
        cameraProvider = null

        if (isFinishing && serviceStarted) {
            stopService(
                Intent(this, RemoteCameraService::class.java)
            )
        }

        super.onDestroy()
    }
}
