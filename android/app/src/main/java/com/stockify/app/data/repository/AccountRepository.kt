package com.stockify.app.data.repository

import com.stockify.app.data.local.SessionStore
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.remote.HOUSEHOLD_NOT_FOUND
import com.stockify.app.data.remote.StockifyApi
import com.stockify.app.data.remote.apiCall
import com.stockify.app.data.remote.dto.ChangePasswordRequest
import com.stockify.app.data.remote.dto.LoginRequest
import com.stockify.app.data.remote.dto.RegisterRequest
import com.stockify.app.data.remote.dto.UpdateMeRequest
import com.stockify.app.model.Me
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class AccountRepository(private val api: StockifyApi, private val sessionStore: SessionStore) {
    private val _me = MutableStateFlow<Me?>(null)

    /** Hasil GET /me terakhir, dipakai bersama oleh beberapa layar. */
    val me = _me.asStateFlow()

    val session = sessionStore.session

    suspend fun register(name: String, email: String, password: String) {
        val result = apiCall { api.register(RegisterRequest(name, email, password)) }
        sessionStore.save(result.token)
    }

    suspend fun login(email: String, password: String) {
        val result = apiCall { api.login(LoginRequest(email, password)) }
        sessionStore.save(result.token)
    }

    suspend fun refreshMe(): Me = apiCall { api.me() }.also { _me.value = it }

    /** ID household aktif. Belum punya household = error yang sama dengan dari server. */
    suspend fun householdId(): String = (me.value ?: refreshMe()).activeHousehold?.id
        ?: throw ApiException(HOUSEHOLD_NOT_FOUND, "Kamu belum punya household.")

    suspend fun rename(name: String) = update(UpdateMeRequest(name = name))

    suspend fun changeAvatar(avatarKey: String) = update(UpdateMeRequest(avatarKey = avatarKey))

    suspend fun avatars() = apiCall { api.catalog() }.avatars

    private suspend fun update(request: UpdateMeRequest) {
        val user = apiCall { api.updateMe(request) }.user
        _me.value = _me.value?.copy(user = user)
    }

    /** Token lama langsung batal, jadi token baru disimpan saat itu juga. */
    suspend fun changePassword(oldPassword: String, newPassword: String) {
        val result = apiCall { api.changePassword(ChangePasswordRequest(oldPassword, newPassword)) }
        sessionStore.save(result.token)
    }

    suspend fun logout() {
        sessionStore.logout()
        _me.value = null
    }
}
