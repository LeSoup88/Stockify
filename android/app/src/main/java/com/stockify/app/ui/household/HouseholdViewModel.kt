package com.stockify.app.ui.household

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.HouseholdRepository
import com.stockify.app.model.Household
import com.stockify.app.ui.TabViewModel

/** E1. */
class HouseholdViewModel(
    account: AccountRepository,
    private val households: HouseholdRepository,
) : TabViewModel(account) {
    var household by mutableStateOf<Household?>(null)
        private set

    var confirming by mutableStateOf(false)

    /** Hasil keluar untuk snackbar; terisi berarti layar ditutup. */
    var left by mutableStateOf<String?>(null)
        private set

    override suspend fun fetch(householdId: String) {
        household = households.get(householdId)
    }

    /**
     * Anggotanya dimuat ulang dulu: jika ternyata tinggal aku, keluar berarti menghapus household,
     * dan dialognya harus yang meminta nama household.
     */
    fun askLeave() = act {
        household = households.get(it)
        confirming = true
    }

    fun leave() {
        confirming = false
        act {
            households.leave(it)
            account.leftHousehold()
            left = "Kamu sudah keluar dari ${household?.name}"
        }
    }
}
