package com.example.pppbdapp.network

import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class UserProfile(
    val id: String,
    val name: String,
    val email: String,
    val phoneNumber: String,
    val phoneVerifiedAt: String?,
    val isWhatsappVerified: Boolean,
    val avatar: String?,
    val role: String
) {
    companion object {
        fun fromJson(obj: JSONObject): UserProfile {
            val phone = obj.optCleanString("phone_number")
            val verifiedAt = obj.optCleanString("phone_verified_at").ifEmpty { null }
            val verifiedFlag = obj.optBoolean("is_whatsapp_verified", phone.isNotBlank() && verifiedAt != null)
            return UserProfile(
                id = obj.optCleanString("id"),
                name = obj.optCleanString("name"),
                email = obj.optCleanString("email"),
                phoneNumber = phone,
                phoneVerifiedAt = verifiedAt,
                isWhatsappVerified = verifiedFlag,
                avatar = obj.optCleanString("avatar").ifEmpty { null },
                role = obj.optCleanString("role").ifEmpty { "user" }
            )
        }
    }
}

data class AuthPayload(
    val user: UserProfile,
    val token: String
)

data class FacilityItem(
    val id: String,
    val name: String
)

data class PropertyImageItem(
    val id: String,
    val imagePath: String,
    val imageUrl: String
)

data class ReviewItem(
    val id: String,
    val rating: Int,
    val comment: String,
    val userName: String,
    val propertyId: String,
    val propertyName: String,
    val createdAt: String
) {
    companion object {
        fun fromJson(obj: JSONObject): ReviewItem {
            val userObj = obj.optJSONObject("user")
            val propObj = obj.optJSONObject("property")
            return ReviewItem(
                id = obj.optCleanString("id"),
                rating = obj.optInt("rating", 5),
                comment = obj.optCleanString("comment"),
                userName = userObj?.optCleanString("name").orEmpty().ifBlank { "Penyewa Griya Kinasih" },
                propertyId = propObj?.optCleanString("id").orEmpty(),
                propertyName = propObj?.optCleanString("name").orEmpty(),
                createdAt = obj.optCleanString("created_at")
            )
        }
    }
}

data class PropertyItem(
    val id: String,
    val name: String,
    val type: String,
    val price: Double,
    val address: String,
    val description: String,
    val status: String,
    val unit: Int,
    val occupiedUnit: Int,
    val availableUnits: Int,
    val duration: String,
    val averageRating: Double,
    val reviewsCount: Int,
    val images: List<PropertyImageItem>,
    val facilities: List<FacilityItem>,
    val topReview: ReviewItem?
) {
    val isRuko: Boolean
        get() = type.equals("ruko", ignoreCase = true) || duration.equals("tahunan", ignoreCase = true)

    val isAvailable: Boolean
        get() = status.equals("tersedia", ignoreCase = true) && availableUnits > 0

    val isMaintenance: Boolean
        get() = status.equals("perlu_pemeriksaan", ignoreCase = true)

    val categoryLabel: String
        get() = if (isRuko) "Ruko" else "Kos"

    val periodSuffix: String
        get() = if (isRuko) "/ tahun" else "/ bulan"

    val primaryImageUrl: String?
        get() = images.firstOrNull()?.imageUrl

    companion object {
        fun fromJson(obj: JSONObject): PropertyItem {
            val imgs = mutableListOf<PropertyImageItem>()
            val imgArr = obj.optJSONArray("images") ?: JSONArray()
            for (i in 0 until imgArr.length()) {
                val item = imgArr.optJSONObject(i) ?: continue
                imgs.add(
                    PropertyImageItem(
                        id = item.optCleanString("id"),
                        imagePath = item.optCleanString("image_path"),
                        imageUrl = item.optCleanString("image_url")
                    )
                )
            }

            val facs = mutableListOf<FacilityItem>()
            val facArr = obj.optJSONArray("facilities") ?: JSONArray()
            for (i in 0 until facArr.length()) {
                val item = facArr.optJSONObject(i) ?: continue
                val facName = item.optCleanString("name")
                if (facName.isNotBlank()) {
                    facs.add(FacilityItem(id = item.optCleanString("id"), name = facName))
                }
            }

            val unitTotal = obj.optInt("unit", 1)
            val occ = obj.optInt("occupied_unit", 0)
            val avail = obj.optInt("available_units", (unitTotal - occ).coerceAtLeast(0))
            val topRevObj = obj.optJSONObject("top_review")

            return PropertyItem(
                id = obj.optCleanString("id"),
                name = obj.optCleanString("name"),
                type = obj.optCleanString("type").ifBlank { "kos" },
                price = obj.optDouble("price", 0.0),
                address = obj.optCleanString("address").ifBlank { "Brebes, Jawa Tengah" },
                description = obj.optCleanString("description"),
                status = obj.optCleanString("status").ifBlank { "tersedia" },
                unit = unitTotal,
                occupiedUnit = occ,
                availableUnits = avail,
                duration = obj.optCleanString("duration").ifBlank { "bulanan" },
                averageRating = obj.optDouble("average_rating", 0.0),
                reviewsCount = obj.optInt("reviews_count", 0),
                images = imgs,
                facilities = facs,
                topReview = topRevObj?.let { ReviewItem.fromJson(it) }
            )
        }
    }
}

