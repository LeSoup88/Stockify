package com.stockify.app.data.remote

import com.stockify.app.model.MAX_PROOF_BYTES
import com.stockify.app.model.proofSizeError
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ProofImageLoaderTest {
    private val servers = mutableListOf<TinyServer>()

    private fun server(respond: (String) -> String?) = TinyServer(respond).also { servers += it }

    @After
    fun stop() = servers.forEach { it.close() }

    @Test
    fun `klien gambar tanpa interceptor dan tanpa cache disk`() {
        val client = createProofClient()
        assertTrue(client.interceptors.isEmpty())
        assertTrue(client.networkInterceptors.isEmpty())
        assertNull(client.cache)
    }

    @Test
    fun `gambar diambil tanpa token login`() = runBlocking {
        val s = server { http("200 OK", "ISI-GAMBAR") }
        assertEquals("ISI-GAMBAR", String(ProofImageLoader().fetch(s.url + "object/sign/proofs/h/x.png?token=t")))
        val request = s.requests.single()
        assertTrue(request.first().startsWith("GET /object/sign/proofs/h/x.png?token=t"))
        assertFalse(request.any { it.startsWith("Authorization", ignoreCase = true) })
    }

    @Test
    fun `jawaban gagal dan server mati menjadi pesan yang jelas`() = runBlocking {
        val s = server { http("403 Forbidden", """{"message":"x"}""") }
        for (url in listOf(s.url + "a", "http://localhost:1/a")) {
            try {
                ProofImageLoader().fetch(url)
                fail("seharusnya gagal")
            } catch (e: ApiException) {
                assertEquals("Gambar bukti tidak bisa dimuat.", e.message)
            }
        }
    }

    @Test
    fun `sisi terpanjang dikecilkan ke kelipatan 2`() {
        assertEquals(1, sampleSizeFor(1600, 900))
        assertEquals(2, sampleSizeFor(1601, 900))
        assertEquals(4, sampleSizeFor(3000, 6000))
    }

    @Test
    fun `ukuran bukti diperiksa sebelum dikirim`() {
        assertNull(proofSizeError(1))
        assertNull(proofSizeError(MAX_PROOF_BYTES))
        assertNotNull(proofSizeError(MAX_PROOF_BYTES + 1))
        assertNotNull(proofSizeError(0))
        assertTrue(proofSizeError(MAX_PROOF_BYTES + 1)!!.contains("4 MB"))
    }
}
