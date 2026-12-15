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

/** Jawaban GET …/balances. Pengajuan menunggu ditampilkan mulai tahap 4. */
@Serializable
data class Balances(val receivable: Long, val debt: Long, val people: List<PersonBalance>)

/**
 * Satu baris riwayat berdua. [amount] searah dengan saldo: positif = piutangku bertambah.
 * [type] "purchase" atau "settlement"; pelunasan baru ada di tahap 4.
 */
@Serializable
data class BalanceEntry(
    val type: String,
    val id: String,
    val date: String,
    val amount: Long,
    val lines: List<PurchaseLine> = emptyList(),
)

/** Jawaban GET …/balances/:userId. */
@Serializable
data class BalanceDetail(val person: Person, val balance: Long, val history: List<BalanceEntry>)
