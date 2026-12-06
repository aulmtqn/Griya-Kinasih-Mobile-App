package com.example.pppbdapp

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.ImageLoader

class ProfileActivity : AppCompatActivity() {

    private lateinit var tvAvatarInitial: TextView
    private lateinit var ivAvatarPhoto: ImageView
    private lateinit var tvUserName: TextView
    private lateinit var tvUserEmail: TextView
    private lateinit var tvGoogleBadge: TextView
    private lateinit var btnGuestLogin: View
    private lateinit var btnMenuInfo: View
    private lateinit var btnMenuWaiting: View
    private lateinit var btnMenuNotif: View
    private lateinit var divMenu1: View
    private lateinit var divMenu2: View
    private lateinit var divMenu3: View
    private lateinit var btnEditProfile: View
    private lateinit var btnLogout: View
    private lateinit var logoutOverlay: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_profile)

        val header = findViewById<View>(R.id.headerProfile)
        val bottomNav = findViewById<View>(R.id.bottomNavigationContainer)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.profileRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.setPadding(
                UiKit.dp(this, 18),
                bars.top + UiKit.dp(this, 16),
                UiKit.dp(this, 18),
                UiKit.dp(this, 14)
            )
            bottomNav.setPadding(0, 0, 0, bars.bottom)
            insets
        }

        tvAvatarInitial = findViewById(R.id.tvUserAvatarInitial)
        ivAvatarPhoto = findViewById(R.id.ivUserAvatarPhoto)
        tvUserName = findViewById(R.id.tvUserName)
        tvUserEmail = findViewById(R.id.tvUserEmail)
        tvGoogleBadge = findViewById(R.id.tvGoogleBadge)
        btnGuestLogin = findViewById(R.id.btnProfileGuestLogin)
        btnMenuInfo = findViewById(R.id.btnMenuInfoProfil)
        btnMenuWaiting = findViewById(R.id.btnMenuWaitingList)
        btnMenuNotif = findViewById(R.id.btnMenuNotifications)
        divMenu1 = findViewById(R.id.divMenu1)
        divMenu2 = findViewById(R.id.divMenu2)
        divMenu3 = findViewById(R.id.divMenu3)
        btnEditProfile = findViewById(R.id.btnEditProfile)
        btnLogout = findViewById(R.id.btnLogout)
        logoutOverlay = findViewById(R.id.logoutDialogOverlay)

        UiKit.setupBottomNav(this, UiKit.NavTab.PROFILE)

        btnGuestLogin.setOnClickListener {
            UiKit.openLoginScreen(this)
        }

        btnMenuInfo.setOnClickListener {
            startActivity(Intent(this, ProfileInfoActivity::class.java))
        }
        btnMenuWaiting.setOnClickListener {
            startActivity(Intent(this, WaitingListActivity::class.java))
        }
        btnMenuNotif.setOnClickListener {
            startActivity(Intent(this, NotificationsActivity::class.java))
        }
        findViewById<View>(R.id.btnMenuContact).setOnClickListener {
            startActivity(Intent(this, ContactActivity::class.java))
        }
        findViewById<View>(R.id.btnMenuPengaturan).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        btnEditProfile.setOnClickListener {
            startActivity(Intent(this, EditProfileActivity::class.java))
        }

        btnLogout.setOnClickListener {
            logoutOverlay.visibility = View.VISIBLE
        }
        findViewById<View>(R.id.btnCancelLogout).setOnClickListener {
            logoutOverlay.visibility = View.GONE
        }
        logoutOverlay.setOnClickListener {
            logoutOverlay.visibility = View.GONE
        }
        findViewById<View>(R.id.btnConfirmLogout).setOnClickListener {
            logoutOverlay.visibility = View.GONE
            GoogleAuthManager.clearSession(this) {
                val intent = Intent(this, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_SKIP_SPLASH, true)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                finish()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        bindProfileUi()
        if (GoogleAuthManager.isLoggedIn(this)) {
            GriyaApi.runAsync(
                activity = this,
                context = this,
                block = { ctx -> GriyaApi.getProfileSync(ctx) },
                onComplete = { res ->
                    if (res is ApiResult.Success) {
                        bindProfileUi()
                    }
                }
            )
        }
    }

    private fun bindProfileUi() {
        val loggedIn = GoogleAuthManager.isLoggedIn(this)
        if (!loggedIn) {
            ivAvatarPhoto.visibility = View.GONE
            tvAvatarInitial.text = "G"
            tvUserName.text = "Tamu Griya Kinasih"
            tvUserEmail.text = "Belum masuk ke akun Google"
            tvGoogleBadge.text = "Mode Jelajah Publik"
            tvGoogleBadge.setBackgroundResource(R.drawable.bg_badge_google)
            tvGoogleBadge.setTextColor(ContextCompat.getColor(this, R.color.brand_800))
            tvGoogleBadge.setOnClickListener(null)

            btnGuestLogin.visibility = View.VISIBLE
            btnMenuInfo.visibility = View.GONE
            btnMenuWaiting.visibility = View.GONE
            btnMenuNotif.visibility = View.GONE
            divMenu1.visibility = View.GONE
            divMenu2.visibility = View.GONE
            divMenu3.visibility = View.GONE
            btnEditProfile.visibility = View.GONE
            btnLogout.visibility = View.GONE
            return
        }

        btnGuestLogin.visibility = View.GONE
        btnMenuInfo.visibility = View.VISIBLE
        btnMenuWaiting.visibility = View.VISIBLE
        btnMenuNotif.visibility = View.VISIBLE
        divMenu1.visibility = View.VISIBLE
        divMenu2.visibility = View.VISIBLE
        divMenu3.visibility = View.VISIBLE
        btnEditProfile.visibility = View.VISIBLE
        btnLogout.visibility = View.VISIBLE

        val name = GoogleAuthManager.getUserName(this)
        tvUserName.text = name
        tvUserEmail.text = GoogleAuthManager.getUserEmail(this)
        tvAvatarInitial.text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "U"

        val avatarUrl = GoogleAuthManager.getUserAvatar(this)
        if (!avatarUrl.isNullOrBlank()) {
            ivAvatarPhoto.visibility = View.VISIBLE
            ImageLoader.load(ivAvatarPhoto, avatarUrl) { ok ->
                ivAvatarPhoto.visibility = if (ok) View.VISIBLE else View.GONE
            }
        } else {
            ivAvatarPhoto.visibility = View.GONE
        }

        if (GoogleAuthManager.isWhatsappVerified(this)) {
            tvGoogleBadge.text = "Google & WhatsApp Terverifikasi (${GoogleAuthManager.getUserPhone(this)})"
            tvGoogleBadge.setBackgroundResource(R.drawable.bg_badge_google)
            tvGoogleBadge.setTextColor(ContextCompat.getColor(this, R.color.brand_800))
            tvGoogleBadge.setOnClickListener(null)
        } else {
            tvGoogleBadge.text = "WhatsApp Belum Terverifikasi (Ketuk untuk Verifikasi)"
            tvGoogleBadge.setBackgroundResource(R.drawable.bg_status_booking_pill)
            tvGoogleBadge.setTextColor(ContextCompat.getColor(this, R.color.warning_text))
            tvGoogleBadge.setOnClickListener {
                startActivity(Intent(this, WhatsAppVerificationActivity::class.java))
            }
        }
    }
}
