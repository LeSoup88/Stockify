package com.stockify.app.data.remote

import com.stockify.app.data.remote.dto.CashSettlementRequest
import com.stockify.app.data.remote.dto.ChangePasswordRequest
import com.stockify.app.data.remote.dto.CreateEntryRequest
import com.stockify.app.data.remote.dto.HouseholdNameRequest
import com.stockify.app.data.remote.dto.JoinRequest
import com.stockify.app.data.remote.dto.LoginRequest
import com.stockify.app.data.remote.dto.PurchaseRequest
import com.stockify.app.data.remote.dto.QuantityRequest
import com.stockify.app.data.remote.dto.RegisterRequest
import com.stockify.app.data.remote.dto.RejectRequest
import com.stockify.app.data.remote.dto.StatusRequest
import com.stockify.app.data.remote.dto.TransferOwnerRequest
import com.stockify.app.data.remote.dto.UpdateMeRequest
import com.stockify.app.model.AuthResult
import com.stockify.app.model.BalanceDetail
import com.stockify.app.model.Balances
import com.stockify.app.model.Catalog
import com.stockify.app.model.Household
import com.stockify.app.model.InviteCodeResult
import com.stockify.app.model.Item
import com.stockify.app.model.Me
import com.stockify.app.model.Purchase
import com.stockify.app.model.PurchasePage
import com.stockify.app.model.ProofUrl
import com.stockify.app.model.Settlement
import com.stockify.app.model.ShoppingEntry
import com.stockify.app.model.TokenResult
import com.stockify.app.model.UserResult
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.JsonObject
import okhttp3.Interceptor
import okhttp3.MultipartBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface StockifyApi {
    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): AuthResult

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): AuthResult

    @GET("me")
    suspend fun me(): Me

    @PATCH("me")
    suspend fun updateMe(@Body body: UpdateMeRequest): UserResult

    @POST("me/password")
    suspend fun changePassword(@Body body: ChangePasswordRequest): TokenResult

    @PATCH("households/{id}")
    suspend fun renameHousehold(@Path("id") id: String, @Body body: HouseholdNameRequest): Household

    @POST("households/{id}/invite-code")
    suspend fun resetInviteCode(@Path("id") id: String): InviteCodeResult

    @DELETE("households/{id}")
    suspend fun deleteHousehold(@Path("id") id: String)

    @POST("households/{id}/leave")
    suspend fun leaveHousehold(@Path("id") id: String)

    @POST("households/{id}/transfer-owner")
    suspend fun transferOwner(@Path("id") id: String, @Body body: TransferOwnerRequest)

    @DELETE("households/{id}/members/{userId}")
    suspend fun removeMember(@Path("id") id: String, @Path("userId") userId: String)

    @GET("catalog")
    suspend fun catalog(): Catalog

    @POST("households")
    suspend fun createHousehold(@Body body: HouseholdNameRequest): Household

    @GET("households/{id}")
    suspend fun household(@Path("id") id: String): Household

    @POST("households/join")
    suspend fun joinHousehold(@Body body: JoinRequest): Household

    @GET("households/{h}/items")
    suspend fun items(@Path("h") householdId: String): List<Item>

    @POST("households/{h}/items")
    suspend fun createItem(@Path("h") householdId: String, @Body body: JsonObject): Item

    @PATCH("households/{h}/items/{id}")
    suspend fun updateItem(@Path("h") householdId: String, @Path("id") id: String, @Body body: JsonObject): Item

    @DELETE("households/{h}/items/{id}")
    suspend fun deleteItem(@Path("h") householdId: String, @Path("id") id: String)

    @PUT("households/{h}/items/{id}/status")
    suspend fun setItemStatus(@Path("h") householdId: String, @Path("id") id: String, @Body body: StatusRequest): Item

    @PUT("households/{h}/items/{id}/quantity")
    suspend fun setItemQuantity(@Path("h") householdId: String, @Path("id") id: String, @Body body: QuantityRequest): Item

    @POST("households/{h}/items/{id}/use")
    suspend fun useItem(@Path("h") householdId: String, @Path("id") id: String): Item

    @POST("households/{h}/shopping-list")
    suspend fun createEntry(@Path("h") householdId: String, @Body body: CreateEntryRequest): ShoppingEntry

    @GET("households/{h}/shopping-list")
    suspend fun shoppingList(@Path("h") householdId: String): List<ShoppingEntry>

    @DELETE("households/{h}/shopping-list/{id}")
    suspend fun deleteEntry(@Path("h") householdId: String, @Path("id") id: String)

    @POST("households/{h}/shopping-list/{id}/claim")
    suspend fun claimEntry(@Path("h") householdId: String, @Path("id") id: String): ShoppingEntry

    @DELETE("households/{h}/shopping-list/{id}/claim")
    suspend fun unclaimEntry(@Path("h") householdId: String, @Path("id") id: String): ShoppingEntry

    @POST("households/{h}/purchases")
    suspend fun createPurchase(@Path("h") householdId: String, @Body body: PurchaseRequest): Purchase

    @GET("households/{h}/purchases")
    suspend fun purchases(@Path("h") householdId: String, @Query("page") page: Int): PurchasePage

    @GET("households/{h}/purchases/{id}")
    suspend fun purchase(@Path("h") householdId: String, @Path("id") id: String): Purchase

    @DELETE("households/{h}/purchases/{id}")
    suspend fun deletePurchase(@Path("h") householdId: String, @Path("id") id: String)

    @GET("households/{h}/balances")
    suspend fun balances(@Path("h") householdId: String): Balances

    @GET("households/{h}/balances/{userId}")
    suspend fun balance(@Path("h") householdId: String, @Path("userId") userId: String): BalanceDetail

    /** Multipart (API.md); bagian `proof` (gambar) boleh tidak ada. */
    @POST("households/{h}/settlements")
    suspend fun createSettlement(@Path("h") householdId: String, @Body body: MultipartBody): Settlement

    @POST("households/{h}/settlements/cash")
    suspend fun recordCash(@Path("h") householdId: String, @Body body: CashSettlementRequest): Settlement

    @POST("households/{h}/settlements/{id}/confirm")
    suspend fun confirmSettlement(@Path("h") householdId: String, @Path("id") id: String): Settlement

    @POST("households/{h}/settlements/{id}/reject")
    suspend fun rejectSettlement(@Path("h") householdId: String, @Path("id") id: String, @Body body: RejectRequest): Settlement

    @GET("households/{h}/settlements/{id}/proof")
    suspend fun settlementProof(@Path("h") householdId: String, @Path("id") id: String): ProofUrl

    @DELETE("households/{h}/settlements/{id}")
    suspend fun cancelSettlement(@Path("h") householdId: String, @Path("id") id: String)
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
