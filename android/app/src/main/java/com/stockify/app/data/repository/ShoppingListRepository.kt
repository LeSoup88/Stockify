package com.stockify.app.data.repository

import com.stockify.app.data.remote.StockifyApi
import com.stockify.app.data.remote.apiCall
import com.stockify.app.data.remote.dto.CreateEntryRequest

class ShoppingListRepository(private val api: StockifyApi) {
    suspend fun addItem(householdId: String, itemId: String) =
        apiCall { api.createEntry(householdId, CreateEntryRequest(itemId = itemId)) }
}
