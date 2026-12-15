package com.stockify.app.ui

import com.stockify.app.data.remote.OpenFoodFactsApi
import com.stockify.app.data.remote.Product
import com.stockify.app.data.remote.ProductResponse
import com.stockify.app.data.repository.OpenFoodFactsRepository
import com.stockify.app.ui.stock.BarcodeNameFill
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BarcodeNameFillTest {
    private val answers = mutableMapOf<String, CompletableDeferred<ProductResponse>>()
    private val api = object : OpenFoodFactsApi {
        override suspend fun product(barcode: String) = answers.getValue(barcode).await()
    }
    private val scope = TestScope(StandardTestDispatcher())
    private val found = mutableListOf<String>()
    private var missing = 0
    private val fill = BarcodeNameFill(scope, OpenFoodFactsRepository(api), { found += it }, { missing++ })

    private fun ask(barcode: String) = CompletableDeferred<ProductResponse>().also {
        answers[barcode] = it
        fill.scan(barcode)
        scope.runCurrent()
    }

    private fun name(value: String) = ProductResponse(Product(value))

    @Test
    fun `nama ditemukan mengisi form`() {
        val a = ask("1")
        assertTrue(fill.searching)
        a.complete(name("Sabun"))
        scope.runCurrent()
        assertEquals(listOf("Sabun"), found)
        assertFalse(fill.searching)
    }

    @Test
    fun `gagal memberi tahu tanpa mengisi`() {
        ask("1").completeExceptionally(java.io.IOException())
        scope.runCurrent()
        assertEquals(1, missing)
        assertTrue(found.isEmpty())
        assertFalse(fill.searching)
    }

    @Test
    fun `pengguna mengetik saat mencari, jawaban lama dibuang tanpa pesan`() {
        val a = ask("1")
        fill.cancel()
        a.complete(name("Sabun"))
        scope.runCurrent()
        assertTrue(found.isEmpty())
        assertEquals(0, missing)
        assertFalse(fill.searching)
    }

    @Test
    fun `scan kedua menggantikan yang pertama walau jawaban pertama datang belakangan`() {
        val a = ask("1")
        val b = ask("2")
        b.complete(name("Mi"))
        scope.runCurrent()
        a.complete(name("Sabun"))
        scope.runCurrent()
        assertEquals(listOf("Mi"), found)
        assertFalse(fill.searching)
    }
}