data class GalleryItem(
    val id: String,
    val title: String,
    val caption: String,
    val imageUrl: String?
) {
    companion object {
        fun fromJson(obj: JSONObject): GalleryItem {
            return GalleryItem(
                id = obj.optCleanString("id"),
                title = obj.optCleanString("title").ifBlank { "Suasana Griya Kinasih" },
                caption = obj.optCleanString("caption"),
                imageUrl = obj.optCleanString("image_url").ifBlank { null }
            )
        }
    }
}

data class PublicSettings(
    val contactName: String,
    val contactPhone: String,
    val contactEmail: String,
    val contactAddress: String,
    val mapsUrl: String,
    val paymentGatewayEnabled: Boolean,
    val midtransClientKey: String,
    val midtransSnapUrl: String,
    val midtransConfigured: Boolean
) {
    companion object {
        fun fromDictionary(dict: JSONObject?): PublicSettings {
            val d = dict ?: JSONObject()
            return PublicSettings(
                contactName = d.optCleanString("contact_name").ifBlank { "Pengelola Griya Kinasih" },
                contactPhone = d.optCleanString("contact_phone").ifBlank { "085742221746" },
                contactEmail = d.optCleanString("contact_email").ifBlank { "admin@griyakinasih.com" },
                contactAddress = d.optCleanString("contact_address").ifBlank {
                    "Jl. MT Haryono, RT.09/RW.02, Kaumanbaru, Kecamatan Brebes, Kabupaten Brebes, Jawa Tengah 52212"
                },
                mapsUrl = d.optCleanString("maps_url").ifBlank { "https://maps.google.com/?q=-6.8778,109.0441" },
                paymentGatewayEnabled = d.optCleanString("payment_gateway_enabled").ifBlank { "true" }
                    .equals("true", ignoreCase = true),
                midtransClientKey = d.optCleanString("midtrans_client_key"),
                midtransSnapUrl = d.optCleanString("midtrans_snap_url")
                    .ifBlank { "https://app.sandbox.midtrans.com/snap/snap.js" },
                midtransConfigured = d.optCleanString("midtrans_configured").equals("true", ignoreCase = true)
            )
        }
    }
}

