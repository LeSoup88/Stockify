package com.stockify.app.ui.household

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.HouseholdRepository
import com.stockify.app.model.Household
import com.stockify.app.ui.TabViewModel

/** Data household aktif untuk E1. */
class HouseholdViewModel(
    account: AccountRepository,
    private val households: HouseholdRepository,
) : TabViewModel(account) {
    var household by mutableStateOf<Household?>(null)
        private set

    override suspend fun fetch(householdId: String) {
        household = households.get(householdId)
    }
}
