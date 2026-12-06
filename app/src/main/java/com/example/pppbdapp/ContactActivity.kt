package com.example.pppbdapp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.PublicSettings

class ContactActivity : AppCompatActivity() {

    private var settings = PublicSettings.fromDictionary(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContentView(R.layout.activity_contact)

        val pbLoading = findViewById<ProgressBar>(R.id.pbContactLoading)
        val tvManager = findViewById<TextView>(R.id.tvContactManagerName)
        val tvAddress = findViewById<TextView>(R.id.tvContactAddress)
        val tvPhone = findViewById<TextView>(R.id.tvContactPhone)
        val tvEmail = findViewById<TextView>(R.id.tvContactEmail)

        fun bindSettings(s: PublicSettings) {
            settings = s
            tvManager.text = s.contactName
            tvAddress.text = s.contactAddress
            tvPhone.text = s.contactPhone
            tvEmail.text = s.contactEmail
        }
        bindSettings(settings)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<View>(R.id.btnCopyContactPhone).setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Nomor Pengelola Griya Kinasih", settings.contactPhone))
            Toast.makeText(this, "Nomor ${settings.contactPhone} disalin", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnContactWhatsApp).setOnClickListener {
            UiKit.openWhatsAppChat(
                this,
                settings.contactPhone,
                "Halo ${settings.contactName}, saya ingin menanyakan informasi penyewaan di Griya Kinasih."
            )
        }

        findViewById<View>(R.id.btnContactMaps).setOnClickListener {
            UiKit.openExternalUrl(this, settings.mapsUrl)
        }

        findViewById<View>(R.id.btnContactEmail).setOnClickListener {
            try {
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${settings.contactEmail}"))
                startActivity(intent)
            } catch (_: Exception) {
                Toast.makeText(this, "Aplikasi email tidak ditemukan.", Toast.LENGTH_SHORT).show()
            }
        }

        pbLoading.visibility = View.VISIBLE
        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getPublicSettingsSync(ctx) },
            onComplete = { res ->
                pbLoading.visibility = View.GONE
                if (res is ApiResult.Success) {
                    bindSettings(res.data)
                }
            }
        )
    }
}
