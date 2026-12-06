package com.example.pppbdapp

import com.example.pppbdapp.network.FormatUtils
import com.example.pppbdapp.network.PropertyItem
import com.example.pppbdapp.network.RentalItem
import com.example.pppbdapp.network.WhatsAppVerificationSession
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun rupiahAndStatusFormatters_workAccurately() {
        assertEquals("Rp1.200.000", FormatUtils.rupiah(1_200_000.0))
        assertEquals("Rp30.000.000", FormatUtils.rupiah(30_000_000.0))
        assertEquals("Menunggu Pembayaran", FormatUtils.rentalStatusLabel("pembayaran"))
        assertEquals("Akan Aktif", FormatUtils.rentalStatusLabel("menunggu"))
        assertEquals("Dihentikan", FormatUtils.rentalStatusLabel("dihentikan"))
        assertEquals("Semua Metode Midtrans", FormatUtils.paymentMethodLabel("Midtrans"))
        assertEquals("★★★★☆", FormatUtils.starsText(4))
    }

    @Test
    fun normalizeWaPhone_convertsIndonesianPrefixes() {
        assertEquals("6281234567890", UiKit.normalizeWaPhone("0812-3456-7890"))
        assertEquals("6285742221746", UiKit.normalizeWaPhone("+62 857 4222 1746"))
    }

    @Test
    fun apiModels_parsePropertyRentalAndWhatsAppPayloads() {
        val propJson = JSONObject(
            """
            {
              "id": "PROPERTIES-ZYSLSJTHOIRN",
              "name": "Kos A",
              "type": "kos",
              "price": 1200000,
              "status": "tersedia",
              "unit": 5,
              "occupied_unit": 1,
              "available_units": 4,
              "duration": "bulanan",
              "average_rating": 4.8,
              "reviews_count": 3
            }
            """.trimIndent()
        )
        val prop = PropertyItem.fromJson(propJson)
        assertTrue(prop.isAvailable)
        assertFalse(prop.isRuko)
        assertEquals("/ bulan", prop.periodSuffix)

        val waFlatJson = JSONObject(
            """
            {
              "verification_id": "WHATSAPP_VERIFICATIONS-ABC",
              "status": "pending",
              "phone_number": "081299887766",
              "token": "GK-AB12-CD34",
              "bot_number": "6285133230617"
            }
            """.trimIndent()
        )
        val wa = WhatsAppVerificationSession.fromJson(waFlatJson)
        assertEquals("GK-AB12-CD34", wa.token)
        assertEquals("pending", wa.status)

        val rentalJson = JSONObject(
            """
            {
              "id": "RENTALS-XYZ",
              "start_date": "2026-12-05",
              "end_date": "2027-02-05",
              "duration_count": 2,
              "status": "selesai",
              "has_reviewed": true,
              "my_review": { "rating": 5, "comment": "Nyaman sekali" },
              "property": { "id": "PROPERTIES-1", "name": "Kos A", "type": "kos", "price": 1200000, "duration": "bulanan" }
            }
            """.trimIndent()
        )
        val rental = RentalItem.fromJson(rentalJson)
        assertEquals("2 bulan", rental.durationLabel)
        assertTrue(rental.hasReviewed)
        assertEquals(5, rental.myReviewRating)
    }
}
