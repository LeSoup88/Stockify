package com.stockify.app.ui.household

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeleteHouseholdTest {
    @Test
    fun `nama household harus diketik lengkap`() {
        assertTrue(matchesHousehold(" kos melati ", "Kos Melati"))
        for (typed in listOf("", "Kos", "Kos Melati 2")) assertFalse(matchesHousehold(typed, "Kos Melati"))
    }
}
