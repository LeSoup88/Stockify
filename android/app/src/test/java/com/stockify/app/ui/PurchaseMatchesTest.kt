package com.stockify.app.ui

import com.stockify.app.data.remote.dto.PurchaseLineRequest
import com.stockify.app.data.remote.dto.PurchaseRequest
import com.stockify.app.model.Person
import com.stockify.app.model.Purchase
import com.stockify.app.model.PurchaseLine
import com.stockify.app.model.Share
import com.stockify.app.ui.purchase.matches
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PurchaseMatchesTest {
    private val budi = Person("budi", "Budi", "cat")
    private val saved = Purchase(
        id = "1", purchasedAt = "2026-12-15T00:00:00Z", total = 10_000, payer = budi, createdBy = budi,
        lines = listOf(PurchaseLine("1", "Galon", null, 10_000, null, null, null, false)),
        shares = listOf(Share("ani", "Ani", "dog", 5000), Share("budi", "Budi", "cat", 5000)),
    )
    private val request = PurchaseRequest(
        "1", "2026-12-15T00:00:01Z", "budi", listOf("ani", "budi"), listOf(PurchaseLineRequest(10_000, name = "Galon")),
    )

    @Test
    fun `isian yang diubah setelah kiriman pertama ketahuan`() {
        assertTrue(saved.matches(request))
        assertFalse(saved.matches(request.copy(payerId = "ani")))
        assertFalse(saved.matches(request.copy(participantIds = listOf("ani", "citra"))))
        assertFalse(saved.matches(request.copy(lines = listOf(PurchaseLineRequest(9_000, name = "Galon")))))
    }
}
