package com.example.pppbdapp

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.example.pppbdapp.network.FormatUtils
import com.example.pppbdapp.network.ImageLoader
import com.example.pppbdapp.network.PropertyItem
import java.time.LocalDate
import java.time.ZoneId

class BookingActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PROP_ID = "extra_prop_id"
        const val EXTRA_PROP_NAME = "extra_prop_name"
        const val EXTRA_PROP_IS_RUKO = "extra_prop_is_ruko"
        const val EXTRA_PROP_PRICE = "extra_prop_price"
        const val EXTRA_PROP_IMAGE = "extra_prop_image"

        fun createIntent(context: Context, prop: PropertyItem): Intent {
            return Intent(context, BookingActivity::class.java).apply {
                putExtra(EXTRA_PROP_ID, prop.id)
                putExtra(EXTRA_PROP_NAME, prop.name)
                putExtra(EXTRA_PROP_IS_RUKO, prop.isRuko)
                putExtra(EXTRA_PROP_PRICE, prop.price)
                putExtra(EXTRA_PROP_IMAGE, prop.primaryImageUrl)
            }
        }
    }

    private var propId: String = ""
    private var propName: String = ""
    private var isRuko: Boolean = false
    private var unitPrice: Double = 0.0
    private var propImage: String? = null

    private var selectedDate: LocalDate = LocalDate.now()
    private var durationCount: Int = 1
    private val maxDuration: Int
        get() = if (isRuko) 5 else 6

    private lateinit var tvBookingError: TextView
    private lateinit var tvSelectedStartDate: TextView
    private lateinit var tvDurationCountValue: TextView
    private lateinit var tvCalculatedPeriod: TextView
    private lateinit var tvFirstBillAmount: TextView
    private lateinit var tvTotalContractHint: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContentView(R.layout.activity_booking)

        if (!UiKit.ensureAuthenticatedAndVerified(this, "melakukan booking properti")) {
            finish()
            return
        }

        propId = intent.getStringExtra(EXTRA_PROP_ID).orEmpty()
        propName = intent.getStringExtra(EXTRA_PROP_NAME).orEmpty().ifBlank { "Properti Griya Kinasih" }
        isRuko = intent.getBooleanExtra(EXTRA_PROP_IS_RUKO, false)
        unitPrice = intent.getDoubleExtra(EXTRA_PROP_PRICE, 0.0)
        propImage = intent.getStringExtra(EXTRA_PROP_IMAGE)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        val frameThumb = findViewById<FrameLayout>(R.id.frameBookingThumb)
        frameThumb.setBackgroundResource(
            if (isRuko) R.drawable.bg_booking_thumb_ruko else R.drawable.bg_booking_thumb_kos
        )
        ImageLoader.load(findViewById<ImageView>(R.id.ivBookingThumb), propImage)

        findViewById<TextView>(R.id.tvBookingCategory).text =
            if (isRuko) "Ruko Tahunan" else "Kos Bulanan"
        findViewById<TextView>(R.id.tvBookingPropName).text = propName
        findViewById<TextView>(R.id.tvBookingUnitPrice).text =
            "${FormatUtils.rupiah(unitPrice)} ${if (isRuko) "/ tahun" else "/ bulan"}"

        findViewById<TextView>(R.id.tvDurationRangeHint).text =
            if (isRuko) "Ruko dapat dibooking 1 hingga 5 tahun." else "Kos dapat dibooking 1 hingga 6 bulan."

        findViewById<TextView>(R.id.tvTenantInfoSummary).text = buildString {
            append("Nama: ${GoogleAuthManager.getUserName(this@BookingActivity)}\n")
            append("Email: ${GoogleAuthManager.getUserEmail(this@BookingActivity)}\n")
            append("WhatsApp: ${GoogleAuthManager.getUserPhone(this@BookingActivity)}")
        }

        tvBookingError = findViewById(R.id.tvBookingError)
        tvSelectedStartDate = findViewById(R.id.tvSelectedStartDate)
        tvDurationCountValue = findViewById(R.id.tvDurationCountValue)
        tvCalculatedPeriod = findViewById(R.id.tvCalculatedPeriod)
        tvFirstBillAmount = findViewById(R.id.tvBookingFirstBillAmount)
        tvTotalContractHint = findViewById(R.id.tvBookingTotalContractHint)

        findViewById<View>(R.id.btnSelectStartDate).setOnClickListener {
            openConstrainedDatePicker()
        }

        findViewById<View>(R.id.btnDurationMinus).setOnClickListener {
            if (durationCount > 1) {
                durationCount--
                refreshSummary()
            }
        }

        findViewById<View>(R.id.btnDurationPlus).setOnClickListener {
            if (durationCount < maxDuration) {
                durationCount++
                refreshSummary()
            }
        }

        findViewById<View>(R.id.btnBookingContinue).setOnClickListener {
            validateAndContinue()
        }

        refreshSummary()
    }

    private fun openConstrainedDatePicker() {
        val today = LocalDate.now()
        val maxDate = today.plusDays(7)
        val zone = ZoneId.systemDefault()

        val dialog = DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                val picked = LocalDate.of(year, month + 1, dayOfMonth)
                if (picked.isBefore(today) || picked.isAfter(maxDate)) {
                    tvBookingError.text = "Tanggal mulai sewa hanya diperbolehkan hari ini hingga H+7 (${FormatUtils.formatDate(maxDate.toString())})."
                    tvBookingError.visibility = View.VISIBLE
                } else {
                    tvBookingError.visibility = View.GONE
                    selectedDate = picked
                    refreshSummary()
                }
            },
            selectedDate.year,
            selectedDate.monthValue - 1,
            selectedDate.dayOfMonth
        )
        dialog.datePicker.minDate = today.atStartOfDay(zone).toInstant().toEpochMilli()
        dialog.datePicker.maxDate = maxDate.atTime(23, 59, 59).atZone(zone).toInstant().toEpochMilli()
        dialog.show()
    }

    private fun computeEndDate(): LocalDate {
        return if (isRuko) {
            selectedDate.plusYears(durationCount.toLong())
        } else {
            selectedDate.plusMonths(durationCount.toLong())
        }
    }

    private fun refreshSummary() {
        val unitLabel = if (isRuko) "Tahun" else "Bulan"
        tvSelectedStartDate.text = FormatUtils.formatDate(selectedDate.toString())
        tvDurationCountValue.text = "$durationCount $unitLabel"
        val endDate = computeEndDate()
        tvCalculatedPeriod.text =
            "Periode sewa: ${FormatUtils.formatDate(selectedDate.toString())} s/d ${FormatUtils.formatDate(endDate.toString())}"
        tvFirstBillAmount.text = FormatUtils.rupiah(unitPrice)

        val totalContract = unitPrice * durationCount
        tvTotalContractHint.text = if (durationCount == 1) {
            "Pembayaran penuh untuk 1 ${unitLabel.lowercase()} masa sewa."
        } else {
            "Total nilai kontrak $durationCount ${unitLabel.lowercase()}: ${FormatUtils.rupiah(totalContract)}. Tagihan periode berikutnya terbit otomatis H-10."
        }
    }

    private fun validateAndContinue() {
        val today = LocalDate.now()
        val maxDate = today.plusDays(7)
        if (selectedDate.isBefore(today) || selectedDate.isAfter(maxDate)) {
            tvBookingError.text = "Tanggal mulai sewa wajib berada dalam rentang hari ini hingga H+7."
            tvBookingError.visibility = View.VISIBLE
            return
        }
        tvBookingError.visibility = View.GONE

        val intent = BookingConfirmActivity.createIntent(
            context = this,
            propId = propId,
            propName = propName,
            isRuko = isRuko,
            unitPrice = unitPrice,
            startDateIso = selectedDate.toString(),
            endDateIso = computeEndDate().toString(),
            durationCount = durationCount
        )
        startActivity(intent)
    }
}
