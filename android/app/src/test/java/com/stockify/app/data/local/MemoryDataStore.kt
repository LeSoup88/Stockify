package com.stockify.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet

/**
 * Tanpa file: di Windows dengan Java 21, DataStore gagal menimpa filenya sendiri
 * ("Unable to rename"). Di Android tidak terjadi.
 */
class MemoryDataStore : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
        data.updateAndGet { transform(it) }
}
