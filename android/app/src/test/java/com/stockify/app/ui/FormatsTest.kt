package com.stockify.app.ui

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatsTest {
    @Test
    fun `uang dan tanggal mengikuti DESIGN`() {
        assertEquals("Rp0", rupiah(0))
        assertEquals("Rp15.000", rupiah(15_000))
        assertEquals("Rp1.000.000.000", rupiah(1_000_000_000))
        assertEquals("26 Nov 2026", fullDate(LocalDate.of(2026, 11, 26)))
    }
}
