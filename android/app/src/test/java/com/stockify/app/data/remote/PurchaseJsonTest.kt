package com.stockify.app.data.remote

import com.stockify.app.model.BalanceDetail
import com.stockify.app.model.Balances
import com.stockify.app.model.Purchase
import com.stockify.app.model.PurchasePage
import org.junit.Assert.assertEquals
import org.junit.Test

/** Jawaban asli server laptop (Citra di Kos Melati), supaya model aplikasi tidak menyimpang dari API. */
class PurchaseJsonTest {
    @Test
    fun `riwayat dan detail pembelian terbaca`() {
        val page = apiJson.decodeFromString<PurchasePage>(PAGE)
        assertEquals(2, page.monthSummary.count)
        val detail = apiJson.decodeFromString<Purchase>(DETAIL)
        assertEquals(21000L, detail.total)
        assertEquals(false, detail.canDelete)
    }

    @Test
    fun `saldo dan riwayat berdua terbaca`() {
        val balances = apiJson.decodeFromString<Balances>(BALANCES)
        assertEquals(13833L, balances.debt)
        val pair = apiJson.decodeFromString<BalanceDetail>(PAIR)
        assertEquals(pair.balance, pair.history.sumOf { it.amount })
    }

    private companion object {
        const val PAGE = """{"purchases": [{"id": "5a63d8be-34d2-4bfe-b46f-2cd9c79897dd", "purchasedAt": "2026-12-14T23:56:46.447Z", "total": 21000, "payer": {"userId": "74530b86-d6c9-4b6f-9732-014f1057dcb1", "name": "Budi", "avatarKey": "dog"}, "createdBy": {"userId": "74530b86-d6c9-4b6f-9732-014f1057dcb1", "name": "Budi", "avatarKey": "dog"}, "lines": [{"id": "df6157a1-363c-4e45-8069-335cdcab2a74", "price": 21000, "owner": null, "isMasked": false, "name": "Gas LPG", "itemId": null, "iconKey": null, "quantity": null, "unit": null}], "shares": [{"userId": "74530b86-d6c9-4b6f-9732-014f1057dcb1", "name": "Budi", "avatarKey": "dog", "amount": 10500}, {"userId": "0179ac17-6d6b-4fd2-a9f7-0652f63e5e6f", "name": "Citra", "avatarKey": "turtle", "amount": 10500}]}, {"id": "ede8ae6b-28d2-432b-9b01-d5b95e493ac6", "purchasedAt": "2026-12-14T23:45:57.408Z", "total": 10000, "payer": {"userId": "2b9ecc38-84ed-49de-8ed8-0a4ef2cf69a5", "name": "Ani", "avatarKey": "rabbit"}, "createdBy": {"userId": "2b9ecc38-84ed-49de-8ed8-0a4ef2cf69a5", "name": "Ani", "avatarKey": "rabbit"}, "lines": [{"id": "15d7150e-cf9e-4cd3-92fb-e335e0b6511d", "price": 5000, "owner": null, "isMasked": false, "name": "Sabun Cair", "itemId": "baf9713c-02a5-4184-814f-909bc1f6a8a1", "iconKey": "spray-can", "quantity": null, "unit": null}, {"id": "9428b985-3ba5-4c2a-8e9d-5160a063abf3", "price": 3000, "owner": null, "isMasked": false, "name": "Telur", "itemId": "7681c26b-886a-4faf-b94b-9d8051fd5c73", "iconKey": "egg", "quantity": 1, "unit": "butir"}, {"id": "9def8b70-9b88-4040-a950-914b9a8be4a3", "price": 2000, "owner": null, "isMasked": false, "name": "Lampu kamar mandi", "itemId": null, "iconKey": null, "quantity": null, "unit": null}], "shares": [{"userId": "2b9ecc38-84ed-49de-8ed8-0a4ef2cf69a5", "name": "Ani", "avatarKey": "rabbit", "amount": 3334}, {"userId": "74530b86-d6c9-4b6f-9732-014f1057dcb1", "name": "Budi", "avatarKey": "dog", "amount": 3333}, {"userId": "0179ac17-6d6b-4fd2-a9f7-0652f63e5e6f", "name": "Citra", "avatarKey": "turtle", "amount": 3333}]}], "hasMore": false, "monthSummary": {"total": 31000, "count": 2}}"""
        const val DETAIL = """{"id": "5a63d8be-34d2-4bfe-b46f-2cd9c79897dd", "purchasedAt": "2026-12-14T23:56:46.447Z", "total": 21000, "payer": {"userId": "74530b86-d6c9-4b6f-9732-014f1057dcb1", "name": "Budi", "avatarKey": "dog"}, "createdBy": {"userId": "74530b86-d6c9-4b6f-9732-014f1057dcb1", "name": "Budi", "avatarKey": "dog"}, "lines": [{"id": "df6157a1-363c-4e45-8069-335cdcab2a74", "price": 21000, "owner": null, "isMasked": false, "name": "Gas LPG", "itemId": null, "iconKey": null, "quantity": null, "unit": null}], "shares": [{"userId": "74530b86-d6c9-4b6f-9732-014f1057dcb1", "name": "Budi", "avatarKey": "dog", "amount": 10500}, {"userId": "0179ac17-6d6b-4fd2-a9f7-0652f63e5e6f", "name": "Citra", "avatarKey": "turtle", "amount": 10500}], "canDelete": false, "deleteBlockedReason": null}"""
        const val BALANCES = """{"receivable": 0, "debt": 13833, "people": [{"userId": "74530b86-d6c9-4b6f-9732-014f1057dcb1", "name": "Budi", "avatarKey": "dog", "isActive": true, "balance": -10500}, {"userId": "2b9ecc38-84ed-49de-8ed8-0a4ef2cf69a5", "name": "Ani", "avatarKey": "rabbit", "isActive": true, "balance": -3333}], "pending": []}"""
        const val PAIR = """{"person": {"userId": "2b9ecc38-84ed-49de-8ed8-0a4ef2cf69a5", "name": "Ani", "avatarKey": "rabbit", "isActive": true}, "balance": -3333, "history": [{"type": "purchase", "id": "ede8ae6b-28d2-432b-9b01-d5b95e493ac6", "date": "2026-12-14T23:45:57.408Z", "amount": -3333, "lines": [{"id": "15d7150e-cf9e-4cd3-92fb-e335e0b6511d", "price": 5000, "owner": null, "isMasked": false, "name": "Sabun Cair", "itemId": "baf9713c-02a5-4184-814f-909bc1f6a8a1", "iconKey": "spray-can", "quantity": null, "unit": null}, {"id": "9428b985-3ba5-4c2a-8e9d-5160a063abf3", "price": 3000, "owner": null, "isMasked": false, "name": "Telur", "itemId": "7681c26b-886a-4faf-b94b-9d8051fd5c73", "iconKey": "egg", "quantity": 1, "unit": "butir"}, {"id": "9def8b70-9b88-4040-a950-914b9a8be4a3", "price": 2000, "owner": null, "isMasked": false, "name": "Lampu kamar mandi", "itemId": null, "iconKey": null, "quantity": null, "unit": null}]}]}"""
    }
}
