package com.stockify.app.data.repository

import com.stockify.app.data.remote.StockifyApi
import com.stockify.app.data.remote.apiCall

class BalanceRepository(private val api: StockifyApi) {
    suspend fun list(householdId: String) = apiCall { api.balances(householdId) }

    suspend fun get(householdId: String, userId: String) = apiCall { api.balance(householdId, userId) }
}
