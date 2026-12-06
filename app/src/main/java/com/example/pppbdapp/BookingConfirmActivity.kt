package com.example.pppbdapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.CheckBox
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.FormatUtils
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.RentalItem

class BookingConfirmActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PROP_ID = "extra_prop_id"
        const val EXTRA_PROP_NAME = "extra_prop_name"
        const val EXTRA_IS_RUKO = "extra_is_ruko"
        const val EXTRA_UNIT_PRICE = "extra_unit_price"
        const val EXTRA_START_DATE = "extra_start_date"
        const val EXTRA_END_DATE = "extra_end_date"
        const val EXTRA_DURATION_COUNT = "extra_duration_count"

        fun createIntent(
            context: Context,
            propId: String,
            propName: String,
            isRuko: Boolean,
            unitPrice: Double,
            startDateIso: String,
            endDateIso: String,
            durationCount: Int
        ): Intent {
            return Intent(context, BookingConfirmActivity::class.java).apply {
                putExtra(EXTRA_PROP_ID, propId)
                putExtra(EXTRA_PROP_NAME, propName)
                putExtra(EXTRA_IS_RUKO, isRuko)
                putExtra(EXTRA_UNIT_PRICE, unitPrice)
                putExtra(EXTRA_START_DATE, startDateIso)
                putExtra(EXTRA_END_DATE, endDateIso)
                putExtra(EXTRA_DURATION_COUNT, durationCount)
            }
        }
    }

    private var createdRental: RentalItem? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContentView(R.layout.activity_booking_confirm)

        val propId = intent.getStringExtra(EXTRA_PROP_ID).orEmpty()
        val propName = intent.getStringExtra(EXTRA_PROP_NAME).orEmpty()
        val isRuko = intent.getBooleanExtra(EXTRA_IS_RUKO, false)
        val unitPrice = intent.getDoubleExtra(EXTRA_UNIT_PRICE, 0.0)
        val startDateIso = intent.getStringExtra(EXTRA_START_DATE).orEmpty()
        val endDateIso = intent.getStringExtra(EXTRA_END_DATE).orEmpty()
        val durationCount = intent.getIntExtra(EXTRA_DURATION_COUNT, 1)

        val pbSubmit = findViewById<ProgressBar>(R.id.pbBookingSubmit)
        val layoutConfirmStep = findViewById<View>(R.id.layoutConfirmStep)
        val cardBookingCreated = findViewById<View>(R.id.cardBookingCreated)
        val cbAgreeTerms = findViewById<CheckBox>(R.id.cbAgreeTerms)
        val tvError = findViewById<TextView>(R.id.tvConfirmValidationError)
        val btnSubmit = findViewById<View>(R.id.btnCreateBookingNow)

        val unitLabel = if (isRuko) "tahun" else "bulan"
        findViewById<TextView>(R.id.tvConfirmSummaryDetails).text = buildString {
            append("Properti: $propName (${if (isRuko) "Ruko" else "Kos"})\n")
            append("Tanggal Mulai: ${FormatUtils.formatDate(startDateIso)}\n")
            append("Tanggal Berakhir: ${FormatUtils.formatDate(endDateIso)}\n")
            append("Durasi Kontrak: $durationCount $unitLabel\n")
            append("Penyewa: ${GoogleAuthManager.getUserName(this@BookingConfirmActivity)}\n")
            append("WhatsApp: ${GoogleAuthManager.getUserPhone(this@BookingConfirmActivity)}")
        }
        findViewById<TextView>(R.id.tvConfirmFirstBill).text = FormatUtils.rupiah(unitPrice)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<View>(R.id.rowAgreementCheckbox).setOnClickListener {
            cbAgreeTerms.isChecked = !cbAgreeTerms.isChecked
            if (cbAgreeTerms.isChecked) {
                tvError.visibility = View.GONE
            }
        }

        btnSubmit.setOnClickListener {
            if (!cbAgreeTerms.isChecked) {
                tvError.text = "Anda wajib mencentang persetujuan rincian booking dan ketentuan penyewaan terlebih dahulu."
                tvError.visibility = View.VISIBLE
                return@setOnClickListener
            }
            tvError.visibility = View.GONE
            pbSubmit.visibility = View.VISIBLE
            btnSubmit.isEnabled = false

            GriyaApi.runAsync(
                activity = this,
                context = this,
                block = { ctx ->
                    GriyaApi.createRentalSync(
                        context = ctx,
                        propertyId = propId,
                        startDateIso = startDateIso,
                        durationCount = durationCount,
                        agreed = true
                    )
                },
                onComplete = { res ->
                    pbSubmit.visibility = View.GONE
                    btnSubmit.isEnabled = true
                    when (res) {
                        is ApiResult.Success -> {
                            val rental = res.data
                            createdRental = rental
                            layoutConfirmStep.visibility = View.GONE
                            cardBookingCreated.visibility = View.VISIBLE
                            val firstBill = rental.bills.firstOrNull()
                            findViewById<TextView>(R.id.tvCreatedBookingInfo).text =
                                "ID Sewaan: ${rental.id}\nProperti: ${rental.propertyName}\nStatus: ${FormatUtils.rentalStatusLabel(rental.status)}"
                            findViewById<TextView>(R.id.tvCreatedDeadline).text =
                                "Jatuh tempo tagihan pertama: ${FormatUtils.formatDate(firstBill?.dueDate ?: startDateIso)} (maksimal 1x24 jam sejak pemesanan)."
                        }
                        is ApiResult.Error -> {
                            tvError.text = res.message
                            tvError.visibility = View.VISIBLE
                        }
                    }
                }
            )
        }

        findViewById<View>(R.id.btnProceedToPayment).setOnClickListener {
            val rental = createdRental ?: return@setOnClickListener
            val bill = rental.bills.firstOrNull()
            if (bill != null) {
                startActivity(PaymentActivity.createIntent(this, bill.id, rental.id))
                finish()
            } else {
                startActivity(RentalDetailActivity.createIntent(this, rental.id))
                finish()
            }
        }

        findViewById<View>(R.id.btnCancelCreatedBooking).setOnClickListener {
            val rental = createdRental ?: return@setOnClickListener
            AlertDialog.Builder(this)
                .setTitle("Batalkan Booking?")
                .setMessage("Apakah Anda yakin ingin membatalkan booking ${rental.propertyName}?")
                .setNegativeButton("Tidak", null)
                .setPositiveButton("Ya, Batalkan") { _, _ ->
                    pbSubmit.visibility = View.VISIBLE
                    GriyaApi.runAsync(
                        activity = this,
                        context = this,
                        block = { ctx -> GriyaApi.cancelRentalSync(ctx, rental.id) },
                        onComplete = { res ->
                            pbSubmit.visibility = View.GONE
                            when (res) {
                                is ApiResult.Success -> {
                                    Toast.makeText(this, "Booking berhasil dibatalkan.", Toast.LENGTH_SHORT).show()
                                    startActivity(RentalDetailActivity.createIntent(this, rental.id))
                                    finish()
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
    }
}