data class PaymentItem(
    val id: String,
    val transactionId: String,
    val amount: Double,
    val status: String,
    val paymentType: String,
    val midtransStatus: String,
    val isSimulated: Boolean,
    val snapToken: String?,
    val redirectUrl: String?,
    val transactionTime: String,
    val settlementTime: String,
    val createdAt: String,
    val billId: String,
    val periodStart: String,
    val periodEnd: String,
    val rentalId: String,
    val propertyName: String,
    val propertyType: String
) {
    val isSuccess: Boolean
        get() = status.equals("berhasil", ignoreCase = true)

    val isPending: Boolean
        get() = status.equals("menunggu", ignoreCase = true)

    companion object {
        fun fromJson(obj: JSONObject): PaymentItem {
            val billObj = obj.optJSONObject("bill")
            val rentalObj = billObj?.optJSONObject("rental")
            val propObj = rentalObj?.optJSONObject("property")
            return PaymentItem(
                id = obj.optCleanString("id"),
                transactionId = obj.optCleanString("transaction_id"),
                amount = obj.optDouble("amount", 0.0),
                status = obj.optCleanString("status").ifBlank { "menunggu" },
                paymentType = obj.optCleanString("payment_type").ifBlank { "Midtrans" },
                midtransStatus = obj.optCleanString("midtrans_status"),
                isSimulated = obj.optBoolean("is_simulated", false),
                snapToken = obj.optCleanString("snap_token").ifBlank { null },
                redirectUrl = obj.optCleanString("redirect_url").ifBlank { null },
                transactionTime = obj.optCleanString("transaction_time"),
                settlementTime = obj.optCleanString("settlement_time"),
                createdAt = obj.optCleanString("created_at"),
                billId = billObj?.optCleanString("id").orEmpty(),
                periodStart = billObj?.optCleanString("period_start").orEmpty(),
                periodEnd = billObj?.optCleanString("period_end").orEmpty(),
                rentalId = rentalObj?.optCleanString("id").orEmpty(),
                propertyName = propObj?.optCleanString("name").orEmpty(),
                propertyType = propObj?.optCleanString("type").orEmpty()
            )
        }
    }
}

data class BillItem(
    val id: String,
    val amount: Double,
    val dueDate: String,
    val status: String,
    val periodStart: String,
    val periodEnd: String,
    val rentalId: String,
    val propertyName: String,
    val propertyType: String,
    val payments: List<PaymentItem>
) {
    val isPaid: Boolean
        get() = status.equals("lunas", ignoreCase = true)

    val isPayable: Boolean
        get() = status.equals("menunggu", ignoreCase = true) || status.equals("terlambat", ignoreCase = true)

    companion object {
        fun fromJson(obj: JSONObject): BillItem {
            val rentalObj = obj.optJSONObject("rental")
            val propObj = rentalObj?.optJSONObject("property")
            val payList = mutableListOf<PaymentItem>()
            val payArr = obj.optJSONArray("payments") ?: JSONArray()
            for (i in 0 until payArr.length()) {
                val p = payArr.optJSONObject(i) ?: continue
                payList.add(PaymentItem.fromJson(p))
            }
            return BillItem(
                id = obj.optCleanString("id"),
                amount = obj.optDouble("amount", 0.0),
                dueDate = obj.optCleanString("due_date"),
                status = obj.optCleanString("status").ifBlank { "menunggu" },
                periodStart = obj.optCleanString("period_start"),
                periodEnd = obj.optCleanString("period_end"),
                rentalId = rentalObj?.optCleanString("id").orEmpty(),
                propertyName = propObj?.optCleanString("name").orEmpty(),
                propertyType = propObj?.optCleanString("type").orEmpty(),
                payments = payList
            )
        }
    }
}

