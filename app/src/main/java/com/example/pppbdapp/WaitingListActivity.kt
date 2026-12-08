package com.example.pppbdapp

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.pppbdapp.adapter.VerticalSpaceItemDecoration
import com.example.pppbdapp.adapter.WaitingListAdapter
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.WaitingListItem
import java.time.LocalDate
import java.time.ZoneId

class WaitingListActivity : AppCompatActivity() {

    private lateinit var pbLoading: ProgressBar
    private lateinit var scrollStates: View
    private lateinit var layoutError: View
    private lateinit var tvError: TextView
    private lateinit var layoutEmpty: View
    private lateinit var rvWaitingList: RecyclerView
    private lateinit var waitingAdapter: WaitingListAdapter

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
        scrollStates = findViewById(R.id.scrollWaitingStates)
        layoutError = findViewById(R.id.layoutWaitingError)
        tvError = findViewById(R.id.tvWaitingError)
        layoutEmpty = findViewById(R.id.layoutWaitingEmpty)
        rvWaitingList = findViewById(R.id.rvWaitingList)

        waitingAdapter = WaitingListAdapter(
            onConfirmOffer = { item -> promptStartDateAndConfirmOffer(item) },
            onViewProperty = { item ->
                if (item.propertyId.isNotBlank()) {
                    startActivity(PropertyDetailActivity.createIntent(this, item.propertyId))
                }
            },
            onCancelWaiting = { item -> confirmCancelWaiting(item) }
        )
        rvWaitingList.layoutManager = LinearLayoutManager(this)
        rvWaitingList.adapter = waitingAdapter
        rvWaitingList.addItemDecoration(VerticalSpaceItemDecoration(UiKit.dp(this, 12)))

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
        scrollStates.visibility = View.GONE
        layoutError.visibility = View.GONE
        layoutEmpty.visibility = View.GONE
        rvWaitingList.visibility = View.GONE
        waitingAdapter.submitList(emptyList())

        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getWaitingListsSync(ctx) },
            onComplete = { res ->
                pbLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        if (res.data.isEmpty()) {
                            scrollStates.visibility = View.VISIBLE
                            layoutEmpty.visibility = View.VISIBLE
                            rvWaitingList.visibility = View.GONE
                        } else {
                            scrollStates.visibility = View.GONE
                            rvWaitingList.visibility = View.VISIBLE
                            waitingAdapter.submitList(res.data)
                        }
                    }
                    is ApiResult.Error -> {
                        tvError.text = res.message
                        scrollStates.visibility = View.VISIBLE
                        layoutError.visibility = View.VISIBLE
                        rvWaitingList.visibility = View.GONE
                    }
                }
            }
        )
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
