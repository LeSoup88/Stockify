package com.stockify.app.data.remote

import com.stockify.app.data.repository.MAX_PRODUCT_NAME
import com.stockify.app.data.repository.OpenFoodFactsRepository
import com.stockify.app.data.repository.cleanProductName
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Server HTTP mini di localhost: mencatat request-nya, membalas [respond] (atau diam jika null). */
private class TinyServer(private val respond: (path: String) -> String?) : AutoCloseable {
    private val socket = ServerSocket(0)
    val requests = CopyOnWriteArrayList<List<String>>()
    val url = "http://localhost:${socket.localPort}/"

    init {
        thread(isDaemon = true) {
            while (!socket.isClosed) {
                val client = try { socket.accept() } catch (e: Exception) { return@thread }
                thread(isDaemon = true) {
                    client.use {
                        val lines = it.getInputStream().bufferedReader().lineSequence().takeWhile { l -> l.isNotEmpty() }.toList()
                        requests += lines
                        val reply = respond(lines.first().split(" ")[1]) ?: return@thread Thread.sleep(5_000)
                        it.getOutputStream().write(reply.toByteArray())
                    }
                }
            }
        }
    }

    override fun close() = socket.close()
}

private fun http(status: String, body: String) =
    "HTTP/1.1 $status\r\nContent-Type: application/json\r\nContent-Length: ${body.toByteArray().size}\r\nConnection: close\r\n\r\n$body"

class OpenFoodFactsTest {
    private val servers = mutableListOf<TinyServer>()

    private fun server(respond: (String) -> String?) = TinyServer(respond).also { servers += it }

    @After
    fun stop() = servers.forEach { it.close() }

    private fun repo(url: String, timeout: Long = 10_000) =
        OpenFoodFactsRepository(createOpenFoodFactsApi(url, timeout))

    @Test
    fun `produk dikenal membaca nama, mengirim User-Agent proyek, dan tidak mengirim token`() = runBlocking {
        val s = server { http("200 OK", """{"code":"8999","status":1,"product":{"product_name":" Indomie Goreng ","extra":1}}""") }
        assertEquals("Indomie Goreng", repo(s.url).nameOf("8999"))
        val request = s.requests.single()
        assertTrue(request.first().startsWith("GET /api/v2/product/8999?"))
        assertTrue(request.first().contains("product_type=all"))
        assertTrue(request.any { it.equals("User-Agent: Stockify/1.0 (stawdummy888@gmail.com)", ignoreCase = true) })
        // Tidak ada header yang membawa token; klien ini memang tidak mengenal sesi.
        assertTrue(request.none { it.startsWith("Authorization", ignoreCase = true) })
    }

    @Test
    fun `produk tidak ditemukan (404), nama kosong, atau tanpa product memberi null`() = runBlocking {
        assertNull(repo(server { http("404 Not Found", """{"status":0,"status_verbose":"product not found"}""") }.url).nameOf("1"))
        assertNull(repo(server { http("200 OK", """{"status":1,"product":{"product_name":"  "}}""") }.url).nameOf("1"))
        assertNull(repo(server { http("200 OK", """{"status":1,"product":{}}""") }.url).nameOf("1"))
        assertNull(repo(server { http("200 OK", """{"status":0}""") }.url).nameOf("1"))
    }

    @Test
    fun `error server dan jawaban rusak memberi null tanpa kirim ulang`() = runBlocking {
        val s = server { http("500 Internal Server Error", "oops") }
        assertNull(repo(s.url).nameOf("1"))
        assertEquals(1, s.requests.size)
        assertNull(repo(server { http("200 OK", "<html>") }.url).nameOf("1"))
    }

    @Test
    fun `server tidak menjawab memberi null setelah batas waktu, tanpa kirim ulang`() = runBlocking {
        val s = server { null }
        val started = System.nanoTime()
        assertNull(repo(s.url, timeout = 300).nameOf("1"))
        assertTrue((System.nanoTime() - started) / 1_000_000 < 3_000)
        assertEquals(1, s.requests.size)
    }

    @Test
    fun `tanpa internet memberi null`() = runBlocking {
        val closed = ServerSocket(0).use { it.localPort } // port ditutup: koneksi ditolak
        assertNull(repo("http://localhost:$closed/").nameOf("1"))
    }

    @Test
    fun `isi selain angka tidak dikirim ke luar`() = runBlocking {
        val s = server { http("200 OK", """{"product":{"product_name":"x"}}""") }
        assertNull(repo(s.url).nameOf("https://contoh.test/qr"))
        assertNull(repo(s.url).nameOf(""))
        assertTrue(s.requests.isEmpty())
    }

    @Test
    fun `nama dirapikan dan dipotong ke 60 karakter`() {
        assertNull(cleanProductName(null))
        assertNull(cleanProductName("   "))
        assertEquals("Sabun", cleanProductName("  Sabun "))
        val sixty = "a".repeat(MAX_PRODUCT_NAME)
        assertEquals(sixty, cleanProductName(sixty))
        assertEquals(sixty, cleanProductName(sixty + "b"))
        // Emoji (dua karakter) di batas tidak boleh terbelah.
        val cut = cleanProductName("a".repeat(MAX_PRODUCT_NAME - 1) + "😀zzz")!!
        assertEquals("a".repeat(MAX_PRODUCT_NAME - 1), cut)
    }
}
