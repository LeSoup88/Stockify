package com.stockify.app.model

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Isi form B3 yang sudah lolos pemeriksaan. Jumlah, satuan, dan batas null = tidak dilacak. */
data class ItemForm(
    val name: String,
    val categoryId: Int,
    val iconKey: String,
    val isPersonal: Boolean,
    val quantity: Int? = null,
    val unit: String? = null,
    val lowThreshold: Int? = null,
) {
    constructor(item: Item) : this(
        item.name, item.categoryId, item.iconKey, item.isPersonal, item.quantity, item.unit, item.lowThreshold,
    )

    private fun fields() = mapOf(
        "name" to JsonPrimitive(name),
        "categoryId" to JsonPrimitive(categoryId),
        "iconKey" to JsonPrimitive(iconKey),
        "isPersonal" to JsonPrimitive(isPersonal),
        "quantity" to JsonPrimitive(quantity),
        "unit" to JsonPrimitive(unit),
        "lowThreshold" to JsonPrimitive(lowThreshold),
    )

    /** Barang baru yang tidak dilacak mulai dengan status Aman, seperti template. */
    fun toCreateBody() = JsonObject(
        if (quantity == null) fields() + ("status" to JsonPrimitive("aman")) else fields(),
    )

    /**
     * Hanya yang berubah dari [old]. Kalau semuanya dikirim, mengganti nama bisa mengembalikan
     * jumlah lama yang baru saja dikurangi orang lain.
     */
    fun toUpdateBody(old: ItemForm): JsonObject {
        val before = old.fields()
        return JsonObject(fields().filter { (key, value) -> value != before[key] })
    }
}
