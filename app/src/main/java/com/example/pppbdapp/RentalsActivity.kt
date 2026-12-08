package com.example.pppbdapp

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.pppbdapp.adapter.RentalAdapter
import com.example.pppbdapp.adapter.VerticalSpaceItemDecoration
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.GriyaApi

class RentalsActivity : AppCompatActivity() {

    private var selectedStatus: String? = null
    private lateinit var scrollStatusChips: View
    private lateinit var containerChips: LinearLayout
    private lateinit var scrollStates: View
    private lateinit var layoutGuest: View
    private lateinit var layoutLoading: View
    private lateinit var layoutError: View
    private lateinit var tvError: TextView
    private lateinit var layoutEmpty: View
    private lateinit var rvRentals: RecyclerView
    private lateinit var rentalAdapter: RentalAdapter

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
        scrollStates = findViewById(R.id.scrollRentalsStates)
        layoutGuest = findViewById(R.id.layoutRentalsGuest)
        layoutLoading = findViewById(R.id.layoutRentalsLoading)
        layoutError = findViewById(R.id.layoutRentalsError)
        tvError = findViewById(R.id.tvRentalsError)
        layoutEmpty = findViewById(R.id.layoutRentalsEmpty)
        rvRentals = findViewById(R.id.rvRentalsList)

        rentalAdapter = RentalAdapter { rental ->
            startActivity(RentalDetailActivity.createIntent(this, rental.id))
        }
        rvRentals.layoutManager = LinearLayoutManager(this)
        rvRentals.adapter = rentalAdapter
        rvRentals.addItemDecoration(VerticalSpaceItemDecoration(UiKit.dp(this, 12)))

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
        rentalAdapter.submitList(emptyList())
        rvRentals.visibility = View.GONE
        scrollStates.visibility = View.VISIBLE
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
                            scrollStates.visibility = View.VISIBLE
                            layoutEmpty.visibility = View.VISIBLE
                            rvRentals.visibility = View.GONE
                        } else {
                            scrollStates.visibility = View.GONE
                            rvRentals.visibility = View.VISIBLE
                            rentalAdapter.submitList(res.data)
                        }
                    }
                    is ApiResult.Error -> {
                        tvError.text = res.message
                        scrollStates.visibility = View.VISIBLE
                        layoutError.visibility = View.VISIBLE
                        rvRentals.visibility = View.GONE
                    }
                }
            }
        )
    }
}
