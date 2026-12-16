package com.stockify.app.data.local

import com.stockify.app.data.remote.isSessionExpired
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionStoreTest {
    @Test
    fun `token ditolak server mengakhiri sesi dengan penanda`() = runBlocking {
        val store = SessionStore(MemoryDataStore())
        store.save("lama")
        store.expire("lama")
        assertEquals(Session(null, expired = true), store.session.first())
        store.save("baru")
        assertEquals(Session("baru"), store.session.first())
        store.logout()
        assertEquals(Session(null), store.session.first())
    }

    @Test
    fun `jawaban terlambat untuk token lama tidak mengeluarkan sesi baru`() = runBlocking {
        val store = SessionStore(MemoryDataStore())
        store.save("baru")
        store.expire("lama")
        assertEquals(Session("baru"), store.session.first())
    }

    @Test
    fun `hanya UNAUTHORIZED yang mengakhiri sesi`() {
        assertTrue(isSessionExpired(401, """{"code":"UNAUTHORIZED","message":"x"}"""))
        assertFalse(isSessionExpired(401, """{"code":"INVALID_CREDENTIALS","message":"x"}"""))
        assertFalse(isSessionExpired(401, "<html>"))
        assertFalse(isSessionExpired(403, """{"code":"UNAUTHORIZED","message":"x"}"""))
    }
}
