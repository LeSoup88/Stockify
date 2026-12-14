package com.stockify.app.data.repository

import com.stockify.app.data.remote.StockifyApi
import com.stockify.app.data.remote.apiCall
import com.stockify.app.data.remote.dto.CreateEntryRequest

class ShoppingListRepository(private val api: StockifyApi) {
    suspend fun list(householdId: String) = apiCall { api.shoppingList(householdId) }

    suspend fun addItem(householdId: String, itemId: String) =
        apiCall { api.createEntry(householdId, CreateEntryRequest(itemId = itemId)) }

    /** Entri bebas, tidak terhubung ke barang. */
    suspend fun addFree(householdId: String, name: String) =
        apiCall { api.createEntry(householdId, CreateEntryRequest(name = name)) }

    suspend fun delete(householdId: String, id: String) = apiCall { api.deleteEntry(householdId, id) }

    suspend fun claim(householdId: String, id: String) = apiCall { api.claimEntry(householdId, id) }

    suspend fun unclaim(householdId: String, id: String) = apiCall { api.unclaimEntry(householdId, id) }
}
