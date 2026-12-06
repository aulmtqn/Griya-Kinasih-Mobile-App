package com.example.pppbdapp

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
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
import com.example.pppbdapp.network.FormatUtils
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.WaitingListItem
import com.google.android.material.card.MaterialCardView
import java.time.LocalDate
import java.time.ZoneId

class WaitingListActivity : AppCompatActivity() {

    private lateinit var pbLoading: ProgressBar
    private lateinit var layoutError: View
    private lateinit var tvError: TextView
    private lateinit var layoutEmpty: View
    private lateinit var container: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContentView(R.layout.activity_waiting_list)

        if (!GoogleAuthManager.isLoggedIn(this)) {
            UiKit.openLoginScreen(this, "Silakan masuk untuk melihat daftar tunggu Anda.")
            finish()
            return
        }

        pbLoading = findViewById(R.id.pbWaitingListLoading)
        layoutError = findViewById(R.id.layoutWaitingError)
        tvError = findViewById(R.id.tvWaitingError)
        layoutEmpty = findViewById(R.id.layoutWaitingEmpty)
        container = findViewById(R.id.containerWaitingList)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnWaitingRetry).setOnClickListener { loadWaitingList() }
        findViewById<View>(R.id.btnBrowseFromWaitingEmpty).setOnClickListener {
            startActivity(Intent(this, PropertiesActivity::class.java))
            finish()
        }

        loadWaitingList()
    }

    private fun loadWaitingList() {
        pbLoading.visibility = View.VISIBLE
        layoutError.visibility = View.GONE
        layoutEmpty.visibility = View.GONE
        container.removeAllViews()

        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getWaitingListsSync(ctx) },
            onComplete = { res ->
                pbLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        if (res.data.isEmpty()) {
                            layoutEmpty.visibility = View.VISIBLE
                        } else {
                            renderItems(res.data)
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

    private fun renderItems(items: List<WaitingListItem>) {
        container.removeAllViews()
        for ((idx, item) in items.withIndex()) {
            val card = MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (idx > 0) topMargin = UiKit.dp(this@WaitingListActivity, 12)
                }
                radius = UiKit.dp(this@WaitingListActivity, 16).toFloat()
                cardElevation = UiKit.dp(this@WaitingListActivity, 2).toFloat()
                setCardBackgroundColor(ContextCompat.getColor(this@WaitingListActivity, R.color.white))
                strokeWidth = UiKit.dp(this@WaitingListActivity, 1)
                strokeColor = ContextCompat.getColor(
                    this@WaitingListActivity,
                    if (item.isOffered) R.color.bijo_200 else R.color.card_stroke
                )
            }

            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                val p = UiKit.dp(this@WaitingListActivity, 16)
                setPadding(p, p, p, p)
            }

            val badgeBg = when (item.status.lowercase()) {
                "ditawarkan", "dikonfirmasi" -> R.drawable.bg_status_available_pill
                "menunggu" -> R.drawable.bg_status_booking_pill
                else -> R.drawable.bg_status_unavailable_pill
            }
            val badgeColor = when (item.status.lowercase()) {
                "ditawarkan", "dikonfirmasi" -> R.color.brand_800
                "menunggu" -> R.color.warning_text
                else -> R.color.danger_800
            }

            box.addView(TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    UiKit.dp(this@WaitingListActivity, 24)
                )
                setBackgroundResource(badgeBg)
                gravity = Gravity.CENTER
                setPadding(UiKit.dp(this@WaitingListActivity, 10), 0, UiKit.dp(this@WaitingListActivity, 10), 0)
                text = FormatUtils.waitingStatusLabel(item.status)
                textSize = 11f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@WaitingListActivity, badgeColor))
            })

            box.addView(TextView(this).apply {
                text = item.propertyName
                textSize = 17f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@WaitingListActivity, R.color.heading_text))
                setPadding(0, UiKit.dp(this@WaitingListActivity, 8), 0, 0)
            })

            box.addView(TextView(this).apply {
                val suffix = if (item.isRuko) "/ tahun" else "/ bulan"
                text = "${FormatUtils.rupiah(item.propertyPrice)} $suffix • Terdaftar ${FormatUtils.formatDateTime(item.createdAt)}"
                textSize = 12f
                setTextColor(ContextCompat.getColor(this@WaitingListActivity, R.color.body_text))
                setPadding(0, UiKit.dp(this@WaitingListActivity, 3), 0, 0)
            })

            if (item.isOffered) {
                box.addView(TextView(this).apply {
                    setBackgroundResource(R.drawable.bg_avail_card)
                    val pad = UiKit.dp(this@WaitingListActivity, 10)
                    setPadding(pad, pad, pad, pad)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = UiKit.dp(this@WaitingListActivity, 10) }
                    text = "Giliran Anda aktif! Konfirmasi sebelum ${FormatUtils.formatDateTime(item.confirmationDeadlineAt)} agar tidak dialihkan ke antrean berikutnya."
                    textSize = 12f
                    setTextColor(ContextCompat.getColor(this@WaitingListActivity, R.color.brand_800))
                })

                val btnConfirmOffer = TextView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        UiKit.dp(this@WaitingListActivity, 46)
                    ).apply { topMargin = UiKit.dp(this@WaitingListActivity, 12) }
                    setBackgroundResource(R.drawable.bg_btn_booking)
                    gravity = Gravity.CENTER
                    text = "Booking Sekarang (Ambil Tawaran)"
                    textSize = 13.5f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(this@WaitingListActivity, R.color.white))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        promptStartDateAndConfirmOffer(item)
                    }
                }
                box.addView(btnConfirmOffer)
            }

            val actionRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                weightSum = if (item.canCancel) 2f else 1f
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = UiKit.dp(this@WaitingListActivity, 10) }
            }

            actionRow.addView(TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, UiKit.dp(this@WaitingListActivity, 44), 1f).apply {
                    if (item.canCancel) marginEnd = UiKit.dp(this@WaitingListActivity, 6)
                }
                setBackgroundResource(R.drawable.bg_btn_outlined_brand)
                gravity = Gravity.CENTER
                text = "Lihat Properti"
                textSize = 12.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@WaitingListActivity, R.color.brand_800))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    if (item.propertyId.isNotBlank()) {
                        startActivity(PropertyDetailActivity.createIntent(this@WaitingListActivity, item.propertyId))
                    }
                }
            })

            if (item.canCancel) {
                actionRow.addView(TextView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, UiKit.dp(this@WaitingListActivity, 44), 1f).apply {
                        marginStart = UiKit.dp(this@WaitingListActivity, 6)
                    }
                    setBackgroundResource(R.drawable.bg_btn_logout)
                    gravity = Gravity.CENTER
                    text = "Batalkan Antrean"
                    textSize = 12.5f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(this@WaitingListActivity, R.color.danger_700))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        confirmCancelWaiting(item)
                    }
                })
            }

            box.addView(actionRow)
            card.addView(box)
            container.addView(card)
        }
    }

    private fun promptStartDateAndConfirmOffer(item: WaitingListItem) {
        val today = LocalDate.now()
        val maxDate = today.plusDays(7)
        val zone = ZoneId.systemDefault()

        val dialog = DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                val picked = LocalDate.of(year, month + 1, dayOfMonth)
                pbLoading.visibility = View.VISIBLE
                GriyaApi.runAsync(
                    activity = this,
                    context = this,
                    block = { ctx -> GriyaApi.confirmWaitingListSync(ctx, item.id, picked.toString()) },
                    onComplete = { res ->
                        pbLoading.visibility = View.GONE
                        when (res) {
                            is ApiResult.Success -> {
                                val rental = res.data
                                val firstBill = rental.bills.firstOrNull()
                                Toast.makeText(
                                    this,
                                    "Tawaran berhasil dikonfirmasi! Silakan selesaikan pembayaran.",
                                    Toast.LENGTH_SHORT
                                ).show()
                                if (firstBill != null) {
                                    startActivity(PaymentActivity.createIntent(this, firstBill.id, rental.id))
                                } else {
                                    startActivity(RentalDetailActivity.createIntent(this, rental.id))
                                }
                                finish()
                            }
                            is ApiResult.Error -> {
                                Toast.makeText(this, res.message, Toast.LENGTH_LONG).show()
                                loadWaitingList()
                            }
                        }
                    }
                )
            },
            today.year,
            today.monthValue - 1,
            today.dayOfMonth
        )
        dialog.setTitle("Pilih Tanggal Mulai Sewa (Maks H+7)")
        dialog.datePicker.minDate = today.atStartOfDay(zone).toInstant().toEpochMilli()
        dialog.datePicker.maxDate = maxDate.atTime(23, 59, 59).atZone(zone).toInstant().toEpochMilli()
        dialog.show()
    }

    private fun confirmCancelWaiting(item: WaitingListItem) {
        AlertDialog.Builder(this)
            .setTitle("Batalkan Waiting List?")
            .setMessage("Antrean Anda untuk ${item.propertyName} akan dibatalkan.")
            .setNegativeButton("Tidak", null)
            .setPositiveButton("Ya, Batalkan") { _, _ ->
                pbLoading.visibility = View.VISIBLE
                GriyaApi.runAsync(
                    activity = this,
                    context = this,
                    block = { ctx -> GriyaApi.cancelWaitingListSync(ctx, item.id) },
                    onComplete = { res ->
                        pbLoading.visibility = View.GONE
                        when (res) {
                            is ApiResult.Success -> {
                                Toast.makeText(this, "Antrean waiting list dibatalkan.", Toast.LENGTH_SHORT).show()
                                loadWaitingList()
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
