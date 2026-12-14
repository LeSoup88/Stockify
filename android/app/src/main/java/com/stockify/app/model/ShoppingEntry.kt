package com.stockify.app.model

import kotlinx.serialization.Serializable

@Serializable
data class EntryItem(val id: String, val iconKey: String, val status: ItemStatus, val isPersonal: Boolean)

@Serializable
data class Claimer(val userId: String, val name: String, val avatarKey: String)

/** [item] null = entri bebas. */
@Serializable
data class ShoppingEntry(
    val id: String,
    val name: String,
    val item: EntryItem?,
    val claimedBy: Claimer?,
    val canDelete: Boolean,
)
