package com.stockify.app.ui.household

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.HouseholdRepository
import com.stockify.app.model.Household
import com.stockify.app.model.Me
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Data household aktif untuk E1. Data lama tetap tampil selama dimuat ulang. */
class HouseholdViewModel(
    private val account: AccountRepository,
    private val households: HouseholdRepository,
) : ViewModel() {
    var me by mutableStateOf<Me?>(account.me.value)
        private set
    var household by mutableStateOf<Household?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var refreshing by mutableStateOf(false)
        private set

    /** Sudah bukan anggota (dikeluarkan atau household dihapus). */
    var removed by mutableStateOf(false)
        private set

    private var job: Job? = null

    fun load(pulled: Boolean = false) {
        if (job?.isActive == true) return
        error = null
        refreshing = pulled
        job = viewModelScope.launch {
            try {
                val latest = account.refreshMe()
                me = latest
                val id = latest.activeHousehold?.id
                if (id == null) removed = true else household = households.get(id)
            } catch (e: ApiException) {
                if (e.code == "HOUSEHOLD_NOT_FOUND") removed = true else error = e.message
            } finally {
                refreshing = false
            }
        }
    }
}
