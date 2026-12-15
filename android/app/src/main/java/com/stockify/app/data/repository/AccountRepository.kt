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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

class AccountRepository(
    private val api: StockifyApi,
    private val sessionStore: SessionStore,
    private val closedHouseholds: Channel<String>,
) {
    private val _me = MutableStateFlow<Me?>(null)

    /** Hasil GET /me terakhir, dipakai bersama oleh beberapa layar. */
    val me = _me.asStateFlow()

    private val _removedFrom = MutableStateFlow<String?>(null)

    /** Nama household yang baru saja mengeluarkanku atau dihapus. Layar Mulai menjelaskannya. */
    val removedFrom = _removedFrom.asStateFlow()

    /** ID household yang aksesnya tertutup. Diteruskan ke [closeHousehold] oleh AppNavigation. */
    val closed = closedHouseholds.receiveAsFlow()

    val session = sessionStore.session

    suspend fun register(name: String, email: String, password: String) {
        val result = apiCall { api.register(RegisterRequest(name, email, password)) }
        sessionStore.save(result.token)
    }

    suspend fun login(email: String, password: String) {
        val result = apiCall { api.login(LoginRequest(email, password)) }
        sessionStore.save(result.token)
    }

    suspend fun refreshMe(): Me {
        val fresh = apiCall { api.me() }
        val before = _me.value?.takeIf { it.user.id == fresh.user.id }?.activeHousehold
        if (fresh.activeHousehold != null) _removedFrom.value = null
        else if (before != null) _removedFrom.value = before.name
        _me.value = fresh
        return fresh
    }

    /**
     * true = household aktifku yang tertutup (ID kosong = memang sudah tidak ada), jadi aplikasi
     * kembali ke awal. false = household lama yang saldonya sudah selesai.
     */
    fun closeHousehold(id: String): Boolean {
        val me = _me.value ?: return true
        val active = me.activeHousehold
        if (active != null && active.id == id) {
            _removedFrom.value = active.name
            leftHousehold()
            return true
        }
        _me.value = me.copy(outstandingHouseholds = me.outstandingHouseholds.filter { it.id != id })
        return id.isEmpty() && active == null
    }

    /** Setelah keluar atau menghapus household sendiri, jadi tidak dianggap dikeluarkan. */
    fun leftHousehold() {
        _me.value = _me.value?.copy(activeHousehold = null)
    }

    /** [old], atau ID household aktif. Belum punya household = error yang sama dengan dari server. */
    suspend fun householdId(old: String? = null): String {
        if (old != null) return old
        (me.value ?: refreshMe()).activeHousehold?.let { return it.id }
        closedHouseholds.trySend("")
        throw ApiException(HOUSEHOLD_NOT_FOUND, "Kamu sudah tidak punya household.")
    }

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
        _removedFrom.value = null
    }
}
