package com.example.pppbdapp

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.GriyaApi
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes

@Suppress("DEPRECATION")
class MainActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SKIP_SPLASH = "extra_skip_splash"
        const val EXTRA_PROMPT_MESSAGE = "extra_prompt_message"
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val smoothInterpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)

    private lateinit var tvLoginError: TextView
    private lateinit var pbLoginLoading: ProgressBar
    private lateinit var btnGoogleLogin: View
    private lateinit var btnExploreGuest: View

    private val googleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            val idToken = account.idToken
            if (idToken.isNullOrBlank()) {
                setLoading(false)
                showError("ID Token Google tidak tersedia. Pastikan koneksi Google Play Services aktif.")
                return@registerForActivityResult
            }
            verifyTokenWithBackend(idToken)
        } catch (e: ApiException) {
            setLoading(false)
            val msg = when (e.statusCode) {
                GoogleSignInStatusCodes.SIGN_IN_CANCELLED,
                CommonStatusCodes.CANCELED -> "Login Google dibatalkan. Silakan pilih akun Google untuk masuk."
                CommonStatusCodes.NETWORK_ERROR -> "Koneksi internet bermasalah saat menghubungi Google."
                CommonStatusCodes.DEVELOPER_ERROR -> "Konfigurasi SHA-1 / Package OAuth belum sinkron di Google Cloud Console (kode 10)."
                else -> "Autentikasi Google gagal (kode ${e.statusCode})."
            }
            showError(msg)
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
        tvLoginError = findViewById(R.id.tvLoginError)
        pbLoginLoading = findViewById(R.id.pbLoginLoading)
        btnGoogleLogin = findViewById(R.id.btnGoogleLogin)
        btnExploreGuest = findViewById(R.id.btnExploreGuest)

        ViewCompat.setOnApplyWindowInsetsListener(mainRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        intent.getStringExtra(EXTRA_PROMPT_MESSAGE)?.takeIf { it.isNotBlank() }?.let {
            showError(it)
        }

        btnGoogleLogin.setOnClickListener {
            tvLoginError.visibility = View.GONE
            setLoading(true)
            val client = GoogleAuthManager.getGoogleSignInClient(this)
            // Sign out cached picker selection first so the user can choose any Google account cleanly.
            client.signOut().addOnCompleteListener {
                googleSignInLauncher.launch(client.signInIntent)
            }
        }

        btnExploreGuest.setOnClickListener {
            navigateToHome()
        }

        findViewById<View>(R.id.btnLoginServerSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        val skipSplash = intent.getBooleanExtra(EXTRA_SKIP_SPLASH, false) || savedInstanceState != null
        val animScale = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

        if (skipSplash || animScale == 0f) {
            if (GoogleAuthManager.isLoggedIn(this)) {
                routeLoggedInUser()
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

    private fun verifyTokenWithBackend(idToken: String) {
        setLoading(true)
        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.loginWithGoogleSync(ctx, idToken) },
            onComplete = { res ->
                setLoading(false)
                when (res) {
                    is ApiResult.Success -> {
                        val payload = res.data
                        if (payload.user.role.equals("admin", ignoreCase = true)) {
                            GoogleAuthManager.getGoogleSignInClient(this).signOut()
                            showError(
                                "Akun ini terdaftar sebagai Admin. Aplikasi Android khusus untuk Penyewa, silakan gunakan Website Griya Kinasih untuk panel Admin."
                            )
                            return@runAsync
                        }
                        GoogleAuthManager.saveAuthPayload(this, payload)
                        routeLoggedInUser()
                    }
                    is ApiResult.Error -> {
                        showError(res.message)
                    }
                }
            }
        )
    }

    private fun routeLoggedInUser() {
        if (!GoogleAuthManager.isWhatsappVerified(this)) {
            val intent = Intent(this, WhatsAppVerificationActivity::class.java)
            startActivity(intent)
            finish()
        } else {
            navigateToHome()
        }
    }

    private fun setLoading(loading: Boolean) {
        pbLoginLoading.visibility = if (loading) View.VISIBLE else View.GONE
        btnGoogleLogin.isEnabled = !loading
        btnGoogleLogin.alpha = if (loading) 0.6f else 1f
        btnExploreGuest.isEnabled = !loading
    }

    private fun showError(msg: String) {
        tvLoginError.text = msg
        tvLoginError.visibility = View.VISIBLE
    }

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

            brandContainer.translationY = bottomOffsetY
            brandContainer.scaleX = 1f
            brandContainer.scaleY = 1f
            brandContainer.alpha = 0f

            mainHandler.postDelayed({
                if (isFinishing || isDestroyed) return@postDelayed
                brandContainer.animate()
                    .translationY(centerOffsetY)
                    .alpha(1f)
                    .setDuration(420L)
                    .setInterpolator(smoothInterpolator)
                    .start()
            }, 220L)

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

            mainHandler.postDelayed({
                if (isFinishing || isDestroyed) return@postDelayed
                brandContainer.animate()
                    .translationY(0f)
                    .setDuration(460L)
                    .setInterpolator(smoothInterpolator)
                    .start()
            }, 2280L)

            mainHandler.postDelayed({
                if (isFinishing || isDestroyed) return@postDelayed
                if (GoogleAuthManager.isLoggedIn(this)) {
                    routeLoggedInUser()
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
