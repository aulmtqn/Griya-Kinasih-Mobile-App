package com.example.pppbdapp

import com.example.pppbdapp.network.ApiClient
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.ConfirmWaitingListRequest
import com.example.pppbdapp.network.CreatePaymentRequest
import com.example.pppbdapp.network.CreateRentalRequest
import com.example.pppbdapp.network.GoogleLoginRequest
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.PropertyItem
import com.example.pppbdapp.network.SubmitReviewRequest
import com.example.pppbdapp.network.UpdateProfileRequest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RetrofitApiUnitTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        ApiClient.clearCache()
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
        ApiClient.clearCache()
    }

    @Test
    fun retrofitGetProperties_sendsQueryAndAcceptHeaderAndParsesItems() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """
                    {
                      "success": true,
                      "message": "OK",
                      "data": {
                        "data": [
                          {
                            "id": "PROP-001",
                            "name": "Kos Melati",
                            "type": "kos",
                            "price": 1350000,
                            "address": "Brebes",
                            "status": "tersedia",
                            "unit": 6,
                            "occupied_unit": 2,
                            "available_units": 4,
                            "duration": "bulanan",
                            "average_rating": 4.9,
                            "reviews_count": 7
                          }
                        ]
                      }
                    }
                    """.trimIndent()
                )
        )

        val baseUrl = server.url("/").toString().trimEnd('/')
        val service = ApiClient.getService(baseUrl)
        val response = service.getProperties(
            authHeader = null,
            query = mapOf("type" to "kos", "sort_price" to "asc", "per_page" to "50")
        ).execute()

        val recorded = server.takeRequest()
        assertEquals("GET", recorded.method)
        assertEquals("application/json", recorded.getHeader("Accept"))
        assertTrue(recorded.path.orEmpty().startsWith("/api/properties?"))
        assertTrue(recorded.path.orEmpty().contains("type=kos"))
        assertTrue(recorded.path.orEmpty().contains("sort_price=asc"))

        val parsed = GriyaApi.parseJsonResponse(response)
        assertTrue(parsed is ApiResult.Success)
        val arr = GriyaApi.extractListArray((parsed as ApiResult.Success).data)
        assertEquals(1, arr.length())
        val item = PropertyItem.fromJson(arr.getJSONObject(0))
        assertEquals("PROP-001", item.id)
        assertEquals("Kos Melati", item.name)
        assertEquals(4, item.availableUnits)
    }

    @Test
    fun retrofitAuthAndBookingAndPatch_serializeJsonBodiesAndBearerHeader() {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody("""{"success":true,"data":{"token":"abc","user":{"id":"U1","name":"Budi","email":"b@mail.com"}}}""")
        )
        server.enqueue(
            MockResponse().setResponseCode(201).setBody("""{"success":true,"message":"Booking dibuat","data":{"id":"R1","status":"pembayaran"}}""")
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody("""{"success":true,"data":{"id":"U1","name":"Budi Baru"}}""")
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody("""{"success":true,"data":{"id":"R1","status":"batal"}}""")
        )

        val service = ApiClient.getService(server.url("/").toString())

        val loginRes = service.loginWithGoogle(GoogleLoginRequest("google-id-token-123")).execute()
        assertTrue(GriyaApi.parseJsonResponse(loginRes) is ApiResult.Success)
        val loginReq = server.takeRequest()
        assertEquals("POST", loginReq.method)
        assertEquals("/api/auth/google", loginReq.path)
        assertEquals("google-id-token-123", JSONObject(loginReq.body.readUtf8()).getString("token"))

        val bookingRes = service.createRental(
            authHeader = "Bearer tok-xyz",
            body = CreateRentalRequest("PROP-001", "2026-12-10", 3, true)
        ).execute()
        assertTrue(GriyaApi.parseJsonResponse(bookingRes) is ApiResult.Success)
        val bookingReq = server.takeRequest()
        assertEquals("POST", bookingReq.method)
        assertEquals("/api/rentals", bookingReq.path)
        assertEquals("Bearer tok-xyz", bookingReq.getHeader("Authorization"))
        val bookingJson = JSONObject(bookingReq.body.readUtf8())
        assertEquals("PROP-001", bookingJson.getString("property_id"))
        assertEquals("2026-12-10", bookingJson.getString("start_date"))
        assertEquals(3, bookingJson.getInt("duration_count"))
        assertTrue(bookingJson.getBoolean("agreed"))

        val profileRes = service.updateProfile("Bearer tok-xyz", UpdateProfileRequest("Budi Baru")).execute()
        assertTrue(GriyaApi.parseJsonResponse(profileRes) is ApiResult.Success)
        val profileReq = server.takeRequest()
        assertEquals("PATCH", profileReq.method)
        assertEquals("/api/profile", profileReq.path)
        assertEquals("Budi Baru", JSONObject(profileReq.body.readUtf8()).getString("name"))

        val cancelRes = service.cancelRental("Bearer tok-xyz", "R1").execute()
        assertTrue(GriyaApi.parseJsonResponse(cancelRes) is ApiResult.Success)
        val cancelReq = server.takeRequest()
        assertEquals("PATCH", cancelReq.method)
        assertEquals("/api/rentals/R1/cancel", cancelReq.path)
    }

    @Test
    fun retrofitMultipartAvatarAndInvoiceDownloads_workCorrectly() {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody("""{"success":true,"data":{"id":"U1","name":"Siti","avatar":"/storage/a.png"}}""")
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setHeader("Content-Type", "text/html").setBody("<html><body>Invoice #1</body></html>")
        )
        val pdfBytes = byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x34)
        server.enqueue(
            MockResponse().setResponseCode(200).setHeader("Content-Type", "application/pdf").setBody(Buffer().write(pdfBytes))
        )

        val transferService = ApiClient.getTransferService(server.url("/").toString())
        val apiService = ApiClient.getService(server.url("/").toString())

        val methodPart = "PATCH".toRequestBody("text/plain".toMediaType())
        val namePart = "Siti".toRequestBody("text/plain".toMediaType())
        val avatarPart = MultipartBody.Part.createFormData(
            "avatar",
            "avatar.png",
            byteArrayOf(1, 2, 3, 4).toRequestBody("image/png".toMediaType())
        )
        val uploadRes = transferService.updateProfileMultipart("Bearer tok-1", methodPart, namePart, avatarPart).execute()
        assertTrue(GriyaApi.parseJsonResponse(uploadRes) is ApiResult.Success)
        val uploadReq = server.takeRequest()
        assertEquals("POST", uploadReq.method)
        assertEquals("/api/profile", uploadReq.path)
        assertTrue(uploadReq.getHeader("Content-Type").orEmpty().startsWith("multipart/form-data"))
        val multipartBody = uploadReq.body.readUtf8()
        assertTrue(multipartBody.contains("name=\"_method\""))
        assertTrue(multipartBody.contains("PATCH"))
        assertTrue(multipartBody.contains("name=\"name\""))
        assertTrue(multipartBody.contains("Siti"))
        assertTrue(multipartBody.contains("filename=\"avatar.png\""))

        val htmlRes = apiService.fetchInvoiceHtml("Bearer tok-1", "PAY-99").execute()
        assertTrue(htmlRes.isSuccessful)
        assertEquals("<html><body>Invoice #1</body></html>", htmlRes.body()?.use { it.string() })
        val htmlReq = server.takeRequest()
        assertEquals("/api/payments/PAY-99/invoice", htmlReq.path)
        assertEquals("text/html,application/json", htmlReq.getHeader("Accept"))

        val pdfRes = transferService.downloadInvoicePdf("Bearer tok-1", "PAY-99").execute()
        assertTrue(pdfRes.isSuccessful)
        assertArrayEquals(pdfBytes, pdfRes.body()?.use { it.bytes() })
        val pdfReq = server.takeRequest()
        assertEquals("/api/payments/PAY-99/invoice?format=pdf", pdfReq.path)
        assertEquals("application/pdf,application/json", pdfReq.getHeader("Accept"))
    }

    @Test
    fun retrofitValidationErrorsAndProbe_handleFailuresGracefully() {
        server.enqueue(
            MockResponse()
                .setResponseCode(422)
                .setBody("""{"success":false,"message":"Validasi gagal","errors":{"comment":["Komentar minimal 3 karakter."]}}""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(500)
                .setBody("<html>Server Error</html>")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"success":true,"data":{"dictionary":{}}}""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(503)
                .setBody("""{"success":false}""")
        )

        val baseUrl = server.url("/").toString().trimEnd('/')
        val service = ApiClient.getService(baseUrl)

        val reviewRes = service.submitReview(
            "Bearer tok-1",
            SubmitReviewRequest("PROP-1", 5, "ok")
        ).execute()
        val parsed422 = GriyaApi.parseJsonResponse(reviewRes)
        assertTrue(parsed422 is ApiResult.Error)
        parsed422 as ApiResult.Error
        assertEquals(422, parsed422.code)
        assertEquals("Validasi gagal", parsed422.message)
        assertEquals("Komentar minimal 3 karakter.", parsed422.fieldErrors["comment"])

        val paymentRes = service.createPayment("Bearer tok-1", CreatePaymentRequest("BILL-1", "qris")).execute()
        val parsed500 = GriyaApi.parseJsonResponse(paymentRes)
        assertTrue(parsed500 is ApiResult.Error)
        assertEquals(500, (parsed500 as ApiResult.Error).code)

        assertTrue(GriyaApi.probeBaseUrlSync(baseUrl))
        assertFalse(GriyaApi.probeBaseUrlSync(baseUrl))
        assertFalse(GriyaApi.probeBaseUrlSync("invalid-url"))

        // Also sanity-check ConfirmWaitingListRequest serialization via service
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"success":true,"data":{"id":"R-NEW"}}"""))
        val wlRes = service.confirmWaitingList("Bearer tok-1", "WL-1", ConfirmWaitingListRequest("2026-12-15")).execute()
        assertTrue(GriyaApi.parseJsonResponse(wlRes) is ApiResult.Success)
    }
}
