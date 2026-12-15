package com.stockify.app.model

import kotlinx.serialization.Serializable

/** [balance] positif = orang itu berutang kepadaku. [isActive] false = mantan anggota. */
@Serializable
data class PersonBalance(
    val userId: String,
    val name: String,
    val avatarKey: String,
    val isActive: Boolean,
    val balance: Long,
)

/** Pengajuan pelunasan yang belum ditanggapi. */
@Serializable
data class PendingSettlement(
    val id: String,
    val fromUserId: String,
    val toUserId: String,
    val amount: Long,
    val createdAt: String,
    val hasProof: Boolean = false,
)

/** Jawaban GET …/balances. [pending]: pengajuan dari atau kepadaku. */
@Serializable
data class Balances(
    val receivable: Long,
    val debt: Long,
    val people: List<PersonBalance>,
    val pending: List<PendingSettlement> = emptyList(),
)

/** Jawaban aksi pelunasan. [status] "pending", "confirmed", atau "rejected". */
@Serializable
data class Settlement(val id: String, val fromUserId: String, val toUserId: String, val amount: Long, val status: String, val hasProof: Boolean = false)

/** Jawaban GET …/settlements/:id/proof: alamat gambar yang berlaku 5 menit. */
@Serializable
data class ProofUrl(val url: String)

/**
 * Satu baris riwayat berdua. [amount] searah dengan saldo: positif = piutangku bertambah.
 * [type] "purchase" atau "settlement". Pelunasan dengan [amount] positif berarti aku yang membayar.
 */
@Serializable
data class BalanceEntry(
    val type: String,
    val id: String,
    val date: String,
    val amount: Long,
    val lines: List<PurchaseLine> = emptyList(),
    val status: String? = null,
    val rejectReason: String? = null,
    val hasProof: Boolean = false,
) {
    val isSettlement get() = type == "settlement"
    val isPending get() = status == "pending"
    val fromMe get() = amount > 0
}

/** Jawaban GET …/balances/:userId. */
@Serializable
data class BalanceDetail(val person: Person, val balance: Long, val history: List<BalanceEntry>) {
    /** Pengajuan menunggu dariku ([fromMe]) atau dari orang itu. Paling banyak satu per arah (B12). */
    fun pending(fromMe: Boolean) = history.find { it.isSettlement && it.isPending && it.fromMe == fromMe }
}
