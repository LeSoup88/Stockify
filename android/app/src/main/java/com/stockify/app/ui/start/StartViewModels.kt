package com.stockify.app.ui.start

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.repository.HouseholdRepository
import com.stockify.app.ui.FormViewModel
import com.stockify.app.ui.cleanInviteCode
import com.stockify.app.ui.householdNameError
import com.stockify.app.ui.inviteCodeError

/** [done] berarti pengguna sekarang punya household, layar pindah. */
abstract class EnterHouseholdViewModel : FormViewModel() {
    var done by mutableStateOf(false)
        protected set

    /**
     * ALREADY_IN_HOUSEHOLD juga berarti sudah masuk: bisa terjadi jika jawaban percobaan
     * sebelumnya hilang di jalan, atau akun yang sama dipakai di HP lain.
     */
    protected suspend fun enter(request: suspend () -> Unit) {
        try {
            request()
        } catch (e: ApiException) {
            if (e.code != "ALREADY_IN_HOUSEHOLD") throw e
        }
        done = true
    }
}

class CreateHouseholdViewModel(private val repository: HouseholdRepository) : EnterHouseholdViewModel() {
    var name by mutableStateOf("")

    fun create() = submit("name" to householdNameError(name)) {
        enter { repository.create(name.trim()) }
    }
}

class JoinHouseholdViewModel(private val repository: HouseholdRepository) : EnterHouseholdViewModel() {
    var code by mutableStateOf("")
        private set

    fun type(input: String) {
        code = cleanInviteCode(input)
    }

    fun join() = submit("inviteCode" to inviteCodeError(code)) {
        enter { repository.join(code) }
    }
}
