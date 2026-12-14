package com.stockify.app.model

import kotlinx.serialization.Serializable

@Serializable
data class EntryItem(val id: String, val iconKey: String, val status: ItemStatus, val isPersonal: Boolean)

/** [item] null = entri bebas. */
@Serializable
data class ShoppingEntry(
    val id: String,
    val name: String,
    val item: EntryItem?,
    val claimedBy: Person?,
    val canDelete: Boolean,
)
