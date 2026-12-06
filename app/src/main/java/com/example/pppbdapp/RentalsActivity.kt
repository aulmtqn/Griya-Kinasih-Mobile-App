package com.example.pppbdapp

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.FormatUtils
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.ImageLoader
import com.example.pppbdapp.network.RentalItem
import com.google.android.material.card.MaterialCardView

class RentalsActivity : AppCompatActivity() {

    private var selectedStatus: String? = null
    private lateinit var scrollStatusChips: View
    private lateinit var containerChips: LinearLayout
    private lateinit var layoutGuest: View
    private lateinit var layoutLoading: View
    private lateinit var layoutError: View
    private lateinit var tvError: TextView
    private lateinit var layoutEmpty: View
    private lateinit var containerList: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_rentals)

        val headerInner = findViewById<View>(R.id.headerRentalsInner)
        val bottomNav = findViewById<View>(R.id.bottomNavigationContainer)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rentalsRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            headerInner.setPadding(
                UiKit.dp(this, 18),
                bars.top + UiKit.dp(this, 14),
                UiKit.dp(this, 18),
                UiKit.dp(this, 12)
            )
            bottomNav.setPadding(0, 0, 0, bars.bottom)
            insets
        }

        scrollStatusChips = findViewById(R.id.scrollRentalStatusChips)
        containerChips = findViewById(R.id.containerRentalFilterChips)
        layoutGuest = findViewById(R.id.layoutRentalsGuest)
        layoutLoading = findViewById(R.id.layoutRentalsLoading)
        layoutError = findViewById(R.id.layoutRentalsError)
        tvError = findViewById(R.id.tvRentalsError)
        layoutEmpty = findViewById(R.id.layoutRentalsEmpty)
        containerList = findViewById(R.id.containerRentalsList)

        UiKit.setupBottomNav(this, UiKit.NavTab.SEWAAN)

        findViewById<View>(R.id.btnRentalsLogin).setOnClickListener {
            UiKit.openLoginScreen(this)
        }
        findViewById<View>(R.id.btnRentalsRetry).setOnClickListener {
            loadRentals()
        }
        findViewById<View>(R.id.btnRentalsSearchProperty).setOnClickListener {
            startActivity(Intent(this, PropertiesActivity::class.java))
        }

        renderStatusChips()
    }

    override fun onResume() {
        super.onResume()
        loadRentals()
    }

    private fun renderStatusChips() {
        containerChips.removeAllViews()
        val filters = listOf<Pair<String?, String>>(
            null to "Semua",
            "pembayaran" to "Menunggu Bayar",
            "menunggu" to "Akan Aktif",
            "aktif" to "Aktif",
            "selesai" to "Selesai",
            "batal" to "Dibatalkan",
            "dihentikan" to "Dihentikan"
        )
        for ((idx, pair) in filters.withIndex()) {
            val (statusVal, label) = pair
            val active = selectedStatus == statusVal
            val chip = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    UiKit.dp(this@RentalsActivity, 44)
                ).apply {
                    if (idx > 0) marginStart = UiKit.dp(this@RentalsActivity, 8)
                }
                setBackgroundResource(
                    if (active) R.drawable.bg_filter_chip_semua_active else R.drawable.bg_filter_chip_inactive
                )
                gravity = Gravity.CENTER
                setPadding(UiKit.dp(this@RentalsActivity, 14), 0, UiKit.dp(this@RentalsActivity, 14), 0)
                text = label
                textSize = 12f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(
                    ContextCompat.getColor(
                        this@RentalsActivity,
                        if (active) R.color.white else R.color.button_text
                    )
                )
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    selectedStatus = statusVal
                    renderStatusChips()
                    loadRentals()
                }
            }
            containerChips.addView(chip)
        }
    }

    private fun loadRentals() {
        containerList.removeAllViews()
        layoutError.visibility = View.GONE
        layoutEmpty.visibility = View.GONE

        if (!GoogleAuthManager.isLoggedIn(this)) {
            scrollStatusChips.visibility = View.GONE
            layoutLoading.visibility = View.GONE
            layoutGuest.visibility = View.VISIBLE
            return
        }

        scrollStatusChips.visibility = View.VISIBLE
        layoutGuest.visibility = View.GONE
        layoutLoading.visibility = View.VISIBLE

        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getRentalsSync(ctx, selectedStatus) },
            onComplete = { res ->
                layoutLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        if (res.data.isEmpty()) {
                            layoutEmpty.visibility = View.VISIBLE
                        } else {
                            renderRentals(res.data)
                        }
                    }
                    is ApiResult.Error -> {
                        tvError.text = res.message
                        layoutError.visibility = View.VISIBLE
                    }
                }
            }
        )
    }

    private fun renderRentals(items: List<RentalItem>) {
        containerList.removeAllViews()
        for ((idx, rental) in items.withIndex()) {
            val card = MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (idx > 0) topMargin = UiKit.dp(this@RentalsActivity, 12)
                }
                radius = UiKit.dp(this@RentalsActivity, 16).toFloat()
                cardElevation = UiKit.dp(this@RentalsActivity, 2).toFloat()
                setCardBackgroundColor(ContextCompat.getColor(this@RentalsActivity, R.color.white))
                strokeWidth = UiKit.dp(this@RentalsActivity, 1)
                strokeColor = ContextCompat.getColor(this@RentalsActivity, R.color.card_stroke)
                isClickable = true
                isFocusable = true
            }

            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                val p = UiKit.dp(this@RentalsActivity, 14)
                setPadding(p, p, p, p)
            }

            val topRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val thumb = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    UiKit.dp(this@RentalsActivity, 64),
                    UiKit.dp(this@RentalsActivity, 64)
                )
                setBackgroundResource(
                    if (rental.isRuko) R.drawable.bg_booking_thumb_ruko else R.drawable.bg_booking_thumb_kos
                )
            }
            val iv = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            ImageLoader.load(iv, rental.propertyImageUrl)
            thumb.addView(iv)
            topRow.addView(thumb)

            val metaCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = UiKit.dp(this@RentalsActivity, 12)
                }
            }

            val (pillBg, pillTextCol) = statusColors(rental.status)
            metaCol.addView(TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    UiKit.dp(this@RentalsActivity, 22)
                )
                setBackgroundResource(pillBg)
                gravity = Gravity.CENTER
                setPadding(UiKit.dp(this@RentalsActivity, 8), 0, UiKit.dp(this@RentalsActivity, 8), 0)
                text = FormatUtils.rentalStatusLabel(rental.status)
                textSize = 10.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@RentalsActivity, pillTextCol))
            })

            metaCol.addView(TextView(this).apply {
                text = rental.propertyName
                textSize = 16f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@RentalsActivity, R.color.heading_text))
                setPadding(0, UiKit.dp(this@RentalsActivity, 4), 0, 0)
            })

            metaCol.addView(TextView(this).apply {
                text = "${FormatUtils.formatDate(rental.startDate)} s/d ${FormatUtils.formatDate(rental.endDate)} (${rental.durationLabel})"
                textSize = 12f
                setTextColor(ContextCompat.getColor(this@RentalsActivity, R.color.body_text))
                setPadding(0, UiKit.dp(this@RentalsActivity, 2), 0, 0)
            })

            topRow.addView(metaCol)
            box.addView(topRow)

            val unpaidBill = rental.bills.firstOrNull { it.isPayable }
            if (unpaidBill != null && rental.status.lowercase() !in listOf("batal", "dihentikan")) {
                box.addView(TextView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = UiKit.dp(this@RentalsActivity, 10) }
                    setBackgroundResource(R.drawable.bg_payment_timer_box)
                    val pad = UiKit.dp(this@RentalsActivity, 10)
                    setPadding(pad, pad, pad, pad)
                    text = "Tagihan belum lunas: ${FormatUtils.rupiah(unpaidBill.amount)} (Jatuh tempo ${FormatUtils.formatDate(unpaidBill.dueDate)})"
                    textSize = 11.5f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(this@RentalsActivity, R.color.warning_text))
                })
            }

            val btnRow = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    UiKit.dp(this@RentalsActivity, 44)
                ).apply { topMargin = UiKit.dp(this@RentalsActivity, 12) }
                setBackgroundResource(R.drawable.bg_btn_lihat_detail_kos)
                gravity = Gravity.CENTER
                text = when {
                    rental.status.equals("pembayaran", ignoreCase = true) -> "Bayar / Lihat Detail Sewaan"
                    rental.status.equals("selesai", ignoreCase = true) && !rental.hasReviewed -> "Lihat Detail & Beri Review"
                    else -> "Lihat Detail Sewaan"
                }
                textSize = 12.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@RentalsActivity, R.color.brand_800))
            }
            box.addView(btnRow)
            card.addView(box)

            val openDetail = View.OnClickListener {
                startActivity(RentalDetailActivity.createIntent(this, rental.id))
            }
            card.setOnClickListener(openDetail)
            btnRow.setOnClickListener(openDetail)
            containerList.addView(card)
        }
    }

    private fun statusColors(status: String): Pair<Int, Int> {
        return when (status.lowercase()) {
            "aktif", "menunggu", "selesai" -> R.drawable.bg_status_available_pill to R.color.brand_800
            "pembayaran" -> R.drawable.bg_status_booking_pill to R.color.warning_text
            else -> R.drawable.bg_status_unavailable_pill to R.color.danger_800
        }
    }
}
