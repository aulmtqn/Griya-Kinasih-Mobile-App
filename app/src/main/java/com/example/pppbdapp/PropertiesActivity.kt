package com.example.pppbdapp

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

@Suppress("DEPRECATION")
class PropertiesActivity : AppCompatActivity() {

    private enum class PropertyFilter {
        SEMUA, KOS, RUKO
    }

    private lateinit var propertiRoot: View
    private lateinit var btnFilterSemua: TextView
    private lateinit var btnFilterKos: TextView
    private lateinit var btnFilterRuko: TextView
    private lateinit var rowKosCards: View
    private lateinit var rowRukoCards: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_properties)

        propertiRoot = findViewById(R.id.propertiRoot)
        val headerProperti = findViewById<View>(R.id.headerProperti)
        val bottomNavigationContainer = findViewById<View>(R.id.bottomNavigationContainer)

        ViewCompat.setOnApplyWindowInsetsListener(propertiRoot) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            headerProperti.setPadding(
                dpToPx(18),
                systemBars.top + dpToPx(22),
                dpToPx(18),
                dpToPx(14)
            )
            bottomNavigationContainer.setPadding(0, 0, 0, systemBars.bottom)
            insets
        }

        btnFilterSemua = findViewById(R.id.btnFilterSemua)
        btnFilterKos = findViewById(R.id.btnFilterKos)
        btnFilterRuko = findViewById(R.id.btnFilterRuko)
        rowKosCards = findViewById(R.id.rowKosCards)
        rowRukoCards = findViewById(R.id.rowRukoCards)

        setupClickListeners()
        applyFilter(PropertyFilter.SEMUA)
    }

    private fun setupClickListeners() {
        btnFilterSemua.setOnClickListener {
            applyFilter(PropertyFilter.SEMUA)
        }

        btnFilterKos.setOnClickListener {
            applyFilter(PropertyFilter.KOS)
        }

        btnFilterRuko.setOnClickListener {
            applyFilter(PropertyFilter.RUKO)
        }

        // Property Card & "Lihat Detail" click listeners
        val openKosA = View.OnClickListener {
            startActivity(
                PropertyDetailActivity.createIntent(this, PropertyDetailActivity.PROP_KOS_A)
            )
        }
        findViewById<View>(R.id.cardPropKosA).setOnClickListener(openKosA)
        findViewById<View>(R.id.btnDetailPropKosA).setOnClickListener(openKosA)

        val openKosB = View.OnClickListener {
            startActivity(
                PropertyDetailActivity.createIntent(this, PropertyDetailActivity.PROP_KOS_B)
            )
        }
        findViewById<View>(R.id.cardPropKosB).setOnClickListener(openKosB)
        findViewById<View>(R.id.btnDetailPropKosB).setOnClickListener(openKosB)

        val openRukoA = View.OnClickListener {
            startActivity(
                PropertyDetailActivity.createIntent(this, PropertyDetailActivity.PROP_RUKO_A)
            )
        }
        findViewById<View>(R.id.cardPropRukoA).setOnClickListener(openRukoA)
        findViewById<View>(R.id.btnDetailPropRukoA).setOnClickListener(openRukoA)

        val openRukoB = View.OnClickListener {
            startActivity(
                PropertyDetailActivity.createIntent(this, PropertyDetailActivity.PROP_RUKO_B)
            )
        }
        findViewById<View>(R.id.cardPropRukoB).setOnClickListener(openRukoB)
        findViewById<View>(R.id.btnDetailPropRukoB).setOnClickListener(openRukoB)

        // Bottom Navigation
        findViewById<View>(R.id.navHome).setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            }
            startActivity(intent)
            overridePendingTransition(0, 0)
        }

        findViewById<View>(R.id.navProperti).setOnClickListener {
            // Already on Properti
        }

        findViewById<View>(R.id.navSewaan).setOnClickListener {
            Toast.makeText(this, getString(R.string.nav_sewaan), Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.navProfile).setOnClickListener {
            val intent = Intent(this, ProfileActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            }
            startActivity(intent)
            overridePendingTransition(0, 0)
        }
    }

    private fun applyFilter(filter: PropertyFilter) {
        val whiteColor = ContextCompat.getColor(this, R.color.white)
        val inactiveTextColor = ContextCompat.getColor(this, R.color.closing_body_text)

        // Reset all chips to inactive first
        btnFilterSemua.setBackgroundResource(R.drawable.bg_filter_chip_inactive)
        btnFilterSemua.setTextColor(inactiveTextColor)
        btnFilterKos.setBackgroundResource(R.drawable.bg_filter_chip_inactive)
        btnFilterKos.setTextColor(inactiveTextColor)
        btnFilterRuko.setBackgroundResource(R.drawable.bg_filter_chip_inactive)
        btnFilterRuko.setTextColor(inactiveTextColor)

        val rukoLayoutParams = rowRukoCards.layoutParams as ViewGroup.MarginLayoutParams

        when (filter) {
            PropertyFilter.SEMUA -> {
                // Matches Figma 1:201 (PROPERTI)
                btnFilterSemua.setBackgroundResource(R.drawable.bg_filter_chip_semua_active)
                btnFilterSemua.setTextColor(whiteColor)
                propertiRoot.setBackgroundResource(R.drawable.bg_profile_screen)
                rowKosCards.visibility = View.VISIBLE
                rowRukoCards.visibility = View.VISIBLE
                rukoLayoutParams.topMargin = dpToPx(12)
                rowRukoCards.layoutParams = rukoLayoutParams
            }
            PropertyFilter.KOS -> {
                // Matches Figma 1:327 (KOS)
                btnFilterKos.setBackgroundResource(R.drawable.bg_filter_chip_kos_active)
                btnFilterKos.setTextColor(whiteColor)
                propertiRoot.setBackgroundColor(ContextCompat.getColor(this, R.color.bijo_25))
                rowKosCards.visibility = View.VISIBLE
                rowRukoCards.visibility = View.GONE
            }
            PropertyFilter.RUKO -> {
                // Matches Figma 1:413 (RUKO)
                btnFilterRuko.setBackgroundResource(R.drawable.bg_filter_chip_ruko_active)
                btnFilterRuko.setTextColor(whiteColor)
                propertiRoot.setBackgroundColor(ContextCompat.getColor(this, R.color.ruko_page_bg))
                rowKosCards.visibility = View.GONE
                rowRukoCards.visibility = View.VISIBLE
                rukoLayoutParams.topMargin = 0
                rowRukoCards.layoutParams = rukoLayoutParams
            }
        }
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }
}
