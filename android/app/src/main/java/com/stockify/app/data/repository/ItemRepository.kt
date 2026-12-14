package com.stockify.app.data.repository

import com.stockify.app.data.remote.StockifyApi
import com.stockify.app.data.remote.apiCall
import com.stockify.app.data.remote.dto.QuantityRequest
import com.stockify.app.data.remote.dto.StatusRequest
import com.stockify.app.model.ItemStatus

class ItemRepository(private val api: StockifyApi) {
    suspend fun list(householdId: String) = apiCall { api.items(householdId) }

    suspend fun setStatus(householdId: String, id: String, status: ItemStatus) =
        apiCall { api.setItemStatus(householdId, id, StatusRequest(status)) }

    suspend fun setQuantity(householdId: String, id: String, quantity: Int) =
        apiCall { api.setItemQuantity(householdId, id, QuantityRequest(quantity)) }

    /** "-1 Pakai". */
    suspend fun use(householdId: String, id: String) = apiCall { api.useItem(householdId, id) }
}
