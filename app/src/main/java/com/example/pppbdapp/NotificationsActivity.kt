package com.example.pppbdapp

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.FormatUtils
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.NotificationItem
import com.google.android.material.card.MaterialCardView

class NotificationsActivity : AppCompatActivity() {

    private var unreadOnly = false
    private lateinit var pbLoading: ProgressBar
    private lateinit var chipAll: TextView
    private lateinit var chipUnread: TextView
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
        setContentView(R.layout.activity_notifications)

        if (!GoogleAuthManager.isLoggedIn(this)) {
            UiKit.openLoginScreen(this, "Silakan masuk untuk melihat notifikasi Anda.")
            finish()
            return
        }

        pbLoading = findViewById(R.id.pbNotifLoading)
        chipAll = findViewById(R.id.chipNotifAll)
        chipUnread = findViewById(R.id.chipNotifUnread)
        layoutError = findViewById(R.id.layoutNotifError)
        tvError = findViewById(R.id.tvNotifError)
        layoutEmpty = findViewById(R.id.layoutNotifEmpty)
        container = findViewById(R.id.containerNotifications)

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
        layoutError.visibility = View.GONE
        layoutEmpty.visibility = View.GONE
        container.removeAllViews()

        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getNotificationsSync(ctx, unreadOnly = unreadOnly) },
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

    private fun renderItems(items: List<NotificationItem>) {
        container.removeAllViews()
        for ((idx, item) in items.withIndex()) {
            val card = MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (idx > 0) topMargin = UiKit.dp(this@NotificationsActivity, 10)
                }
                radius = UiKit.dp(this@NotificationsActivity, 14).toFloat()
                cardElevation = UiKit.dp(this@NotificationsActivity, if (item.isRead) 1 else 2).toFloat()
                setCardBackgroundColor(
                    ContextCompat.getColor(
                        this@NotificationsActivity,
                        if (item.isRead) R.color.white else R.color.brand_50
                    )
                )
                strokeWidth = UiKit.dp(this@NotificationsActivity, 1)
                strokeColor = ContextCompat.getColor(
                    this@NotificationsActivity,
                    if (item.isRead) R.color.card_stroke else R.color.bijo_200
                )
                isClickable = true
                isFocusable = true
            }

            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                val p = UiKit.dp(this@NotificationsActivity, 14)
                setPadding(p, p, p, p)
            }

            val topRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            topRow.addView(TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                text = item.title
                textSize = 14f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@NotificationsActivity, R.color.heading_text))
            })

            if (!item.isRead) {
                topRow.addView(TextView(this).apply {
                    setBackgroundResource(R.drawable.bg_status_available_pill)
                    setPadding(UiKit.dp(this@NotificationsActivity, 8), UiKit.dp(this@NotificationsActivity, 2), UiKit.dp(this@NotificationsActivity, 8), UiKit.dp(this@NotificationsActivity, 2))
                    text = "Baru"
                    textSize = 10f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(this@NotificationsActivity, R.color.brand_800))
                })
            }
            box.addView(topRow)

            box.addView(TextView(this).apply {
                text = item.message
                textSize = 12.5f
                setTextColor(ContextCompat.getColor(this@NotificationsActivity, R.color.button_text))
                setPadding(0, UiKit.dp(this@NotificationsActivity, 6), 0, UiKit.dp(this@NotificationsActivity, 8))
            })

            box.addView(TextView(this).apply {
                text = FormatUtils.formatDateTime(item.createdAt)
                textSize = 11f
                setTextColor(ContextCompat.getColor(this@NotificationsActivity, R.color.body_text))
            })

            card.addView(box)
            card.setOnClickListener {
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
            container.addView(card)
        }
    }
}
