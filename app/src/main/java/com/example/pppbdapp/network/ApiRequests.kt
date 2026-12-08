package com.example.pppbdapp.network

import com.google.gson.annotations.SerializedName

data class GoogleLoginRequest(
    @SerializedName("token")
    val token: String
)

data class UpdateProfileRequest(
    @SerializedName("name")
    val name: String
)

data class StartWhatsAppRequest(
    @SerializedName("name")
    val name: String,
    @SerializedName("phone_number")
    val phoneNumber: String
)

data class WhatsAppVerificationIdRequest(
    @SerializedName("verification_id")
    val verificationId: String? = null
)

data class CreateRentalRequest(
    @SerializedName("property_id")
    val propertyId: String,
    @SerializedName("start_date")
    val startDate: String,
    @SerializedName("duration_count")
    val durationCount: Int,
    @SerializedName("agreed")
    val agreed: Boolean
)

data class CreatePaymentRequest(
    @SerializedName("bill_id")
    val billId: String,
    @SerializedName("payment_preference")
    val paymentPreference: String? = null
)

data class SimulatePaymentRequest(
    @SerializedName("outcome")
    val outcome: String,
    @SerializedName("payment_type")
    val paymentType: String? = null
)

data class JoinWaitingListRequest(
    @SerializedName("property_id")
    val propertyId: String
)

data class ConfirmWaitingListRequest(
    @SerializedName("start_date")
    val startDate: String
)

data class SubmitReviewRequest(
    @SerializedName("property_id")
    val propertyId: String,
    @SerializedName("rating")
    val rating: Int,
    @SerializedName("comment")
    val comment: String
)
