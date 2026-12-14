package com.stockify.app.ui.purchase

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.PurchaseRepository
import com.stockify.app.model.PurchasePage
import com.stockify.app.ui.TabViewModel

/** C3. */
class HistoryViewModel(account: AccountRepository, private val repository: PurchaseRepository) :
    TabViewModel(account) {
    var history by mutableStateOf<PurchasePage?>(null)
        private set
    private var page = 1

    override suspend fun fetch(householdId: String) {
        history = repository.list(householdId, 1)
        page = 1
    }

    fun loadMore() = act { household ->
        val next = repository.list(household, page + 1)
        val current = history ?: return@act
        // Struk baru yang masuk di antara dua halaman menggeser isinya, jadi yang sama dibuang.
        history = next.copy(purchases = (current.purchases + next.purchases).distinctBy { it.id })
        page++
    }
}
