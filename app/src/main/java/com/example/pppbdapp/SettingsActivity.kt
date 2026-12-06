package com.example.pppbdapp

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.GriyaApi

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContentView(R.layout.activity_settings)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        val tvOAuthSummary = findViewById<TextView>(R.id.tvSettingsOAuthSummary)
        val etServerUrl = findViewById<EditText>(R.id.etServerUrl)
        val tvTestStatus = findViewById<TextView>(R.id.tvServerTestStatus)

        tvOAuthSummary.text = buildString {
            append("Package: ${applicationContext.packageName}\n")
            append("Status Login: ${if (GoogleAuthManager.isLoggedIn(this@SettingsActivity)) "Aktif (${GoogleAuthManager.getUserEmail(this@SettingsActivity)})" else "Tamu (Belum Login)"}\n")
            append("Google SSO Client: Terkonfigurasi")
        }

        etServerUrl.setText(GriyaApi.getBaseUrl(this))

        findViewById<View>(R.id.btnSaveAndTestServer).setOnClickListener {
            val raw = etServerUrl.text.toString().trim().trimEnd('/')
            if (!raw.startsWith("http://") && !raw.startsWith("https://")) {
                tvTestStatus.setBackgroundResource(R.drawable.bg_unavail_card)
                tvTestStatus.setTextColor(ContextCompat.getColor(this, R.color.danger_800))
                tvTestStatus.text = "URL wajib diawali http:// atau https://"
                tvTestStatus.visibility = View.VISIBLE
                return@setOnClickListener
            }

            GriyaApi.setCustomBaseUrl(this, raw)
            tvTestStatus.setBackgroundResource(R.drawable.bg_avail_card)
            tvTestStatus.setTextColor(ContextCompat.getColor(this, R.color.brand_800))
            tvTestStatus.text = "Menguji koneksi ke $raw..."
            tvTestStatus.visibility = View.VISIBLE

            GriyaApi.runAsync(
                activity = this,
                context = this,
                block = { _ ->
                    if (GriyaApi.probeBaseUrlSync(raw)) {
                        ApiResult.Success(true)
                    } else {
                        ApiResult.Error(0, "Server $raw belum merespons. Pastikan php artisan serve aktif.")
                    }
                },
                onComplete = { res ->
                    when (res) {
                        is ApiResult.Success -> {
                            tvTestStatus.setBackgroundResource(R.drawable.bg_avail_card)
                            tvTestStatus.setTextColor(ContextCompat.getColor(this, R.color.brand_800))
                            tvTestStatus.text = "Berhasil terhubung ke server Griya Kinasih ($raw)."
                        }
                        is ApiResult.Error -> {
                            tvTestStatus.setBackgroundResource(R.drawable.bg_unavail_card)
                            tvTestStatus.setTextColor(ContextCompat.getColor(this, R.color.danger_800))
                            tvTestStatus.text = res.message
                        }
                    }
                }
            )
        }

        findViewById<View>(R.id.btnResetAutoServer).setOnClickListener {
            GriyaApi.setCustomBaseUrl(this, "")
            val autoUrl = GriyaApi.getDefaultBaseUrl()
            etServerUrl.setText(autoUrl)
            Toast.makeText(this, "Deteksi otomatis aktif ($autoUrl)", Toast.LENGTH_SHORT).show()
        }
    }
}
