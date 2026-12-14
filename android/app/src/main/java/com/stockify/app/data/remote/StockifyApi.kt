package com.stockify.app.data.remote

import com.stockify.app.data.remote.dto.HouseholdNameRequest
import com.stockify.app.data.remote.dto.JoinRequest
import com.stockify.app.data.remote.dto.LoginRequest
import com.stockify.app.data.remote.dto.RegisterRequest
import com.stockify.app.model.AuthResult
import com.stockify.app.model.Household
import com.stockify.app.model.Me
import java.util.concurrent.TimeUnit
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface StockifyApi {
    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): AuthResult

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): AuthResult

    @GET("me")
    suspend fun me(): Me

    @POST("households")
    suspend fun createHousehold(@Body body: HouseholdNameRequest): Household

    @GET("households/{id}")
    suspend fun household(@Path("id") id: String): Household

    @POST("households/join")
    suspend fun joinHousehold(@Body body: JoinRequest): Household
}

fun createStockifyApi(baseUrl: String, auth: Interceptor): StockifyApi {
    // Lebih lama dari bawaan, karena server yang lama diam butuh waktu untuk bangun.
    val client = OkHttpClient.Builder()
        .addInterceptor(auth)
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
