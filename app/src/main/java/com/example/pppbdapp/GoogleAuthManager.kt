package com.example.pppbdapp

import android.accounts.AccountManager
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.AccountPicker
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

@Suppress("DEPRECATION")
object GoogleAuthManager {
    private const val PREFS_NAME = "griya_kinasih_auth_prefs"
    private const val KEY_IS_LOGGED_IN = "is_logged_in"
    private const val KEY_USER_NAME = "user_name"
    private const val KEY_USER_EMAIL = "user_email"
    private const val KEY_ID_TOKEN = "id_token"
    private const val KEY_ACCESS_TOKEN = "access_token"

    val clientId: String
        get() = BuildConfig.GOOGLE_CLIENT_ID

    val clientSecret: String
        get() = BuildConfig.GOOGLE_CLIENT_SECRET

    fun createAccountPickerIntent(): Intent {
        return AccountPicker.newChooseAccountIntent(
            AccountPicker.AccountChooserOptions.Builder()
                .setAllowableAccountsTypes(listOf("com.google"))
                .build()
        )
    }

    fun getGoogleSignInClient(context: Context): GoogleSignInClient {
        val builder = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestProfile()
        if (clientId.isNotBlank()) {
            builder.requestIdToken(clientId)
            builder.requestServerAuthCode(clientId)
        }
        return GoogleSignIn.getClient(context, builder.build())
    }

    fun saveUserSession(
        context: Context,
        name: String,
        email: String,
        idToken: String? = null,
        accessToken: String? = null
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_IS_LOGGED_IN, true)
            .putString(KEY_USER_NAME, name)
            .putString(KEY_USER_EMAIL, email)
            .apply {
                if (!idToken.isNullOrBlank()) putString(KEY_ID_TOKEN, idToken)
                if (!accessToken.isNullOrBlank()) putString(KEY_ACCESS_TOKEN, accessToken)
            }
            .apply()
    }

    fun saveFromAccountPicker(context: Context, data: Intent?): Boolean {
        val email = data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return false

        val lastGoogleAccount = GoogleSignIn.getLastSignedInAccount(context)
        val displayName = if (
            lastGoogleAccount != null &&
            lastGoogleAccount.email.equals(email, ignoreCase = true) &&
            !lastGoogleAccount.displayName.isNullOrBlank()
        ) {
            lastGoogleAccount.displayName!!
        } else {
            deriveDisplayNameFromEmail(email)
        }

        saveUserSession(
            context = context,
            name = displayName,
            email = email,
            idToken = lastGoogleAccount?.idToken
        )
        return true
    }

    fun saveFromAccount(context: Context, account: GoogleSignInAccount) {
        val email = account.email?.takeIf { it.isNotBlank() } ?: return
        val name = account.displayName?.takeIf { it.isNotBlank() }
            ?: deriveDisplayNameFromEmail(email)
        saveUserSession(context, name, email, account.idToken)

        val authCode = account.serverAuthCode
        if (!authCode.isNullOrBlank()) {
            exchangeAuthCodeAsync(context.applicationContext, authCode)
        }
    }

    fun deriveDisplayNameFromEmail(email: String): String {
        val localPart = email.substringBefore("@").trim()
        if (localPart.isEmpty()) return email

        val parts = localPart
            .split(".", "_", "-")
            .map { part ->
                val stripped = part.trimEnd { it.isDigit() }
                (if (stripped.isNotEmpty()) stripped else part).lowercase()
            }
            .filter { it.isNotEmpty() }

        if (parts.isEmpty()) {
            return localPart.replaceFirstChar { it.uppercaseChar() }
        }

        return parts.joinToString(" ") { word ->
            word.replaceFirstChar { it.uppercaseChar() }
        }
    }

    fun isLoggedIn(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val storedEmail = prefs.getString(KEY_USER_EMAIL, null)
        val defaultPlaceholderEmail = context.getString(R.string.profile_default_email)

        if (storedEmail == defaultPlaceholderEmail) {
            prefs.edit().clear().apply()
            return false
        }

        val hasValidPrefs = prefs.getBoolean(KEY_IS_LOGGED_IN, false) &&
            !storedEmail.isNullOrBlank()
        val hasGoogleAccount = !GoogleSignIn.getLastSignedInAccount(context)?.email.isNullOrBlank()
        return hasValidPrefs || hasGoogleAccount
    }

    fun getUserName(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val storedName = prefs.getString(KEY_USER_NAME, null)?.takeIf { it.isNotBlank() }
        if (storedName != null) {
            return storedName
        }

        val account = GoogleSignIn.getLastSignedInAccount(context)
        if (!account?.displayName.isNullOrBlank()) {
            return account!!.displayName!!
        }
        if (!account?.email.isNullOrBlank()) {
            return deriveDisplayNameFromEmail(account!!.email!!)
        }

        val storedEmail = prefs.getString(KEY_USER_EMAIL, null)?.takeIf { it.isNotBlank() }
        if (storedEmail != null) {
            return deriveDisplayNameFromEmail(storedEmail)
        }

        return context.getString(R.string.profile_default_name)
    }

    fun getUserEmail(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val storedEmail = prefs.getString(KEY_USER_EMAIL, null)?.takeIf { it.isNotBlank() }
        if (storedEmail != null) {
            return storedEmail
        }

        val account = GoogleSignIn.getLastSignedInAccount(context)
        if (!account?.email.isNullOrBlank()) {
            return account!!.email!!
        }

        return context.getString(R.string.profile_default_email)
    }

    fun clearSession(context: Context, onComplete: () -> Unit) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
        getGoogleSignInClient(context).signOut().addOnCompleteListener {
            onComplete()
        }
    }

    private fun exchangeAuthCodeAsync(context: Context, authCode: String) {
        Thread {
            try {
                val tokenUrl = URL("https://oauth2.googleapis.com/token")
                val conn = (tokenUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                }
                val body = listOf(
                    "code" to authCode,
                    "client_id" to clientId,
                    "client_secret" to clientSecret,
                    "grant_type" to "authorization_code",
                    "redirect_uri" to ""
                ).joinToString("&") { (k, v) ->
                    "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
                }
                OutputStreamWriter(conn.outputStream).use { it.write(body) }
                if (conn.responseCode in 200..299) {
                    val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(responseText)
                    val idToken = json.optString("id_token")
                    val accessToken = json.optString("access_token")

                    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    prefs.edit().apply {
                        if (idToken.isNotBlank()) putString(KEY_ID_TOKEN, idToken)
                        if (accessToken.isNotBlank()) putString(KEY_ACCESS_TOKEN, accessToken)
                    }.apply()

                    if (accessToken.isNotBlank()) {
                        fetchGoogleUserInfo(context, accessToken)
                    }
                }
            } catch (_: Exception) {
                // Keep local session if token exchange fails
            }
        }.start()
    }

    private fun fetchGoogleUserInfo(context: Context, accessToken: String) {
        try {
            val userInfoUrl = URL("https://www.googleapis.com/oauth2/v3/userinfo")
            val conn = (userInfoUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            if (conn.responseCode in 200..299) {
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseText)
                val email = json.optString("email")
                val name = json.optString("name")
                if (email.isNotBlank()) {
                    saveUserSession(
                        context = context,
                        name = name.ifBlank { deriveDisplayNameFromEmail(email) },
                        email = email,
                        accessToken = accessToken
                    )
                }
            }
        } catch (_: Exception) {
            // Ignore network errors and keep existing profile info
        }
    }
}
