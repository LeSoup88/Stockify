package com.stockify.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PurchaseFormTest {
    private fun item(isPersonal: Boolean = false, quantity: Int? = null) = Item(
        id = "id", name = "Barang", categoryId = 3, categoryName = "Mandi", iconKey = "smile", isPersonal = isPersonal,
        status = ItemStatus.AMAN, quantity = quantity, unit = quantity?.let { "buah" }, lowThreshold = quantity,
        createdBy = "ani", inShoppingList = false, canEdit = true,
    )

    private fun shared(price: String) = FormLine(0, "Galon", price = price)
    private val sampo = FormLine(1, "Sampo", item(isPersonal = true), price = "25000")

    private fun split(lines: List<FormLine>, payer: String, vararg participants: String) =
        splitBill(lines, payer, participants.toList(), me = "ani")

    private fun errors(lines: List<FormLine>, participants: List<String> = listOf("ani")) =
        purchaseChecks(lines, participants).filter { it.second != null }.map { it.first }

    /** Angka yang sama dengan tes server (TEST_SCENARIOS S1–S7). */
    @Test
    fun `pratinjau bagian sama dengan hitungan server`() {
        assertEquals(
            mapOf("ani" to 3333L, "budi" to 3334L, "citra" to 3333L),
            split(listOf(shared("10000")), "budi", "ani", "budi", "citra"),
        )
        assertEquals(mapOf("ani" to 5000L, "citra" to 5000L), split(listOf(shared("10000")), "budi", "ani", "citra"))
        assertEquals(
            mapOf("ani" to 5000L, "citra" to 5000L, "budi" to 1L),
            split(listOf(shared("10001")), "budi", "ani", "citra"),
        )
        assertEquals(
            mapOf("ani" to 3334L, "budi" to 3333L, "citra" to 3333L),
            split(listOf(shared("5000"), shared("5000")), "ani", "ani", "budi", "citra"),
        )
        assertEquals(
            mapOf("ani" to 35_000L, "budi" to 10_000L),
            split(listOf(shared("20000"), sampo), "budi", "ani", "budi"),
        )
        assertEquals(mapOf("ani" to 25_000L), split(listOf(sampo), "ani", "ani", "budi"))
        assertEquals(mapOf("ani" to 1L, "budi" to 0L), split(listOf(shared("1")), "ani", "ani", "budi"))
        assertEquals(emptyMap<String, Long>(), split(listOf(shared("1")), "ani"))
    }

    @Test
    fun `isian diperiksa per baris`() {
        assertEquals(listOf("lines"), errors(emptyList()))
        assertEquals(emptyList<String>(), errors(listOf(shared("0"))))
        assertEquals(listOf("lines.1.price"), errors(listOf(shared("1"), shared(""))))
        assertEquals(listOf("lines.0.price"), errors(listOf(shared("100000001"))))
        assertEquals(listOf("lines"), errors(List(11) { shared("100000000") }))
        val tracked = FormLine(0, "Telur", item(quantity = 3), price = "1")
        assertEquals(listOf("lines.0.quantity"), errors(listOf(tracked)))
        assertEquals(listOf("lines.0.quantity"), errors(listOf(tracked.copy(quantity = "0"))))
        assertEquals(emptyList<String>(), errors(listOf(tracked.copy(quantity = "9999"))))
    }

    @Test
    fun `peserta hanya wajib jika ada barang bersama`() {
        assertEquals(listOf("participantIds"), errors(listOf(shared("1")), emptyList()))
        assertEquals(emptyList<String>(), errors(listOf(sampo), emptyList()))
    }
}
