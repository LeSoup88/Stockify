package com.stockify.app.ui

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
}
