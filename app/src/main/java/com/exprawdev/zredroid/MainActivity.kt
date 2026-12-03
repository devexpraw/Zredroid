
package com.exprawdev.zredroid

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider

class MainActivity : Activity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var statusText: TextView
    private lateinit var googleButton: Button
    private lateinit var contentLayout: LinearLayout

    companion object {
        private const val RC_SIGN_IN = 1001
        private const val NAVY = 0xFF0B1020.toInt()
        private const val CARD = 0xFF151D32.toInt()
        private const val CYAN = 0xFF35D6E8.toInt()
        private const val PURPLE = 0xFF9274FF.toInt()
        private const val WHITE = 0xFFF4F7FF.toInt()
        private const val MUTED = 0xFF9AA8C2.toInt()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        auth = FirebaseAuth.getInstance()
        showWelcomeScreen()
    }

    private fun showWelcomeScreen() {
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
            LinearLayout.LayoutParams(dp(86), dp(86)).apply {
                bottomMargin = dp(24)
            }
        )

        addText(
            "ZREDROID",
            27f,
            WHITE,
            true,
            Gravity.CENTER
        )

        addText(
            "Your device connection companion",
            14f,
            MUTED,
            false,
            Gravity.CENTER
        ).apply {
            setPadding(0, dp(9), 0, dp(38))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(25), dp(22), dp(24))
            background = roundedBackground(
                intArrayOf(CARD, 0xFF19243D.toInt()),
                22
            )
        }

        contentLayout.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val title = TextView(this).apply {
            text = "Welcome to Zredroid"
            textSize = 21f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(WHITE)
        }

        card.addView(title)

        val description = TextView(this).apply {
            text = "Sign in with your Google account to continue setting up your device connection."
            textSize = 14f
            setTextColor(MUTED)
            setLineSpacing(dp(5).toFloat(), 1f)
            setPadding(0, dp(12), 0, dp(24))
        }

        card.addView(description)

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
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener {
                startGoogleSignIn()
            }
        }

        card.addView(
            googleButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(54)
            )
        )

        statusText = TextView(this).apply {
            text = "Not signed in"
            textSize = 13f
            setTextColor(MUTED)
            gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, 0)
        }

        card.addView(statusText)

        addText(
            "Secure sign-in powered by Firebase",
            12f,
            MUTED,
            false,
            Gravity.CENTER
        ).apply {
            setPadding(0, dp(28), 0, 0)
        }

        updateLoginState()
    }

    private fun addText(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean,
        gravityValue: Int
    ): TextView {
        val view = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = gravityValue

            if (bold) {
                typeface = Typeface.DEFAULT_BOLD
            }
        }

        contentLayout.addView(
            view,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        return view
    }

    private fun startGoogleSignIn() {
        val options = GoogleSignInOptions.Builder(
            GoogleSignInOptions.DEFAULT_SIGN_IN
        )
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()

        val client = GoogleSignIn.getClient(this, options)

        googleButton.isEnabled = false
        googleButton.text = "Opening Google..."
        statusText.text = "Connecting to Google..."

        startActivityForResult(
            client.signInIntent,
            RC_SIGN_IN
        )
    }

    @Deprecated("Using activity result for Google Sign-In")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: android.content.Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == RC_SIGN_IN) {
            try {
                val task = GoogleSignIn.getSignedInAccountFromIntent(data)
                val account = task.getResult(ApiException::class.java)

                val credential = GoogleAuthProvider.getCredential(
                    account.idToken,
                    null
                )

                auth.signInWithCredential(credential)
                    .addOnCompleteListener(this) { result ->
                        googleButton.isEnabled = true
                        googleButton.text = "Continue with Google"

                        if (result.isSuccessful) {
                            updateLoginState()
                            Toast.makeText(
                                this,
                                "Google sign-in successful",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            statusText.text = "Sign-in failed. Please try again."
                            Toast.makeText(
                                this,
                                result.exception?.localizedMessage
                                    ?: "Authentication failed",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }

            } catch (e: ApiException) {
                googleButton.isEnabled = true
                googleButton.text = "Continue with Google"
                statusText.text = "Google sign-in cancelled or failed."

                Toast.makeText(
                    this,
                    "Google sign-in error: ${e.statusCode}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun updateLoginState() {
        val user = auth.currentUser

        if (user != null) {
            statusText.text = "Signed in as\n${user.email ?: "Google account"}"
            statusText.setTextColor(CYAN)
            googleButton.text = "Google Account Connected"
            googleButton.isEnabled = false
        } else {
            statusText.text = "Not signed in"
            statusText.setTextColor(MUTED)
            googleButton.text = "Continue with Google"
            googleButton.isEnabled = true
        }
    }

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

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
