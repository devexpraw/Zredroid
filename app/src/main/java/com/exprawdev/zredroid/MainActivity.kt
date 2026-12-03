package com.exprawdev.zredroid

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.os.Build
import android.view.Gravity
import android.text.InputFilter
import android.text.InputType
import android.widget.*
import android.content.Intent
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var contentLayout: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var googleButton: Button
    private lateinit var codeInput: EditText
    private lateinit var connectButton: Button

    private val executor = Executors.newSingleThreadExecutor()

    companion object {
        private const val RC_SIGN_IN = 1001

        private const val API_URL =
            "https://zradroid-api.exprawdev.workers.dev/api/pairing/connect"

        private const val DISCONNECT_API_URL =
            "https://zradroid-api.exprawdev.workers.dev/api/device/disconnect-self"

        private const val NAVY = 0xFF0B1020.toInt()
        private const val CARD = 0xFF151D32.toInt()
        private const val CYAN = 0xFF35D6E8.toInt()
        private const val PURPLE = 0xFF9274FF.toInt()
        private const val WHITE = 0xFFF4F7FF.toInt()
        private const val MUTED = 0xFF9AA8C2.toInt()

        private const val PREFS_NAME = "zredroid"
        private const val PERMISSION_SETUP_KEY =
            "permission_setup_completed"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        auth = FirebaseAuth.getInstance()

        val prefs = getSharedPreferences(
            PREFS_NAME,
            MODE_PRIVATE
        )

        val savedToken = prefs.getString(
            "device_token",
            null
        )

        val cameraConsent = prefs.getBoolean(
            "remote_camera_consent",
            false
        )

        if (!savedToken.isNullOrBlank() && cameraConsent) {
            RemoteCameraWorkScheduler.start(this)
        }

        if (auth.currentUser != null) {
            showPostLoginScreen()
        } else {
            showWelcomeScreen()
        }
    }

    override fun onResume() {
        super.onResume()

        val prefs = getSharedPreferences(
            PREFS_NAME,
            MODE_PRIVATE
        )

        val deviceToken = prefs.getString(
            "device_token",
            null
        )

        val cameraConsent = prefs.getBoolean(
            "remote_camera_consent",
            false
        )

        if (!deviceToken.isNullOrBlank() && cameraConsent) {
            RemoteCameraWorkScheduler.start(this)
        } else {
            RemoteCameraWorkScheduler.stop(this)
        }
    }

    private fun showPostLoginScreen() {
        showConnectionScreen()

        val prefs = getSharedPreferences(
            PREFS_NAME,
            MODE_PRIVATE
        )

        val setupCompleted = prefs.getBoolean(
            PERMISSION_SETUP_KEY,
            false
        )

        if (!setupCompleted) {
            startActivity(
                Intent(
                    this,
                    PermissionSetupActivity::class.java
                )
            )
        }
    }

    private fun prepareScreen() {
        window.statusBarColor = NAVY
        window.navigationBarColor = NAVY

        val scroll = ScrollView(this).apply {
            setBackgroundColor(NAVY)
            isFillViewport = true
        }

        contentLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(26), dp(45), dp(26), dp(35))
        }

        scroll.addView(contentLayout)
        setContentView(scroll)
    }

    private fun showWelcomeScreen() {
        prepareScreen()

        addLogo()
        addText("ZREDROID", 27f, WHITE, true)

        addText(
            "Your device connection companion",
            14f,
            MUTED,
            false
        )

        val card = createCard()
        contentLayout.addView(card, matchWrap())

        addCardText(
            card,
            "Welcome to Zredroid",
            21f,
            WHITE,
            true
        )

        addCardText(
            card,
            "Sign in with your Google account to connect your device.",
            14f,
            MUTED,
            false,
            18
        )

        googleButton = Button(this).apply {
            text = "Continue with Google"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false
            setTextColor(NAVY)

            background = roundedBackground(
                intArrayOf(CYAN, 0xFF8CECF2.toInt()),
                14
            )

            setOnClickListener {
                startGoogleSignIn()
            }
        }

        card.addView(googleButton, buttonParams())

        statusText = addCardText(
            card,
            "Not signed in",
            13f,
            MUTED,
            false,
            18
        )

        updateLoginState()
    }

    private fun showConnectionScreen() {
        prepareScreen()

        addLogo()
        addText("DEVICE CONNECTION", 24f, WHITE, true)

        val user = auth.currentUser

        addText(
            user?.email ?: "Google account",
            14f,
            CYAN,
            false
        )

        val card = createCard()
        contentLayout.addView(card, matchWrap())

        addCardText(
            card,
            "Connect your device",
            21f,
            WHITE,
            true
        )

        addCardText(
            card,
            "Enter the 6-digit connection code generated by Zradroid.",
            14f,
            MUTED,
            false,
            12
        )

        codeInput = EditText(this).apply {
            hint = "000000"
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(WHITE)
            setHintTextColor(MUTED)
            inputType = InputType.TYPE_CLASS_NUMBER

            filters = arrayOf(
                InputFilter.LengthFilter(6)
            )

            background = roundedBackground(
                intArrayOf(
                    0xFF202B43.toInt(),
                    0xFF202B43.toInt()
                ),
                14
            )

            setPadding(
                dp(12),
                dp(12),
                dp(12),
                dp(12)
            )
        }

        card.addView(
            codeInput,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(60)
            ).apply {
                topMargin = dp(18)
                bottomMargin = dp(16)
            }
        )

        connectButton = Button(this).apply {
            text = "Connect Device"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false
            setTextColor(NAVY)

            background = roundedBackground(
                intArrayOf(CYAN, 0xFF8CECF2.toInt()),
                14
            )

            setOnClickListener {
                connectDevice()
            }
        }

        card.addView(connectButton, buttonParams())

        statusText = addCardText(
            card,
            "Ready to connect",
            14f,
            MUTED,
            false,
            20
        )

        val prefs = getSharedPreferences(
            PREFS_NAME,
            MODE_PRIVATE
        )

        val savedDeviceId = prefs.getString(
            "device_id",
            null
        )

        if (!savedDeviceId.isNullOrBlank()) {
            statusText.text =
                "Connection previously completed on this device."

            statusText.setTextColor(CYAN)
            connectButton.text = "Connect Another Device"
        }

        val remoteCameraButton = Button(this).apply {
            text = "Remote Camera Permissions"
            isAllCaps = false
            setTextColor(WHITE)

            background = roundedBackground(
                intArrayOf(CARD, CARD),
                14
            )

            setOnClickListener {
                startActivity(
                    Intent(
                        this@MainActivity,
                        RemoteCameraConsentActivity::class.java
                    )
                )
            }
        }

        contentLayout.addView(
            remoteCameraButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(50)
            ).apply {
                topMargin = dp(12)
            }
        )

        val locationSharingButton = Button(this).apply {
            text = "Location Sharing"
            isAllCaps = false
            setTextColor(WHITE)

            background = roundedBackground(
                intArrayOf(CARD, CARD),
                14
            )

            setOnClickListener {
                startActivity(
                    Intent(
                        this@MainActivity,
                        LocationSharingActivity::class.java
                    )
                )
            }
        }

        contentLayout.addView(
            locationSharingButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(50)
            ).apply {
                topMargin = dp(12)
            }
        )

        val signOut = Button(this).apply {
            text = "Sign Out"
            isAllCaps = false
            setTextColor(WHITE)

            background = roundedBackground(
                intArrayOf(CARD, CARD),
                14
            )

            setOnClickListener {
                disconnectAndSignOut(this)
            }
        }

        contentLayout.addView(
            signOut,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(50)
            ).apply {
                topMargin = dp(18)
            }
        )
    }

    private fun connectDevice() {
        val code = codeInput.text.toString().trim()

        if (!code.matches(Regex("\\d{6}"))) {
            statusText.text = "Enter a valid 6-digit code."
            statusText.setTextColor(0xFFFF7777.toInt())
            return
        }

        val user = auth.currentUser

        if (user == null) {
            showWelcomeScreen()
            return
        }

        connectButton.isEnabled = false
        connectButton.text = "Connecting..."

        statusText.text =
            "Authenticating and connecting..."

        statusText.setTextColor(MUTED)

        user.getIdToken(true).addOnCompleteListener { tokenTask ->

            if (!tokenTask.isSuccessful) {
                showConnectionError(
                    "Unable to verify Google account."
                )
                return@addOnCompleteListener
            }

            val idToken = tokenTask.result?.token

            if (idToken.isNullOrBlank()) {
                showConnectionError(
                    "Authentication token is missing."
                )
                return@addOnCompleteListener
            }

            val androidId = Settings.Secure.getString(
                contentResolver,
                Settings.Secure.ANDROID_ID
            ) ?: "unknown-device"

            val fingerprint =
                "$androidId:${Build.FINGERPRINT}"

            val deviceName =
                "${Build.MANUFACTURER} ${Build.MODEL}".trim()

            executor.execute {
                try {
                    val connection =
                        URL(API_URL).openConnection()
                            as HttpURLConnection

                    connection.requestMethod = "POST"
                    connection.connectTimeout = 20000
                    connection.readTimeout = 20000
                    connection.doOutput = true

                    connection.setRequestProperty(
                        "Content-Type",
                        "application/json"
                    )

                    connection.setRequestProperty(
                        "Authorization",
                        "Bearer $idToken"
                    )

                    val body = JSONObject().apply {
                        put("code", code)
                        put("deviceName", deviceName)
                        put("platform", "android")
                        put("fingerprint", fingerprint)
                    }

                    connection.outputStream.use {
                        it.write(
                            body.toString().toByteArray(
                                Charsets.UTF_8
                            )
                        )
                    }

                    val responseCode =
                        connection.responseCode

                    val stream =
                        if (responseCode in 200..299) {
                            connection.inputStream
                        } else {
                            connection.errorStream
                        }

                    val response = stream.bufferedReader().use {
                        it.readText()
                    }

                    connection.disconnect()

                    val json = JSONObject(response)

                    runOnUiThread {

                        if (
                            responseCode in 200..299 &&
                            json.optBoolean("success")
                        ) {
                            val prefs =
                                getSharedPreferences(
                                    PREFS_NAME,
                                    MODE_PRIVATE
                                )

                            prefs.edit()
                                .putString(
                                    "device_id",
                                    json.optString("deviceId")
                                )
                                .putString(
                                    "device_token",
                                    json.optString("deviceToken")
                                )
                                .putString(
                                    "device_name",
                                    json.optString("deviceName")
                                )
                                .apply()

                            val cameraConsent = prefs.getBoolean(
                                "remote_camera_consent",
                                false
                            )

                            if (cameraConsent) {
                                RemoteCameraWorkScheduler.start(
                                    this@MainActivity
                                )
                            }

                            statusText.text =
                                "Device connected successfully!"

                            statusText.setTextColor(CYAN)

                            connectButton.text = "Connected"
                            codeInput.isEnabled = false
                            connectButton.isEnabled = false

                            Toast.makeText(
                                this@MainActivity,
                                "Zredroid connected successfully",
                                Toast.LENGTH_LONG
                            ).show()

                            showLocationSetupDialog()

                        } else {
                            showConnectionError(
                                json.optString(
                                    "error",
                                    "Connection failed. Try again."
                                )
                            )
                        }
                    }

                } catch (e: Exception) {
                    runOnUiThread {
                        showConnectionError(
                            e.localizedMessage
                                ?: "Network error."
                        )
                    }
                }
            }
        }
    }

    private fun showLocationSetupDialog() {
        AlertDialog.Builder(this)
            .setTitle("Enable Location Sharing?")
            .setMessage(
                "Your device is now connected to Zradroid.\n\n" +
                "Would you like to configure location sharing? " +
                "Your location will only be shared after you " +
                "enable the feature and grant the required permissions."
            )
            .setPositiveButton("Set Up Location") { _, _ ->
                startActivity(
                    Intent(
                        this@MainActivity,
                        LocationSharingActivity::class.java
                    )
                )
            }
            .setNegativeButton("Later", null)
            .setCancelable(false)
            .show()
    }

    private fun disconnectAndSignOut(button: Button) {
        val prefs = getSharedPreferences(
            PREFS_NAME,
            MODE_PRIVATE
        )

        val deviceToken = prefs.getString(
            "device_token",
            null
        )

        if (deviceToken.isNullOrBlank()) {
            finishLocalSignOut()
            return
        }

        button.isEnabled = false
        button.text = "Disconnecting..."

        statusText.text =
            "Disconnecting this device from Zradroid..."

        statusText.setTextColor(MUTED)

        executor.execute {
            var success = false
            var errorMessage = "Unable to disconnect device."

            try {
                val connection =
                    URL(DISCONNECT_API_URL).openConnection()
                        as HttpURLConnection

                connection.requestMethod = "POST"
                connection.connectTimeout = 20000
                connection.readTimeout = 20000

                connection.setRequestProperty(
                    "Authorization",
                    "Bearer $deviceToken"
                )

                connection.setRequestProperty(
                    "Content-Type",
                    "application/json"
                )

                val responseCode =
                    connection.responseCode

                val stream =
                    if (responseCode in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }

                val response = stream?.bufferedReader()?.use {
                    it.readText()
                } ?: ""

                connection.disconnect()

                val json = JSONObject(response)

                success =
                    responseCode in 200..299 &&
                    json.optBoolean("success")

                if (!success) {
                    errorMessage = json.optString(
                        "error",
                        errorMessage
                    )
                }

            } catch (e: Exception) {
                errorMessage =
                    e.localizedMessage
                        ?: "Network error. Try again."
            }

            runOnUiThread {
                if (success) {
                    finishLocalSignOut()
                } else {
                    button.isEnabled = true
                    button.text = "Sign Out"

                    statusText.text = errorMessage
                    statusText.setTextColor(
                        0xFFFF7777.toInt()
                    )

                    Toast.makeText(
                        this@MainActivity,
                        "Disconnect failed. Device is still connected.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun finishLocalSignOut() {
        RemoteCameraWorkScheduler.stop(this)

        val prefs = getSharedPreferences(
            PREFS_NAME,
            MODE_PRIVATE
        )

        prefs.edit()
            .remove("device_id")
            .remove("device_token")
            .remove("device_name")
            .putBoolean("remote_camera_consent", false)
            .apply()

        auth.signOut()

        GoogleSignIn.getClient(
            this,
            GoogleSignInOptions.Builder(
                GoogleSignInOptions.DEFAULT_SIGN_IN
            ).build()
        ).signOut()

        showWelcomeScreen()

        Toast.makeText(
            this,
            "Device disconnected. Sign in and pair again to reconnect.",
            Toast.LENGTH_LONG
        ).show()
    }

    private fun showConnectionError(message: String) {
        connectButton.isEnabled = true
        connectButton.text = "Connect Device"

        statusText.text = message
        statusText.setTextColor(0xFFFF7777.toInt())
    }

    private fun startGoogleSignIn() {
        val options = GoogleSignInOptions.Builder(
            GoogleSignInOptions.DEFAULT_SIGN_IN
        )
            .requestIdToken(
                getString(R.string.default_web_client_id)
            )
            .requestEmail()
            .build()

        val client = GoogleSignIn.getClient(
            this,
            options
        )

        googleButton.isEnabled = false
        googleButton.text = "Opening Google..."

        startActivityForResult(
            client.signInIntent,
            RC_SIGN_IN
        )
    }

    @Deprecated("Using activity result for Google Sign-In")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(
            requestCode,
            resultCode,
            data
        )

        if (requestCode != RC_SIGN_IN) return

        try {
            val task =
                GoogleSignIn.getSignedInAccountFromIntent(data)

            val account =
                task.getResult(ApiException::class.java)

            val credential =
                GoogleAuthProvider.getCredential(
                    account.idToken,
                    null
                )

            auth.signInWithCredential(credential)
                .addOnCompleteListener(this) { result ->

                    if (result.isSuccessful) {
                        showPostLoginScreen()

                        Toast.makeText(
                            this,
                            "Google sign-in successful",
                            Toast.LENGTH_SHORT
                        ).show()

                    } else {
                        googleButton.isEnabled = true
                        googleButton.text =
                            "Continue with Google"

                        statusText.text =
                            result.exception?.localizedMessage
                                ?: "Authentication failed."
                    }
                }

        } catch (e: ApiException) {
            googleButton.isEnabled = true
            googleButton.text = "Continue with Google"

            statusText.text =
                "Google sign-in failed: ${e.statusCode}"
        }
    }

    private fun updateLoginState() {
        if (auth.currentUser != null) {
            showPostLoginScreen()
        }
    }

    private fun addLogo() {
        val logo = TextView(this).apply {
            text = "Z"
            textSize = 42f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER

            background = roundedBackground(
                intArrayOf(CYAN, PURPLE),
                28
            )
        }

        contentLayout.addView(
            logo,
            LinearLayout.LayoutParams(
                dp(86),
                dp(86)
            ).apply {
                bottomMargin = dp(24)
            }
        )
    }

    private fun createCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(22),
                dp(25),
                dp(22),
                dp(24)
            )

            background = roundedBackground(
                intArrayOf(
                    CARD,
                    0xFF19243D.toInt()
                ),
                22
            )
        }
    }

    private fun addText(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean
    ) {
        val view = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER

            if (bold) {
                typeface = Typeface.DEFAULT_BOLD
            }

            setPadding(
                0,
                dp(5),
                0,
                dp(8)
            )
        }

        contentLayout.addView(
            view,
            matchWrap()
        )
    }

    private fun addCardText(
        parent: LinearLayout,
        value: String,
        size: Float,
        color: Int,
        bold: Boolean,
        top: Int = 0
    ): TextView {

        val view = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)

            if (bold) {
                typeface = Typeface.DEFAULT_BOLD
            }

            setLineSpacing(
                dp(4).toFloat(),
                1f
            )
        }

        parent.addView(
            view,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(top)
            }
        )

        return view
    }

    private fun matchWrap() =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

    private fun buttonParams() =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(54)
        )

    private fun roundedBackground(
        colors: IntArray,
        radius: Int
    ): GradientDrawable {

        return GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            colors
        ).apply {
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun dp(value: Int): Int =
        (
            value * resources.displayMetrics.density
        ).toInt()

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
