package com.stockify.app

import com.stockify.app.data.remote.createStockifyApi
import com.stockify.app.data.repository.HealthRepository

/** Membuat API dan repository, pengganti Hilt. */
class AppContainer {
    private val api = createStockifyApi(BuildConfig.API_URL)

    val healthRepository = HealthRepository(api)
}
