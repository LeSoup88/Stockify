package com.stockify.app.data.remote.dto

import kotlinx.serialization.Serializable

/** Tepat salah satu dari [itemId] dan [name]. */
@Serializable
data class PurchaseLineRequest(
    val price: Long,
    val itemId: String? = null,
    val name: String? = null,
    val entryId: String? = null,
    val quantity: Int? = null,
)

/** [id] dibuat aplikasi, jadi kiriman ulang tidak membuat struk kedua. */
@Serializable
data class PurchaseRequest(
    val id: String,
    val purchasedAt: String,
    val payerId: String,
    val participantIds: List<String>,
    val lines: List<PurchaseLineRequest>,
)

/** [id] dibuat aplikasi, seperti pembelian. */
@Serializable
data class CashSettlementRequest(val id: String, val fromUserId: String, val amount: Long)

@Serializable
data class RejectRequest(val reason: String)
