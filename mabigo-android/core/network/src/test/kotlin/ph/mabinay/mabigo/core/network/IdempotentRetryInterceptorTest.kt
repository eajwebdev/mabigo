package ph.mabinay.mabigo.core.network

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import ph.mabinay.mabigo.core.network.interceptor.IdempotentRetryInterceptor

class IdempotentRetryInterceptorTest {
    private lateinit var server: MockWebServer
    private val sleeps = mutableListOf<Long>()
    private lateinit var client: OkHttpClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = OkHttpClient.Builder()
            .addInterceptor(IdempotentRetryInterceptor(maxRetries = 2, baseDelayMs = 100, sleeper = { sleeps += it }))
            .build()
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `GET is retried on 503 then succeeds`() {
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setBody("""{"status":"ok"}"""))

        val response = client.newCall(Request.Builder().url(server.url("/api/v1/health")).build()).execute()

        assertEquals(200, response.code)
        assertEquals(3, server.requestCount)
        assertEquals(listOf(100L, 200L), sleeps)
    }

    @Test
    fun `GET gives up after max retries`() {
        repeat(3) { server.enqueue(MockResponse().setResponseCode(502)) }
        val response = client.newCall(Request.Builder().url(server.url("/x")).build()).execute()
        assertEquals(502, response.code)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `POST is never retried`() {
        server.enqueue(MockResponse().setResponseCode(503))
        val body = "{}".toRequestBody("application/json".toMediaType())
        val response = client.newCall(Request.Builder().url(server.url("/rides")).post(body).build()).execute()
        assertEquals(503, response.code)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `4xx is not retried`() {
        server.enqueue(MockResponse().setResponseCode(404))
        client.newCall(Request.Builder().url(server.url("/missing")).build()).execute()
        assertEquals(1, server.requestCount)
    }
}
