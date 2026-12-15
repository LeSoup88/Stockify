package com.stockify.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidatorsTest {
    @Test
    fun `batas nama, email, dan password sama dengan backend`() {
        assertNull(nameError(" Andi "))
        assertNotNull(nameError("   "))
        assertNotNull(nameError("x".repeat(51)))
        assertNull(emailError(" andi@example.com "))
        assertNotNull(emailError("andi@example"))
        assertNull(newPasswordError("12345678"))
        assertNotNull(newPasswordError("1234567"))
        assertNotNull(newPasswordError("é".repeat(37)))
    }

    @Test
    fun `kode undangan dibersihkan saat diketik atau ditempel`() {
        assertEquals("K7MX2P", cleanInviteCode(" k7mx-2p "))
        assertEquals("ABC", cleanInviteCode("a0bO1cI"))
        assertEquals("ABCDEF", cleanInviteCode("abcdefgh"))
        assertNotNull(inviteCodeError("ABC"))
        assertNull(inviteCodeError("ABCDEF"))
    }

    @Test
    fun `batas nama barang dan jumlah stok sama dengan backend`() {
        assertNull(itemNameError("x".repeat(60)))
        assertNotNull(itemNameError("x".repeat(61)))
        assertNotNull(itemNameError(" "))
        assertNull(stockNumberError("0"))
        assertNull(stockNumberError("9999"))
        assertNotNull(stockNumberError("10000"))
        assertNotNull(stockNumberError(""))
    }

    @Test
    fun `nominal pelunasan Rp1 sampai sisa utang, alasan tolak 1-200 karakter`() {
        assertNotNull(settlementAmountError("", 10_000))
        assertNotNull(settlementAmountError("0", 10_000))
        assertNull(settlementAmountError("1", 10_000))
        assertNull(settlementAmountError("10000", 10_000))
        assertEquals("Maksimal Rp10.000, sebesar sisa utang.", settlementAmountError("10001", 10_000))
        assertNotNull(rejectReasonError("   "))
        assertNull(rejectReasonError(" Transfer belum masuk "))
        assertNotNull(rejectReasonError("x".repeat(201)))
    }
}
