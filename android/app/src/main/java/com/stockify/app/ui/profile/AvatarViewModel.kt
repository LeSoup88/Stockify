package com.stockify.app.ui.profile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.ui.FormViewModel
import kotlinx.coroutines.launch

class AvatarViewModel(private val account: AccountRepository) : FormViewModel() {
    var avatars by mutableStateOf<List<String>?>(null)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set
    var selected by mutableStateOf("")
    var done by mutableStateOf(false)
        private set

    init {
        load()
    }

    fun load() {
        loadError = null
        viewModelScope.launch {
            try {
                selected = (account.me.value ?: account.refreshMe()).user.avatarKey
                avatars = account.avatars()
            } catch (e: ApiException) {
                loadError = e.message
            }
        }
    }

    fun save() = submit {
        account.changeAvatar(selected)
        done = true
    }
}
