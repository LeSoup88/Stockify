package com.stockify.app.ui.components

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

class FieldsTest {
    private fun format(digits: String) = ThousandsTransformation.filter(AnnotatedString(digits))

    @Test
    fun `titik ribuan ditampilkan`() {
        val expected = mapOf(
            "" to "", "0" to "0", "500" to "500", "1000" to "1.000",
            "15000" to "15.000", "100000" to "100.000", "1000000000" to "1.000.000.000",
        )
        expected.forEach { (digits, shown) -> assertEquals(shown, format(digits).text.text) }
    }

    @Test
    fun `posisi kursor selalu sesuai dengan digitnya`() {
        for (length in 0..10) {
            val result = format("1234567890".take(length))
            for (offset in 0..length) {
                val shown = result.offsetMapping.originalToTransformed(offset)
                assertEquals("$length digit, kursor $offset", offset, result.offsetMapping.transformedToOriginal(shown))
            }
            assertEquals(0, result.offsetMapping.originalToTransformed(0))
            assertEquals(result.text.length, result.offsetMapping.originalToTransformed(length))
        }
    }

    @Test
    fun `hanya angka yang diterima`() {
        assertEquals("15000", digitsOnly("Rp15.000"))
        assertEquals("5", digitsOnly("05"))
        assertEquals("0", digitsOnly("00"))
        assertEquals("", digitsOnly("abc"))
        assertEquals("1234567890", digitsOnly("12345678901"))
    }
}
