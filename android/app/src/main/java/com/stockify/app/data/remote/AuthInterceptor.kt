package com.stockify.app.data.remote

import com.stockify.app.data.local.SessionStore
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import okhttp3.Interceptor

/** 401 `INVALID_CREDENTIALS` (password salah) tidak boleh mengakhiri sesi, hanya `UNAUTHORIZED`. */
internal fun isSessionExpired(status: Int, body: String) =
    status == 401 && parseError(body)?.code == "UNAUTHORIZED"

/** ID household di alamat [url] jika server menjawab pengguna sudah tidak punya akses ke sana. */
internal fun closedHousehold(status: Int, body: String, url: HttpUrl): String? {
    if (status != 404 || parseError(body)?.code != HOUSEHOLD_NOT_FOUND) return null
    val segments = url.pathSegments
    return segments.getOrNull(segments.indexOf("households") + 1)
}

/**
 * Menempelkan token, dan menghapusnya jika server menyatakan sesinya habis. Household yang sudah
 * tertutup dikirim ke [closedHouseholds], supaya semua layar ditangani di satu tempat.
 */
fun authInterceptor(sessionStore: SessionStore, closedHouseholds: SendChannel<String>) = Interceptor { chain ->
    // Interceptor berjalan di thread OkHttp, jadi aman menunggu DataStore di sini.
    val token = runBlocking { sessionStore.token() }
    val request = chain.request()
    val response = chain.proceed(
        if (token == null) request
        else request.newBuilder().header("Authorization", "Bearer $token").build(),
    )
    if (token != null && !response.isSuccessful) {
        val body = response.peekBody(10_000).string()
        if (isSessionExpired(response.code, body)) runBlocking { sessionStore.expire(token) }
        closedHousehold(response.code, body, request.url)?.let { closedHouseholds.trySend(it) }
    }
    response
}
