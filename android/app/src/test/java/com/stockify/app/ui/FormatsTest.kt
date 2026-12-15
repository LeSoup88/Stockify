package com.stockify.app.ui

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatsTest {
    @Test
    fun `uang dan tanggal mengikuti DESIGN`() {
        assertEquals("Rp0", rupiah(0))
        assertEquals("Rp15.000", rupiah(15_000))
        assertEquals("Rp1.000.000.000", rupiah(1_000_000_000))
        assertEquals("26 Nov 2026", fullDate(LocalDate.of(2026, 11, 26)))
        assertEquals("Desember 2026", monthLabel(LocalDate.of(2026, 12, 15)))
        assertEquals("26 Nov 2026, 14.20", dateTime("2026-11-26T07:20:00Z", ZoneId.of("Asia/Jakarta")))
    }

    @Test
    fun `tanggal riwayat memakai zona waktu HP`() {
        val today = LocalDate.of(2026, 12, 15)
        // 23.30 UTC = 06.30 WIB keesokan harinya.
        assertEquals(today, localDate("2026-12-14T23:30:00Z", ZoneId.of("Asia/Jakarta")))
        assertEquals("Hari ini · 15 Des", dayLabel(today, today))
        assertEquals("24 Nov", dayLabel(LocalDate.of(2026, 11, 24), today))
        assertEquals("24 Nov 2025", dayLabel(LocalDate.of(2025, 11, 24), today))
    }
}
