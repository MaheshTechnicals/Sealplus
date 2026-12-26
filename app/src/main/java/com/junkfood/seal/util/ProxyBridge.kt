package com.junkfood.seal.util

import com.junkfood.seal.util.CountryAccess.rememberAccount
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import okhttp3.Credentials

private const val TAG = "ProxyBridge"

/**
 * An HTTP proxy on this phone that hands everything on to [target], a SOCKS5 proxy with an account.
 * WebView and ffmpeg have no way to sign in to one of those.
 *
 * Every app on the phone can connect to it, so it has a random password of its own.
 */
internal class ProxyBridge(private val target: ProxyAddress, password: String = randomPassword()) {
    private val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    val address = ProxyAddress(isSocks = false, "127.0.0.1", server.localPort, "seal", password)
    private val expected = Credentials.basic(address.user, password)

    init {
        rememberAccount(target)
        thread(name = TAG, isDaemon = true) {
            while (!server.isClosed) {
                val client = runCatching { server.accept() }.getOrNull()
                if (client == null) {
                    // Too many open files, for example. That passes.
                    Thread.sleep(200)
                    continue
                }
                thread(name = TAG, isDaemon = true) {
                    // A connection that breaks is nothing special. The client sees it as well.
                    client.use { runCatching { handle(it) } }
                }
            }
        }
    }

    private fun handle(client: Socket) {
        client.soTimeout = 30_000
        val input = client.getInputStream().buffered()
        val request = ProxyRequest.read(input) ?: return
        val output = client.getOutputStream()
        if (request.authorization != expected) {
            output.answer("407 Proxy Authentication Required", "Proxy-Authenticate: Basic realm=\"SealPlus\"\r\n")
            return
        }
        val upstream =
            try {
                connect(request.host, request.port)
            } catch (error: IOException) {
                output.answer("502 Bad Gateway")
                throw error
            }
        upstream.use {
            client.soTimeout = 0
            val toServer = it.getOutputStream()
            if (request.isTunnel) output.write("HTTP/1.1 200 Connection established\r\n\r\n".toByteArray())
            else toServer.write(request.forServer)
            // Ends when one of the two connections is closed.
            thread(name = TAG, isDaemon = true) { copy(input, toServer, it) }
            copy(it.getInputStream(), output, client)
        }
    }

    private fun connect(host: String, port: Int): Socket {
        val proxy = Proxy(Proxy.Type.SOCKS, InetSocketAddress.createUnresolved(target.host, target.port))
        return Socket(proxy).also {
            try {
                // The proxy looks up the name, which may be blocked here.
                it.connect(InetSocketAddress.createUnresolved(host, port), 20_000)
            } catch (error: Throwable) {
                it.close()
                throw error
            }
        }
    }

    private fun OutputStream.answer(status: String, header: String = "") =
        write("HTTP/1.1 $status\r\n${header}Content-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())

    /** Until one side ends. The other side then has to know it. */
    private fun copy(from: InputStream, to: OutputStream, target: Socket) {
        runCatching { from.copyTo(to, bufferSize = 32 * 1024) }
        runCatching { target.shutdownOutput() }
    }

    companion object {
        private val bridges = ConcurrentHashMap<ProxyAddress, ProxyBridge>()

        /** [address] itself, or the address of a bridge to it. A bridge stays until the app ends. */
        fun httpAddressOf(address: ProxyAddress): ProxyAddress =
            if (!address.isSocks || address.user.isEmpty()) address
            else synchronized(this) { bridges.getOrPut(address) { ProxyBridge(address) }.address }

        private fun randomPassword(): String =
            ByteArray(18).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) }
    }
}

/** What a client asks an HTTP proxy for. */
internal class ProxyRequest(
    val host: String,
    val port: Int,
    val isTunnel: Boolean,
    val authorization: String?,
    /** The same request as its server wants to see it. */
    val forServer: ByteArray,
) {
    companion object {
        private const val MAX_HEAD = 64 * 1024

        /** Reads the head of a request and leaves its content in [input]. Null if there is none. */
        fun read(input: InputStream): ProxyRequest? {
            val head = StringBuilder()
            while (!head.endsWith("\r\n\r\n")) {
                val byte = input.read()
                if (byte < 0 || head.length > MAX_HEAD) return null
                head.append(byte.toChar())
            }
            return parse(head.toString())
        }

        internal fun parse(head: String): ProxyRequest? {
            val lines = head.trimEnd().split("\r\n")
            val (method, target) = lines.first().split(' ').takeIf { it.size == 3 } ?: return null
            val headers = lines.drop(1)
            val authorization =
                headers.firstOrNull { it.startsWith("Proxy-Authorization:", ignoreCase = true) }
                    ?.substringAfter(':')?.trim()
            val isTunnel = method.equals("CONNECT", ignoreCase = true)
            val server = if (isTunnel) target else target.substringAfter("://", "").substringBefore('/').substringBefore('?')
            val host = server.substringBeforeLast(':').removeSurrounding("[", "]")
            val port = if (server.contains(':')) server.substringAfterLast(':').toIntOrNull() else 80
            if (host.isEmpty() || port == null) return null
            val path = target.substringAfter("://").removePrefix(server).let { if (it.startsWith('/')) it else "/$it" }
            // One connection for each request: the next one may be for another server.
            val kept =
                headers.filterNot {
                    it.startsWith("Proxy-", ignoreCase = true) || it.startsWith("Connection:", ignoreCase = true)
                }
            val forServer = (listOf("$method $path HTTP/1.1") + kept + "Connection: close").joinToString("\r\n") + "\r\n\r\n"
            return ProxyRequest(host, port, isTunnel, authorization, forServer.toByteArray(Charsets.ISO_8859_1))
        }
    }
}
