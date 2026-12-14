package com.stockify.app.ui

import com.stockify.app.model.EntryItem
import com.stockify.app.model.Item
import com.stockify.app.model.ItemStatus
import com.stockify.app.model.ShoppingEntry
import com.stockify.app.ui.shopping.matchingItems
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
        val entries = listOf(
            ShoppingEntry("1", "Sabun", EntryItem("Sabun", "smile", ItemStatus.HABIS, false), null, true),
            ShoppingEntry("2", "Sabun Cuci", null, null, true), // entri bebas, bukan barangnya
        )
        assertEquals(listOf("Sabun Cuci"), matchingItems(items, entries, " sabun ").map { it.name })
        assertEquals(emptyList<Item>(), matchingItems(items, entries, " "))
    }
}
