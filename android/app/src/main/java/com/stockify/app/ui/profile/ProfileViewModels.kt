package com.stockify.app.ui.profile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.ui.FormViewModel
import com.stockify.app.ui.nameError
import com.stockify.app.ui.newPasswordError
import com.stockify.app.ui.requiredError
import kotlinx.coroutines.launch

class ProfileViewModel(private val account: AccountRepository) : FormViewModel() {
    val me = account.me
    var loadError by mutableStateOf<String?>(null)
        private set

    /** Isian dialog ubah nama; null = dialog tertutup. */
    var newName by mutableStateOf<String?>(null)

    init {
        load()
    }

    fun load() {
        loadError = null
        viewModelScope.launch {
            try {
                account.refreshMe()
            } catch (e: ApiException) {
                loadError = e.message
            }
        }
    }

    fun saveName() {
        val name = newName ?: return
        submit("name" to nameError(name)) {
            account.rename(name.trim())
            newName = null
        }
    }

    fun logout() {
        viewModelScope.launch { account.logout() }
    }
}

class PasswordViewModel(private val account: AccountRepository) : FormViewModel() {
    var oldPassword by mutableStateOf("")
    var newPassword by mutableStateOf("")
    var done by mutableStateOf(false)
        private set

    fun save() = submit(
        "oldPassword" to requiredError(oldPassword),
        "newPassword" to newPasswordError(newPassword),
    ) {
        account.changePassword(oldPassword, newPassword)
        done = true
    }
}
