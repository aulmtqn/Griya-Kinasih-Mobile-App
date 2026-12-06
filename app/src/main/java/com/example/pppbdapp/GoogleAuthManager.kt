package com.example.pppbdapp

import android.content.Context
import com.example.pppbdapp.network.AuthPayload
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.UserProfile
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions

@Suppress("DEPRECATION")
object GoogleAuthManager {
    private const val PREFS_NAME = "griya_kinasih_auth_prefs"
    private const val KEY_IS_LOGGED_IN = "is_logged_in"
    private const val KEY_API_TOKEN = "api_token"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_USER_NAME = "user_name"
    private const val KEY_USER_EMAIL = "user_email"
    private const val KEY_USER_PHONE = "user_phone"
    private const val KEY_USER_AVATAR = "user_avatar"
    private const val KEY_USER_ROLE = "user_role"
    private const val KEY_WA_VERIFIED = "is_whatsapp_verified"

    val webClientId: String
        get() = BuildConfig.GOOGLE_CLIENT_ID

    val androidClientId: String
        get() = BuildConfig.GOOGLE_ANDROID_CLIENT_ID

    fun getGoogleSignInClient(context: Context): GoogleSignInClient {
        val builder = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestProfile()
        if (webClientId.isNotBlank()) {
            builder.requestIdToken(webClientId)
        }
        return GoogleSignIn.getClient(context, builder.build())
    }

    fun saveAuthPayload(context: Context, payload: AuthPayload) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_IS_LOGGED_IN, true)
            .putString(KEY_API_TOKEN, payload.token)
            .putString(KEY_USER_ID, payload.user.id)
            .putString(KEY_USER_NAME, payload.user.name)
            .putString(KEY_USER_EMAIL, payload.user.email)
            .putString(KEY_USER_PHONE, payload.user.phoneNumber)
            .putString(KEY_USER_AVATAR, payload.user.avatar.orEmpty())
            .putString(KEY_USER_ROLE, payload.user.role)
            .putBoolean(KEY_WA_VERIFIED, payload.user.isWhatsappVerified)
            .apply()
    }

    fun updateCachedUser(context: Context, user: UserProfile) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_IS_LOGGED_IN, false)) return
        prefs.edit()
            .putString(KEY_USER_ID, user.id)
            .putString(KEY_USER_NAME, user.name)
            .putString(KEY_USER_EMAIL, user.email)
            .putString(KEY_USER_PHONE, user.phoneNumber)
            .putString(KEY_USER_AVATAR, user.avatar.orEmpty())
            .putString(KEY_USER_ROLE, user.role)
            .putBoolean(KEY_WA_VERIFIED, user.isWhatsappVerified)
            .apply()
    }

    fun isLoggedIn(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_IS_LOGGED_IN, false) &&
            !prefs.getString(KEY_API_TOKEN, null).isNullOrBlank()
    }

    fun isWhatsappVerified(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_WA_VERIFIED, false)
    }

    fun getApiToken(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_API_TOKEN, "")
            .orEmpty()
    }

    fun getUserId(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_USER_ID, "")
            .orEmpty()
    }

    fun getUserName(context: Context): String {
        val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_USER_NAME, "")
            .orEmpty()
            .trim()
        return stored.ifBlank { "Pengguna Griya Kinasih" }
    }

    fun getUserEmail(context: Context): String {
        val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_USER_EMAIL, "")
            .orEmpty()
            .trim()
        return stored.ifBlank { "-" }
    }

    fun getUserPhone(context: Context): String {
        val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_USER_PHONE, "")
            .orEmpty()
            .trim()
        return stored.ifBlank { "Belum diverifikasi" }
    }

    fun getRawUserPhone(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_USER_PHONE, "")
            .orEmpty()
            .trim()
    }

    fun getUserAvatar(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_USER_AVATAR, null)
            ?.takeIf { it.isNotBlank() }
    }

    fun clearLocalOnly(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    fun clearSession(context: Context, onComplete: () -> Unit) {
        val appCtx = context.applicationContext
        GriyaApi.runAsync(
            activity = null,
            context = appCtx,
            block = { ctx -> GriyaApi.logoutSync(ctx) },
            onComplete = {
                clearLocalOnly(appCtx)
                getGoogleSignInClient(appCtx).signOut().addOnCompleteListener {
                    onComplete()
                }
            }
        )
    }
}
