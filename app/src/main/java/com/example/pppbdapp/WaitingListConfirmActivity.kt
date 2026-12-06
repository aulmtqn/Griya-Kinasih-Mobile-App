package com.example.pppbdapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.FormatUtils
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.PropertyItem

class WaitingListConfirmActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PROP_ID = "extra_prop_id"
        const val EXTRA_PROP_NAME = "extra_prop_name"
        const val EXTRA_PROP_PRICE = "extra_prop_price"
        const val EXTRA_PROP_SUFFIX = "extra_prop_suffix"

        fun createIntent(context: Context, prop: PropertyItem): Intent {
            return Intent(context, WaitingListConfirmActivity::class.java).apply {
                putExtra(EXTRA_PROP_ID, prop.id)
                putExtra(EXTRA_PROP_NAME, prop.name)
                putExtra(EXTRA_PROP_PRICE, prop.price)
                putExtra(EXTRA_PROP_SUFFIX, prop.periodSuffix)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContentView(R.layout.activity_waiting_list_confirm)

        if (!UiKit.ensureAuthenticatedAndVerified(this, "masuk ke waiting list")) {
            finish()
            return
        }

        val propId = intent.getStringExtra(EXTRA_PROP_ID).orEmpty()
        val propName = intent.getStringExtra(EXTRA_PROP_NAME).orEmpty().ifBlank { "Properti Griya Kinasih" }
        val propPrice = intent.getDoubleExtra(EXTRA_PROP_PRICE, 0.0)
        val suffix = intent.getStringExtra(EXTRA_PROP_SUFFIX).orEmpty().ifBlank { "/ bulan" }

        val pbLoading = findViewById<ProgressBar>(R.id.pbWaitingConfirm)
        val cardPrompt = findViewById<View>(R.id.cardWaitingPrompt)
        val cardSuccess = findViewById<View>(R.id.cardWaitingSuccess)
        val tvError = findViewById<TextView>(R.id.tvWaitingConfirmError)
        val btnSubmit = findViewById<View>(R.id.btnSubmitJoinWaitingList)

        findViewById<TextView>(R.id.tvWaitingPropName).text = propName
        findViewById<TextView>(R.id.tvWaitingPropPrice).text = "${FormatUtils.rupiah(propPrice)} $suffix"

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnCancelJoinWaiting).setOnClickListener { finish() }

        btnSubmit.setOnClickListener {
            tvError.visibility = View.GONE
            pbLoading.visibility = View.VISIBLE
            btnSubmit.isEnabled = false
            GriyaApi.runAsync(
                activity = this,
                context = this,
                block = { ctx -> GriyaApi.joinWaitingListSync(ctx, propId) },
                onComplete = { res ->
                    pbLoading.visibility = View.GONE
                    btnSubmit.isEnabled = true
                    when (res) {
                        is ApiResult.Success -> {
                            cardPrompt.visibility = View.GONE
                            cardSuccess.visibility = View.VISIBLE
                        }
                        is ApiResult.Error -> {
                            tvError.text = res.message
                            tvError.visibility = View.VISIBLE
                        }
                    }
                }
            )
        }

        findViewById<View>(R.id.btnOpenMyWaitingList).setOnClickListener {
            startActivity(Intent(this, WaitingListActivity::class.java))
            finish()
        }
    }
}
