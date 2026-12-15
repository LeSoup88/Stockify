package com.stockify.app

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import com.stockify.app.data.local.SessionStore
import com.stockify.app.data.remote.authInterceptor
import com.stockify.app.data.remote.ProofImageLoader
import com.stockify.app.data.remote.createOpenFoodFactsApi
import com.stockify.app.data.remote.createStockifyApi
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.BalanceRepository
import com.stockify.app.data.repository.HouseholdRepository
import com.stockify.app.data.repository.ItemRepository
import com.stockify.app.data.repository.OpenFoodFactsRepository
import com.stockify.app.data.repository.PurchaseRepository
import com.stockify.app.data.repository.ShoppingListRepository
import kotlinx.coroutines.channels.Channel

private val Context.dataStore by preferencesDataStore("session")

/** Membuat API dan repository, pengganti Hilt. */
class AppContainer(context: Context) {
    private val sessionStore = SessionStore(context.dataStore)
    private val closedHouseholds = Channel<String>(Channel.CONFLATED)
    private val api = createStockifyApi(BuildConfig.API_URL, authInterceptor(sessionStore, closedHouseholds))

    val accountRepository = AccountRepository(api, sessionStore, closedHouseholds)
    val householdRepository = HouseholdRepository(api)
    val itemRepository = ItemRepository(api)
    val shoppingListRepository = ShoppingListRepository(api)
    val purchaseRepository = PurchaseRepository(api)
    val balanceRepository = BalanceRepository(api)
    val proofImages = ProofImageLoader()
    val openFoodFactsRepository = OpenFoodFactsRepository(createOpenFoodFactsApi())
}
