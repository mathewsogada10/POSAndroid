package com.mogada.pos.core.network

import com.mogada.pos.data.remote.decimal
import java.math.BigDecimal
import java.net.InetAddress
import java.util.UUID
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PosApiTest {
    @Test
    fun checkoutSendsBearerAndOriginalCommandIdentityWithDecimalBody() = runBlocking {
        MockWebServer().use { server ->
            server.start(InetAddress.getByName("127.0.0.1"), 0)
            server.enqueue(
                MockResponse().setBody("""{"subtotal":125.50,"tax":20.08,"total":145.58}""")
            )
            val api =
                PosApi().apply {
                    configure(server.url("/").newBuilder().host("127.0.0.1").build().toString())
                    token = UUID.randomUUID().toString()
                }
            val key = UUID.randomUUID().toString()
            val result =
                checkNotNull(
                    api.request(
                        "/api/sales",
                        JSONObject().put("expectedTotal", BigDecimal("145.58")),
                        key,
                    )
                )
            val sent = server.takeRequest()
            assertEquals("/api/sales", sent.path)
            assertEquals("Bearer ${api.token}", sent.getHeader("Authorization"))
            assertEquals(key, sent.getHeader("Idempotency-Key"))
            assertEquals("android", sent.getHeader("X-POS-Client"))
            assertEquals(
                0,
                JSONObject(sent.body.readUtf8())
                    .decimal("expectedTotal")
                    .compareTo(BigDecimal("145.58")),
            )
            assertEquals(0, result.decimal("total").compareTo(BigDecimal("145.58")))
        }
    }

    @Test
    fun missingTillAndStructuredServerFailureAreNotSuccessShapedDefaults() = runBlocking {
        MockWebServer().use { server ->
            server.start(InetAddress.getByName("127.0.0.1"), 0)
            val api =
                PosApi().apply {
                    configure(server.url("/").newBuilder().host("127.0.0.1").build().toString())
                }
            server.enqueue(MockResponse().setResponseCode(200))
            assertNull(api.request("/api/tills/current"))
            server.enqueue(
                MockResponse()
                    .setResponseCode(409)
                    .setBody("""{"code":"CONFLICT","message":"Stock changed"}""")
            )
            try {
                api.request("/api/sales", JSONObject())
                fail("Expected a stock conflict")
            } catch (error: ApiException) {
                assertEquals(409, error.status)
                assertEquals("Stock changed", error.message)
                assertFalse(error.uncertain)
            }
            server.enqueue(MockResponse().setResponseCode(503).setBody("unavailable"))
            try {
                api.request("/api/sales", JSONObject())
                fail("Expected an uncertain server outcome")
            } catch (error: ApiException) {
                assertTrue(error.uncertain)
            }
        }
    }
}
