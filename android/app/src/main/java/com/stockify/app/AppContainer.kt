package com.stockify.app

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import com.stockify.app.data.local.SessionStore
import com.stockify.app.data.remote.authInterceptor
import com.stockify.app.data.remote.createStockifyApi
import com.stockify.app.data.repository.AccountRepository

private val Context.dataStore by preferencesDataStore("session")

/** Membuat API dan repository, pengganti Hilt. */
class AppContainer(context: Context) {
    private val sessionStore = SessionStore(context.dataStore)
    private val api = createStockifyApi(BuildConfig.API_URL, authInterceptor(sessionStore))

    val accountRepository = AccountRepository(api, sessionStore)
}
