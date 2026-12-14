package com.stockify.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** [expired] = dikeluarkan server, bukan logout sendiri. Login menampilkan pesannya. */
data class Session(val token: String?, val expired: Boolean = false)

private val TOKEN = stringPreferencesKey("token")
private val EXPIRED = booleanPreferencesKey("expired")

class SessionStore(private val dataStore: DataStore<Preferences>) {
    val session = dataStore.data.map { Session(it[TOKEN], it[EXPIRED] == true) }

    suspend fun token(): String? = session.first().token

    suspend fun save(token: String) {
        dataStore.edit {
            it[TOKEN] = token
            it.remove(EXPIRED)
        }
    }

    suspend fun logout() {
        dataStore.edit { it.clear() }
    }

    /**
     * Hanya menghapus jika token yang ditolak masih token sekarang: jawaban terlambat untuk
     * token lama (mis. setelah ganti password) tidak boleh mengeluarkan sesi baru.
     */
    suspend fun expire(rejectedToken: String) {
        dataStore.edit {
            if (it[TOKEN] == rejectedToken) {
                it.remove(TOKEN)
                it[EXPIRED] = true
            }
        }
    }
}
