package com.example.pppbdapp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.WhatsAppVerificationSession

class WhatsAppVerificationActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_IS_CHANGE_MODE = "extra_is_change_mode"
    }

    private val pollHandler = Handler(Looper.getMainLooper())
    private var isChangeMode = false
    private var activeSession: WhatsAppVerificationSession? = null
    private var lastSubmittedPhone: String = ""
    private var isPollingActive = false
    private var keepBackgroundPollUntil: Long = 0L

    private lateinit var pbWaLoading: ProgressBar
    private lateinit var layoutWaForm: View
    private lateinit var layoutWaPending: View
    private lateinit var layoutWaSuccess: View
    private lateinit var layoutWaFailed: View

    private lateinit var tvWaFormError: TextView
    private lateinit var etWaName: EditText
    private lateinit var etWaPhone: EditText
    private lateinit var tvWaTargetNumber: TextView
    private lateinit var tvWaTokenCode: TextView
    private lateinit var tvWaBotInfo: TextView
    private lateinit var tvWaHintStatus: TextView
    private lateinit var tvWaVerifiedNumber: TextView
    private lateinit var tvWaFailedReason: TextView
    private lateinit var btnWaFinishSuccess: TextView

    private val autoPollRunnable = object : Runnable {
        override fun run() {
            if (isFinishing || isDestroyed) return
            val allowBg = System.currentTimeMillis() < keepBackgroundPollUntil
            if (!isPollingActive && !allowBg) return
            val verId = activeSession?.verificationId
            if (!verId.isNullOrBlank() && layoutWaPending.visibility == View.VISIBLE) {
                checkVerificationStatus(silent = true)
                pollHandler.postDelayed(this, 3000L)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContentView(R.layout.activity_whatsapp_verification)

        isChangeMode = intent.getBooleanExtra(EXTRA_IS_CHANGE_MODE, false)

        pbWaLoading = findViewById(R.id.pbWaLoading)
        layoutWaForm = findViewById(R.id.layoutWaForm)
        layoutWaPending = findViewById(R.id.layoutWaPending)
        layoutWaSuccess = findViewById(R.id.layoutWaSuccess)
        layoutWaFailed = findViewById(R.id.layoutWaFailed)

        tvWaFormError = findViewById(R.id.tvWaFormError)
        etWaName = findViewById(R.id.etWaName)
        etWaPhone = findViewById(R.id.etWaPhone)
        tvWaTargetNumber = findViewById(R.id.tvWaTargetNumber)
        tvWaTokenCode = findViewById(R.id.tvWaTokenCode)
        tvWaBotInfo = findViewById(R.id.tvWaBotInfo)
        tvWaHintStatus = findViewById(R.id.tvWaHintStatus)
        tvWaVerifiedNumber = findViewById(R.id.tvWaVerifiedNumber)
        tvWaFailedReason = findViewById(R.id.tvWaFailedReason)
        btnWaFinishSuccess = findViewById(R.id.btnWaFinishSuccess)

        etWaName.setText(GoogleAuthManager.getUserName(this))
        val existingPhone = GoogleAuthManager.getRawUserPhone(this)
        if (!isChangeMode && existingPhone.isNotBlank()) {
            etWaPhone.setText(existingPhone)
        }

        if (isChangeMode) {
            findViewById<TextView>(R.id.tvWaHeaderTitle).text = "Ubah Nomor WhatsApp"
            findViewById<TextView>(R.id.tvWaFormHeading).text = "Verifikasi Nomor WhatsApp Baru"
            findViewById<View>(R.id.btnSkipWaToExplore).visibility = View.GONE
            btnWaFinishSuccess.text = "Kembali ke Profil"
        }

        findViewById<View>(R.id.btnBack).setOnClickListener {
            if (isChangeMode) {
                finish()
            } else {
                navigateHome()
            }
        }

        findViewById<View>(R.id.btnSkipWaToExplore).setOnClickListener {
            navigateHome()
        }

        findViewById<View>(R.id.btnStartWaVerification).setOnClickListener {
            submitStartVerification()
        }

        findViewById<View>(R.id.btnCopyToken).setOnClickListener {
            val token = activeSession?.token.orEmpty()
            if (token.isNotBlank()) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Kode Verifikasi Griya Kinasih", token))
                Toast.makeText(this, "Kode $token disalin ke papan klip", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<View>(R.id.btnOpenWhatsAppBot).setOnClickListener {
            openWhatsAppToSendToken()
        }

        findViewById<View>(R.id.btnCheckWaStatus).setOnClickListener {
            checkVerificationStatus(silent = false)
        }

        findViewById<View>(R.id.btnChangeWaNumber).setOnClickListener {
            cancelPendingAndShowForm()
        }

        findViewById<View>(R.id.btnRegenerateWaToken).setOnClickListener {
            if (lastSubmittedPhone.isNotBlank()) {
                etWaPhone.setText(lastSubmittedPhone)
                submitStartVerification()
            } else {
                showOnlyState(layoutWaForm)
            }
        }

        findViewById<View>(R.id.btnFailedEditNumber).setOnClickListener {
            cancelPendingAndShowForm()
        }

        btnWaFinishSuccess.setOnClickListener {
            if (isChangeMode) {
                finish()
            } else {
                navigateHome()
            }
        }

        if (!isChangeMode) {
            loadInitialVerificationState()
        }
    }

    override fun onResume() {
        super.onResume()
        isPollingActive = true
        if (layoutWaPending.visibility == View.VISIBLE && activeSession != null) {
            checkVerificationStatus(silent = true)
            pollHandler.removeCallbacks(autoPollRunnable)
            pollHandler.postDelayed(autoPollRunnable, 3000L)
        }
    }

    override fun onPause() {
        isPollingActive = false
        if (System.currentTimeMillis() >= keepBackgroundPollUntil) {
            pollHandler.removeCallbacks(autoPollRunnable)
        }
        super.onPause()
    }

    override fun onDestroy() {
        keepBackgroundPollUntil = 0L
        pollHandler.removeCallbacks(autoPollRunnable)
        super.onDestroy()
    }

    private fun loadInitialVerificationState() {
        pbWaLoading.visibility = View.VISIBLE
        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getWhatsAppStatusSync(ctx) },
            onComplete = { res ->
                pbWaLoading.visibility = View.GONE
                if (res is ApiResult.Success) {
                    if (GoogleAuthManager.isWhatsappVerified(this) && !isChangeMode) {
                        navigateHome()
                        return@runAsync
                    }
                    val ver = res.data
                    if (ver != null) {
                        applySessionToUi(ver)
                    }
                }
            }
        )
    }

    private fun submitStartVerification() {
        val name = etWaName.text.toString().trim()
        val phone = etWaPhone.text.toString().trim()
        tvWaFormError.visibility = View.GONE

        if (name.length < 2) {
            showFormError("Nama lengkap wajib diisi minimal 2 karakter.")
            return
        }
        if (phone.isBlank()) {
            showFormError("Nomor WhatsApp wajib diisi.")
            return
        }
        val cleanDigits = phone.replace(Regex("[\\s\\-.()]"), "")
        if (!Regex("^(?:\\+?62|0)(8[0-9]{8,11})$").matches(cleanDigits)) {
            showFormError("Format nomor tidak valid. Gunakan 08 diikuti 8-11 digit.")
            return
        }

        lastSubmittedPhone = phone
        pbWaLoading.visibility = View.VISIBLE
        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.startWhatsAppVerificationSync(ctx, name, phone) },
            onComplete = { res ->
                pbWaLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        applySessionToUi(res.data)
                    }
                    is ApiResult.Error -> {
                        showFormError(res.message)
                    }
                }
            }
        )
    }

    private fun checkVerificationStatus(silent: Boolean) {
        if (!silent) pbWaLoading.visibility = View.VISIBLE
        val verId = activeSession?.verificationId
        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.checkWhatsAppVerificationSync(ctx, verId) },
            onComplete = { res ->
                if (!silent) pbWaLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        applySessionToUi(res.data)
                        if (!silent && res.data.status == "pending") {
                            Toast.makeText(
                                this,
                                res.data.hintMessage.ifBlank { "Belum ada pesan masuk dari nomor Anda." },
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    is ApiResult.Error -> {
                        if (!silent) {
                            Toast.makeText(this, res.message, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        )
    }

    private fun cancelPendingAndShowForm() {
        val verId = activeSession?.verificationId
        pollHandler.removeCallbacks(autoPollRunnable)
        activeSession = null
        showOnlyState(layoutWaForm)
        if (!verId.isNullOrBlank()) {
            GriyaApi.runAsync(
                activity = this,
                context = this,
                block = { ctx -> GriyaApi.cancelWhatsAppVerificationSync(ctx, verId) },
                onComplete = {}
            )
        }
    }

    private fun applySessionToUi(session: WhatsAppVerificationSession) {
        activeSession = session
        if (session.phoneNumber.isNotBlank()) {
            lastSubmittedPhone = session.phoneNumber
        }
        when (session.status.lowercase()) {
            "verified" -> {
                keepBackgroundPollUntil = 0L
                pollHandler.removeCallbacks(autoPollRunnable)
                tvWaVerifiedNumber.text =
                    "Nomor WhatsApp ${session.phoneNumber.ifBlank { GoogleAuthManager.getUserPhone(this) }} berhasil diverifikasi."
                showOnlyState(layoutWaSuccess)
            }
            "failed", "expired" -> {
                keepBackgroundPollUntil = 0L
                pollHandler.removeCallbacks(autoPollRunnable)
                tvWaFailedReason.text = session.failureReason
                    ?: session.hintMessage.ifBlank {
                        "Token verifikasi sudah melewati batas 15 menit atau kode tidak sesuai."
                    }
                showOnlyState(layoutWaFailed)
            }
            "pending" -> {
                tvWaTargetNumber.text = "Nomor Anda: ${session.phoneNumber}"
                tvWaTokenCode.text = session.token
                tvWaBotInfo.text = "Bot OpenWA: +${session.botNumber}"
                tvWaHintStatus.text = "Status: ${session.hintMessage.ifBlank { "Menunggu pesan verifikasi masuk..." }}"
                showOnlyState(layoutWaPending)
                pollHandler.removeCallbacks(autoPollRunnable)
                if (isPollingActive || System.currentTimeMillis() < keepBackgroundPollUntil) {
                    pollHandler.postDelayed(autoPollRunnable, 3000L)
                }
            }
            else -> {
                showOnlyState(layoutWaForm)
            }
        }
    }

    private fun openWhatsAppToSendToken() {
        val session = activeSession ?: return
        // Keep polling active for 3 minutes while user is inside WhatsApp so OpenWA v5 replies promptly.
        keepBackgroundPollUntil = System.currentTimeMillis() + 180_000L
        pollHandler.removeCallbacks(autoPollRunnable)
        pollHandler.postDelayed(autoPollRunnable, 3000L)
        val url = session.waUrl.ifBlank {
            val bot = session.botNumber.ifBlank { BuildConfig.OPENWA_BOT_NUMBER }
            val msg = session.messageText.ifBlank {
                "Halo Griya Kinasih, kode verifikasi saya: ${session.token}"
            }
            "https://wa.me/$bot?text=${Uri.encode(msg)}"
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "Aplikasi WhatsApp atau browser tidak ditemukan.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showFormError(msg: String) {
        tvWaFormError.text = msg
        tvWaFormError.visibility = View.VISIBLE
    }

    private fun showOnlyState(target: View) {
        layoutWaForm.visibility = if (target === layoutWaForm) View.VISIBLE else View.GONE
        layoutWaPending.visibility = if (target === layoutWaPending) View.VISIBLE else View.GONE
        layoutWaSuccess.visibility = if (target === layoutWaSuccess) View.VISIBLE else View.GONE
        layoutWaFailed.visibility = if (target === layoutWaFailed) View.VISIBLE else View.GONE
    }

    private fun navigateHome() {
        val intent = Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
        finish()
    }
}