data class RentalItem(
    val id: String,
    val startDate: String,
    val endDate: String,
    val durationCount: Int,
    val status: String,
    val terminationReason: String,
    val terminatedAt: String,
    val propertyId: String,
    val propertyName: String,
    val propertyType: String,
    val propertyPrice: Double,
    val propertyDuration: String,
    val propertyAddress: String,
    val propertyImageUrl: String?,
    val bills: List<BillItem>,
    val hasReviewed: Boolean,
    val myReviewRating: Int?,
    val myReviewComment: String?,
    val createdAt: String
) {
    val isRuko: Boolean
        get() = propertyType.equals("ruko", ignoreCase = true) || propertyDuration.equals("tahunan", ignoreCase = true)

    val durationLabel: String
        get() = if (isRuko) "$durationCount tahun" else "$durationCount bulan"

    companion object {
        fun fromJson(obj: JSONObject): RentalItem {
            val propObj = obj.optJSONObject("property")
            val imgs = propObj?.optJSONArray("images")
            val firstImg = imgs?.optJSONObject(0)?.optCleanString("image_url")?.ifBlank { null }

            val billList = mutableListOf<BillItem>()
            val billArr = obj.optJSONArray("bills") ?: JSONArray()
            for (i in 0 until billArr.length()) {
                val b = billArr.optJSONObject(i) ?: continue
                billList.add(BillItem.fromJson(b))
            }
            val myRev = obj.optJSONObject("my_review")

            return RentalItem(
                id = obj.optCleanString("id"),
                startDate = obj.optCleanString("start_date"),
                endDate = obj.optCleanString("end_date"),
                durationCount = obj.optInt("duration_count", 1).coerceAtLeast(1),
                status = obj.optCleanString("status").ifBlank { "pembayaran" },
                terminationReason = obj.optCleanString("termination_reason"),
                terminatedAt = obj.optCleanString("terminated_at"),
                propertyId = propObj?.optCleanString("id").orEmpty(),
                propertyName = propObj?.optCleanString("name").orEmpty().ifBlank { "Properti Griya Kinasih" },
                propertyType = propObj?.optCleanString("type").orEmpty().ifBlank { "kos" },
                propertyPrice = propObj?.optDouble("price", 0.0) ?: 0.0,
                propertyDuration = propObj?.optCleanString("duration").orEmpty().ifBlank { "bulanan" },
                propertyAddress = propObj?.optCleanString("address").orEmpty().ifBlank { "Brebes, Jawa Tengah" },
                propertyImageUrl = firstImg,
                bills = billList,
                hasReviewed = obj.optBoolean("has_reviewed", myRev != null),
                myReviewRating = myRev?.optInt("rating")?.takeIf { it > 0 },
                myReviewComment = myRev?.optCleanString("comment")?.ifBlank { null },
                createdAt = obj.optCleanString("created_at")
            )
        }
    }
}

data class WaitingListItem(
    val id: String,
    val status: String,
    val offeredAt: String,
    val confirmationDeadlineAt: String,
    val propertyId: String,
    val propertyName: String,
    val propertyType: String,
    val propertyPrice: Double,
    val propertyDuration: String,
    val propertyAddress: String,
    val propertyImageUrl: String?,
    val createdAt: String
) {
    val isRuko: Boolean
        get() = propertyType.equals("ruko", ignoreCase = true) || propertyDuration.equals("tahunan", ignoreCase = true)

    val isOffered: Boolean
        get() = status.equals("ditawarkan", ignoreCase = true)

    val canCancel: Boolean
        get() = status.equals("menunggu", ignoreCase = true) || status.equals("ditawarkan", ignoreCase = true)

    companion object {
        fun fromJson(obj: JSONObject): WaitingListItem {
            val propObj = obj.optJSONObject("property")
            val imgs = propObj?.optJSONArray("images")
            val firstImg = imgs?.optJSONObject(0)?.optCleanString("image_url")?.ifBlank { null }
            return WaitingListItem(
                id = obj.optCleanString("id"),
                status = obj.optCleanString("status").ifBlank { "menunggu" },
                offeredAt = obj.optCleanString("offered_at"),
                confirmationDeadlineAt = obj.optCleanString("confirmation_deadline_at"),
                propertyId = propObj?.optCleanString("id").orEmpty(),
                propertyName = propObj?.optCleanString("name").orEmpty().ifBlank { "Properti Griya Kinasih" },
                propertyType = propObj?.optCleanString("type").orEmpty().ifBlank { "kos" },
                propertyPrice = propObj?.optDouble("price", 0.0) ?: 0.0,
                propertyDuration = propObj?.optCleanString("duration").orEmpty().ifBlank { "bulanan" },
                propertyAddress = propObj?.optCleanString("address").orEmpty().ifBlank { "Brebes, Jawa Tengah" },
                propertyImageUrl = firstImg,
                createdAt = obj.optCleanString("created_at")
            )
        }
    }
}

