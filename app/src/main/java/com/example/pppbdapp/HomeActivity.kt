package com.example.pppbdapp

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

@Suppress("DEPRECATION")
class HomeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_home)

        val headerHomeInner = findViewById<View>(R.id.headerHomeInner)
        val bottomNavigationContainer = findViewById<View>(R.id.bottomNavigationContainer)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.homeRoot)) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            headerHomeInner.setPadding(
                dpToPx(18),
                systemBars.top + dpToPx(10),
                dpToPx(18),
                dpToPx(10)
            )
            bottomNavigationContainer.setPadding(0, 0, 0, systemBars.bottom)
            insets
        }

        setupClickListeners()
    }

    private fun setupClickListeners() {
        findViewById<View>(R.id.btnNotification).setOnClickListener {
            Toast.makeText(this, "Tidak ada notifikasi baru", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnSeeAllProperties).setOnClickListener {
            navigateToProperties()
        }

        // Property Card & "Lihat Detail" click listeners
        val openKosA = View.OnClickListener {
            startActivity(
                PropertyDetailActivity.createIntent(this, PropertyDetailActivity.PROP_KOS_A)
            )
        }
        findViewById<View>(R.id.cardHomeKosA).setOnClickListener(openKosA)
        findViewById<View>(R.id.btnDetailHomeKosA).setOnClickListener(openKosA)

        val openKosB = View.OnClickListener {
            startActivity(
                PropertyDetailActivity.createIntent(this, PropertyDetailActivity.PROP_KOS_B)
            )
        }
        findViewById<View>(R.id.cardHomeKosB).setOnClickListener(openKosB)
        findViewById<View>(R.id.btnDetailHomeKosB).setOnClickListener(openKosB)

        val openRukoA = View.OnClickListener {
            startActivity(
                PropertyDetailActivity.createIntent(this, PropertyDetailActivity.PROP_RUKO_A)
            )
        }
        findViewById<View>(R.id.cardHomeRukoA).setOnClickListener(openRukoA)
        findViewById<View>(R.id.btnDetailHomeRukoA).setOnClickListener(openRukoA)

        val openRukoB = View.OnClickListener {
            startActivity(
                PropertyDetailActivity.createIntent(this, PropertyDetailActivity.PROP_RUKO_B)
            )
        }
        findViewById<View>(R.id.cardHomeRukoB).setOnClickListener(openRukoB)
        findViewById<View>(R.id.btnDetailHomeRukoB).setOnClickListener(openRukoB)

        // Bottom Navigation
        findViewById<View>(R.id.navHome).setOnClickListener {
            // Already on Home
        }

        findViewById<View>(R.id.navProperti).setOnClickListener {
            navigateToProperties()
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

    private fun navigateToProperties() {
        val intent = Intent(this, PropertiesActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        startActivity(intent)
        overridePendingTransition(0, 0)
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }
}
