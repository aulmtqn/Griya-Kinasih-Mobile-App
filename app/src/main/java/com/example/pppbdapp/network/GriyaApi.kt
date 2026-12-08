package com.example.pppbdapp.network

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.pppbdapp.BuildConfig
import com.example.pppbdapp.GoogleAuthManager
import com.google.gson.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Call
import retrofit2.Response
import java.io.File
import java.net.URI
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

    private val executor by lazy { Executors.newFixedThreadPool(4) }
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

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
            if (clean.isBlank()) return false
            val response = ApiClient.getProbeService(clean).getPublicSettings().execute()
            response.isSuccessful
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

    private fun cleanQuery(vararg pairs: Pair<String, String?>): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        for ((k, v) in pairs) {
            if (!v.isNullOrBlank()) {
                map[k] = v
            }
        }
        return map
    }

    private fun bearerHeader(token: String): String? {
        val trimmed = token.trim()
        return if (trimmed.isNotBlank()) "Bearer $trimmed" else null
    }

    internal fun parseJsonResponse(response: Response<JsonObject>): ApiResult<JSONObject> {
        val code = response.code()
        val rawText = if (response.isSuccessful) {
            response.body()?.toString().orEmpty()
        } else {
            response.errorBody()?.string().orEmpty()
        }
        val json = try {
            if (rawText.isNotBlank()) JSONObject(rawText) else JSONObject()
        } catch (_: Exception) {
            JSONObject()
        }

        return if (response.isSuccessful && json.optBoolean("success", true)) {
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
    }

    private fun executeRetrofitJson(
        context: Context,
        requireAuth: Boolean = false,
        useTransferClient: Boolean = false,
        networkErrorMessage: ((String, Exception) -> String)? = null,
        callFactory: (service: GriyaApiService, authHeader: String?) -> Call<JsonObject>
    ): ApiResult<JSONObject> {
        val token = GoogleAuthManager.getApiToken(context)
        val authHeader = bearerHeader(token)
        if (requireAuth && authHeader == null) {
            return ApiResult.Error(401, "Sesi login tidak ditemukan. Silakan masuk terlebih dahulu.")
        }

        fun attempt(baseUrl: String): ApiResult<JSONObject> {
            return try {
                val service = if (useTransferClient) {
                    ApiClient.getTransferService(baseUrl)
                } else {
                    ApiClient.getService(baseUrl)
                }
                val response = callFactory(service, authHeader).execute()
                if (response.code() == 401 && requireAuth) {
                    GoogleAuthManager.clearLocalOnly(context)
                }
                parseJsonResponse(response)
            } catch (e: Exception) {
                val msg = networkErrorMessage?.invoke(baseUrl, e)
                    ?: "Tidak dapat terhubung ke server Griya Kinasih ($baseUrl). Pastikan backend Laravel aktif."
                ApiResult.Error(0, msg)
            }
        }

        val initialBaseUrl = getBaseUrl(context)
        val firstAttempt = attempt(initialBaseUrl)
        if (firstAttempt is ApiResult.Error && firstAttempt.code == 0 && getCustomBaseUrl(context).isBlank()) {
            val discovered = resolveReachableBaseUrlSync(context)
            if (discovered != initialBaseUrl) {
                return attempt(discovered)
            }
        }
        return firstAttempt
    }

    internal fun extractListArray(root: JSONObject): JSONArray {
        val dataNode = root.opt("data")
        return when (dataNode) {
            is JSONArray -> dataNode
            is JSONObject -> dataNode.optJSONArray("data") ?: JSONArray()
            else -> JSONArray()
        }
    }

    fun loginWithGoogleSync(context: Context, idToken: String): ApiResult<AuthPayload> {
        return when (
            val res = executeRetrofitJson(context, requireAuth = false) { service, _ ->
                service.loginWithGoogle(GoogleLoginRequest(token = idToken))
            }
        ) {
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
        return when (
            val res = executeRetrofitJson(context, requireAuth = false) { service, auth ->
                service.logout(auth)
            }
        ) {
            is ApiResult.Success -> ApiResult.Success(true, res.message)
            is ApiResult.Error -> ApiResult.Success(true)
        }
    }

    fun getProfileSync(context: Context): ApiResult<UserProfile> {
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.getProfile(auth!!)
            }
        ) {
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
            return when (
                val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                    service.updateProfile(auth!!, UpdateProfileRequest(name = name.trim()))
                }
            ) {
                is ApiResult.Success -> {
                    val user = UserProfile.fromJson(res.data.optJSONObject("data") ?: JSONObject())
                    GoogleAuthManager.updateCachedUser(context, user)
                    ApiResult.Success(user, res.message)
                }
                is ApiResult.Error -> res
            }
        }

        val ext = avatarFile.extension.lowercase()
        val mime = when (ext) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }
        val textPlain = "text/plain".toMediaType()
        val methodPart = "PATCH".toRequestBody(textPlain)
        val namePart = name.trim().toRequestBody(textPlain)
        val avatarPart = MultipartBody.Part.createFormData(
            "avatar",
            avatarFile.name,
            avatarFile.asRequestBody(mime.toMediaType())
        )

        return when (
            val res = executeRetrofitJson(
                context = context,
                requireAuth = true,
                useTransferClient = true,
                networkErrorMessage = { _, e -> "Gagal mengunggah foto profil: ${e.localizedMessage}" }
            ) { service, auth ->
                service.updateProfileMultipart(auth!!, methodPart, namePart, avatarPart)
            }
        ) {
            is ApiResult.Success -> {
                val user = UserProfile.fromJson(res.data.optJSONObject("data") ?: JSONObject())
                GoogleAuthManager.updateCachedUser(context, user)
                ApiResult.Success(user, res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun getWhatsAppStatusSync(context: Context): ApiResult<WhatsAppVerificationSession?> {
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.getWhatsAppStatus(auth!!)
            }
        ) {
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
        val body = StartWhatsAppRequest(name = name.trim(), phoneNumber = phoneNumber.trim())
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.startWhatsAppVerification(auth!!, body)
            }
        ) {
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
        val body = WhatsAppVerificationIdRequest(verificationId = verificationId?.takeIf { it.isNotBlank() })
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.checkWhatsAppVerification(auth!!, body)
            }
        ) {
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
        val body = WhatsAppVerificationIdRequest(verificationId = verificationId?.takeIf { it.isNotBlank() })
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.cancelWhatsAppVerification(auth!!, body)
            }
        ) {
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
        val query = cleanQuery(
            "search" to search,
            "type" to type,
            "status" to status,
            "sort_price" to sortPrice,
            "per_page" to perPage.toString()
        )
        return when (
            val res = executeRetrofitJson(context, requireAuth = false) { service, auth ->
                service.getProperties(auth, query)
            }
        ) {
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
        return when (
            val res = executeRetrofitJson(context, requireAuth = false) { service, auth ->
                service.getPropertyDetail(auth, propertyId)
            }
        ) {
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
        val query = cleanQuery(
            "rating" to rating?.toString(),
            "per_page" to perPage.toString()
        )
        return when (
            val res = executeRetrofitJson(context, requireAuth = false) { service, auth ->
                service.getPropertyReviews(auth, propertyId, query)
            }
        ) {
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
        return when (
            val res = executeRetrofitJson(context, requireAuth = false) { service, auth ->
                service.getGalleries(auth, perPage = 20)
            }
        ) {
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
        return when (
            val res = executeRetrofitJson(context, requireAuth = false) { service, auth ->
                service.getPublicSettings(auth)
            }
        ) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data")
                val dict = data?.optJSONObject("dictionary")
                ApiResult.Success(PublicSettings.fromDictionary(dict), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun getRentalsSync(context: Context, status: String? = null): ApiResult<List<RentalItem>> {
        val query = cleanQuery("status" to status, "per_page" to "50")
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.getRentals(auth!!, query)
            }
        ) {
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
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.getRentalDetail(auth!!, rentalId)
            }
        ) {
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
        val body = CreateRentalRequest(
            propertyId = propertyId,
            startDate = startDateIso,
            durationCount = durationCount,
            agreed = agreed
        )
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.createRental(auth!!, body)
            }
        ) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(RentalItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun cancelRentalSync(context: Context, rentalId: String): ApiResult<RentalItem> {
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.cancelRental(auth!!, rentalId)
            }
        ) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(RentalItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun generateNextBillSync(context: Context, rentalId: String): ApiResult<BillItem> {
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.generateNextBill(auth!!, rentalId)
            }
        ) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(BillItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun getBillsSync(context: Context, status: String? = null): ApiResult<List<BillItem>> {
        val query = cleanQuery("status" to status, "per_page" to "50")
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.getBills(auth!!, query)
            }
        ) {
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
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.getBillDetail(auth!!, billId)
            }
        ) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(BillItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun getPaymentsSync(context: Context): ApiResult<List<PaymentItem>> {
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.getPayments(auth!!, perPage = 50)
            }
        ) {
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
        val body = CreatePaymentRequest(
            billId = billId,
            paymentPreference = preference?.takeIf { it.isNotBlank() }
        )
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.createPayment(auth!!, body)
            }
        ) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(PaymentItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun syncPaymentSync(context: Context, paymentId: String): ApiResult<PaymentItem> {
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.syncPayment(auth!!, paymentId)
            }
        ) {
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
        val body = SimulatePaymentRequest(
            outcome = outcome,
            paymentType = paymentType?.takeIf { it.isNotBlank() }
        )
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.simulatePayment(auth!!, paymentId, body)
            }
        ) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(PaymentItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun fetchInvoiceHtmlSync(context: Context, paymentId: String): ApiResult<String> {
        val authHeader = bearerHeader(GoogleAuthManager.getApiToken(context))
            ?: return ApiResult.Error(401, "Sesi login tidak ditemukan.")

        fun attempt(baseUrl: String): ApiResult<String> {
            return try {
                val response: Response<ResponseBody> =
                    ApiClient.getService(baseUrl).fetchInvoiceHtml(authHeader, paymentId).execute()
                if (response.code() == 401) {
                    GoogleAuthManager.clearLocalOnly(context)
                }
                val text = response.body()?.use { it.string() }.orEmpty()
                if (response.isSuccessful && text.isNotBlank()) {
                    ApiResult.Success(text)
                } else {
                    ApiResult.Error(response.code(), "Gagal memuat pratinjau bukti pembayaran.")
                }
            } catch (e: Exception) {
                ApiResult.Error(0, "Gagal memuat bukti pembayaran: ${e.localizedMessage}")
            }
        }

        val baseUrl = getBaseUrl(context)
        val first = attempt(baseUrl)
        if (first is ApiResult.Error && first.code == 0 && getCustomBaseUrl(context).isBlank()) {
            val discovered = resolveReachableBaseUrlSync(context)
            if (discovered != baseUrl) return attempt(discovered)
        }
        return first
    }

    fun downloadInvoicePdfSync(context: Context, paymentId: String, targetFile: File): ApiResult<File> {
        val authHeader = bearerHeader(GoogleAuthManager.getApiToken(context))
            ?: return ApiResult.Error(401, "Sesi login tidak ditemukan.")

        fun attempt(baseUrl: String): ApiResult<File> {
            return try {
                val response: Response<ResponseBody> =
                    ApiClient.getTransferService(baseUrl).downloadInvoicePdf(authHeader, paymentId).execute()
                if (response.code() == 401) {
                    GoogleAuthManager.clearLocalOnly(context)
                }
                if (response.isSuccessful) {
                    val bytes = response.body()?.use { it.bytes() } ?: ByteArray(0)
                    if (bytes.isEmpty()) {
                        return ApiResult.Error(500, "Berkas PDF kosong.")
                    }
                    targetFile.parentFile?.mkdirs()
                    targetFile.writeBytes(bytes)
                    ApiResult.Success(targetFile, "Invoice PDF berhasil diunduh.")
                } else {
                    ApiResult.Error(response.code(), "Gagal mengunduh PDF bukti pembayaran.")
                }
            } catch (e: Exception) {
                ApiResult.Error(0, "Gagal mengunduh PDF: ${e.localizedMessage}")
            }
        }

        val baseUrl = getBaseUrl(context)
        val first = attempt(baseUrl)
        if (first is ApiResult.Error && first.code == 0 && getCustomBaseUrl(context).isBlank()) {
            val discovered = resolveReachableBaseUrlSync(context)
            if (discovered != baseUrl) return attempt(discovered)
        }
        return first
    }

    fun getWaitingListsSync(context: Context, status: String? = null): ApiResult<List<WaitingListItem>> {
        val query = cleanQuery("status" to status, "per_page" to "50")
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.getWaitingLists(auth!!, query)
            }
        ) {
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
        val body = JoinWaitingListRequest(propertyId = propertyId)
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.joinWaitingList(auth!!, body)
            }
        ) {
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
        val body = ConfirmWaitingListRequest(startDate = startDateIso)
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.confirmWaitingList(auth!!, waitingListId, body)
            }
        ) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(RentalItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun cancelWaitingListSync(context: Context, waitingListId: String): ApiResult<WaitingListItem> {
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.cancelWaitingList(auth!!, waitingListId)
            }
        ) {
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
        val body = SubmitReviewRequest(
            propertyId = propertyId,
            rating = rating,
            comment = comment.trim()
        )
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.submitReview(auth!!, body)
            }
        ) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(ReviewItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun getNotificationsSync(context: Context, unreadOnly: Boolean = false): ApiResult<List<NotificationItem>> {
        val query = cleanQuery(
            "per_page" to "50",
            "is_read" to if (unreadOnly) "false" else null
        )
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.getNotifications(auth!!, query)
            }
        ) {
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
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.markNotificationRead(auth!!, notificationId)
            }
        ) {
            is ApiResult.Success -> {
                val data = res.data.optJSONObject("data") ?: JSONObject()
                ApiResult.Success(NotificationItem.fromJson(data), res.message)
            }
            is ApiResult.Error -> res
        }
    }

    fun markAllNotificationsReadSync(context: Context): ApiResult<Boolean> {
        return when (
            val res = executeRetrofitJson(context, requireAuth = true) { service, auth ->
                service.markAllNotificationsRead(auth!!)
            }
        ) {
            is ApiResult.Success -> ApiResult.Success(true, res.message)
            is ApiResult.Error -> res
        }
    }
}
