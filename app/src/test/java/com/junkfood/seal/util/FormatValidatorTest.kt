package com.junkfood.seal.util

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatValidatorTest {
    private fun video(
        id: String,
        tbr: Double,
        size: Double? = null,
        height: Double = 1080.0,
        fps: Double = 30.0,
        note: String = "",
    ) =
        Format(
            formatId = id,
            formatNote = note,
            width = height * 16 / 9,
            height = height,
            fps = fps,
            tbr = tbr,
            fileSize = size,
            protocol = if (size == null) "m3u8_native" else "https",
            vcodec = "vp9",
            acodec = "none",
        )

    private fun kept(vararg formats: Format) =
        FormatValidator.deduplicateByResolution(formats.toList()).map { it.formatId }

    @Test
    fun aFileIsBetterThanTheSameVideoAsStream() {
        // YouTube: the stream says 4.6 Mbit/s but has less than half of that.
        assertEquals(
            listOf("137"),
            kept(video("614", 4600.0), video("248", 900.0, 6e8), video("137", 1800.0, 1.2e9)),
        )
    }

    @Test
    fun streamsStayIfThereIsNothingAsGood() {
        assertEquals(listOf("614"), kept(video("614", 4600.0), video("605", 700.0)))
        assertEquals(
            listOf("617"),
            kept(video("617", 6000.0, fps = 60.0), video("137", 1800.0, 1.2e9)),
        )
        assertEquals(
            listOf("614", "136"),
            kept(video("614", 4600.0), video("136", 900.0, 6e8, height = 720.0)),
        )
    }

    @Test
    fun premiumIsAnotherVideo() {
        assertEquals(
            setOf("616", "137"),
            kept(
                    video("616", 7000.0, note = "Premium"),
                    video("614", 4600.0),
                    video("137", 1800.0, 1.2e9),
                )
                .toSet(),
        )
    }

    @Test
    fun streamsThatDoNotWorkYetAreNotListed() {
        val answers =
            mapOf(
                "/good" to (200 to "#EXTM3U\n#EXTINF:5,\n/piece\n"),
                "/piece" to (200 to "x"),
                "/noPlaylist" to (404 to ""),
                "/noPieces" to (200 to "#EXTM3U\n#EXTINF:5,\nrefused\n"),
                "/refused" to (403 to ""),
                "/empty" to (200 to "#EXTM3U\n"),
                "/busy" to (503 to ""),
            )
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val (code, text) = answers.getValue(exchange.requestURI.path)
            exchange.sendResponseHeaders(code, if (text.isEmpty()) -1 else text.length.toLong())
            exchange.responseBody.use { it.write(text.toByteArray()) }
        }
        server.start()
        try {
            fun stream(name: String, height: Double, isMarked: Boolean = true) =
                video(name, 700.0, height = height)
                    .copy(
                        url = "http://127.0.0.1:${server.address.port}/$name",
                        needsTesting = isMarked,
                    )
            val formats =
                listOf(
                    stream("noPlaylist", 144.0),
                    stream("noPieces", 240.0),
                    stream("empty", 360.0),
                    stream("good", 480.0),
                    stream("busy", 720.0),
                    // Not marked, so nothing is asked.
                    stream("noPlaylist", 1080.0, isMarked = false),
                    // The same video is there as a file.
                    stream("good", 1440.0),
                    video("400", 5000.0, 1e9, height = 1440.0),
                )
            assertEquals(
                listOf("good", "busy", "noPlaylist", "400"),
                runBlocking { FormatValidator.withoutBrokenStreams(formats) }.map { it.formatId },
            )
        } finally {
            server.stop(0)
        }
    }
}
