package com.example.pppbdapp.network

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.pppbdapp.BuildConfig
import com.example.pppbdapp.GoogleAuthManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.Executors

sealed class ApiResult<out T> {
    data class Success<T>(val data: T, val message: String = "") : ApiResult<T>()
    data class Error(
        val code: Int,
        val message: String,
        val fieldErrors: Map<String, String> = emptyMap()
    ) : ApiResult<Nothing>()
}

object GriyaApi {
    private const val PREF_SERVER = "griya_kinasih_server_prefs"
    private const val KEY_CUSTOM_BASE_URL = "custom_base_url"
    private const val KEY_RESOLVED_BASE_URL = "resolved_base_url"

    private val executor = Executors.newFixedThreadPool(4)
    private val mainHandler = Handler(Looper.getMainLooper())

    fun isEmulator(): Boolean {
        return (Build.FINGERPRINT.startsWith("generic")
            || Build.FINGERPRINT.lowercase().contains("emulator")
            || Build.MODEL.contains("google_sdk")
            || Build.MODEL.contains("Emulator")
            || Build.MODEL.contains("Android SDK built for")
            || Build.MANUFACTURER.contains("Genymotion")
            || Build.PRODUCT.contains("sdk")
            || Build.HARDWARE.contains("goldfish")
            || Build.HARDWARE.contains("ranchu"))
    }

    fun getDefaultBaseUrl(): String {
        return if (isEmulator()) {
            BuildConfig.API_BASE_URL_EMULATOR.trimEnd('/')
        } else {
            BuildConfig.API_BASE_URL_LAN.trimEnd('/')
        }
    }

    fun getCustomBaseUrl(context: Context): String {
        return context.getSharedPreferences(PREF_SERVER, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_BASE_URL, "")
            .orEmpty()
            .trim()
            .trimEnd('/')
    }

    fun setCustomBaseUrl(context: Context, url: String) {
        val cleaned = url.trim().trimEnd('/')
        context.getSharedPreferences(PREF_SERVER, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_BASE_URL, cleaned)
            .putString(KEY_RESOLVED_BASE_URL, cleaned)
            .apply()
    }

