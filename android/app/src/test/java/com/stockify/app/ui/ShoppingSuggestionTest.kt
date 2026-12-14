package com.stockify.app.ui

import com.stockify.app.model.Item
import com.stockify.app.model.ItemStatus
import com.stockify.app.ui.components.matchingItems
import org.junit.Assert.assertEquals
import org.junit.Test

class ShoppingSuggestionTest {
    private fun item(name: String) = Item(
        id = name, name = name, categoryId = 3, categoryName = "Mandi", iconKey = "smile", isPersonal = false,
        status = ItemStatus.AMAN, quantity = null, unit = null, lowThreshold = null, createdBy = "ani",
        inShoppingList = false, canEdit = true,
    )

    @Test
    fun `saran hanya barang yang cocok dan belum ada di daftar`() {
        val items = listOf(item("Sabun"), item("Sabun Cuci"), item("Tisu"))
        val used = setOf("Sabun")
        assertEquals(listOf("Sabun Cuci"), matchingItems(items, used, " sabun ").map { it.name })
        assertEquals(emptyList<Item>(), matchingItems(items, used, " "))
    }
}
