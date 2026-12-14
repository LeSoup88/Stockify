package com.stockify.app.model

import kotlinx.serialization.Serializable

@Serializable
data class Person(val userId: String, val name: String, val avatarKey: String)

/** [owner] null = barang bersama. Jika [isMasked], server tidak mengirim nama dan jumlahnya. */
@Serializable
data class PurchaseLine(
    val id: String,
    val name: String?,
    val iconKey: String?,
    val price: Long,
    val quantity: Int?,
    val unit: String?,
    val owner: Person?,
    val isMasked: Boolean,
)

@Serializable
data class Share(val userId: String, val name: String, val avatarKey: String, val amount: Long)

/** [purchasedAt] = ISO 8601 UTC. */
@Serializable
data class Purchase(
    val id: String,
    val purchasedAt: String,
    val total: Long,
    val payer: Person,
    val createdBy: Person,
    val lines: List<PurchaseLine>,
    val shares: List<Share>,
    /** Hanya di detail (C4). */
    val canDelete: Boolean = false,
    val deleteBlockedReason: String? = null,
)

@Serializable
data class MonthSummary(val total: Long, val count: Int)

/** Satu halaman riwayat (C3). */
@Serializable
data class PurchasePage(val purchases: List<Purchase>, val hasMore: Boolean, val monthSummary: MonthSummary)
