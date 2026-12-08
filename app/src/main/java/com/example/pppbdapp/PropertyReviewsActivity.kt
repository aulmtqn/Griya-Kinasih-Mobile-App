package com.example.pppbdapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.pppbdapp.adapter.ReviewAdapter
import com.example.pppbdapp.adapter.VerticalSpaceItemDecoration
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.GriyaApi

class PropertyReviewsActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PROPERTY_ID = "extra_property_id"
        const val EXTRA_PROPERTY_NAME = "extra_property_name"

        fun createIntent(context: Context, propertyId: String, propertyName: String): Intent {
            return Intent(context, PropertyReviewsActivity::class.java).apply {
                putExtra(EXTRA_PROPERTY_ID, propertyId)
                putExtra(EXTRA_PROPERTY_NAME, propertyName)
            }
        }
    }

    private var propertyId: String = ""
    private var selectedRating: Int? = null
    private lateinit var pbLoading: ProgressBar
    private lateinit var tvEmpty: TextView
    private lateinit var containerChips: LinearLayout
    private lateinit var rvReviews: RecyclerView
    private lateinit var reviewAdapter: ReviewAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContentView(R.layout.activity_property_reviews)

        propertyId = intent.getStringExtra(EXTRA_PROPERTY_ID).orEmpty()
        val propName = intent.getStringExtra(EXTRA_PROPERTY_NAME).orEmpty().ifBlank { "Properti Griya Kinasih" }

        findViewById<TextView>(R.id.tvReviewsPropertyName).text = propName
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        pbLoading = findViewById(R.id.pbReviewsLoading)
        tvEmpty = findViewById(R.id.tvReviewsEmpty)
        containerChips = findViewById(R.id.containerRatingFilterChips)
        rvReviews = findViewById(R.id.rvPropertyReviews)

        reviewAdapter = ReviewAdapter(compact = false)
        rvReviews.layoutManager = LinearLayoutManager(this)
        rvReviews.adapter = reviewAdapter
        rvReviews.addItemDecoration(VerticalSpaceItemDecoration(UiKit.dp(this, 10)))

        renderRatingChips()
        loadReviews()
    }

    private fun renderRatingChips() {
        containerChips.removeAllViews()
        val options = listOf<Pair<Int?, String>>(
            null to "Semua",
            5 to "5 ★",
            4 to "4 ★",
            3 to "3 ★",
            2 to "2 ★",
            1 to "1 ★"
        )
        for ((idx, pair) in options.withIndex()) {
            val (ratingVal, label) = pair
            val active = selectedRating == ratingVal
            val chip = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    UiKit.dp(this@PropertyReviewsActivity, 44)
                ).apply {
                    if (idx > 0) marginStart = UiKit.dp(this@PropertyReviewsActivity, 8)
                }
                setBackgroundResource(
                    if (active) R.drawable.bg_filter_chip_semua_active else R.drawable.bg_filter_chip_inactive
                )
                gravity = Gravity.CENTER
                setPadding(UiKit.dp(this@PropertyReviewsActivity, 14), 0, UiKit.dp(this@PropertyReviewsActivity, 14), 0)
                text = label
                textSize = 12f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(
                    ContextCompat.getColor(
                        this@PropertyReviewsActivity,
                        if (active) R.color.white else R.color.button_text
                    )
                )
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    selectedRating = ratingVal
                    renderRatingChips()
                    loadReviews()
                }
            }
            containerChips.addView(chip)
        }
    }

    private fun loadReviews() {
        pbLoading.visibility = View.VISIBLE
        tvEmpty.visibility = View.GONE
        rvReviews.visibility = View.GONE
        reviewAdapter.submitList(emptyList())

        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getPropertyReviewsSync(ctx, propertyId, rating = selectedRating) },
            onComplete = { res ->
                pbLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        if (res.data.isEmpty()) {
                            tvEmpty.text = "Belum ada ulasan untuk pilihan rating ini."
                            tvEmpty.visibility = View.VISIBLE
                            rvReviews.visibility = View.GONE
                        } else {
                            tvEmpty.visibility = View.GONE
                            rvReviews.visibility = View.VISIBLE
                            reviewAdapter.submitList(res.data)
                        }
                    }
                    is ApiResult.Error -> {
                        tvEmpty.text = res.message
                        tvEmpty.visibility = View.VISIBLE
                        rvReviews.visibility = View.GONE
                    }
                }
            }
        )
    }
}
