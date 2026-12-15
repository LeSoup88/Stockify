package com.stockify.app.data.repository

import com.stockify.app.data.remote.StockifyApi
import com.stockify.app.data.remote.apiCall
import com.stockify.app.data.remote.dto.CashSettlementRequest
import com.stockify.app.data.remote.dto.RejectRequest
import com.stockify.app.model.ProofFile
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** Saldo dan pelunasan. Pengajuan dan catat penerimaan aman dikirim ulang dengan ID yang sama. */
class BalanceRepository(private val api: StockifyApi) {
    suspend fun list(householdId: String) = apiCall { api.balances(householdId) }

    suspend fun get(householdId: String, userId: String) = apiCall { api.balance(householdId, userId) }

    suspend fun propose(householdId: String, id: String, toUserId: String, amount: Long, proof: ProofFile? = null) = apiCall {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("id", id)
            .addFormDataPart("toUserId", toUserId)
            .addFormDataPart("amount", amount.toString())
            // Nama file tetap: nama dari HP tidak ikut terkirim.
            .apply { proof?.let { addFormDataPart("proof", "bukti", it.bytes.toRequestBody(it.contentType.toMediaType())) } }
            .build()
        api.createSettlement(householdId, body)
    }

    suspend fun recordCash(householdId: String, id: String, fromUserId: String, amount: Long) =
        apiCall { api.recordCash(householdId, CashSettlementRequest(id, fromUserId, amount)) }

    suspend fun confirm(householdId: String, id: String) = apiCall { api.confirmSettlement(householdId, id) }

    suspend fun reject(householdId: String, id: String, reason: String) =
        apiCall { api.rejectSettlement(householdId, id, RejectRequest(reason)) }

    /** Alamat bertanda tangan yang kedaluwarsa 5 menit: minta yang baru setiap kali bukti dibuka. */
    suspend fun proofUrl(householdId: String, id: String) = apiCall { api.settlementProof(householdId, id).url }

    suspend fun cancel(householdId: String, id: String) = apiCall { api.cancelSettlement(householdId, id) }
}
