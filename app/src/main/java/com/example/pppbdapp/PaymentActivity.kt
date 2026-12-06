package com.example.pppbdapp

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.BillItem
import com.example.pppbdapp.network.FormatUtils
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.PaymentItem

class PaymentActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_BILL_ID = "extra_bill_id"
        const val EXTRA_RENTAL_ID = "extra_rental_id"

        fun createIntent(context: Context, billId: String, rentalId: String): Intent {
            return Intent(context, PaymentActivity::class.java).apply {
                putExtra(EXTRA_BILL_ID, billId)
                putExtra(EXTRA_RENTAL_ID, rentalId)
            }
        }
    }

    private var billId: String = ""
    private var rentalId: String = ""
    private var currentBill: BillItem? = null
    private var activePayment: PaymentItem? = null

    private lateinit var pbLoading: ProgressBar
    private lateinit var tvPayPropertyName: TextView
    private lateinit var tvPayPeriodInfo: TextView
    private lateinit var tvPayAmount: TextView

    private lateinit var layoutPayCheckout: View
    private lateinit var tvPayStatusBanner: TextView
    private lateinit var btnPayWithMidtrans: TextView
    private lateinit var btnSyncPaymentStatus: TextView
    private lateinit var layoutSimulationControls: View
    private lateinit var cardPaymentSuccess: View
    private lateinit var tvPaymentSuccessMeta: TextView
    private lateinit var btnOpenInvoice: TextView

    private lateinit var overlaySnapWebView: View
    private lateinit var webViewSnap: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContentView(R.layout.activity_payment)

        billId = intent.getStringExtra(EXTRA_BILL_ID).orEmpty()
        rentalId = intent.getStringExtra(EXTRA_RENTAL_ID).orEmpty()

        pbLoading = findViewById(R.id.pbPaymentLoading)
        tvPayPropertyName = findViewById(R.id.tvPayPropertyName)
        tvPayPeriodInfo = findViewById(R.id.tvPayPeriodInfo)
        tvPayAmount = findViewById(R.id.tvPayAmount)

        layoutPayCheckout = findViewById(R.id.layoutPayCheckout)
        tvPayStatusBanner = findViewById(R.id.tvPayStatusBanner)
        btnPayWithMidtrans = findViewById(R.id.btnPayWithMidtrans)
        btnSyncPaymentStatus = findViewById(R.id.btnSyncPaymentStatus)
        layoutSimulationControls = findViewById(R.id.layoutSimulationControls)
        cardPaymentSuccess = findViewById(R.id.cardPaymentSuccess)
        tvPaymentSuccessMeta = findViewById(R.id.tvPaymentSuccessMeta)
        btnOpenInvoice = findViewById(R.id.btnOpenInvoice)

        overlaySnapWebView = findViewById(R.id.overlaySnapWebView)
        webViewSnap = findViewById(R.id.webViewMidtransSnap)

        webViewSnap.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
        }
        webViewSnap.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString().orEmpty()
                if (url.contains("transaction_status=") || url.contains("status_code=") || url.contains("/rentals")) {
                    closeSnapOverlayAndSync()
                    return true
                }
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    UiKit.openExternalUrl(this@PaymentActivity, url)
                    return true
                }
                return false
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (overlaySnapWebView.visibility == View.VISIBLE) {
                    closeSnapOverlayAndSync()
                } else {
                    finish()
                }
            }
        })

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        btnPayWithMidtrans.setOnClickListener {
            initiateMidtransPayment()
        }

        btnSyncPaymentStatus.setOnClickListener {
            syncActivePayment()
        }

        findViewById<View>(R.id.btnCloseSnapAndSync).setOnClickListener {
            closeSnapOverlayAndSync()
        }

        findViewById<View>(R.id.btnSnapOpenBrowser).setOnClickListener {
            val redirect = activePayment?.redirectUrl
            if (!redirect.isNullOrBlank()) {
                UiKit.openExternalUrl(this, redirect)
            }
        }

        findViewById<View>(R.id.btnSimSuccess).setOnClickListener {
            runSimulation("success")
        }
        findViewById<View>(R.id.btnSimFail).setOnClickListener {
            runSimulation("failed")
        }

        btnOpenInvoice.setOnClickListener {
            val payId = activePayment?.id
                ?: currentBill?.payments?.firstOrNull { it.isSuccess }?.id
            if (!payId.isNullOrBlank()) {
                startActivity(InvoiceActivity.createIntent(this, payId))
            } else {
                Toast.makeText(this, "ID pembayaran lunas belum ditemukan.", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<View>(R.id.btnGoToRentalDetail).setOnClickListener {
            val rId = rentalId.ifBlank { currentBill?.rentalId.orEmpty() }
            if (rId.isNotBlank()) {
                startActivity(RentalDetailActivity.createIntent(this, rId))
                finish()
            }
        }

        findViewById<View>(R.id.btnGoToHome).setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(intent)
            finish()
        }

        loadBillInformation()
    }

    override fun onResume() {
        super.onResume()
        if (activePayment != null && overlaySnapWebView.visibility != View.VISIBLE) {
            syncActivePayment(silent = true)
        }
    }

    private fun loadBillInformation() {
        if (billId.isBlank()) {
            tvPayPropertyName.text = "Tagihan tidak ditemukan"
            return
        }
        pbLoading.visibility = View.VISIBLE
        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getBillDetailSync(ctx, billId) },
            onComplete = { res ->
                pbLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        val bill = res.data
                        currentBill = bill
                        if (rentalId.isBlank()) rentalId = bill.rentalId
                        tvPayPropertyName.text = bill.propertyName.ifBlank { "Tagihan Sewa Griya Kinasih" }
                        tvPayPeriodInfo.text =
                            "Periode ${FormatUtils.formatDate(bill.periodStart)} s/d ${FormatUtils.formatDate(bill.periodEnd)} • Jatuh tempo ${FormatUtils.formatDate(bill.dueDate)}"
                        tvPayAmount.text = FormatUtils.rupiah(bill.amount)

                        val latestPay = bill.payments.firstOrNull()
                        if (latestPay != null) {
                            activePayment = latestPay
                        }

                        if (bill.isPaid || latestPay?.isSuccess == true) {
                            showSuccessState(latestPay)
                        } else if (bill.status.equals("batal", ignoreCase = true)) {
                            tvPayStatusBanner.text = "Tagihan ini sudah dibatalkan karena melewati batas waktu pembayaran 24 jam."
                            tvPayStatusBanner.visibility = View.VISIBLE
                            btnPayWithMidtrans.visibility = View.GONE
                        } else if (latestPay != null && latestPay.isPending) {
                            btnSyncPaymentStatus.visibility = View.VISIBLE
                            btnPayWithMidtrans.text = "Lanjutkan Pembayaran Midtrans"
                            if (latestPay.isSimulated) {
                                layoutSimulationControls.visibility = View.VISIBLE
                            }
                        } else if (latestPay != null && !latestPay.isSuccess) {
                            tvPayStatusBanner.text =
                                "Pembayaran sebelumnya berstatus ${FormatUtils.paymentStatusLabel(latestPay.status)}. Silakan klik Bayar Ulang."
                            tvPayStatusBanner.visibility = View.VISIBLE
                            btnPayWithMidtrans.text = "Bayar Ulang via Midtrans"
                        }
                    }
                    is ApiResult.Error -> {
                        tvPayStatusBanner.text = res.message
                        tvPayStatusBanner.visibility = View.VISIBLE
                    }
                }
            }
        )
    }

    private fun initiateMidtransPayment() {
        val existingPending = activePayment?.takeIf { it.isPending && !it.redirectUrl.isNullOrBlank() }
        if (existingPending != null && !existingPending.redirectUrl.isNullOrBlank()) {
            openSnapOverlay(existingPending.redirectUrl)
            return
        }

        pbLoading.visibility = View.VISIBLE
        btnPayWithMidtrans.isEnabled = false
        tvPayStatusBanner.visibility = View.GONE

        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.createPaymentSync(ctx, billId) },
            onComplete = { res ->
                pbLoading.visibility = View.GONE
                btnPayWithMidtrans.isEnabled = true
                when (res) {
                    is ApiResult.Success -> {
                        val pay = res.data
                        activePayment = pay
                        btnSyncPaymentStatus.visibility = View.VISIBLE
                        if (pay.isSuccess) {
                            showSuccessState(pay)
                        } else if (pay.isSimulated) {
                            layoutSimulationControls.visibility = View.VISIBLE
                            Toast.makeText(
                                this,
                                "Transaksi simulasi siap. Pilih Simulasi Lunas atau Simulasi Gagal.",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else if (!pay.redirectUrl.isNullOrBlank()) {
                            openSnapOverlay(pay.redirectUrl)
                        } else {
                            tvPayStatusBanner.text = "Transaksi dibuat (${pay.transactionId}). Silakan cek status pembayaran."
                            tvPayStatusBanner.visibility = View.VISIBLE
                        }
                    }
                    is ApiResult.Error -> {
                        tvPayStatusBanner.text = res.message
                        tvPayStatusBanner.visibility = View.VISIBLE
                    }
                }
            }
        )
    }

    private fun openSnapOverlay(redirectUrl: String) {
        overlaySnapWebView.visibility = View.VISIBLE
        webViewSnap.loadUrl(redirectUrl)
    }

    private fun closeSnapOverlayAndSync() {
        webViewSnap.stopLoading()
        overlaySnapWebView.visibility = View.GONE
        syncActivePayment(silent = false)
    }

    private fun syncActivePayment(silent: Boolean = false) {
        val pay = activePayment ?: run {
            loadBillInformation()
            return
        }
        if (!silent) pbLoading.visibility = View.VISIBLE
        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.syncPaymentSync(ctx, pay.id) },
            onComplete = { res ->
                if (!silent) pbLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        val updated = res.data
                        activePayment = updated
                        when {
                            updated.isSuccess -> showSuccessState(updated)
                            updated.isPending -> {
                                if (!silent) {
                                    Toast.makeText(
                                        this,
                                        "Status masih menunggu pembayaran di Midtrans.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            else -> {
                                activePayment = null
                                tvPayStatusBanner.text =
                                    "Status pembayaran: ${FormatUtils.paymentStatusLabel(updated.status)}. Anda dapat melakukan Bayar Ulang selama masa tunggu 24 jam masih berlaku."
                                tvPayStatusBanner.visibility = View.VISIBLE
                                btnPayWithMidtrans.text = "Bayar Ulang via Midtrans"
                            }
                        }
                    }
                    is ApiResult.Error -> {
                        if (!silent) {
                            tvPayStatusBanner.text = res.message
                            tvPayStatusBanner.visibility = View.VISIBLE
                        }
                    }
                }
            }
        )
    }

    private fun runSimulation(outcome: String) {
        val pay = activePayment ?: return
        pbLoading.visibility = View.VISIBLE
        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.simulatePaymentSync(ctx, pay.id, outcome, "qris") },
            onComplete = { res ->
                pbLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        val updated = res.data
                        activePayment = updated
                        if (updated.isSuccess) {
                            showSuccessState(updated)
                        } else {
                            activePayment = null
                            layoutSimulationControls.visibility = View.GONE
                            tvPayStatusBanner.text =
                                "Pembayaran gagal atau kedaluwarsa (${FormatUtils.paymentStatusLabel(updated.status)}). Silakan klik Bayar Ulang."
                            tvPayStatusBanner.visibility = View.VISIBLE
                            btnPayWithMidtrans.text = "Bayar Ulang via Midtrans"
                        }
                    }
                    is ApiResult.Error -> {
                        tvPayStatusBanner.text = res.message
                        tvPayStatusBanner.visibility = View.VISIBLE
                    }
                }
            }
        )
    }

    private fun showSuccessState(pay: PaymentItem?) {
        layoutPayCheckout.visibility = View.GONE
        cardPaymentSuccess.visibility = View.VISIBLE
        val txInfo = if (pay != null) {
            "Order ID: ${pay.transactionId}\nMetode: ${FormatUtils.paymentMethodLabel(pay.paymentType)}\nStatus: Lunas"
        } else {
            "Tagihan telah tercatat lunas dan status sewaan Anda telah diperbarui."
        }
        tvPaymentSuccessMeta.text = txInfo
    }
}
