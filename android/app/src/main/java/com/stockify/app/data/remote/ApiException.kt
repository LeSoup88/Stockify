package com.stockify.app.data.remote

import java.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import retrofit2.HttpException

/** Field baru dari server tidak boleh merusak aplikasi versi lama. */
val apiJson = Json { ignoreUnknownKeys = true }

/**
 * Satu-satunya error yang keluar dari repository.
 * Keputusan diambil dari [code] (lihat API.md), sedangkan [message] boleh langsung ditampilkan.
 */
class ApiException(
    val code: String,
    override val message: String,
    val details: JsonObject? = null,
) : Exception(message) {
    companion object {
        /** Dibuat aplikasi, bukan server: tidak ada jawaban yang sampai. */
        const val NETWORK_ERROR = "NETWORK_ERROR"

        /** Dibuat aplikasi, bukan server: ada jawaban, tetapi bukan format API kita. */
        const val UNKNOWN_ERROR = "UNKNOWN_ERROR"
    }
}

@Serializable
internal data class ErrorBody(
    val code: String,
    val message: String,
    val details: JsonObject? = null,
)

/** Kode dari server: bukan anggota household ini (lagi). */
const val HOUSEHOLD_NOT_FOUND = "HOUSEHOLD_NOT_FOUND"

/** Menjalankan request dan mengubah semua kegagalannya menjadi [ApiException]. */
suspend fun <T> apiCall(request: suspend () -> T): T = try {
    request()
} catch (e: HttpException) {
    throw e.toApiException()
} catch (e: IOException) {
    throw ApiException(
        ApiException.NETWORK_ERROR,
        "Tidak bisa terhubung ke server. Periksa internetmu, lalu coba lagi.",
    )
} catch (e: SerializationException) {
    throw unknownError()
}

/** null = bukan format API kita, misalnya halaman error Vercel saat server gagal menyala. */
internal fun parseError(body: String): ErrorBody? = try {
    apiJson.decodeFromString<ErrorBody>(body)
} catch (e: SerializationException) {
    null
}

private fun HttpException.toApiException(): ApiException = try {
    parseError(response()?.errorBody()?.string().orEmpty())
        ?.let { ApiException(it.code, it.message, it.details) }
        ?: unknownError()
} catch (e: IOException) {
    unknownError()
}

private fun unknownError() =
    ApiException(ApiException.UNKNOWN_ERROR, "Server sedang bermasalah. Coba lagi sebentar lagi.")