data class NotificationItem(
    val id: String,
    val title: String,
    val message: String,
    val type: String,
    val isRead: Boolean,
    val rentalId: String?,
    val createdAt: String
) {
    companion object {
        fun fromJson(obj: JSONObject): NotificationItem {
            val rentalObj = obj.optJSONObject("rental")
            return NotificationItem(
                id = obj.optCleanString("id"),
                title = obj.optCleanString("title"),
                message = obj.optCleanString("message"),
                type = obj.optCleanString("type"),
                isRead = obj.optBoolean("is_read", false),
                rentalId = rentalObj?.optCleanString("id")?.ifBlank { null },
                createdAt = obj.optCleanString("created_at")
            )
        }
    }
}

data class WhatsAppVerificationSession(
    val verificationId: String,
    val status: String,
    val phoneNumber: String,
    val token: String,
    val botNumber: String,
    val messageText: String,
    val waUrl: String,
    val failureCode: String?,
    val failureReason: String?,
    val expiresAt: String?,
    val hintMessage: String,
    val user: UserProfile?
) {
    companion object {
        fun fromJson(obj: JSONObject): WhatsAppVerificationSession {
            val verObj = obj.optJSONObject("verification") ?: obj
            val userObj = obj.optJSONObject("user")
            return WhatsAppVerificationSession(
                verificationId = verObj.optCleanString("verification_id").ifBlank { verObj.optCleanString("id") },
                status = obj.optCleanString("status").ifBlank { verObj.optCleanString("status").ifBlank { "pending" } },
                phoneNumber = verObj.optCleanString("phone_number"),
                token = verObj.optCleanString("token"),
                botNumber = verObj.optCleanString("bot_number").ifBlank { "6285133230617" },
                messageText = verObj.optCleanString("message_text"),
                waUrl = verObj.optCleanString("wa_url"),
                failureCode = obj.optCleanString("failure_code").ifBlank { verObj.optCleanString("failure_code") }.ifBlank { null },
                failureReason = obj.optCleanString("failure_reason").ifBlank { verObj.optCleanString("failure_reason") }.ifBlank { null },
                expiresAt = verObj.optCleanString("expires_at").ifBlank { null },
                hintMessage = obj.optCleanString("hint_message"),
                user = userObj?.let { UserProfile.fromJson(it) }
            )
        }
    }
}

fun JSONObject.optCleanString(key: String): String {
    if (isNull(key)) return ""
    val raw = optString(key, "").trim()
    return if (raw.equals("null", ignoreCase = true)) "" else raw
}

object FormatUtils {
    private val idLocale = Locale("id", "ID")
    private val displayDateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", idLocale)
    private val displayDateTimeFmt = DateTimeFormatter.ofPattern("dd MMM yyyy, HH.mm", idLocale)

    fun rupiah(amount: Double): String {
        val fmt = NumberFormat.getNumberInstance(idLocale).apply {
            maximumFractionDigits = 0
        }
        return "Rp${fmt.format(amount.toLong())}"
    }

    fun formatDate(raw: String?): String {
        if (raw.isNullOrBlank()) return "-"
        return try {
            val datePart = raw.take(10)
            LocalDate.parse(datePart).format(displayDateFmt)
        } catch (_: Exception) {
            raw
        }
    }

