package com.example.pppbdapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.BillItem
import com.example.pppbdapp.network.FormatUtils
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.PublicSettings
import com.example.pppbdapp.network.RentalItem
import com.google.android.material.card.MaterialCardView

class RentalDetailActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_RENTAL_ID = "extra_rental_id"

        fun createIntent(context: Context, rentalId: String): Intent {
            return Intent(context, RentalDetailActivity::class.java).apply {
                putExtra(EXTRA_RENTAL_ID, rentalId)
            }
        }
    }

    private var rentalId: String = ""
    private var currentRental: RentalItem? = null
    private var selectedStars: Int = 0
    private var managerPhone: String = "085742221746"

    private lateinit var pbLoading: ProgressBar
    private lateinit var tvError: TextView
    private lateinit var contentDetail: View
    private lateinit var tvStatusBadge: TextView
    private lateinit var tvPropName: TextView
    private lateinit var tvStatusSub: TextView
    private lateinit var tvTerminationBox: TextView
    private lateinit var tvMetaDetails: TextView
    private lateinit var layoutPendingActions: View
    private lateinit var cardKeyPickup: View
    private lateinit var btnGenerateNextBill: TextView
    private lateinit var containerBills: LinearLayout

    private lateinit var tvReviewLockedNotice: TextView
    private lateinit var layoutReviewSubmitted: View
    private lateinit var tvSubmittedStars: TextView
    private lateinit var tvSubmittedComment: TextView
    private lateinit var layoutReviewForm: View
    private lateinit var containerStarButtons: LinearLayout
    private lateinit var etReviewComment: EditText
    private lateinit var tvReviewFormError: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContentView(R.layout.activity_rental_detail)

        rentalId = intent.getStringExtra(EXTRA_RENTAL_ID).orEmpty()

        pbLoading = findViewById(R.id.pbRentalDetailLoading)
        tvError = findViewById(R.id.tvRentalDetailError)
        contentDetail = findViewById(R.id.contentRentalDetail)
        tvStatusBadge = findViewById(R.id.tvRentalStatusBadge)
        tvPropName = findViewById(R.id.tvRentalPropName)
        tvStatusSub = findViewById(R.id.tvRentalStatusSub)
        tvTerminationBox = findViewById(R.id.tvTerminationReasonBox)
        tvMetaDetails = findViewById(R.id.tvRentalMetaDetails)
        layoutPendingActions = findViewById(R.id.layoutPendingActions)
        cardKeyPickup = findViewById(R.id.cardKeyPickupInfo)
        btnGenerateNextBill = findViewById(R.id.btnGenerateNextBill)
        containerBills = findViewById(R.id.containerRentalBills)

        tvReviewLockedNotice = findViewById(R.id.tvReviewLockedNotice)
        layoutReviewSubmitted = findViewById(R.id.layoutReviewSubmitted)
        tvSubmittedStars = findViewById(R.id.tvSubmittedStars)
        tvSubmittedComment = findViewById(R.id.tvSubmittedComment)
        layoutReviewForm = findViewById(R.id.layoutReviewForm)
        containerStarButtons = findViewById(R.id.containerStarButtons)
        etReviewComment = findViewById(R.id.etReviewComment)
        tvReviewFormError = findViewById(R.id.tvReviewFormError)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<View>(R.id.btnKeyPickupWhatsApp).setOnClickListener {
            val r = currentRental ?: return@setOnClickListener
            UiKit.openWhatsAppChat(
                this,
                managerPhone,
                "Halo Pengelola Griya Kinasih, saya penyewa unit ${r.propertyName} (ID: ${r.id}) ingin konfirmasi pengambilan kunci."
            )
        }

        findViewById<View>(R.id.btnPayFirstBill).setOnClickListener {
            val r = currentRental ?: return@setOnClickListener
            val bill = r.bills.firstOrNull { it.isPayable } ?: r.bills.firstOrNull()
            if (bill != null) {
                startActivity(PaymentActivity.createIntent(this, bill.id, r.id))
            }
        }

        findViewById<View>(R.id.btnCancelPendingRental).setOnClickListener {
            val r = currentRental ?: return@setOnClickListener
            AlertDialog.Builder(this)
                .setTitle("Batalkan Sewaan?")
                .setMessage("Booking ${r.propertyName} akan dibatalkan dan kuota unit dilepas kembali.")
                .setNegativeButton("Tidak", null)
                .setPositiveButton("Ya, Batalkan") { _, _ ->
                    pbLoading.visibility = View.VISIBLE
                    GriyaApi.runAsync(
                        activity = this,
                        context = this,
                        block = { ctx -> GriyaApi.cancelRentalSync(ctx, r.id) },
                        onComplete = { res ->
                            pbLoading.visibility = View.GONE
                            when (res) {
                                is ApiResult.Success -> {
                                    Toast.makeText(this, "Sewaan dibatalkan.", Toast.LENGTH_SHORT).show()
                                    loadRentalDetail()
                                }
                                is ApiResult.Error -> {
                                    Toast.makeText(this, res.message, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                }
                .show()
        }

        btnGenerateNextBill.setOnClickListener {
            val r = currentRental ?: return@setOnClickListener
            pbLoading.visibility = View.VISIBLE
            GriyaApi.runAsync(
                activity = this,
                context = this,
                block = { ctx -> GriyaApi.generateNextBillSync(ctx, r.id) },
                onComplete = { res ->
                    pbLoading.visibility = View.GONE
                    when (res) {
                        is ApiResult.Success -> {
                            Toast.makeText(this, "Tagihan periode berikutnya berhasil diterbitkan.", Toast.LENGTH_SHORT).show()
                            startActivity(PaymentActivity.createIntent(this, res.data.id, r.id))
                        }
                        is ApiResult.Error -> {
                            Toast.makeText(this, res.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            )
        }

        findViewById<View>(R.id.btnSubmitReview).setOnClickListener {
            submitReview()
        }

        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getPublicSettingsSync(ctx) },
            onComplete = { res ->
                if (res is ApiResult.Success) {
                    managerPhone = res.data.contactPhone
                }
            }
        )

        renderStarSelector()
        loadRentalDetail()
    }

    override fun onResume() {
        super.onResume()
        if (currentRental != null) {
            loadRentalDetail()
        }
    }

    private fun renderStarSelector() {
        containerStarButtons.removeAllViews()
        for (star in 1..5) {
            val selected = star <= selectedStars
            val btn = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    UiKit.dp(this@RentalDetailActivity, 48),
                    UiKit.dp(this@RentalDetailActivity, 48)
                ).apply {
                    if (star > 1) marginStart = UiKit.dp(this@RentalDetailActivity, 6)
                }
                setBackgroundResource(
                    if (selected) R.drawable.bg_payment_method_selected else R.drawable.bg_input_field
                )
                gravity = Gravity.CENTER
                text = if (selected) "★" else "☆"
                textSize = 22f
                setTextColor(
                    ContextCompat.getColor(
                        this@RentalDetailActivity,
                        if (selected) R.color.warning_text else R.color.body_text
                    )
                )
                isClickable = true
                isFocusable = true
                contentDescription = "Rating $star bintang"
                setOnClickListener {
                    selectedStars = star
                    tvReviewFormError.visibility = View.GONE
                    renderStarSelector()
                }
            }
            containerStarButtons.addView(btn)
        }
    }

    private fun loadRentalDetail() {
        if (rentalId.isBlank()) {
            tvError.text = "ID sewaan tidak ditemukan."
            tvError.visibility = View.VISIBLE
            return
        }
        pbLoading.visibility = View.VISIBLE
        tvError.visibility = View.GONE

        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getRentalDetailSync(ctx, rentalId) },
            onComplete = { res ->
                pbLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        currentRental = res.data
                        bindRental(res.data)
                    }
                    is ApiResult.Error -> {
                        tvError.text = res.message
                        tvError.visibility = View.VISIBLE
                    }
                }
            }
        )
    }

    private fun bindRental(r: RentalItem) {
        contentDetail.visibility = View.VISIBLE
        val st = r.status.lowercase()

        val (pillBg, pillColor) = when (st) {
            "aktif", "menunggu", "selesai" -> R.drawable.bg_status_available_pill to R.color.brand_800
            "pembayaran" -> R.drawable.bg_status_booking_pill to R.color.warning_text
            else -> R.drawable.bg_status_unavailable_pill to R.color.danger_800
        }
        tvStatusBadge.setBackgroundResource(pillBg)
        tvStatusBadge.setTextColor(ContextCompat.getColor(this, pillColor))
        tvStatusBadge.text = FormatUtils.rentalStatusLabel(r.status)

        tvPropName.text = r.propertyName
        tvStatusSub.text = FormatUtils.rentalStatusSubtitle(r.status)

        if (st == "dihentikan" && r.terminationReason.isNotBlank()) {
            tvTerminationBox.text = "Alasan penghentian pengelola: ${r.terminationReason}"
            tvTerminationBox.visibility = View.VISIBLE
        } else {
            tvTerminationBox.visibility = View.GONE
        }

        val suffix = if (r.isRuko) "/ tahun" else "/ bulan"
        tvMetaDetails.text = buildString {
            append("ID Sewaan: ${r.id}\n")
            append("Kategori: ${if (r.isRuko) "Ruko Tahunan" else "Kos Bulanan"}\n")
            append("Mulai Sewa: ${FormatUtils.formatDate(r.startDate)}\n")
            append("Berakhir: ${FormatUtils.formatDate(r.endDate)}\n")
            append("Durasi Kontrak: ${r.durationLabel}\n")
            append("Harga per Periode: ${FormatUtils.rupiah(r.propertyPrice)} $suffix")
        }

        layoutPendingActions.visibility = if (st == "pembayaran") View.VISIBLE else View.GONE
        cardKeyPickup.visibility = if (st == "menunggu" || st == "aktif") View.VISIBLE else View.GONE

        val hasUnpaid = r.bills.any { it.isPayable }
        btnGenerateNextBill.visibility =
            if (st == "aktif" && r.bills.size < r.durationCount && !hasUnpaid) View.VISIBLE else View.GONE

        renderBills(r, st)
        bindReviewSection(r, st)
    }

    private fun renderBills(r: RentalItem, rentalStatusLower: String) {
        containerBills.removeAllViews()
        if (r.bills.isEmpty()) {
            containerBills.addView(TextView(this).apply {
                text = "Belum ada data tagihan."
                textSize = 12.5f
                setTextColor(ContextCompat.getColor(this@RentalDetailActivity, R.color.body_text))
            })
            return
        }

        for ((idx, bill) in r.bills.withIndex()) {
            containerBills.addView(buildBillCard(r, bill, idx + 1, rentalStatusLower))
        }
    }

    private fun buildBillCard(
        rental: RentalItem,
        bill: BillItem,
        periodIndex: Int,
        rentalStatusLower: String
    ): MaterialCardView {
        return MaterialCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                if (periodIndex > 1) topMargin = UiKit.dp(this@RentalDetailActivity, 10)
            }
            radius = UiKit.dp(this@RentalDetailActivity, 14).toFloat()
            cardElevation = UiKit.dp(this@RentalDetailActivity, 1).toFloat()
            setCardBackgroundColor(ContextCompat.getColor(this@RentalDetailActivity, R.color.white))
            strokeWidth = UiKit.dp(this@RentalDetailActivity, 1)
            strokeColor = ContextCompat.getColor(this@RentalDetailActivity, R.color.card_stroke)

            val box = LinearLayout(this@RentalDetailActivity).apply {
                orientation = LinearLayout.VERTICAL
                val p = UiKit.dp(this@RentalDetailActivity, 14)
                setPadding(p, p, p, p)
            }

            val top = LinearLayout(this@RentalDetailActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            top.addView(TextView(this@RentalDetailActivity).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                text = "Tagihan Periode $periodIndex"
                textSize = 14.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@RentalDetailActivity, R.color.heading_text))
            })
            top.addView(TextView(this@RentalDetailActivity).apply {
                val bg = when {
                    bill.isPaid -> R.drawable.bg_status_available_pill
                    bill.isPayable -> R.drawable.bg_status_booking_pill
                    else -> R.drawable.bg_status_unavailable_pill
                }
                val col = when {
                    bill.isPaid -> R.color.brand_800
                    bill.isPayable -> R.color.warning_text
                    else -> R.color.danger_800
                }
                setBackgroundResource(bg)
                setPadding(UiKit.dp(this@RentalDetailActivity, 8), UiKit.dp(this@RentalDetailActivity, 3), UiKit.dp(this@RentalDetailActivity, 8), UiKit.dp(this@RentalDetailActivity, 3))
                text = FormatUtils.billStatusLabel(bill.status)
                textSize = 10.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@RentalDetailActivity, col))
            })
            box.addView(top)

            box.addView(TextView(this@RentalDetailActivity).apply {
                text = "Periode ${FormatUtils.formatDate(bill.periodStart)} s/d ${FormatUtils.formatDate(bill.periodEnd)}\nJatuh tempo: ${FormatUtils.formatDate(bill.dueDate)} • Nominal: ${FormatUtils.rupiah(bill.amount)}"
                textSize = 12.5f
                setTextColor(ContextCompat.getColor(this@RentalDetailActivity, R.color.button_text))
                setPadding(0, UiKit.dp(this@RentalDetailActivity, 6), 0, 0)
            })

            val paidPayment = bill.payments.firstOrNull { it.isSuccess }
            if (paidPayment != null) {
                box.addView(TextView(this@RentalDetailActivity).apply {
                    text = "Lunas via ${FormatUtils.paymentMethodLabel(paidPayment.paymentType)} (${paidPayment.transactionId})"
                    textSize = 11.5f
                    setTextColor(ContextCompat.getColor(this@RentalDetailActivity, R.color.brand_800))
                    setPadding(0, UiKit.dp(this@RentalDetailActivity, 4), 0, 0)
                })
                box.addView(TextView(this@RentalDetailActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        UiKit.dp(this@RentalDetailActivity, 44)
                    ).apply { topMargin = UiKit.dp(this@RentalDetailActivity, 10) }
                    setBackgroundResource(R.drawable.bg_btn_outlined_brand)
                    gravity = Gravity.CENTER
                    text = "Cetak / Lihat Bukti Pembayaran"
                    textSize = 12.5f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(this@RentalDetailActivity, R.color.brand_800))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        startActivity(InvoiceActivity.createIntent(this@RentalDetailActivity, paidPayment.id))
                    }
                })
            } else if (bill.isPayable && rentalStatusLower !in listOf("batal", "dihentikan")) {
                box.addView(TextView(this@RentalDetailActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        UiKit.dp(this@RentalDetailActivity, 46)
                    ).apply { topMargin = UiKit.dp(this@RentalDetailActivity, 10) }
                    setBackgroundResource(R.drawable.bg_btn_booking)
                    gravity = Gravity.CENTER
                    text = "Bayar Tagihan Ini"
                    textSize = 13f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(this@RentalDetailActivity, R.color.white))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        startActivity(PaymentActivity.createIntent(this@RentalDetailActivity, bill.id, rental.id))
                    }
                })
            }

            addView(box)
        }
    }

    private fun bindReviewSection(r: RentalItem, statusLower: String) {
        if (r.hasReviewed) {
            tvReviewLockedNotice.visibility = View.GONE
            layoutReviewForm.visibility = View.GONE
            layoutReviewSubmitted.visibility = View.VISIBLE
            tvSubmittedStars.text = "Ulasan Anda: ${FormatUtils.starsText(r.myReviewRating ?: 5)}"
            tvSubmittedComment.text = r.myReviewComment ?: "Terima kasih atas ulasan Anda."
        } else if (statusLower == "selesai") {
            tvReviewLockedNotice.visibility = View.GONE
            layoutReviewSubmitted.visibility = View.GONE
            layoutReviewForm.visibility = View.VISIBLE
        } else {
            layoutReviewSubmitted.visibility = View.GONE
            layoutReviewForm.visibility = View.GONE
            tvReviewLockedNotice.visibility = View.VISIBLE
            tvReviewLockedNotice.text =
                "Ulasan dan rating properti baru dapat diberikan setelah masa sewa berstatus Selesai (saat ini: ${FormatUtils.rentalStatusLabel(r.status)})."
        }
    }

    private fun submitReview() {
        val r = currentRental ?: return
        val comment = etReviewComment.text.toString().trim()
        tvReviewFormError.visibility = View.GONE

        if (selectedStars < 1 || selectedStars > 5) {
            tvReviewFormError.text = "Silakan pilih rating bintang (1 sampai 5) terlebih dahulu."
            tvReviewFormError.visibility = View.VISIBLE
            return
        }
        if (comment.length < 3) {
            tvReviewFormError.text = "Komentar ulasan wajib diisi minimal 3 karakter."
            tvReviewFormError.visibility = View.VISIBLE
            return
        }

        pbLoading.visibility = View.VISIBLE
        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.submitReviewSync(ctx, r.propertyId, selectedStars, comment) },
            onComplete = { res ->
                pbLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        Toast.makeText(this, "Ulasan berhasil dikirim! Terima kasih.", Toast.LENGTH_SHORT).show()
                        loadRentalDetail()
                    }
                    is ApiResult.Error -> {
                        tvReviewFormError.text = res.message
                        tvReviewFormError.visibility = View.VISIBLE
                    }
                }
            }
        )
    }
}
