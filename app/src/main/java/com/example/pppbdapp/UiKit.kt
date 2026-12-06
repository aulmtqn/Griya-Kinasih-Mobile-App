package com.example.pppbdapp

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.Toast

@Suppress("DEPRECATION")
object UiKit {

    enum class NavTab { HOME, PROPERTI, SEWAAN, PROFILE }

    fun dp(context: Context, value: Int): Int {
        return (value * context.resources.displayMetrics.density).toInt()
    }

    fun setupBottomNav(activity: Activity, current: NavTab) {
        activity.findViewById<View?>(R.id.navHome)?.setOnClickListener {
            if (current != NavTab.HOME) {
                switchTab(activity, HomeActivity::class.java)
            }
        }
        activity.findViewById<View?>(R.id.navProperti)?.setOnClickListener {
            if (current != NavTab.PROPERTI) {
                switchTab(activity, PropertiesActivity::class.java)
            }
        }
        activity.findViewById<View?>(R.id.navSewaan)?.setOnClickListener {
            if (current != NavTab.SEWAAN) {
                switchTab(activity, RentalsActivity::class.java)
            }
        }
        activity.findViewById<View?>(R.id.navProfile)?.setOnClickListener {
            if (current != NavTab.PROFILE) {
                switchTab(activity, ProfileActivity::class.java)
            }
        }
    }

    private fun switchTab(activity: Activity, target: Class<out Activity>) {
        val intent = Intent(activity, target).apply {
            flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        activity.startActivity(intent)
        activity.overridePendingTransition(0, 0)
    }

    fun ensureAuthenticatedAndVerified(activity: Activity, actionLabel: String): Boolean {
        if (!GoogleAuthManager.isLoggedIn(activity)) {
            val intent = Intent(activity, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_SKIP_SPLASH, true)
                putExtra(
                    MainActivity.EXTRA_PROMPT_MESSAGE,
                    "Silakan masuk dengan akun Google terlebih dahulu untuk $actionLabel."
                )
            }
            activity.startActivity(intent)
            return false
        }
        if (!GoogleAuthManager.isWhatsappVerified(activity)) {
            Toast.makeText(
                activity,
                "Verifikasi nomor WhatsApp terlebih dahulu sebelum $actionLabel.",
                Toast.LENGTH_LONG
            ).show()
            activity.startActivity(Intent(activity, WhatsAppVerificationActivity::class.java))
            return false
        }
        return true
    }

    fun openLoginScreen(activity: Activity, promptMessage: String? = null) {
        val intent = Intent(activity, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_SKIP_SPLASH, true)
            if (!promptMessage.isNullOrBlank()) {
                putExtra(MainActivity.EXTRA_PROMPT_MESSAGE, promptMessage)
            }
        }
        activity.startActivity(intent)
    }

    fun normalizeWaPhone(raw: String): String {
        val digits = raw.replace(Regex("[^0-9]"), "")
        return when {
            digits.startsWith("0") -> "62" + digits.drop(1)
            digits.startsWith("62") -> digits
            digits.startsWith("8") -> "62$digits"
            else -> digits.ifBlank { "6285742221746" }
        }
    }

    fun openWhatsAppChat(context: Context, rawPhone: String, message: String) {
        val normalized = normalizeWaPhone(rawPhone)
        val url = "https://wa.me/$normalized?text=${Uri.encode(message)}"
        openExternalUrl(context, url)
    }

    fun openExternalUrl(context: Context, url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Tidak dapat membuka tautan eksternal pada perangkat ini.", Toast.LENGTH_SHORT).show()
        }
    }
}
