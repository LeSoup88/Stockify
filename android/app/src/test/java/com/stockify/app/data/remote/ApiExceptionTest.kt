package com.stockify.app.data.remote

import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class ApiExceptionTest {
    private suspend fun errorFrom(cause: Exception): ApiException {
        try {
            apiCall { throw cause }
        } catch (e: ApiException) {
            return e
        }
        fail("Seharusnya melempar ApiException")
        throw AssertionError()
    }

    private fun http(status: Int, body: String) =
        HttpException(Response.error<Unit>(status, body.toResponseBody()))

    @Test
    fun `error dari server memakai code, message, dan details-nya`() = runTest {
        val error = errorFrom(
            http(
                409,
                """{"code":"SETTLEMENT_EXCEEDS_DEBT","message":"Nominal melebihi sisa utang.","details":{"max":15000}}""",
            ),
        )
        assertEquals("SETTLEMENT_EXCEEDS_DEBT", error.code)
        assertEquals("Nominal melebihi sisa utang.", error.message)
        assertEquals(15000, error.details?.get("max")?.jsonPrimitive?.int)
    }

    @Test
    fun `error tanpa details tetap terbaca`() = runTest {
        assertEquals("UNAUTHORIZED", errorFrom(http(401, """{"code":"UNAUTHORIZED","message":"x"}""")).code)
    }

    @Test
    fun `halaman HTML dari Render menjadi UNKNOWN_ERROR`() = runTest {
        assertEquals(ApiException.UNKNOWN_ERROR, errorFrom(http(502, "<html>Bad Gateway</html>")).code)
        assertEquals(ApiException.UNKNOWN_ERROR, errorFrom(http(503, "")).code)
    }

    @Test
    fun `timeout dan internet mati menjadi NETWORK_ERROR`() = runTest {
        assertEquals(ApiException.NETWORK_ERROR, errorFrom(SocketTimeoutException()).code)
    }

    @Test
    fun `jawaban sukses yang tidak terbaca menjadi UNKNOWN_ERROR`() = runTest {
        assertEquals(ApiException.UNKNOWN_ERROR, errorFrom(SerializationException("rusak")).code)
    }

    @Test
    fun `pembatalan coroutine tidak dianggap error`() {
        assertThrows(CancellationException::class.java) {
            kotlinx.coroutines.runBlocking { apiCall { throw CancellationException() } }
        }
    }
}
