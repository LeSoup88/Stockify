package com.stockify.app.data.remote

import com.stockify.app.data.remote.dto.HealthDto
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET

interface StockifyApi {
    @GET("health")
    suspend fun health(): HealthDto
}

fun createStockifyApi(baseUrl: String): StockifyApi {
    // Lebih lama dari bawaan, karena server yang lama diam butuh waktu untuk bangun.
    val client = OkHttpClient.Builder()
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()
    return Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(apiJson.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(StockifyApi::class.java)
}
