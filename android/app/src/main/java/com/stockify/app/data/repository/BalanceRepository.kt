package com.stockify.app.data.repository

import com.stockify.app.data.remote.StockifyApi
import com.stockify.app.data.remote.apiCall
import com.stockify.app.data.remote.dto.CashSettlementRequest
import com.stockify.app.data.remote.dto.RejectRequest
import okhttp3.MultipartBody

/** Saldo dan pelunasan. Pengajuan dan catat penerimaan aman dikirim ulang dengan ID yang sama. */
class BalanceRepository(private val api: StockifyApi) {
    suspend fun list(householdId: String) = apiCall { api.balances(householdId) }

    suspend fun get(householdId: String, userId: String) = apiCall { api.balance(householdId, userId) }

    suspend fun propose(householdId: String, id: String, toUserId: String, amount: Long) = apiCall {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("id", id)
            .addFormDataPart("toUserId", toUserId)
            .addFormDataPart("amount", amount.toString())
            .build()
        api.createSettlement(householdId, body)
    }

    suspend fun recordCash(householdId: String, id: String, fromUserId: String, amount: Long) =
        apiCall { api.recordCash(householdId, CashSettlementRequest(id, fromUserId, amount)) }

    suspend fun confirm(householdId: String, id: String) = apiCall { api.confirmSettlement(householdId, id) }

    suspend fun reject(householdId: String, id: String, reason: String) =
        apiCall { api.rejectSettlement(householdId, id, RejectRequest(reason)) }

    suspend fun cancel(householdId: String, id: String) = apiCall { api.cancelSettlement(householdId, id) }
}
