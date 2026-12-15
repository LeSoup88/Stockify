package com.stockify.app.ui.household

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.HouseholdRepository
import com.stockify.app.model.Household
import com.stockify.app.model.Member
import com.stockify.app.model.OWNER
import com.stockify.app.ui.FormViewModel
import com.stockify.app.ui.householdNameError
import kotlinx.coroutines.launch

/** Aksi E2 yang menunggu konfirmasi. */
sealed interface ManageAction {
    data class Transfer(val member: Member) : ManageAction
    data class Remove(val member: Member) : ManageAction
    data object Delete : ManageAction
}

class ManageHouseholdViewModel(
    private val account: AccountRepository,
    private val households: HouseholdRepository,
) : FormViewModel() {
    var household by mutableStateOf<Household?>(null)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set
    var name by mutableStateOf("")
    var confirming by mutableStateOf<ManageAction?>(null)

    /** Sudah bukan owner, jadi kembali ke E1. */
    var demoted by mutableStateOf(false)
        private set
    var deleted by mutableStateOf(false)
        private set

    /** Hasil aksi untuk snackbar. */
    var message by mutableStateOf<String?>(null)

    val others get() = household?.members.orEmpty().filter { it.role != OWNER }

    init {
        load()
    }

    fun load() {
        loadError = null
        viewModelScope.launch {
            try {
                fetch()
            } catch (e: ApiException) {
                loadError = e.message
            }
        }
    }

    private suspend fun fetch() {
        val me = account.refreshMe()
        val fresh = households.get(account.householdId())
        // Nama yang sedang diketik tidak ditimpa.
        if (household == null) name = fresh.name
        household = fresh
        demoted = fresh.roleOf(me.user.id) != OWNER
    }

    /** Ditolak server berarti datanya sudah diubah orang lain, jadi dimuat ulang. */
    private fun act(vararg checks: Pair<String, String?>, request: suspend (Household) -> Unit) {
        val current = household ?: return
        submit(*checks) {
            try {
                request(current)
            } catch (e: ApiException) {
                if (e.code != ApiException.NETWORK_ERROR && e.code != ApiException.UNKNOWN_ERROR) load()
                throw e
            }
        }
    }

    fun rename() = act("name" to householdNameError(name)) {
        household = households.rename(it.id, name.trim())
        message = "Nama household disimpan"
    }

    fun resetCode() = act {
        household = it.copy(inviteCode = households.resetInviteCode(it.id))
        message = "Kode undangan diganti"
    }

    fun confirm(action: ManageAction) {
        confirming = null
        act {
            when (action) {
                is ManageAction.Transfer -> {
                    households.transferOwner(it.id, action.member.userId)
                    message = "${action.member.name} sekarang menjadi owner"
                    demoted = true
                }
                is ManageAction.Remove -> {
                    households.removeMember(it.id, action.member.userId)
                    household = it.copy(members = it.members - action.member)
                    message = "${action.member.name} dikeluarkan"
                    load() // Kode undangannya ikut berganti.
                }
                ManageAction.Delete -> {
                    households.delete(it.id)
                    account.leftHousehold()
                    message = "${it.name} dihapus"
                    deleted = true
                }
            }
        }
    }
}
