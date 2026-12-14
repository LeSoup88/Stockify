package com.stockify.app.ui.household

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.HouseholdRepository
import com.stockify.app.model.Household
import com.stockify.app.ui.FormViewModel
import com.stockify.app.ui.householdNameError
import kotlinx.coroutines.launch

class ManageHouseholdViewModel(
    private val account: AccountRepository,
    private val households: HouseholdRepository,
) : FormViewModel() {
    var household by mutableStateOf<Household?>(null)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set
    var removed by mutableStateOf(false)
        private set
    var name by mutableStateOf("")

    /** Hasil aksi untuk snackbar. */
    var message by mutableStateOf<String?>(null)

    init {
        load()
    }

    fun load() {
        loadError = null
        viewModelScope.launch {
            try {
                val id = account.refreshMe().activeHousehold?.id
                if (id == null) {
                    removed = true
                } else {
                    household = households.get(id).also { name = it.name }
                }
            } catch (e: ApiException) {
                if (e.code == "HOUSEHOLD_NOT_FOUND") removed = true else loadError = e.message
            }
        }
    }

    fun rename() {
        val current = household ?: return
        submit("name" to householdNameError(name)) {
            household = households.rename(current.id, name.trim())
            message = "Nama household disimpan"
        }
    }

    fun resetCode() {
        val current = household ?: return
        submit {
            household = current.copy(inviteCode = households.resetInviteCode(current.id))
            message = "Kode undangan diganti"
        }
    }
}
