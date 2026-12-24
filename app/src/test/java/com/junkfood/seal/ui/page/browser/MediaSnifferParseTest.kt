package com.junkfood.seal.ui.page.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaSnifferParseTest {

    private val sixResolutionMaster =
        """
        #EXTM3U
        #EXT-X-VERSION:3
        #EXT-X-STREAM-INF:BANDWIDTH=20000000,RESOLUTION=3840x2160,CODECS="avc1.640028,mp4a.40.2"
        2160p/index.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=10000000,RESOLUTION=2560x1440,CODECS="avc1.640028,mp4a.40.2"
        1440p/index.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=6000000,RESOLUTION=1920x1080,CODECS="avc1.640028,mp4a.40.2"
        1080p/index.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1280x720,CODECS="avc1.640028,mp4a.40.2"
        720p/index.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=1500000,RESOLUTION=960x540,CODECS="avc1.640028,mp4a.40.2"
        540p/index.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=854x480,CODECS="avc1.640028,mp4a.40.2"
        480p/index.m3u8
        """.trimIndent()

    @Test
    fun masterPlaylistYieldsEveryResolution() {
        val variants = MediaSniffer.parseHlsVariants(sixResolutionMaster)
        assertEquals(6, variants.size)
        assertEquals(
            listOf("3840x2160", "2560x1440", "1920x1080", "1280x720", "960x540", "854x480"),
            variants.map { "${it.width}x${it.height}" },
        )
        assertEquals("2160p/index.m3u8", variants.first().uri)
    }

    @Test
    fun variantWithoutResolutionKeepsBandwidth() {
        val body = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1200000\nlow/index.m3u8\n"
        val v = MediaSniffer.parseHlsVariants(body).single()
        assertNull(v.width)
        assertNull(v.height)
        assertEquals(1_200_000L, v.bitrate)
    }

    private val masterUrl = "https://cdn.example.com/v/master.m3u8"

    private fun media(url: String, pageUrl: String = "https://example.com/watch") =
        SniffedMedia(url, pageUrl, "UA", SniffedKind.Stream, pageTitle = "Title", pageThumbnail = "t.jpg")

    private fun List<SniffedMedia>.resolved(offered: SniffedMedia, body: String) =
        with(MediaSniffer) { withHlsMaster(offered, parseHlsMaster(offered.url, body)!!) }

    @Test
    fun masterWithSoundListsEachVariantInsteadOfItself() {
        val master = media(masterUrl)
        val items = listOf(master).resolved(master, sixResolutionMaster)
        assertEquals(6, items.size)
        assertEquals("https://cdn.example.com/v/2160p/index.m3u8", items.first().url)
        assertTrue(items.none { it.url == masterUrl })
        assertTrue(items.all { it.pageTitle == "Title" && it.pageThumbnail == "t.jpg" })
    }

    @Test
    fun repeatedVariantUrlIsListedOnce() {
        val body =
            """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1280x720
            720.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=3100000,RESOLUTION=1280x720
            /v/720.m3u8
            """
                .trimIndent()
        val master = media(masterUrl)
        val urls = listOf(master).resolved(master, body).map { it.url }
        assertEquals(listOf("https://cdn.example.com/v/720.m3u8"), urls)
    }

    private val separateAudioMaster =
        """
        #EXTM3U
        #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="lo",NAME="English",DEFAULT=YES,URI="audio/lo.m3u8"
        #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="hi",NAME="English",DEFAULT=YES,URI="audio/hi.m3u8"
        #EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID="subs",NAME="English",URI="subs/en.m3u8"
        #EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1280x720,CODECS="avc1.640028,mp4a.40.2",AUDIO="lo"
        video/720.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=6000000,RESOLUTION=1920x1080,CODECS="avc1.640028,mp4a.40.2",AUDIO="lo"
        video/1080.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=6200000,RESOLUTION=1920x1080,CODECS="avc1.640028,mp4a.40.2",AUDIO="hi"
        video/1080.m3u8
        """
            .trimIndent()

    @Test
    fun masterWithSeparateAudioStaysListedAndSilentVariantsAreRemoved() {
        val master = media(masterUrl)
        // The player already loaded one silent quality and the audio track.
        val before =
            listOf(
                master,
                media("https://cdn.example.com/v/video/720.m3u8"),
                media("https://cdn.example.com/v/audio/lo.m3u8"),
                media("https://cdn.example.com/other.m3u8"),
            )
        val items = before.resolved(master, separateAudioMaster)
        assertEquals(listOf("https://cdn.example.com/other.m3u8", masterUrl), items.map { it.url })
        assertEquals("1920×1080", items.last().resolutionLabel)
        assertEquals("Title", items.last().pageTitle)
    }

    @Test
    fun audioGroupWithoutUriMeansSoundIsInTheVariant() {
        val body =
            """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aac",NAME="Main",DEFAULT=YES
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aac",NAME="Commentary",URI="commentary.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1280x720,AUDIO="aac"
            720.m3u8
            """
                .trimIndent()
        val parsed = MediaSniffer.parseHlsMaster(masterUrl, body)!!
        assertEquals(listOf("https://cdn.example.com/v/720.m3u8"), parsed.playable.map { it.uri })
        assertNull(parsed.bestWithSeparateAudio)
        assertTrue(parsed.partialUrls.isEmpty())
    }

    @Test
    fun pageInfoOnlyChangesMediaOfThatPage() {
        val first = media("https://cdn.example.com/1.mp4", pageUrl = "https://example.com/1")
        val second = media("https://cdn.example.com/2.mp4", pageUrl = "https://example.com/2")
        val items =
            with(MediaSniffer) {
                listOf(first, second).withPageInfo("https://example.com/2", title = "Second", thumbnail = "")
            }
        assertEquals(listOf("Title", "Second"), items.map { it.pageTitle })
        assertEquals(listOf("t.jpg", "t.jpg"), items.map { it.pageThumbnail })
    }

    @Test
    fun mp4TkhdReadsVideoDimensions() {
        // Minimal tkhd (version 0) with width 1920 and height 1080 as 16.16 fixed point.
        val payload = ByteArray(76 + 8)
        payload[0] = 0 // version 0
        val width = 1920 shl 16
        val height = 1080 shl 16
        writeBe32(payload, 76, width)
        writeBe32(payload, 80, height)
        val box = byteArrayOf(0, 0, 0, (8 + payload.size).toByte()) + "tkhd".toByteArray() + payload
        assertEquals(1920 to 1080, MediaSniffer.parseTkhdDimensions(box))
    }

    private fun box(type: String, size: Int, payload: ByteArray = ByteArray(0)): ByteArray {
        val head = ByteArray(8)
        writeBe32(head, 0, size)
        type.toByteArray().copyInto(head, 4)
        return head + payload
    }

    @Test
    fun moovIsFoundBehindTheMediaData() {
        val start = box("ftyp", 24, ByteArray(16)) + box("free", 8) + box("mdat", 5_000_000, ByteArray(64))
        assertEquals(24L + 8 + 5_000_000, MediaSniffer.moovAfterMediaData(start))
    }

    @Test
    fun moovBehindALargeMdatUsesThe64BitSize() {
        val size = ByteArray(8)
        writeBe32(size, 0, 1)
        writeBe32(size, 4, 0)
        val start = box("ftyp", 16, ByteArray(8)) + box("mdat", 1, size + ByteArray(16))
        assertEquals(16L + (1L shl 32), MediaSniffer.moovAfterMediaData(start))
    }

    @Test
    fun noMoovPositionForOtherFiles() {
        assertNull(MediaSniffer.moovAfterMediaData("<html><body>not a video</body></html>".toByteArray()))
        assertNull(MediaSniffer.moovAfterMediaData(ByteArray(64)))
        assertNull(MediaSniffer.moovAfterMediaData(ByteArray(0)))
        // A size near the largest number must not overflow.
        val huge = box("free", 1, ByteArray(8) { if (it == 0) 0x7F else -1 }) + ByteArray(64)
        assertNull(MediaSniffer.moovAfterMediaData(huge))
    }

    private fun writeBe32(b: ByteArray, at: Int, v: Int) {
        b[at] = (v shr 24).toByte()
        b[at + 1] = (v shr 16).toByte()
        b[at + 2] = (v shr 8).toByte()
        b[at + 3] = v.toByte()
    }
}
