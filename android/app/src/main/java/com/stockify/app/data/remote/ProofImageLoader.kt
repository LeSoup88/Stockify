package com.stockify.app.data.remote

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

private const val MAX_DOWNLOAD = 8 * 1024 * 1024
private const val MAX_SIDE = 1600

/**
 * Mengambil gambar dari alamat bertanda tangan di Storage. Klien ini **sengaja terpisah** dari
 * [createStockifyApi]: tanpa `authInterceptor` supaya token login tidak terkirim ke host lain, dan
 * tanpa cache disk supaya gambar bukti tidak tertinggal di HP. PRD menyebut Coil, tetapi untuk satu
 * gambar tanpa cache, kode ini lebih ringan daripada satu library tambahan yang harus dikonfigurasi.
 */
class ProofImageLoader(
    private val client: OkHttpClient = createProofClient(),
) {
    suspend fun load(url: String): Bitmap = decodeSampled(fetch(url)) ?: throw failed()

    internal suspend fun fetch(url: String): ByteArray = suspendCancellableCoroutine { cont ->
        val call = client.newCall(Request.Builder().url(url).get().build())
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = cont.resumeWithException(failed())

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    if (!it.isSuccessful) return cont.resumeWithException(failed())
                    try {
                        // Satu byte lebih dari batas cukup untuk tahu isinya terlalu besar.
                        val source = it.body.source()
                        source.request(MAX_DOWNLOAD + 1L)
                        if (source.buffer.size > MAX_DOWNLOAD) cont.resumeWithException(failed())
                        else cont.resume(source.readByteArray())
                    } catch (e: IOException) {
                        cont.resumeWithException(failed())
                    }
                }
            }
        })
    }
}

/** Tanpa interceptor, tanpa cache. */
fun createProofClient(): OkHttpClient = OkHttpClient.Builder()
    .callTimeout(20, TimeUnit.SECONDS)
    .build()

private fun failed() = ApiException(ApiException.NETWORK_ERROR, "Gambar bukti tidak bisa dimuat.")

/** Kelipatan 2 terkecil yang membuat sisi terpanjang tidak melebihi [maxSide]. */
fun sampleSizeFor(width: Int, height: Int, maxSide: Int = MAX_SIDE): Int {
    var sample = 1
    while (maxOf(width, height) / sample > maxSide) sample *= 2
    return sample
}

/** Dibaca mengecil, supaya gambar besar tidak menghabiskan memori. null = bukan gambar yang bisa dibaca. */
fun decodeSampled(bytes: ByteArray, maxSide: Int = MAX_SIDE): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxSide) }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}
