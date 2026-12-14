package com.stockify.app.model

import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ItemStatus(val label: String) {
    @SerialName("aman") AMAN("Aman"),
    @SerialName("hampir_habis") HAMPIR_HABIS("Hampir Habis"),
    @SerialName("habis") HABIS("Habis"),
}

/** [quantity], [unit], dan [lowThreshold] semuanya null jika jumlahnya tidak dilacak. */
@Serializable
data class Item(
    val id: String,
    val name: String,
    val categoryId: Int,
    val categoryName: String,
    val iconKey: String,
    val isPersonal: Boolean,
    val status: ItemStatus,
    val quantity: Int?,
    val unit: String?,
    val lowThreshold: Int?,
    val createdBy: String,
    val inShoppingList: Boolean,
    val canEdit: Boolean,
)

fun kindLabel(isPersonal: Boolean) = if (isPersonal) "Pribadi" else "Bersama"

/** Angka kartu ringkasan B1. */
data class StockSummary(val total: Int, val toBuy: Int) {
    val safePercent get() = if (total == 0) 0 else ((total - toBuy) * 100f / total).roundToInt()
}

fun List<Item>.summary() = StockSummary(size, count { it.status != ItemStatus.AMAN })

/** Urutan yang sama dengan server: Habis, Hampir Habis, Aman, lalu abjad. */
fun List<Item>.sortedForStock() =
    sortedWith(compareByDescending<Item> { it.status }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
