package com.example.pppbdapp.network

import com.google.gson.JsonObject
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap
import retrofit2.http.Streaming

interface GriyaApiService {

    // Public endpoints
    @GET("api/settings")
    fun getPublicSettings(
        @Header("Authorization") authHeader: String? = null
    ): Call<JsonObject>

    @GET("api/properties")
    fun getProperties(
        @Header("Authorization") authHeader: String? = null,
        @QueryMap query: Map<String, String> = emptyMap()
    ): Call<JsonObject>

    @GET("api/properties/{id}")
    fun getPropertyDetail(
        @Header("Authorization") authHeader: String? = null,
        @Path("id") propertyId: String
    ): Call<JsonObject>

    @GET("api/properties/{id}/reviews")
    fun getPropertyReviews(
        @Header("Authorization") authHeader: String? = null,
        @Path("id") propertyId: String,
        @QueryMap query: Map<String, String> = emptyMap()
    ): Call<JsonObject>

    @GET("api/galleries")
    fun getGalleries(
        @Header("Authorization") authHeader: String? = null,
        @Query("per_page") perPage: Int = 20
    ): Call<JsonObject>

    // Authentication
    @POST("api/auth/google")
    fun loginWithGoogle(
        @Body body: GoogleLoginRequest
    ): Call<JsonObject>

    @POST("api/logout")
    fun logout(
        @Header("Authorization") authHeader: String? = null
    ): Call<JsonObject>

    // Profile
    @GET("api/profile")
    fun getProfile(
        @Header("Authorization") authHeader: String
    ): Call<JsonObject>

    @PATCH("api/profile")
    fun updateProfile(
        @Header("Authorization") authHeader: String,
        @Body body: UpdateProfileRequest
    ): Call<JsonObject>

    @Multipart
    @POST("api/profile")
    fun updateProfileMultipart(
        @Header("Authorization") authHeader: String,
        @Part("_method") method: RequestBody,
        @Part("name") name: RequestBody,
        @Part avatar: MultipartBody.Part
    ): Call<JsonObject>

    // WhatsApp Verification (OpenWA)
    @GET("api/whatsapp-verification/status")
    fun getWhatsAppStatus(
        @Header("Authorization") authHeader: String
    ): Call<JsonObject>

    @POST("api/whatsapp-verification/start")
    fun startWhatsAppVerification(
        @Header("Authorization") authHeader: String,
        @Body body: StartWhatsAppRequest
    ): Call<JsonObject>

    @POST("api/whatsapp-verification/check")
    fun checkWhatsAppVerification(
        @Header("Authorization") authHeader: String,
        @Body body: WhatsAppVerificationIdRequest
    ): Call<JsonObject>

    @POST("api/whatsapp-verification/cancel")
    fun cancelWhatsAppVerification(
        @Header("Authorization") authHeader: String,
        @Body body: WhatsAppVerificationIdRequest
    ): Call<JsonObject>

    // Rentals
    @GET("api/rentals")
    fun getRentals(
        @Header("Authorization") authHeader: String,
        @QueryMap query: Map<String, String> = emptyMap()
    ): Call<JsonObject>

    @GET("api/rentals/{id}")
    fun getRentalDetail(
        @Header("Authorization") authHeader: String,
        @Path("id") rentalId: String
    ): Call<JsonObject>

    @POST("api/rentals")
    fun createRental(
        @Header("Authorization") authHeader: String,
        @Body body: CreateRentalRequest
    ): Call<JsonObject>

    @PATCH("api/rentals/{id}/cancel")
    fun cancelRental(
        @Header("Authorization") authHeader: String,
        @Path("id") rentalId: String
    ): Call<JsonObject>

    @POST("api/rentals/{id}/generate-next-bill")
    fun generateNextBill(
        @Header("Authorization") authHeader: String,
        @Path("id") rentalId: String
    ): Call<JsonObject>

    // Bills
    @GET("api/bills")
    fun getBills(
        @Header("Authorization") authHeader: String,
        @QueryMap query: Map<String, String> = emptyMap()
    ): Call<JsonObject>

    @GET("api/bills/{id}")
    fun getBillDetail(
        @Header("Authorization") authHeader: String,
        @Path("id") billId: String
    ): Call<JsonObject>

    // Payments & Invoice
    @GET("api/payments")
    fun getPayments(
        @Header("Authorization") authHeader: String,
        @Query("per_page") perPage: Int = 50
    ): Call<JsonObject>

    @POST("api/payments")
    fun createPayment(
        @Header("Authorization") authHeader: String,
        @Body body: CreatePaymentRequest
    ): Call<JsonObject>

    @POST("api/payments/{id}/sync")
    fun syncPayment(
        @Header("Authorization") authHeader: String,
        @Path("id") paymentId: String
    ): Call<JsonObject>

    @POST("api/payments/{id}/simulate")
    fun simulatePayment(
        @Header("Authorization") authHeader: String,
        @Path("id") paymentId: String,
        @Body body: SimulatePaymentRequest
    ): Call<JsonObject>

    @Headers("Accept: text/html,application/json")
    @GET("api/payments/{id}/invoice")
    fun fetchInvoiceHtml(
        @Header("Authorization") authHeader: String,
        @Path("id") paymentId: String
    ): Call<ResponseBody>

    @Streaming
    @Headers("Accept: application/pdf,application/json")
    @GET("api/payments/{id}/invoice")
    fun downloadInvoicePdf(
        @Header("Authorization") authHeader: String,
        @Path("id") paymentId: String,
        @Query("format") format: String = "pdf"
    ): Call<ResponseBody>

    // Waiting Lists
    @GET("api/waiting-lists")
    fun getWaitingLists(
        @Header("Authorization") authHeader: String,
        @QueryMap query: Map<String, String> = emptyMap()
    ): Call<JsonObject>

    @POST("api/waiting-lists")
    fun joinWaitingList(
        @Header("Authorization") authHeader: String,
        @Body body: JoinWaitingListRequest
    ): Call<JsonObject>

    @POST("api/waiting-lists/{id}/confirm")
    fun confirmWaitingList(
        @Header("Authorization") authHeader: String,
        @Path("id") waitingListId: String,
        @Body body: ConfirmWaitingListRequest
    ): Call<JsonObject>

    @PATCH("api/waiting-lists/{id}/cancel")
    fun cancelWaitingList(
        @Header("Authorization") authHeader: String,
        @Path("id") waitingListId: String
    ): Call<JsonObject>

    // Reviews
    @POST("api/property-reviews")
    fun submitReview(
        @Header("Authorization") authHeader: String,
        @Body body: SubmitReviewRequest
    ): Call<JsonObject>

    // Notifications
    @GET("api/system-notifications")
    fun getNotifications(
        @Header("Authorization") authHeader: String,
        @QueryMap query: Map<String, String> = emptyMap()
    ): Call<JsonObject>

    @PATCH("api/system-notifications/{id}/read")
    fun markNotificationRead(
        @Header("Authorization") authHeader: String,
        @Path("id") notificationId: String
    ): Call<JsonObject>

    @PATCH("api/system-notifications/read-all")
    fun markAllNotificationsRead(
        @Header("Authorization") authHeader: String
    ): Call<JsonObject>
}
