package com.stockify.app.data.remote

import com.stockify.app.data.local.SessionStore
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor

/** 401 `INVALID_CREDENTIALS` (password salah) tidak boleh mengakhiri sesi, hanya `UNAUTHORIZED`. */
internal fun isSessionExpired(status: Int, body: String) =
    status == 401 && parseError(body)?.code == "UNAUTHORIZED"

/** Menempelkan token, dan menghapusnya jika server menyatakan sesinya habis. */
fun authInterceptor(sessionStore: SessionStore) = Interceptor { chain ->
    // Interceptor berjalan di thread OkHttp, jadi aman menunggu DataStore di sini.
    val token = runBlocking { sessionStore.token() }
    val request = chain.request()
    val response = chain.proceed(
        if (token == null) request
        else request.newBuilder().header("Authorization", "Bearer $token").build(),
    )
    if (token != null && isSessionExpired(response.code, response.peekBody(10_000).string())) {
        runBlocking { sessionStore.expire(token) }
    }
    response
}