    fun formatDateTime(raw: String?): String {
        if (raw.isNullOrBlank()) return "-"
        return try {
            OffsetDateTime.parse(raw).toLocalDateTime().format(displayDateTimeFmt)
        } catch (_: Exception) {
            try {
                val cleaned = raw.replace(" ", "T").take(16)
                java.time.LocalDateTime.parse(cleaned).format(displayDateTimeFmt)
            } catch (_: Exception) {
                formatDate(raw)
            }
        }
    }

    fun rentalStatusLabel(status: String): String {
        return when (status.lowercase(Locale.ROOT)) {
            "pembayaran" -> "Menunggu Pembayaran"
            "menunggu" -> "Akan Aktif"
            "aktif" -> "Aktif"
            "selesai" -> "Selesai"
            "batal" -> "Dibatalkan"
            "dihentikan" -> "Dihentikan"
            else -> status.replaceFirstChar { it.uppercaseChar() }
        }
    }

    fun rentalStatusSubtitle(status: String): String {
        return when (status.lowercase(Locale.ROOT)) {
            "pembayaran" -> "Selesaikan pembayaran tagihan pertama dalam 24 jam"
            "menunggu" -> "Pembayaran lunas, menunggu tanggal mulai sewa"
            "aktif" -> "Periode sewa sedang berlangsung"
            "selesai" -> "Masa sewa telah selesai"
            "batal" -> "Pemesanan dibatalkan atau melewati batas waktu pembayaran"
            "dihentikan" -> "Masa sewa dihentikan oleh pengelola"
            else -> ""
        }
    }

    fun billStatusLabel(status: String): String {
        return when (status.lowercase(Locale.ROOT)) {
            "lunas" -> "Lunas"
            "menunggu" -> "Belum Lunas"
            "terlambat" -> "Terlambat"
            "batal" -> "Dibatalkan"
            else -> status.replaceFirstChar { it.uppercaseChar() }
        }
    }

    fun paymentStatusLabel(status: String): String {
        return when (status.lowercase(Locale.ROOT)) {
            "berhasil" -> "Berhasil"
            "menunggu" -> "Menunggu Pembayaran"
            "gagal" -> "Gagal"
            "kedaluwarsa" -> "Kedaluwarsa"
            "batal" -> "Dibatalkan"
            else -> status.replaceFirstChar { it.uppercaseChar() }
        }
    }

    fun waitingStatusLabel(status: String): String {
        return when (status.lowercase(Locale.ROOT)) {
            "menunggu" -> "Menunggu Tersedia"
            "ditawarkan" -> "Unit Tersedia (Konfirmasi 24 Jam)"
            "dikonfirmasi" -> "Sudah Dikonfirmasi"
            "kedaluwarsa" -> "Tawaran Kedaluwarsa"
            "batal" -> "Dibatalkan"
            else -> status.replaceFirstChar { it.uppercaseChar() }
        }
    }

    fun paymentMethodLabel(raw: String?): String {
        val v = raw?.trim().orEmpty().lowercase(Locale.ROOT)
        return when {
            v.isBlank() || v == "midtrans" -> "Semua Metode Midtrans"
            v.contains("qris") -> "QRIS"
            v.contains("va") || v.contains("bank") || v.contains("echannel") -> "Virtual Account (${raw!!.uppercase(Locale.ROOT)})"
            v.contains("gopay") || v.contains("shopee") || v.contains("dana") || v.contains("ewallet") -> "E-Wallet (${raw!!})"
            v.contains("credit") -> "Kartu Kredit"
            else -> raw!!.replace("_", " ").replaceFirstChar { it.uppercaseChar() }
        }
    }

    fun starsText(rating: Int): String {
        val clamped = rating.coerceIn(0, 5)
        return "★".repeat(clamped) + "☆".repeat(5 - clamped)
    }
}
