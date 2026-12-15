package com.stockify.app.data.repository

import com.stockify.app.data.remote.OpenFoodFactsApi
import kotlinx.coroutines.CancellationException

const val MAX_PRODUCT_NAME = 60

/** Nama dari jawaban Open Food Facts: dirapikan dan dipotong, atau null jika kosong. */
fun cleanProductName(raw: String?): String? {
    val name = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (name.length <= MAX_PRODUCT_NAME) return name
    // Jangan memotong di tengah pasangan surrogate (emoji).
    val cut = if (name[MAX_PRODUCT_NAME - 1].isHighSurrogate()) MAX_PRODUCT_NAME - 1 else MAX_PRODUCT_NAME
    return name.take(cut).trimEnd()
}

class OpenFoodFactsRepository(private val api: OpenFoodFactsApi) {
    /** Nama produk, atau null untuk semua keadaan gagal (tidak ada, kosong, timeout, tanpa internet, error). */
    suspend fun nameOf(barcode: String): String? {
        // Hanya angka: barcode barang kemasan. QR atau teks lain tidak perlu dikirim ke luar.
        if (barcode.isEmpty() || !barcode.all { it in '0'..'9' }) return null
        return try {
            cleanProductName(api.product(barcode).product?.name)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
}
