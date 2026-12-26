package com.junkfood.seal.util

import com.junkfood.seal.util.CountryAccess.via
import java.io.DataInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxyBridgeTest {
    private val file = ByteArray(300_000) { (it * 7).toByte() }
    private val names = mutableListOf<String>()

    private fun serve(answer: (Socket) -> Unit): Int {
        val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            while (true) {
                val client = server.accept()
                thread(isDaemon = true) { client.use { runCatching { answer(it) } } }
            }
        }
        return server.localPort
    }

    private fun headOf(input: InputStream): String {
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) head.append(input.read().toChar())
        return head.toString()
    }

    private val site = serve { client ->
        val head = headOf(client.getInputStream())
        val body = if (head.startsWith("GET /file ")) file else head.toByteArray()
        client.getOutputStream().run {
            write("HTTP/1.1 200 OK\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray())
            write(body)
        }
    }

    /** A SOCKS5 proxy for "me" with "p@s s". All names lead to [site]. */
    private val socks = serve { client ->
        val input = DataInputStream(client.getInputStream())
        val output = client.getOutputStream()
        fun text() = String(ByteArray(input.read()).also(input::readFully))
        input.read()
        repeat(input.read()) { input.read() }
        output.write(byteArrayOf(5, 2))
        input.read()
        val isWelcome = text() == "me" && text() == "p@s s"
        output.write(byteArrayOf(1, if (isWelcome) 0 else 1))
        if (!isWelcome) return@serve
        repeat(3) { input.read() }
        synchronized(names) { names += if (input.read() == 3) text() else "address" }
        input.readShort()
        val upstream = Socket("127.0.0.1", site)
        output.write(byteArrayOf(5, 0, 0, 1, 0, 0, 0, 0, 0, 0))
        val upload = thread(isDaemon = true) { runCatching { client.getInputStream().copyTo(upstream.getOutputStream() as OutputStream) } }
        upstream.getInputStream().copyTo(output)
        client.shutdownOutput()
        upload.join(500)
    }

    private fun get(url: String, proxy: ProxyAddress) =
        OkHttpClient.Builder().via(proxy).build().newCall(Request.Builder().url(url).build()).execute().use {
            it.code to it.body!!.bytes()
        }

    @Test
    fun aSocksProxyWithAnAccountIsUsedLikeAnHttpProxy() {
        val bridge = ProxyBridge(ProxyAddress(isSocks = true, "127.0.0.1", socks, "me", "p@s s")).address
        val (code, bytes) = get("http://blocked.example/file", bridge)
        assertEquals(200, code)
        assertArrayEquals(file, bytes)
        // The proxy looks up the name, not this phone.
        assertEquals(listOf("blocked.example"), names)
        val seen = String(get("http://blocked.example/a?b=1", bridge).second)
        assertTrue(seen, seen.startsWith("GET /a?b=1 HTTP/1.1\r\n"))
        assertTrue(seen, !seen.contains("Proxy-", ignoreCase = true))
    }

    /** An exception in one of the threads would close the app. */
    @Test
    fun brokenConnectionsDoNoHarm() {
        val problems = java.util.Collections.synchronizedList(mutableListOf<Throwable>())
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, error -> problems += error }
        try {
            val bridge = ProxyBridge(ProxyAddress(isSocks = true, "127.0.0.1", socks, "me", "p@s s")).address
            val account = okhttp3.Credentials.basic(bridge.user, bridge.password)
            repeat(60) { round ->
                Socket("127.0.0.1", bridge.port).use { client ->
                    val head = "GET http://blocked.example/file HTTP/1.1\r\nProxy-Authorization: $account\r\n\r\n"
                    client.getOutputStream().write(head.take(if (round % 3 == 0) 20 else head.length).toByteArray())
                    if (round % 3 == 1) client.getInputStream().read()
                }
            }
            assertEquals(200, get("http://blocked.example/file", bridge).first)
            Thread.sleep(300)
            assertEquals(emptyList<Throwable>(), problems)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
        }
    }

    @Test
    fun otherAppsCannotUseTheBridge() {
        val bridge = ProxyBridge(ProxyAddress(isSocks = true, "127.0.0.1", socks, "me", "p@s s")).address
        assertEquals(407, get("http://blocked.example/file", bridge.copy(password = "guess")).first)
        assertEquals(407, get("http://blocked.example/file", bridge.copy(user = "", password = "")).first)
    }

    @Test
    fun aWrongAccountIsAnError() {
        val bridge = ProxyBridge(ProxyAddress(isSocks = true, "127.0.0.1", socks, "me2", "wrong")).address
        assertEquals(502, get("http://blocked.example/file", bridge).first)
    }

    @Test
    fun requestsAreReadLikeAProxyDoes() {
        val tunnel = ProxyRequest.parse("CONNECT a.com:443 HTTP/1.1\r\nHost: a.com:443\r\nProxy-Authorization: Basic eA==\r\n\r\n")!!
        assertEquals(listOf("a.com", 443, true, "Basic eA=="), listOf(tunnel.host, tunnel.port, tunnel.isTunnel, tunnel.authorization))
        val plain = ProxyRequest.parse("GET http://[2001:db8::1]:8080?q=1 HTTP/1.1\r\nHost: x\r\nConnection: keep-alive\r\n\r\n")!!
        assertEquals("2001:db8::1", plain.host)
        assertEquals(8080, plain.port)
        assertEquals("GET /?q=1 HTTP/1.1\r\nHost: x\r\nConnection: close\r\n\r\n", String(plain.forServer))
        assertNull(ProxyRequest.parse("GET / HTTP/1.1\r\n\r\n"))
        assertNull(ProxyRequest.parse("hello\r\n\r\n"))
    }
}
