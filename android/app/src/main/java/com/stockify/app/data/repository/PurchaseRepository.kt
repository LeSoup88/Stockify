package com.stockify.app.data.repository

import com.stockify.app.data.remote.StockifyApi
import com.stockify.app.data.remote.apiCall
import com.stockify.app.data.remote.dto.PurchaseRequest

class PurchaseRepository(private val api: StockifyApi) {
    /** Aman dikirim ulang dengan ID yang sama: jawabannya pembelian yang sudah tersimpan. */
    suspend fun create(householdId: String, request: PurchaseRequest) =
        apiCall { api.createPurchase(householdId, request) }

    suspend fun list(householdId: String, page: Int) = apiCall { api.purchases(householdId, page) }

    suspend fun get(householdId: String, id: String) = apiCall { api.purchase(householdId, id) }

    suspend fun delete(householdId: String, id: String) = apiCall { api.deletePurchase(householdId, id) }
}
