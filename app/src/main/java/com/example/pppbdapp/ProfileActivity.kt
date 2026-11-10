package com.example.pppbdapp

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible

@Suppress("DEPRECATION")
class ProfileActivity : AppCompatActivity() {

    private lateinit var logoutDialogOverlay: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_profile)

        val headerProfile = findViewById<View>(R.id.headerProfile)
        val bottomNavigationContainer = findViewById<View>(R.id.bottomNavigationContainer)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.profileRoot)) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            headerProfile.setPadding(
                dpToPx(18),
                systemBars.top + dpToPx(22),
                dpToPx(18),
                dpToPx(14)
            )
            bottomNavigationContainer.setPadding(0, 0, 0, systemBars.bottom)
            insets
        }

        bindUserProfile()
        setupClickListeners()
    }

    private fun bindUserProfile() {
        val userName = GoogleAuthManager.getUserName(this)
        val userEmail = GoogleAuthManager.getUserEmail(this)
        val initial = userName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "H"

        findViewById<TextView>(R.id.tvUserAvatar).text = initial
        findViewById<TextView>(R.id.tvUserName).text = userName
        findViewById<TextView>(R.id.tvUserEmail).text = userEmail
    }

    private fun setupClickListeners() {
        logoutDialogOverlay = findViewById(R.id.logoutDialogOverlay)

        findViewById<View>(R.id.btnMenuInfoProfil).setOnClickListener {
            Toast.makeText(this, getString(R.string.profile_menu_info), Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnMenuWaitingList).setOnClickListener {
            Toast.makeText(this, getString(R.string.profile_menu_waiting_list), Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnMenuPengaturan).setOnClickListener {
            Toast.makeText(this, getString(R.string.profile_menu_settings), Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnEditProfile).setOnClickListener {
            Toast.makeText(this, getString(R.string.profile_btn_edit), Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnLogout).setOnClickListener {
            logoutDialogOverlay.visibility = View.VISIBLE
        }

        findViewById<View>(R.id.btnCancelLogout).setOnClickListener {
            logoutDialogOverlay.visibility = View.GONE
        }

        logoutDialogOverlay.setOnClickListener {
            logoutDialogOverlay.visibility = View.GONE
        }

        findViewById<View>(R.id.btnConfirmLogout).setOnClickListener {
            GoogleAuthManager.clearSession(this) {
                val intent = Intent(this, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_SKIP_SPLASH, true)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                finish()
            }
        }

        // Bottom Navigation
        findViewById<View>(R.id.navHome).setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            }
            startActivity(intent)
            overridePendingTransition(0, 0)
        }

        findViewById<View>(R.id.navProperti).setOnClickListener {
            val intent = Intent(this, PropertiesActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            }
            startActivity(intent)
            overridePendingTransition(0, 0)
        }

        findViewById<View>(R.id.navSewaan).setOnClickListener {
            Toast.makeText(this, getString(R.string.nav_sewaan), Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.navProfile).setOnClickListener {
            // Already on Profile
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (logoutDialogOverlay.isVisible) {
                    logoutDialogOverlay.visibility = View.GONE
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }
}