    fun getBaseUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_SERVER, Context.MODE_PRIVATE)
        val custom = prefs.getString(KEY_CUSTOM_BASE_URL, "").orEmpty().trim().trimEnd('/')
        if (custom.isNotBlank()) return custom
        val resolved = prefs.getString(KEY_RESOLVED_BASE_URL, "").orEmpty().trim().trimEnd('/')
        if (resolved.isNotBlank()) return resolved
        return getDefaultBaseUrl()
    }

    private fun resolveReachableBaseUrlSync(context: Context): String {
        val custom = getCustomBaseUrl(context)
        if (custom.isNotBlank()) return custom

        val candidates = if (isEmulator()) {
            listOf(
                BuildConfig.API_BASE_URL_EMULATOR.trimEnd('/'),
                "http://10.0.2.2:8000",
                "http://127.0.0.1:8000"
            ).distinct()
        } else {
            listOf(
                getBaseUrl(context),
                "http://127.0.0.1:8000",
                BuildConfig.API_BASE_URL_LAN.trimEnd('/'),
                "http://192.168.137.1:8000"
            ).distinct()
        }

        for (base in candidates) {
            if (base.isBlank()) continue
            if (probeBaseUrlSync(base)) {
                context.getSharedPreferences(PREF_SERVER, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_RESOLVED_BASE_URL, base)
                    .apply()
                return base
            }
        }
        return getDefaultBaseUrl()
    }

    fun probeBaseUrlSync(base: String): Boolean {
        return try {
            val clean = base.trim().trimEnd('/')
            val conn = (URL("$clean/api/settings").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 1400
                readTimeout = 2000
                setRequestProperty("Accept", "application/json")
            }
            val ok = conn.responseCode in 200..299
            conn.disconnect()
            ok
        } catch (_: Exception) {
            false
        }
    }

    fun resolveAssetUrl(context: Context, rawUrl: String?): String? {
        val cleaned = rawUrl?.trim().orEmpty()
        if (cleaned.isBlank() || cleaned.equals("null", ignoreCase = true)) return null
        val activeBase = getBaseUrl(context)
        return try {
            if (!cleaned.startsWith("http://") && !cleaned.startsWith("https://")) {
                "$activeBase/${cleaned.trimStart('/')}"
            } else {
                val uri = URI(cleaned)
                val host = uri.host?.lowercase().orEmpty()
                if (host == "localhost" || host == "127.0.0.1" || host == "0.0.0.0" || host == "10.0.2.2") {
                    val activeUri = URI(activeBase)
                    URI(
                        activeUri.scheme,
                        null,
                        activeUri.host,
                        activeUri.port,
                        uri.path,
                        uri.query,
                        uri.fragment
                    ).toString()
                } else {
                    cleaned
                }
            }
        } catch (_: Exception) {
            cleaned
        }
    }

    fun <T> runAsync(
        activity: Activity?,
        context: Context,
        block: (Context) -> ApiResult<T>,
        onComplete: (ApiResult<T>) -> Unit
    ) {
        val appCtx = context.applicationContext
        executor.execute {
            val res = try {
                block(appCtx)
            } catch (e: Exception) {
                ApiResult.Error(0, "Gagal terhubung ke server: ${e.localizedMessage ?: "Periksa jaringan Anda"}")
            }
            mainHandler.post {
                if (activity != null && (activity.isFinishing || activity.isDestroyed)) {
                    return@post
                }
                onComplete(res)
            }
        }
    }

    private fun requestJsonSync(
        context: Context,
        method: String,
        path: String,
        query: Map<String, String?> = emptyMap(),
        jsonBody: JSONObject? = null,
        requireAuth: Boolean = false
    ): ApiResult<JSONObject> {
        var baseUrl = getBaseUrl(context)
        val firstAttempt = executeHttpJson(context, baseUrl, method, path, query, jsonBody, requireAuth)
        if (firstAttempt is ApiResult.Error && firstAttempt.code == 0 && getCustomBaseUrl(context).isBlank()) {
            val discovered = resolveReachableBaseUrlSync(context)
            if (discovered != baseUrl) {
                baseUrl = discovered
                return executeHttpJson(context, baseUrl, method, path, query, jsonBody, requireAuth)
            }
        }
        return firstAttempt
    }

    private fun executeHttpJson(
        context: Context,
        baseUrl: String,
        method: String,
        path: String,
        query: Map<String, String?>,
        jsonBody: JSONObject?,
        requireAuth: Boolean
    ): ApiResult<JSONObject> {
        val token = GoogleAuthManager.getApiToken(context)
        if (requireAuth && token.isBlank()) {
            return ApiResult.Error(401, "Sesi login tidak ditemukan. Silakan masuk terlebih dahulu.")
        }

        val qs = query.entries
            .filter { !it.value.isNullOrBlank() }
            .joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v!!, "UTF-8")}"
            }
        val fullUrl = buildString {
            append(baseUrl.trimEnd('/'))
            append(if (path.startsWith("/")) path else "/$path")
            if (qs.isNotEmpty()) {
                append(if (path.contains("?")) "&" else "?")
                append(qs)
            }
        }

        var conn: HttpURLConnection? = null
        return try {
            val upperMethod = method.uppercase()
            conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9000
                readTimeout = 12000
                setRequestProperty("Accept", "application/json")
                if (token.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
                if (upperMethod == "PATCH") {
                    requestMethod = "POST"
                    setRequestProperty("X-HTTP-Method-Override", "PATCH")
                } else {
                    requestMethod = upperMethod
                }
                if (jsonBody != null || upperMethod == "POST" || upperMethod == "PATCH") {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
            }

            if (jsonBody != null || method.uppercase() in listOf("POST", "PATCH")) {
                val payload = (jsonBody?.toString() ?: "{}").toByteArray(Charsets.UTF_8)
                conn.outputStream.use { it.write(payload) }
            }

            val code = conn.responseCode
            val rawText = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()

            if (code == 401 && requireAuth) {
                GoogleAuthManager.clearLocalOnly(context)
            }

            val json = if (rawText.isNotBlank()) JSONObject(rawText) else JSONObject()
            if (code in 200..299 && json.optBoolean("success", true)) {
                ApiResult.Success(json, json.optCleanString("message"))
            } else {
                val errMap = mutableMapOf<String, String>()
                val errorsObj = json.optJSONObject("errors")
                if (errorsObj != null) {
                    val keys = errorsObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val arr = errorsObj.optJSONArray(k)
                        val firstMsg = arr?.optString(0).orEmpty().ifBlank { errorsObj.optCleanString(k) }
                        if (firstMsg.isNotBlank()) {
                            errMap[k] = firstMsg
                        }
                    }
                }
                val msg = json.optCleanString("message").ifBlank {
                    errMap.values.firstOrNull() ?: "Permintaan gagal diproses (HTTP $code)."
                }
                ApiResult.Error(code, msg, errMap)
            }
        } catch (e: Exception) {
            ApiResult.Error(
                0,
                "Tidak dapat terhubung ke server Griya Kinasih ($baseUrl). Pastikan backend Laravel aktif."
            )
        } finally {
            conn?.disconnect()
        }
    }

    private fun extractListArray(root: JSONObject): JSONArray {
        val dataNode = root.opt("data")
        return when (dataNode) {
            is JSONArray -> dataNode
            is JSONObject -> dataNode.optJSONArray("data") ?: JSONArray()
            else -> JSONArray()
        }
    }

    fun loginWithGoogleSync(context: Context, idToken: String): ApiResult<AuthPayload> {
        val body = JSONObject().put("token", idToken)
        return when (val res = requestJsonSync(context, "POST", "/api/auth/google", jsonBody = body)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                val userObj = data.optJSONObject("user") ?: JSONObject()
                val token = data.optCleanString("token")
                val user = UserProfile.fromJson(userObj)
                if (token.isBlank() || user.id.isBlank()) {
                    ApiResult.Error(500, "Data autentikasi dari server tidak lengkap.")
                } else {
                    ApiResult.Success(AuthPayload(user, token), res.message)
                }
            }
            is ApiResult.Error -> res
        }
    }

    fun logoutSync(context: Context): ApiResult<Boolean> {
        return when (val res = requestJsonSync(context, "POST", "/api/logout", requireAuth = false)) {
            is ApiResult.Success -> ApiResult.Success(true, res.message)
            is ApiResult.Error -> ApiResult.Success(true)
        }
    }

    fun getProfileSync(context: Context): ApiResult<UserProfile> {
        return when (val res = requestJsonSync(context, "GET", "/api/profile", requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                val user = UserProfile.fromJson(data)
                GoogleAuthManager.updateCachedUser(context, user)
                ApiResult.Success(user, res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun updateProfileSync(context: Context, name: String, avatarFile: File? = null): ApiResult<UserProfile> {
        if (avatarFile == null) {
            val body = JSONObject().put("name", name.trim())
            return when (val res = requestJsonSync(context, "PATCH", "/api/profile", jsonBody = body, requireAuth = true)) {
                is ApiResult.Success -> {
                    val user = UserProfile.fromJson(res.data.optJSONObject("data") ?: JSONObject())
                    GoogleAuthManager.updateCachedUser(context, user)
                    ApiResult.Success(user, res.message)
                }
                is ApiResult.Error -> res
            }
        }

        val token = GoogleAuthManager.getApiToken(context)
        if (token.isBlank()) {
            return ApiResult.Error(401, "Sesi login tidak ditemukan.")
        }
        val baseUrl = getBaseUrl(context)
        val boundary = "----GriyaKinasihBoundary${UUID.randomUUID()}"
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("$baseUrl/api/profile").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 12000
                readTimeout = 15000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }
            DataOutputStream(conn.outputStream).use { out ->
                fun writeField(fieldName: String, value: String) {
                    out.writeBytes("--$boundary\r\n")
                    out.writeBytes("Content-Disposition: form-data; name=\"$fieldName\"\r\n\r\n")
                    out.write(value.toByteArray(Charsets.UTF_8))
                    out.writeBytes("\r\n")
                }
                writeField("_method", "PATCH")
                writeField("name", name.trim())

                val ext = avatarFile.extension.lowercase()
                val mime = when (ext) {
                    "png" -> "image/png"
                    "webp" -> "image/webp"
                    else -> "image/jpeg"
                }
                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Disposition: form-data; name=\"avatar\"; filename=\"${avatarFile.name}\"\r\n")
                out.writeBytes("Content-Type: $mime\r\n\r\n")
                out.write(avatarFile.readBytes())
                out.writeBytes("\r\n")
                out.writeBytes("--$boundary--\r\n")
                out.flush()
            }

            val code = conn.responseCode
            val raw = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()
            val json = if (raw.isNotBlank()) JSONObject(raw) else JSONObject()
            if (code in 200..299 && json.optBoolean("success", true)) {
                val user = UserProfile.fromJson(json.optJSONObject("data") ?: JSONObject())
                GoogleAuthManager.updateCachedUser(context, user)
                ApiResult.Success(user, json.optCleanString("message"))
            } else {
                ApiResult.Error(code, json.optCleanString("message").ifBlank { "Gagal memperbarui profil." })
            }
        } catch (e: Exception) {
            ApiResult.Error(0, "Gagal mengunggah foto profil: ${e.localizedMessage}")
        } finally {
            conn?.disconnect()
        }
    }

    fun getWhatsAppStatusSync(context: Context): ApiResult<WhatsAppVerificationSession?> {
        return when (val res = requestJsonSync(context, "GET", "/api/whatsapp-verification/status", requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                data.optJSONObject("user")?.let {
                    GoogleAuthManager.updateCachedUser(context, UserProfile.fromJson(it))
                }
                val verObj = data.optJSONObject("verification")
                if (verObj != null) {
                    ApiResult.Success(WhatsAppVerificationSession.fromJson(data), res.message)
                } else {
                    ApiResult.Success(null, res.message)
                }
            }
            is ApiResult.Error -> res
        }
    }

    fun startWhatsAppVerificationSync(
        context: Context,
        name: String,
        phoneNumber: String
    ): ApiResult<WhatsAppVerificationSession> {
        val body = JSONObject()
            .put("name", name.trim())
            .put("phone_number", phoneNumber.trim())
        return when (val res = requestJsonSync(context, "POST", "/api/whatsapp-verification/start", jsonBody = body, requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                val session = WhatsAppVerificationSession.fromJson(data)
                session.user?.let { GoogleAuthManager.updateCachedUser(context, it) }
                ApiResult.Success(session, res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun checkWhatsAppVerificationSync(
        context: Context,
        verificationId: String?
    ): ApiResult<WhatsAppVerificationSession> {
        val body = JSONObject().apply {
            if (!verificationId.isNullOrBlank()) put("verification_id", verificationId)
        }
        return when (val res = requestJsonSync(context, "POST", "/api/whatsapp-verification/check", jsonBody = body, requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                val session = WhatsAppVerificationSession.fromJson(data)
                session.user?.let { GoogleAuthManager.updateCachedUser(context, it) }
                ApiResult.Success(session, res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun cancelWhatsAppVerificationSync(context: Context, verificationId: String?): ApiResult<Boolean> {
        val body = JSONObject().apply {
            if (!verificationId.isNullOrBlank()) put("verification_id", verificationId)
        }
        return when (val res = requestJsonSync(context, "POST", "/api/whatsapp-verification/cancel", jsonBody = body, requireAuth = true)) {
            is ApiResult.Success -> ApiResult.Success(true, res.message)
            is ApiResult.Error -> res
        }
    }

    fun getPropertiesSync(
        context: Context,
        search: String? = null,
        type: String? = null,
        status: String? = null,
        sortPrice: String? = null,
        perPage: Int = 50
    ): ApiResult<List<PropertyItem>> {
        val query = mapOf(
            "search" to search,
            "type" to type,
            "status" to status,
            "sort_price" to sortPrice,
            "per_page" to perPage.toString()
        )
        return when (val res = requestJsonSync(context, "GET", "/api/properties", query = query)) {
            is ApiResult.Success -> {
                val arr = extractListArray(res.data)
                val list = mutableListOf<PropertyItem>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { list.add(PropertyItem.fromJson(it)) }
                }
                ApiResult.Success(list, res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun getPropertyDetailSync(context: Context, propertyId: String): ApiResult<PropertyItem> {
        return when (val res = requestJsonSync(context, "GET", "/api/properties/$propertyId")) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                if (data.optCleanString("id").isBlank()) {
                    ApiResult.Error(404, "Properti tidak ditemukan.")
                } else {
                    ApiResult.Success(PropertyItem.fromJson(data), res.message)
                }
            }
            is ApiResult.Error -> {
                if (res.code == 404) ApiResult.Error(404, "Properti tidak ditemukan.") else res
            }
        }
    }

    fun getPropertyReviewsSync(
        context: Context,
        propertyId: String,
        rating: Int? = null,
        perPage: Int = 50
    ): ApiResult<List<ReviewItem>> {
        val query = mapOf(
            "rating" to rating?.toString(),
            "per_page" to perPage.toString()
        )
        return when (val res = requestJsonSync(context, "GET", "/api/properties/$propertyId/reviews", query = query)) {
            is ApiResult.Success -> {
                val arr = extractListArray(res.data)
                val list = mutableListOf<ReviewItem>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { list.add(ReviewItem.fromJson(it)) }
                }
                ApiResult.Success(list, res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun getGalleriesSync(context: Context): ApiResult<List<GalleryItem>> {
        return when (val res = requestJsonSync(context, "GET", "/api/galleries", query = mapOf("per_page" to "20"))) {
            is ApiResult.Success -> {
                val arr = extractListArray(res.data)
                val list = mutableListOf<GalleryItem>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { list.add(GalleryItem.fromJson(it)) }
                }
                ApiResult.Success(list, res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun getPublicSettingsSync(context: Context): ApiResult<PublicSettings> {
        return when (val res = requestJsonSync(context, "GET", "/api/settings")) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data")
                val dict = data?.optJSONObject("dictionary")
                ApiResult.Success(PublicSettings.fromDictionary(dict), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun getRentalsSync(context: Context, status: String? = null): ApiResult<List<RentalItem>> {
        val query = mapOf("status" to status, "per_page" to "50")
        return when (val res = requestJsonSync(context, "GET", "/api/rentals", query = query, requireAuth = true)) {
            is ApiResult.Success -> {
                val arr = extractListArray(res.data)
                val list = mutableListOf<RentalItem>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { list.add(RentalItem.fromJson(it)) }
                }
                ApiResult.Success(list, res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun getRentalDetailSync(context: Context, rentalId: String): ApiResult<RentalItem> {
        return when (val res = requestJsonSync(context, "GET", "/api/rentals/$rentalId", requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(RentalItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun createRentalSync(
        context: Context,
        propertyId: String,
        startDateIso: String,
        durationCount: Int,
        agreed: Boolean
    ): ApiResult<RentalItem> {
        val body = JSONObject()
            .put("property_id", propertyId)
            .put("start_date", startDateIso)
            .put("duration_count", durationCount)
            .put("agreed", agreed)
        return when (val res = requestJsonSync(context, "POST", "/api/rentals", jsonBody = body, requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(RentalItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun cancelRentalSync(context: Context, rentalId: String): ApiResult<RentalItem> {
        return when (val res = requestJsonSync(context, "PATCH", "/api/rentals/$rentalId/cancel", requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(RentalItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun generateNextBillSync(context: Context, rentalId: String): ApiResult<BillItem> {
        return when (val res = requestJsonSync(context, "POST", "/api/rentals/$rentalId/generate-next-bill", requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(BillItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun getBillsSync(context: Context, status: String? = null): ApiResult<List<BillItem>> {
        val query = mapOf("status" to status, "per_page" to "50")
        return when (val res = requestJsonSync(context, "GET", "/api/bills", query = query, requireAuth = true)) {
            is ApiResult.Success -> {
                val arr = extractListArray(res.data)
                val list = mutableListOf<BillItem>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { list.add(BillItem.fromJson(it)) }
                }
                ApiResult.Success(list, res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun getBillDetailSync(context: Context, billId: String): ApiResult<BillItem> {
        return when (val res = requestJsonSync(context, "GET", "/api/bills/$billId", requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(BillItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun getPaymentsSync(context: Context): ApiResult<List<PaymentItem>> {
        return when (val res = requestJsonSync(context, "GET", "/api/payments", query = mapOf("per_page" to "50"), requireAuth = true)) {
            is ApiResult.Success -> {
                val arr = extractListArray(res.data)
                val list = mutableListOf<PaymentItem>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { list.add(PaymentItem.fromJson(it)) }
                }
                ApiResult.Success(list, res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun createPaymentSync(
        context: Context,
        billId: String,
        preference: String? = null
    ): ApiResult<PaymentItem> {
        val body = JSONObject().put("bill_id", billId).apply {
            if (!preference.isNullOrBlank()) put("payment_preference", preference)
        }
        return when (val res = requestJsonSync(context, "POST", "/api/payments", jsonBody = body, requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(PaymentItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun syncPaymentSync(context: Context, paymentId: String): ApiResult<PaymentItem> {
        return when (val res = requestJsonSync(context, "POST", "/api/payments/$paymentId/sync", requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(PaymentItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun simulatePaymentSync(
        context: Context,
        paymentId: String,
        outcome: String,
        paymentType: String? = null
    ): ApiResult<PaymentItem> {
        val body = JSONObject().put("outcome", outcome).apply {
            if (!paymentType.isNullOrBlank()) put("payment_type", paymentType)
        }
        return when (val res = requestJsonSync(context, "POST", "/api/payments/$paymentId/simulate", jsonBody = body, requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(PaymentItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun fetchInvoiceHtmlSync(context: Context, paymentId: String): ApiResult<String> {
        val token = GoogleAuthManager.getApiToken(context)
        if (token.isBlank()) return ApiResult.Error(401, "Sesi login tidak ditemukan.")
        val baseUrl = getBaseUrl(context)
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("$baseUrl/api/payments/$paymentId/invoice").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 9000
                readTimeout = 12000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "text/html,application/json")
            }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()
            if (code in 200..299 && text.isNotBlank()) {
                ApiResult.Success(text)
            } else {
                ApiResult.Error(code, "Gagal memuat pratinjau bukti pembayaran.")
            }
        } catch (e: Exception) {
            ApiResult.Error(0, "Gagal memuat bukti pembayaran: ${e.localizedMessage}")
        } finally {
            conn?.disconnect()
        }
    }

    fun downloadInvoicePdfSync(context: Context, paymentId: String, targetFile: File): ApiResult<File> {
        val token = GoogleAuthManager.getApiToken(context)
        if (token.isBlank()) return ApiResult.Error(401, "Sesi login tidak ditemukan.")
        val baseUrl = getBaseUrl(context)
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("$baseUrl/api/payments/$paymentId/invoice?format=pdf").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12000
                readTimeout = 20000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/pdf,application/json")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val bytes = conn.inputStream.use { it.readBytes() }
                if (bytes.isEmpty()) {
                    return ApiResult.Error(500, "Berkas PDF kosong.")
                }
                targetFile.parentFile?.mkdirs()
                targetFile.writeBytes(bytes)
                ApiResult.Success(targetFile, "Invoice PDF berhasil diunduh.")
            } else {
                ApiResult.Error(code, "Gagal mengunduh PDF bukti pembayaran.")
            }
        } catch (e: Exception) {
            ApiResult.Error(0, "Gagal mengunduh PDF: ${e.localizedMessage}")
        } finally {
            conn?.disconnect()
        }
    }

    fun getWaitingListsSync(context: Context, status: String? = null): ApiResult<List<WaitingListItem>> {
        val query = mapOf("status" to status, "per_page" to "50")
        return when (val res = requestJsonSync(context, "GET", "/api/waiting-lists", query = query, requireAuth = true)) {
            is ApiResult.Success -> {
                val arr = extractListArray(res.data)
                val list = mutableListOf<WaitingListItem>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { list.add(WaitingListItem.fromJson(it)) }
                }
                ApiResult.Success(list, res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun joinWaitingListSync(context: Context, propertyId: String): ApiResult<WaitingListItem> {
        val body = JSONObject().put("property_id", propertyId)
        return when (val res = requestJsonSync(context, "POST", "/api/waiting-lists", jsonBody = body, requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(WaitingListItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun confirmWaitingListSync(
        context: Context,
        waitingListId: String,
        startDateIso: String
    ): ApiResult<RentalItem> {
        val body = JSONObject().put("start_date", startDateIso)
        return when (val res = requestJsonSync(context, "POST", "/api/waiting-lists/$waitingListId/confirm", jsonBody = body, requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(RentalItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun cancelWaitingListSync(context: Context, waitingListId: String): ApiResult<WaitingListItem> {
        return when (val res = requestJsonSync(context, "PATCH", "/api/waiting-lists/$waitingListId/cancel", requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(WaitingListItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun submitReviewSync(
        context: Context,
        propertyId: String,
        rating: Int,
        comment: String
    ): ApiResult<ReviewItem> {
        val body = JSONObject()
            .put("property_id", propertyId)
            .put("rating", rating)
            .put("comment", comment.trim())
        return when (val res = requestJsonSync(context, "POST", "/api/property-reviews", jsonBody = body, requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(ReviewItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun getNotificationsSync(context: Context, unreadOnly: Boolean = false): ApiResult<List<NotificationItem>> {
        val query = mutableMapOf<String, String?>("per_page" to "50")
        if (unreadOnly) query["is_read"] = "false"
        return when (val res = requestJsonSync(context, "GET", "/api/system-notifications", query = query, requireAuth = true)) {
            is ApiResult.Success -> {
                val arr = extractListArray(res.data)
                val list = mutableListOf<NotificationItem>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { list.add(NotificationItem.fromJson(it)) }
                }
                ApiResult.Success(list, res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun markNotificationReadSync(context: Context, notificationId: String): ApiResult<NotificationItem> {
        return when (val res = requestJsonSync(context, "PATCH", "/api/system-notifications/$notificationId/read", requireAuth = true)) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(NotificationItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun markAllNotificationsReadSync(context: Context): ApiResult<Boolean> {
        return when (val res = requestJsonSync(context, "PATCH", "/api/system-notifications/read-all", requireAuth = true)) {
            is ApiResult.Success -> ApiResult.Success(true, res.message)
            is ApiResult.Error -> res
        }
    }
}
