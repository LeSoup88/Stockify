package com.stockify.app.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.stockify.app.data.local.SessionStore
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.remote.StockifyApi
import com.stockify.app.data.remote.apiJson
import com.stockify.app.model.Me
import java.lang.reflect.Proxy
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private val NO_API = Proxy.newProxyInstance(StockifyApi::class.java.classLoader, arrayOf(StockifyApi::class.java)) { _, _, _ ->
    error("Tidak dipakai di tes ini")
} as StockifyApi

private class FakeApi(var me: Me) : StockifyApi by NO_API {
    override suspend fun me() = me
}

/** Jawaban GET /me dari server. */
private fun me(active: String?, vararg old: String, user: String = "citra") = apiJson.decodeFromString<Me>(
    """{"user":{"id":"$user","name":"Citra","email":"c@example.com","avatarKey":"cat"},
       "activeHousehold":${active?.let { """{"id":"$it","name":"Kos $it","role":"member","memberCount":2,"showBalances":true}""" }},
       "outstandingHouseholds":[${old.joinToString { """{"id":"$it","name":"Kos $it"}""" }}]}""",
)

class AccountRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val api = FakeApi(me("A"))
    private val repository = AccountRepository(
        api,
        SessionStore(PreferenceDataStoreFactory.create { folder.root.resolve("sesi.preferences_pb") }),
        Channel(Channel.CONFLATED),
    )

    @Test
    fun `dikeluarkan diketahui dari GET me, lalu hilang setelah punya household lagi`() = runBlocking {
        repository.refreshMe()
        assertNull(repository.removedFrom.value)
        api.me = me(null, "A")
        repository.refreshMe()
        assertEquals("Kos A", repository.removedFrom.value)
        try {
            repository.householdId()
            fail("Seharusnya gagal")
        } catch (e: ApiException) {
            assertEquals("HOUSEHOLD_NOT_FOUND", e.code)
        }
        assertTrue(repository.closeHousehold(repository.closed.first()))
        assertEquals("A", repository.householdId("A"))
        api.me = me("B", "A")
        repository.refreshMe()
        assertNull(repository.removedFrom.value)
    }

    @Test
    fun `dikeluarkan diketahui dari penolakan server`() = runBlocking {
        repository.refreshMe()
        assertTrue(repository.closeHousehold("A"))
        assertEquals("Kos A", repository.removedFrom.value)
        // Penolakan kedua untuk household yang sama tidak mengulang dari awal lagi.
        assertFalse(repository.closeHousehold("A"))
    }

    @Test
    fun `keluar sendiri dan ganti akun tidak dianggap dikeluarkan`() = runBlocking {
        repository.refreshMe()
        repository.leftHousehold()
        api.me = me(null)
        repository.refreshMe()
        assertNull(repository.removedFrom.value)

        api.me = me("A")
        repository.refreshMe()
        api.me = me(null, user = "dedi")
        repository.refreshMe()
        assertNull(repository.removedFrom.value)
    }

    @Test
    fun `household lama yang selesai tidak mengganggu household aktif`() = runBlocking {
        api.me = me("B", "A")
        repository.refreshMe()
        assertFalse(repository.closeHousehold("A"))
        assertEquals(me("B"), repository.me.value)
        assertNull(repository.removedFrom.value)
    }
}
