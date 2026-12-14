package com.stockify.app.model

import com.stockify.app.data.remote.apiJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ItemTest {
    private fun item(name: String, status: ItemStatus) = Item(
        id = name, name = name, categoryId = 4, categoryName = "Dapur", iconKey = "egg", isPersonal = false,
        status = status, quantity = null, unit = null, lowThreshold = null, createdBy = "ani",
        inShoppingList = false, canEdit = true,
    )

    @Test
    fun `jawaban server terbaca, termasuk barang yang tidak dilacak`() {
        val parsed = apiJson.decodeFromString<Item>(
            """{"id":"1","name":"Sabun","categoryId":3,"categoryName":"Mandi","iconKey":"smile","isPersonal":true,
               "status":"hampir_habis","quantity":null,"unit":null,"lowThreshold":null,"createdBy":"2",
               "inShoppingList":true,"canEdit":false,"fieldBaru":1}""",
        )
        assertEquals(ItemStatus.HAMPIR_HABIS, parsed.status)
        assertNull(parsed.quantity)
    }

    @Test
    fun `urutan Habis, Hampir Habis, Aman, lalu abjad`() {
        val sorted = listOf(
            item("Tisu", ItemStatus.AMAN), item("beras", ItemStatus.AMAN), item("Galon", ItemStatus.HAMPIR_HABIS),
            item("Sabun", ItemStatus.HABIS), item("Kopi", ItemStatus.AMAN),
        ).sortedForStock()
        assertEquals(listOf("Sabun", "Galon", "beras", "Kopi", "Tisu"), sorted.map { it.name })
    }

    @Test
    fun `ringkasan menghitung yang perlu dibeli dan persentase aman`() {
        val summary = listOf(
            item("A", ItemStatus.AMAN), item("B", ItemStatus.AMAN), item("C", ItemStatus.HABIS),
        ).summary()
        assertEquals(StockSummary(total = 3, toBuy = 1), summary)
        assertEquals(67, summary.safePercent)
        assertEquals(0, emptyList<Item>().summary().safePercent)
    }
}
