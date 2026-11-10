package com.example.pppbdapp

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException

@Suppress("DEPRECATION")
class MainActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SKIP_SPLASH = "extra_skip_splash"
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val smoothInterpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)

    private val googleAccountPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            if (GoogleAuthManager.saveFromAccountPicker(this, result.data)) {
                navigateToHome()
                return@registerForActivityResult
            }
        }

        // Also handle standard GoogleSignInAccount intent payload if present
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            GoogleAuthManager.saveFromAccount(this, account)
            navigateToHome()
        } catch (_: ApiException) {
            // User canceled or closed the dialog without selecting an account
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        val mainRoot = findViewById<View>(R.id.main)
        val brandContainer = findViewById<View>(R.id.brandContainer)
        val splashLargeBrand = findViewById<View>(R.id.splashLargeBrand)
        val cardLogin = findViewById<View>(R.id.cardLogin)

        ViewCompat.setOnApplyWindowInsetsListener(mainRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        findViewById<View>(R.id.btnGoogleLogin).setOnClickListener {
            try {
                val pickerIntent = GoogleAuthManager.createAccountPickerIntent()
                googleAccountPickerLauncher.launch(pickerIntent)
            } catch (e: Exception) {
                Toast.makeText(
                    this,
                    "Gagal membuka pemilihan akun Google: ${e.localizedMessage}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val skipSplash = intent.getBooleanExtra(EXTRA_SKIP_SPLASH, false) || savedInstanceState != null
        if (skipSplash) {
            if (GoogleAuthManager.isLoggedIn(this)) {
                navigateToHome()
                return
            }
            brandContainer.alpha = 1f
            brandContainer.translationY = 0f
            splashLargeBrand.visibility = View.GONE
            cardLogin.visibility = View.VISIBLE
            cardLogin.alpha = 1f
        } else {
            runFiveStageSplashSequence(mainRoot, brandContainer, splashLargeBrand, cardLogin)
        }
    }

    /**
     * Plays the 5-stage opening splash sequence from Figma:
     * 1. Frame 33:10: Blank gradient screen (brand starts off-screen at bottom)
     * 2. Frame 33:48: Compact horizontal brand (45dp logo + GRIYA/KINASIH) glides to screen center
     * 3. Frame 33:61: Expands into large centered vertical brand (150dp logo + 24sp GRIYA/KINASIH below)
     * 4. Frame 33:74: Contracts back into compact horizontal brand in screen center
     * 5. Frame 33:87 -> 1:22: Glides upward to top header position (marginTop = 18dp), then reveals Login or Home
     */
    private fun runFiveStageSplashSequence(
        mainRoot: View,
        brandContainer: View,
        splashLargeBrand: View,
        cardLogin: View
    ) {
        brandContainer.alpha = 0f
        splashLargeBrand.alpha = 0f
        splashLargeBrand.visibility = View.INVISIBLE
        cardLogin.alpha = 0f
        cardLogin.visibility = View.INVISIBLE

        mainRoot.post {
            if (isFinishing || isDestroyed) return@post

            val centerOffsetY = (mainRoot.height / 2f) - (brandContainer.top + brandContainer.height / 2f)
            val bottomOffsetY = (mainRoot.height - brandContainer.top).toFloat()

            // Stage 1 (33:10): Start off-screen at the bottom on a blank gradient screen
            brandContainer.translationY = bottomOffsetY
            brandContainer.scaleX = 1f
            brandContainer.scaleY = 1f
            brandContainer.alpha = 0f

            // Stage 2 (33:48): Compact horizontal brand rises into the center of the screen
            mainHandler.postDelayed({
                if (isFinishing || isDestroyed) return@postDelayed
                brandContainer.animate()
                    .translationY(centerOffsetY)
                    .alpha(1f)
                    .setDuration(420L)
                    .setInterpolator(smoothInterpolator)
                    .start()
            }, 220L)

            // Stage 3 (33:61): Morphs/expands into the large centered vertical brand (150dp logo + 24sp text)
            mainHandler.postDelayed({
                if (isFinishing || isDestroyed) return@postDelayed
                brandContainer.animate()
                    .scaleX(1.35f)
                    .scaleY(1.35f)
                    .alpha(0f)
                    .setDuration(300L)
                    .setInterpolator(smoothInterpolator)
                    .start()

                splashLargeBrand.visibility = View.VISIBLE
                splashLargeBrand.scaleX = 0.55f
                splashLargeBrand.scaleY = 0.55f
                splashLargeBrand.alpha = 0f
                splashLargeBrand.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(380L)
                    .setInterpolator(smoothInterpolator)
                    .start()
            }, 860L)

            // Stage 4 (33:74): Contracts back into the compact horizontal brand in the center
            mainHandler.postDelayed({
                if (isFinishing || isDestroyed) return@postDelayed
                splashLargeBrand.animate()
                    .scaleX(0.55f)
                    .scaleY(0.55f)
                    .alpha(0f)
                    .setDuration(340L)
                    .setInterpolator(smoothInterpolator)
                    .withEndAction {
                        splashLargeBrand.visibility = View.GONE
                    }
                    .start()

                brandContainer.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(340L)
                    .setInterpolator(smoothInterpolator)
                    .start()
            }, 1720L)

            // Stage 5 (33:87): Compact horizontal brand glides upward from center to top header
            mainHandler.postDelayed({
                if (isFinishing || isDestroyed) return@postDelayed
                brandContainer.animate()
                    .translationY(0f)
                    .setDuration(460L)
                    .setInterpolator(smoothInterpolator)
                    .start()
            }, 2280L)

            // Final Stage (1:22 Login Card or HomeActivity if logged in)
            mainHandler.postDelayed({
                if (isFinishing || isDestroyed) return@postDelayed
                if (GoogleAuthManager.isLoggedIn(this)) {
                    navigateToHome()
                } else {
                    cardLogin.visibility = View.VISIBLE
                    cardLogin.translationY = dpToPx(28).toFloat()
                    cardLogin.alpha = 0f
                    cardLogin.animate()
                        .translationY(0f)
                        .alpha(1f)
                        .setDuration(360L)
                        .setInterpolator(smoothInterpolator)
                        .start()
                }
            }, 2860L)
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun navigateToHome() {
        val intent = Intent(this, HomeActivity::class.java)
        startActivity(intent)
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }
}
