package com.stockify.app.data.remote.dto

import com.stockify.app.model.ItemStatus
import kotlinx.serialization.Serializable

@Serializable
data class StatusRequest(val status: ItemStatus)

@Serializable
data class QuantityRequest(val quantity: Int)

/** Tepat salah satu: barang, atau nama entri bebas. */
@Serializable
data class CreateEntryRequest(val itemId: String? = null, val name: String? = null)
