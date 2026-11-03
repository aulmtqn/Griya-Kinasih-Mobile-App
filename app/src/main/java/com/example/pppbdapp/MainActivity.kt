package com.example.pppbdapp

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException

@Suppress("DEPRECATION")
class MainActivity : AppCompatActivity() {

    private val googleAccountPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            if (GoogleAuthManager.saveFromAccountPicker(this, result.data)) {
                navigateToProfile()
                return@registerForActivityResult
            }
        }

        // Also handle standard GoogleSignInAccount intent payload if present
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            GoogleAuthManager.saveFromAccount(this, account)
            navigateToProfile()
        } catch (_: ApiException) {
            // User canceled or closed the dialog without selecting an account
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (GoogleAuthManager.isLoggedIn(this)) {
            navigateToProfile()
            return
        }

        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        findViewById<View>(R.id.btnGoogleLogin).setOnClickListener {
            try {
                val pickerIntent = GoogleAuthManager.createAccountPickerIntent()
                googleAccountPickerLauncher.launch(pickerIntent)
            } catch (e: Exception) {
                Toast.makeText(
                    this,
                    "Gagal membuka pemilihan akun Google: ${e.localizedMessage}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun navigateToProfile() {
        val intent = Intent(this, ProfileActivity::class.java)
        startActivity(intent)
        finish()
    }
}
