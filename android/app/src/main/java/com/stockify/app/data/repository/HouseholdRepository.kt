package com.stockify.app.data.repository

import com.stockify.app.data.remote.StockifyApi
import com.stockify.app.data.remote.apiCall
import com.stockify.app.data.remote.dto.HouseholdNameRequest
import com.stockify.app.data.remote.dto.JoinRequest
import com.stockify.app.data.remote.dto.TransferOwnerRequest

class HouseholdRepository(private val api: StockifyApi) {
    suspend fun get(id: String) = apiCall { api.household(id) }

    suspend fun rename(id: String, name: String) =
        apiCall { api.renameHousehold(id, HouseholdNameRequest(name)) }

    suspend fun resetInviteCode(id: String) = apiCall { api.resetInviteCode(id) }.inviteCode

    /** Anggota terakhir yang keluar = household dihapus permanen (B10). */
    suspend fun leave(id: String) = apiCall { api.leaveHousehold(id) }

    suspend fun delete(id: String) = apiCall { api.deleteHousehold(id) }

    suspend fun transferOwner(id: String, userId: String) =
        apiCall { api.transferOwner(id, TransferOwnerRequest(userId)) }

    suspend fun removeMember(id: String, userId: String) = apiCall { api.removeMember(id, userId) }

    suspend fun create(name: String) = apiCall { api.createHousehold(HouseholdNameRequest(name)) }

    suspend fun join(inviteCode: String) = apiCall { api.joinHousehold(JoinRequest(inviteCode)) }
}
