package com.example.pppbdapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class PropertyDetailActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PROPERTY_ID = "extra_property_id"
        const val PROP_KOS_A = "kos_a"
        const val PROP_KOS_B = "kos_b"
        const val PROP_RUKO_A = "ruko_a"
        const val PROP_RUKO_B = "ruko_b"

        fun createIntent(context: Context, propertyId: String): Intent {
            return Intent(context, PropertyDetailActivity::class.java).apply {
                putExtra(EXTRA_PROPERTY_ID, propertyId)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_property_detail)

        val headerDetailInner = findViewById<View>(R.id.headerDetailInner)
        val bottomBookingContainer = findViewById<View>(R.id.bottomBookingContainer)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.detailRoot)) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            headerDetailInner.setPadding(
                dpToPx(14),
                systemBars.top + dpToPx(8),
                dpToPx(14),
                dpToPx(8)
            )
            bottomBookingContainer.setPadding(0, 0, 0, systemBars.bottom)
            insets
        }

        val propertyId = intent.getStringExtra(EXTRA_PROPERTY_ID) ?: PROP_KOS_A
        bindPropertyDetails(propertyId)

        findViewById<View>(R.id.btnBack).setOnClickListener {
            finish()
        }
    }

    private fun bindPropertyDetails(propertyId: String) {
        val tvHeaderTitle = findViewById<TextView>(R.id.tvDetailHeaderTitle)
        val mediaContainer = findViewById<View>(R.id.detailMediaContainer)
        val tvCategoryBadge = findViewById<TextView>(R.id.tvDetailCategoryBadge)
        val tvPropertyName = findViewById<TextView>(R.id.tvDetailPropertyName)
        val tvPrice = findViewById<TextView>(R.id.tvDetailPrice)
        val tvPeriod = findViewById<TextView>(R.id.tvDetailPeriod)
        val tvDescription = findViewById<TextView>(R.id.tvDetailDescription)

        val availabilityCard = findViewById<View>(R.id.availabilityCard)
        val ivStatusCheck = findViewById<ImageView>(R.id.ivStatusCheck)
        val tvAvailabilityTitle = findViewById<TextView>(R.id.tvAvailabilityTitle)
        val tvAvailabilityDesc = findViewById<TextView>(R.id.tvAvailabilityDesc)

        val layoutAvailableAction = findViewById<View>(R.id.layoutAvailableAction)
        val layoutUnavailableAction = findViewById<View>(R.id.layoutUnavailableAction)
        val tvBottomPriceAvail = findViewById<TextView>(R.id.tvBottomPriceAvail)
        val tvBottomPriceUnavail = findViewById<TextView>(R.id.tvBottomPriceUnavail)
        val btnBookingNow = findViewById<View>(R.id.btnBookingNow)
        val btnWaitingList = findViewById<View>(R.id.btnWaitingList)

        val isRuko = propertyId == PROP_RUKO_A || propertyId == PROP_RUKO_B
        val isAvailable = propertyId != PROP_RUKO_B

        val nameText = when (propertyId) {
            PROP_KOS_B -> getString(R.string.prop_kos_b_name)
            PROP_RUKO_A -> getString(R.string.prop_ruko_a_name)
            PROP_RUKO_B -> getString(R.string.prop_ruko_b_name)
            else -> getString(R.string.prop_kos_a_name)
        }

        val priceText = when (propertyId) {
            PROP_KOS_B -> getString(R.string.prop_kos_b_price)
            PROP_RUKO_A -> getString(R.string.prop_ruko_a_price)
            PROP_RUKO_B -> getString(R.string.prop_ruko_b_price)
            else -> getString(R.string.prop_kos_a_price)
        }

        val periodText = if (isRuko) {
            getString(R.string.prop_period_year)
        } else {
            getString(R.string.prop_period_month)
        }

        val descText = when (propertyId) {
            PROP_RUKO_A -> getString(R.string.detail_desc_ruko_a)
            PROP_RUKO_B -> getString(R.string.detail_desc_ruko_b)
            else -> getString(R.string.detail_desc_kos)
        }

        tvHeaderTitle.text = if (propertyId == PROP_RUKO_B) {
            "Detail $nameText"
        } else {
            getString(R.string.detail_title_default)
        }

        tvPropertyName.text = nameText
        tvPrice.text = priceText
        tvPeriod.text = periodText
        tvDescription.text = descText

        val accentColor = ContextCompat.getColor(
            this,
            if (isRuko) R.color.danger_700 else R.color.brand_800
        )

        if (isRuko) {
            mediaContainer.setBackgroundResource(R.drawable.bg_detail_ruko_media)
            tvCategoryBadge.setBackgroundResource(R.drawable.bg_status_unavailable_pill)
            tvCategoryBadge.setTextColor(accentColor)
            tvCategoryBadge.text = getString(R.string.filter_ruko)
        } else {
            mediaContainer.setBackgroundResource(R.drawable.bg_detail_kos_media)
            tvCategoryBadge.setBackgroundResource(R.drawable.bg_status_available_pill)
            tvCategoryBadge.setTextColor(accentColor)
            tvCategoryBadge.text = getString(R.string.filter_kos)
        }

        tvPrice.setTextColor(accentColor)

        if (isAvailable) {
            availabilityCard.setBackgroundResource(R.drawable.bg_avail_card)
            ivStatusCheck.visibility = View.VISIBLE
            tvAvailabilityTitle.text = getString(R.string.prop_status_available)
            tvAvailabilityTitle.setTextColor(ContextCompat.getColor(this, R.color.brand_800))
            tvAvailabilityDesc.text = getString(R.string.detail_avail_desc)

            layoutAvailableAction.visibility = View.VISIBLE
            layoutUnavailableAction.visibility = View.GONE
            tvBottomPriceAvail.text = priceText
            tvBottomPriceAvail.setTextColor(accentColor)

            btnBookingNow.setOnClickListener {
                Toast.makeText(
                    this,
                    "Booking $nameText dipilih",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else {
            availabilityCard.setBackgroundResource(R.drawable.bg_unavail_card)
            ivStatusCheck.visibility = View.GONE
            tvAvailabilityTitle.text = getString(R.string.prop_status_unavailable)
            tvAvailabilityTitle.setTextColor(ContextCompat.getColor(this, R.color.danger_700))
            tvAvailabilityDesc.text = getString(R.string.detail_unavail_desc)

            layoutAvailableAction.visibility = View.GONE
            layoutUnavailableAction.visibility = View.VISIBLE
            tvBottomPriceUnavail.text = priceText
            tvBottomPriceUnavail.setTextColor(accentColor)

            btnWaitingList.setOnClickListener {
                Toast.makeText(
                    this,
                    "Berhasil masuk Waiting List untuk $nameText",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }
}
