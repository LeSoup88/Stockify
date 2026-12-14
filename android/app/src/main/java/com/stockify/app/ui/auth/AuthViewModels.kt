package com.stockify.app.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.ui.FormViewModel
import com.stockify.app.ui.emailError
import com.stockify.app.ui.nameError
import com.stockify.app.ui.newPasswordError
import com.stockify.app.ui.requiredError

// Setelah berhasil, navigasi berpindah sendiri karena sesinya berubah (lihat AppNavigation).

class LoginViewModel(private val repository: AccountRepository) : FormViewModel() {
    var email by mutableStateOf("")
    var password by mutableStateOf("")

    fun login() = submit("email" to emailError(email), "password" to requiredError(password)) {
        repository.login(email.trim(), password)
    }
}

class RegisterViewModel(private val repository: AccountRepository) : FormViewModel() {
    var name by mutableStateOf("")
    var email by mutableStateOf("")
    var password by mutableStateOf("")

    fun register() = submit(
        "name" to nameError(name),
        "email" to emailError(email),
        "password" to newPasswordError(password),
    ) { repository.register(name.trim(), email.trim(), password) }
}
