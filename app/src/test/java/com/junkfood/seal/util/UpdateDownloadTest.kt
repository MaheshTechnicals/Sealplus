package com.junkfood.seal.util

import com.junkfood.seal.util.UpdateUtil.DownloadStatus
import java.io.File
import java.io.IOException
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdateDownloadTest {
    @get:Rule val folder = TemporaryFolder()

    private val server = ServerSocket(0)
    private val url = "http://127.0.0.1:${server.localPort}/app.apk"
    private val apk = ByteArray(1_000_000) { it.toByte() }
    private val saveFile by lazy { File(folder.root, "latest.apk") }

    /** Answers requests with [body] once [answer] is open, claiming that it has [length] bytes. */
    private fun serve(
        answer: CountDownLatch = CountDownLatch(0),
        status: String = "200 OK",
        body: ByteArray = apk,
        length: Int = body.size,
    ) = thread(isDaemon = true) {
        runCatching {
            while (true) {
                val socket = server.accept()
                thread(isDaemon = true) {
                    runCatching {
                        socket.use {
                            val request = it.getInputStream().bufferedReader()
                            while (!request.readLine().isNullOrEmpty()) Unit
                            answer.await()
                            it.getOutputStream().run {
                                write("HTTP/1.1 $status\r\nContent-Length: $length\r\n\r\n".toByteArray())
                                write(body)
                                flush()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun download(size: Int = apk.size) =
        UpdateUtil.downloadFile(url, saveFile, expectedSize = size.toLong())

    @After fun stopServer() = server.close()

    @Test
    fun `progress is shown before the server answers`() = runBlocking {
        serve(answer = CountDownLatch(1))
        val first = withTimeout(5_000) { download().first() }
        assertEquals(DownloadStatus.Progress(0), first)
    }

    @Test
    fun `percent goes up to 100 and the file is complete`() = runBlocking {
        serve()
        val all = download().toList()
        val percents = all.filterIsInstance<DownloadStatus.Progress>().map { it.percent }
        assertEquals(percents.distinct().sorted(), percents)
        assertEquals(100, percents.last())
        assertEquals(DownloadStatus.Finished(saveFile), all.last())
        assertArrayEquals(apk, saveFile.readBytes())
        assertEquals(listOf("latest.apk"), folder.root.list()!!.toList())
    }

    @Test
    fun `closing the dialog ends a connection without an answer`() = runBlocking {
        serve(answer = CountDownLatch(1))
        val job = launch(Dispatchers.IO) { download().collect {} }
        TimeUnit.MILLISECONDS.sleep(500)
        withTimeout(2_000) { job.cancelAndJoin() }
        assertTrue(folder.root.list()!!.isEmpty())
    }

    @Test
    fun `cut off, wrong and missing files are never installed`() {
        saveFile.writeText("older download")
        fun assertFails(message: String, download: () -> Unit) {
            assertTrue(message, assertThrows(IOException::class.java, download).message != null)
            assertEquals(message, "older download", saveFile.readText())
            assertEquals(message, 1, folder.root.list()!!.size)
        }
        val server = serve(body = "login page".toByteArray())
        assertFails("another file") { runBlocking { download().collect {} } }
        assertFails("cut off") {
            ServerSocket(0).use { cut ->
                thread(isDaemon = true) {
                    cut.accept().use {
                        val request = it.getInputStream().bufferedReader()
                        while (!request.readLine().isNullOrEmpty()) Unit
                        it.getOutputStream()
                            .write("HTTP/1.1 200 OK\r\nContent-Length: 900\r\n\r\nabc".toByteArray())
                    }
                }
                runBlocking {
                    UpdateUtil.downloadFile("http://127.0.0.1:${cut.localPort}/", saveFile, 900)
                        .collect {}
                }
            }
        }
        assertTrue(server.isAlive)
    }

    @Test
    fun `an error page is reported`() {
        serve(status = "404 Not Found")
        val error =
            assertThrows(IOException::class.java) { runBlocking { download().collect {} } }
        assertEquals("HTTP 404", error.message)
    }
}
