package com.example.pppbdapp

import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.pppbdapp.adapter.NotificationAdapter
import com.example.pppbdapp.adapter.VerticalSpaceItemDecoration
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.GriyaApi

class NotificationsActivity : AppCompatActivity() {

    private var unreadOnly = false
    private lateinit var pbLoading: ProgressBar
    private lateinit var chipAll: TextView
    private lateinit var chipUnread: TextView
    private lateinit var scrollStates: View
    private lateinit var layoutError: View
    private lateinit var tvError: TextView
    private lateinit var layoutEmpty: View
    private lateinit var rvNotifications: RecyclerView
    private lateinit var notificationAdapter: NotificationAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContentView(R.layout.activity_notifications)

        if (!GoogleAuthManager.isLoggedIn(this)) {
            UiKit.openLoginScreen(this, "Silakan masuk untuk melihat notifikasi Anda.")
            finish()
            return
        }

        pbLoading = findViewById(R.id.pbNotifLoading)
        chipAll = findViewById(R.id.chipNotifAll)
        chipUnread = findViewById(R.id.chipNotifUnread)
        scrollStates = findViewById(R.id.scrollNotifStates)
        layoutError = findViewById(R.id.layoutNotifError)
        tvError = findViewById(R.id.tvNotifError)
        layoutEmpty = findViewById(R.id.layoutNotifEmpty)
        rvNotifications = findViewById(R.id.rvNotifications)

        notificationAdapter = NotificationAdapter { item ->
            if (!item.isRead) {
                GriyaApi.runAsync(
                    activity = this,
                    context = this,
                    block = { ctx -> GriyaApi.markNotificationReadSync(ctx, item.id) },
                    onComplete = { loadNotifications() }
                )
            }
            if (!item.rentalId.isNullOrBlank()) {
                startActivity(RentalDetailActivity.createIntent(this, item.rentalId))
            }
        }
        rvNotifications.layoutManager = LinearLayoutManager(this)
        rvNotifications.adapter = notificationAdapter
        rvNotifications.addItemDecoration(VerticalSpaceItemDecoration(UiKit.dp(this, 10)))

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        chipAll.setOnClickListener {
            if (unreadOnly) {
                unreadOnly = false
                updateFilterChips()
                loadNotifications()
            }
        }
        chipUnread.setOnClickListener {
            if (!unreadOnly) {
                unreadOnly = true
                updateFilterChips()
                loadNotifications()
            }
        }

        findViewById<View>(R.id.btnNotifRetry).setOnClickListener {
            loadNotifications()
        }

        findViewById<View>(R.id.btnMarkAllRead).setOnClickListener {
            pbLoading.visibility = View.VISIBLE
            GriyaApi.runAsync(
                activity = this,
                context = this,
                block = { ctx -> GriyaApi.markAllNotificationsReadSync(ctx) },
                onComplete = { res ->
                    pbLoading.visibility = View.GONE
                    when (res) {
                        is ApiResult.Success -> {
                            Toast.makeText(this, "Semua notifikasi ditandai sudah dibaca.", Toast.LENGTH_SHORT).show()
                            loadNotifications()
                        }
                        is ApiResult.Error -> {
                            Toast.makeText(this, res.message, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
        }

        loadNotifications()
    }

    private fun updateFilterChips() {
        if (!unreadOnly) {
            chipAll.setBackgroundResource(R.drawable.bg_filter_chip_semua_active)
            chipAll.setTextColor(ContextCompat.getColor(this, R.color.white))
            chipUnread.setBackgroundResource(R.drawable.bg_filter_chip_inactive)
            chipUnread.setTextColor(ContextCompat.getColor(this, R.color.button_text))
        } else {
            chipUnread.setBackgroundResource(R.drawable.bg_filter_chip_semua_active)
            chipUnread.setTextColor(ContextCompat.getColor(this, R.color.white))
            chipAll.setBackgroundResource(R.drawable.bg_filter_chip_inactive)
            chipAll.setTextColor(ContextCompat.getColor(this, R.color.button_text))
        }
    }

    private fun loadNotifications() {
        pbLoading.visibility = View.VISIBLE
        scrollStates.visibility = View.GONE
        layoutError.visibility = View.GONE
        layoutEmpty.visibility = View.GONE
        rvNotifications.visibility = View.GONE
        notificationAdapter.submitList(emptyList())

        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getNotificationsSync(ctx, unreadOnly = unreadOnly) },
            onComplete = { res ->
                pbLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        if (res.data.isEmpty()) {
                            scrollStates.visibility = View.VISIBLE
                            layoutEmpty.visibility = View.VISIBLE
                            rvNotifications.visibility = View.GONE
                        } else {
                            scrollStates.visibility = View.GONE
                            rvNotifications.visibility = View.VISIBLE
                            notificationAdapter.submitList(res.data)
                        }
                    }
                    is ApiResult.Error -> {
                        tvError.text = res.message
                        scrollStates.visibility = View.VISIBLE
                        layoutError.visibility = View.VISIBLE
                        rvNotifications.visibility = View.GONE
                    }
                }
            }
        )
    }
}
