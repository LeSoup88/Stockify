package com.stockify.app.data.remote

import com.stockify.app.model.BalanceDetail
import com.stockify.app.model.Balances
import com.stockify.app.model.Settlement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Jawaban asli server laptop (Budi menerima dari Citra), supaya model pelunasan tidak menyimpang dari API. */
class SettlementJsonTest {
    @Test
    fun `pengajuan menunggu dan riwayat pelunasan terbaca`() {
        val settlement = apiJson.decodeFromString<Settlement>(SETTLEMENT)
        assertEquals("pending", settlement.status)
        val balances = apiJson.decodeFromString<Balances>(BALANCES)
        assertEquals(listOf(2000L), balances.pending.map { it.amount })

        val pair = apiJson.decodeFromString<BalanceDetail>(PAIR)
        // Hanya pembelian dan pelunasan yang dikonfirmasi yang dihitung.
        assertEquals(pair.balance, pair.history.filter { !it.isSettlement || it.status == "confirmed" }.sumOf { it.amount })
        assertEquals(settlement.id, pair.pending(fromMe = false)?.id)
        assertNull(pair.pending(fromMe = true))
    }

    @Test
    fun `penanda hasProof terbaca, dan jawaban lama tanpa penanda dianggap tanpa bukti`() {
        val withProof = SETTLEMENT.replace(""""rejectReason":null""", """"rejectReason":null,"hasProof":true""")
        assertEquals(true, apiJson.decodeFromString<Settlement>(withProof).hasProof)
        assertEquals(false, apiJson.decodeFromString<Settlement>(SETTLEMENT).hasProof)
        val pair = apiJson.decodeFromString<BalanceDetail>(PAIR.replaceFirst(""""rejectReason":null""", """"rejectReason":null,"hasProof":true"""))
        assertEquals(listOf(true, false, false), pair.history.map { it.hasProof })
    }

    private companion object {
        const val SETTLEMENT = """{"id":"f95ad760-8e39-4d3a-be97-004e4fa5f62d","fromUserId":"33f66e16-36ee-471d-b328-6bbd65dd477e","toUserId":"2cc666cd-c3a8-47d3-814c-e898aef95808","amount":2000,"status":"pending","createdAt":"2026-12-15T01:06:34.883Z","respondedAt":null,"rejectReason":null}"""
        const val BALANCES = """{"receivable":6000,"debt":0,"people":[{"userId":"33f66e16-36ee-471d-b328-6bbd65dd477e","name":"Citra","avatarKey":"bird","isActive":true,"balance":6000},{"userId":"780977ac-ab3a-439c-a8fa-f468b87e5ac7","name":"Ani","avatarKey":"rabbit","isActive":true,"balance":0}],"pending":[{"id":"f95ad760-8e39-4d3a-be97-004e4fa5f62d","fromUserId":"33f66e16-36ee-471d-b328-6bbd65dd477e","toUserId":"2cc666cd-c3a8-47d3-814c-e898aef95808","amount":2000,"createdAt":"2026-12-15T01:06:34.883Z"}]}"""
        const val PAIR = """{"person":{"userId":"33f66e16-36ee-471d-b328-6bbd65dd477e","name":"Citra","avatarKey":"bird","isActive":true},"balance":6000,"history":[{"type":"settlement","id":"f95ad760-8e39-4d3a-be97-004e4fa5f62d","date":"2026-12-15T01:06:34.883Z","amount":-2000,"status":"pending","rejectReason":null},{"type":"settlement","id":"4eb9ef38-ffcc-427b-8437-cc3380c4b944","date":"2026-12-15T01:04:35.579Z","amount":-4000,"status":"confirmed","rejectReason":null},{"type":"purchase","id":"711188c6-c744-4c56-acc8-5ed105a04199","date":"2026-12-15T00:49:08.544Z","amount":10000,"lines":[{"id":"770aaf31-e45d-468f-8c4a-a6b5bbcb3552","price":30000,"owner":null,"isMasked":false,"name":"Galon","itemId":null,"iconKey":null,"quantity":null,"unit":null}]}]}"""
    }
}
