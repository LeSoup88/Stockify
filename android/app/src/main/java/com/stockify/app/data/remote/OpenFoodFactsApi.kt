package com.stockify.app.data.remote

import java.util.concurrent.TimeUnit
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path

/** Email kontak proyek yang diminta Open Food Facts. Satu-satunya tempat email ini ditulis. */
internal const val OFF_USER_AGENT = "Stockify/1.0 (stawdummy888@gmail.com)"

const val OFF_BASE_URL = "https://world.openfoodfacts.org/"

/** Produk tidak dikenal dijawab 404 (HttpException), jadi pemanggil menganggap semua error sebagai "tidak ketemu". */
interface OpenFoodFactsApi {
    @GET("api/v2/product/{barcode}?product_type=all&fields=product_name")
    suspend fun product(@Path("barcode") barcode: String): ProductResponse
}

@Serializable
data class ProductResponse(val product: Product? = null)

@Serializable
data class Product(@SerialName("product_name") val name: String? = null)

/**
 * Klien terpisah dari [createStockifyApi]: sengaja tanpa `authInterceptor`, supaya token login
 * tidak pernah sampai ke server luar. Tanpa kirim ulang otomatis: satu scan = satu permintaan.
 */
fun createOpenFoodFactsApi(baseUrl: String = OFF_BASE_URL, timeoutMillis: Long = 10_000): OpenFoodFactsApi {
    val client = OkHttpClient.Builder()
        .addInterceptor { it.proceed(it.request().newBuilder().header("User-Agent", OFF_USER_AGENT).build()) }
        .retryOnConnectionFailure(false)
        .callTimeout(timeoutMillis, TimeUnit.MILLISECONDS)
        .build()
    return Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(apiJson.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(OpenFoodFactsApi::class.java)
}
