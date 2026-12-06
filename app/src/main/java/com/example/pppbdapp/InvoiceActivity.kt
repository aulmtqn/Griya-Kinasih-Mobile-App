package com.example.pppbdapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.View
import android.webkit.WebView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.GriyaApi
import java.io.File

class InvoiceActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PAYMENT_ID = "extra_payment_id"

        fun createIntent(context: Context, paymentId: String): Intent {
            return Intent(context, InvoiceActivity::class.java).apply {
                putExtra(EXTRA_PAYMENT_ID, paymentId)
            }
        }
    }

    private var paymentId: String = ""
    private var invoiceLoaded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContentView(R.layout.activity_invoice)

        paymentId = intent.getStringExtra(EXTRA_PAYMENT_ID).orEmpty()

        val pbLoading = findViewById<ProgressBar>(R.id.pbInvoiceLoading)
        val tvError = findViewById<TextView>(R.id.tvInvoiceError)
        val webView = findViewById<WebView>(R.id.webViewInvoice)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<View>(R.id.btnPrintInvoice).setOnClickListener {
            if (!invoiceLoaded) {
                Toast.makeText(this, "Tunggu pratinjau invoice selesai dimuat.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val printManager = getSystemService(Context.PRINT_SERVICE) as PrintManager
            val jobName = "Invoice_GriyaKinasih_$paymentId"
            val adapter = webView.createPrintDocumentAdapter(jobName)
            printManager.print(jobName, adapter, PrintAttributes.Builder().build())
        }

        findViewById<View>(R.id.btnDownloadSharePdf).setOnClickListener {
            if (paymentId.isBlank()) return@setOnClickListener
            pbLoading.visibility = View.VISIBLE
            val outDir = File(cacheDir, "invoices").apply { mkdirs() }
            val outFile = File(outDir, "Invoice-$paymentId.pdf")
            GriyaApi.runAsync(
                activity = this,
                context = this,
                block = { ctx -> GriyaApi.downloadInvoicePdfSync(ctx, paymentId, outFile) },
                onComplete = { res ->
                    pbLoading.visibility = View.GONE
                    when (res) {
                        is ApiResult.Success -> {
                            shareOrOpenPdf(res.data)
                        }
                        is ApiResult.Error -> {
                            Toast.makeText(this, res.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            )
        }

        if (paymentId.isBlank()) {
            tvError.text = "ID pembayaran tidak valid."
            tvError.visibility = View.VISIBLE
            return
        }

        pbLoading.visibility = View.VISIBLE
        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.fetchInvoiceHtmlSync(ctx, paymentId) },
            onComplete = { res ->
                pbLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        invoiceLoaded = true
                        webView.loadDataWithBaseURL(
                            GriyaApi.getBaseUrl(this),
                            res.data,
                            "text/html",
                            "UTF-8",
                            null
                        )
                    }
                    is ApiResult.Error -> {
                        tvError.text = res.message
                        tvError.visibility = View.VISIBLE
                    }
                }
            }
        )
    }

    private fun shareOrOpenPdf(file: File) {
        try {
            val uri = FileProvider.getUriForFile(
                this,
                "${applicationContext.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Bukti Pembayaran Griya Kinasih")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, "Simpan atau Bagikan Invoice PDF"))
        } catch (_: Exception) {
            Toast.makeText(this, "PDF berhasil disimpan di cache aplikasi.", Toast.LENGTH_SHORT).show()
        }
    }
}
