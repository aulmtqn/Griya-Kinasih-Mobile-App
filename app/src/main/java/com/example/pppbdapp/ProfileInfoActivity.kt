package com.example.pppbdapp

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.GriyaApi

class ProfileInfoActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContentView(R.layout.activity_profile_info)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnInfoEditProfile).setOnClickListener {
            startActivity(Intent(this, EditProfileActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        bindInfo()
        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getProfileSync(ctx) },
            onComplete = { res ->
                if (res is ApiResult.Success) {
                    bindInfo()
                }
            }
        )
    }

    private fun bindInfo() {
        findViewById<TextView>(R.id.tvInfoName).text = GoogleAuthManager.getUserName(this)
        findViewById<TextView>(R.id.tvInfoEmail).text = GoogleAuthManager.getUserEmail(this)
        val waVerified = GoogleAuthManager.isWhatsappVerified(this)
        findViewById<TextView>(R.id.tvInfoPhone).text = if (waVerified) {
            "${GoogleAuthManager.getUserPhone(this)} (Terverifikasi OpenWA)"
        } else {
            "${GoogleAuthManager.getUserPhone(this)} (Belum terverifikasi)"
        }
        findViewById<TextView>(R.id.tvInfoStatus).text =
            "Akun Google SSO Terhubung"
    }
}
