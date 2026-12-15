package com.stockify.app.data.remote

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClosedHouseholdTest {
    private val url = "https://x.test/api/v1/households/h-1/balances/u-2?page=1".toHttpUrl()
    private fun body(code: String) = """{"code":"$code","message":"x"}"""

    @Test
    fun `ID household diambil dari alamatnya`() {
        assertEquals("h-1", closedHousehold(404, body("HOUSEHOLD_NOT_FOUND"), url))
    }

    @Test
    fun `error lain tidak menutup household`() {
        assertNull(closedHousehold(404, body("MEMBER_NOT_FOUND"), url))
        assertNull(closedHousehold(403, body("FORBIDDEN"), url))
        assertNull(closedHousehold(404, "<html></html>", url))
    }
}
