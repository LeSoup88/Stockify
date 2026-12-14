package com.stockify.app.data.repository

import com.stockify.app.data.remote.StockifyApi
import com.stockify.app.data.remote.apiCall

class HealthRepository(private val api: StockifyApi) {
    suspend fun check() {
        apiCall { api.health() }
    }
}
