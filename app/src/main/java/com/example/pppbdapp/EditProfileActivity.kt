package com.example.pppbdapp

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.ImageLoader
import java.io.File

class EditProfileActivity : AppCompatActivity() {

    private var pendingAvatarFile: File? = null

    private lateinit var pbLoading: ProgressBar
    private lateinit var tvAvatarInitial: TextView
    private lateinit var ivAvatarPreview: ImageView
    private lateinit var tvError: TextView
    private lateinit var etName: EditText
    private lateinit var tvReadOnlyEmail: TextView
    private lateinit var tvReadOnlyPhone: TextView

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            copyPickedImageToTempFile(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContentView(R.layout.activity_edit_profile)

        pbLoading = findViewById(R.id.pbEditProfile)
        tvAvatarInitial = findViewById(R.id.tvEditAvatarInitial)
        ivAvatarPreview = findViewById(R.id.ivEditAvatarPreview)
        tvError = findViewById(R.id.tvEditProfileError)
        etName = findViewById(R.id.etEditName)
        tvReadOnlyEmail = findViewById(R.id.tvReadOnlyEmail)
        tvReadOnlyPhone = findViewById(R.id.tvReadOnlyPhone)

        etName.setText(GoogleAuthManager.getUserName(this))

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<View>(R.id.btnPickAvatarPhoto).setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        findViewById<View>(R.id.btnChangePhoneViaWa).setOnClickListener {
            val intent = Intent(this, WhatsAppVerificationActivity::class.java).apply {
                putExtra(WhatsAppVerificationActivity.EXTRA_IS_CHANGE_MODE, true)
            }
            startActivity(intent)
        }

        findViewById<View>(R.id.btnSaveProfile).setOnClickListener {
            saveProfileChanges()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshReadOnlyFields()
    }

    private fun refreshReadOnlyFields() {
        val name = GoogleAuthManager.getUserName(this)
        tvAvatarInitial.text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "U"
        tvReadOnlyEmail.text = GoogleAuthManager.getUserEmail(this)
        tvReadOnlyPhone.text = GoogleAuthManager.getUserPhone(this)

        if (pendingAvatarFile == null) {
            val avatarUrl = GoogleAuthManager.getUserAvatar(this)
            if (!avatarUrl.isNullOrBlank()) {
                ivAvatarPreview.visibility = View.VISIBLE
                ImageLoader.load(ivAvatarPreview, avatarUrl) { ok ->
                    ivAvatarPreview.visibility = if (ok) View.VISIBLE else View.GONE
                }
            } else {
                ivAvatarPreview.visibility = View.GONE
            }
        }
    }

    private fun copyPickedImageToTempFile(uri: Uri) {
        try {
            val mime = contentResolver.getType(uri).orEmpty()
            val ext = when {
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                else -> "jpg"
            }
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return
            if (bytes.size > 2 * 1024 * 1024) {
                tvError.text = "Ukuran foto maksimal 2 MB. Pilih gambar yang lebih kecil."
                tvError.visibility = View.VISIBLE
                return
            }
            val file = File(cacheDir, "upload_avatar_${System.currentTimeMillis()}.$ext")
            file.writeBytes(bytes)
            pendingAvatarFile = file
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bmp != null) {
                ivAvatarPreview.setImageBitmap(bmp)
                ivAvatarPreview.visibility = View.VISIBLE
                tvError.visibility = View.GONE
            }
        } catch (e: Exception) {
            tvError.text = "Gagal membaca foto: ${e.localizedMessage}"
            tvError.visibility = View.VISIBLE
        }
    }

    private fun saveProfileChanges() {
        val newName = etName.text.toString().trim()
        tvError.visibility = View.GONE

        if (newName.length < 2) {
            tvError.text = "Nama lengkap wajib diisi minimal 2 karakter."
            tvError.visibility = View.VISIBLE
            return
        }

        pbLoading.visibility = View.VISIBLE
        val avatarToUpload = pendingAvatarFile
        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.updateProfileSync(ctx, newName, avatarToUpload) },
            onComplete = { res ->
                pbLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        Toast.makeText(this, "Profil berhasil diperbarui.", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                    is ApiResult.Error -> {
                        tvError.text = res.message
                        tvError.visibility = View.VISIBLE
                    }
                }
            }
        )
    }
}
