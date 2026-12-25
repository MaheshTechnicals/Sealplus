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
        val variants = MediaParser.parseHlsVariants(sixResolutionMaster)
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
        val v = MediaParser.parseHlsVariants(body).single()
        assertNull(v.width)
        assertNull(v.height)
        assertEquals(1_200_000L, v.bitrate)
    }

    private val masterUrl = "https://cdn.example.com/v/master.m3u8"

    private fun media(url: String, pageUrl: String = "https://example.com/watch") =
        SniffedMedia(url, pageUrl, "UA", SniffedKind.Stream, pageTitle = "Title", pageThumbnail = "t.jpg")

    private fun List<SniffedMedia>.resolved(offered: SniffedMedia, body: String) =
        with(MediaSniffer) { withHlsMaster(offered, MediaParser.parseHlsMaster(offered.url, body)!!) }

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
    fun masterWithSeparateAudioIsListedOncePerQualityInsteadOfItsSilentVariants() {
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
        assertEquals("https://cdn.example.com/other.m3u8", items.first().url)
        assertEquals(listOf("$masterUrl#1080", "$masterUrl#720"), items.drop(1).map { it.key })
        assertEquals(listOf("1920×1080", "1280×720"), items.drop(1).map { it.resolutionLabel })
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
        val parsed = MediaParser.parseHlsMaster(masterUrl, body)!!
        assertEquals(listOf("https://cdn.example.com/v/720.m3u8"), parsed.playable.map { it.uri })
        assertTrue(parsed.withSeparateAudio.isEmpty())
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
        assertEquals(1920 to 1080, MediaParser.parseTkhdDimensions(box))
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
        assertEquals(24L + 8 + 5_000_000, MediaParser.moovAfterMediaData(start))
    }

    @Test
    fun moovBehindALargeMdatUsesThe64BitSize() {
        val size = ByteArray(8)
        writeBe32(size, 0, 1)
        writeBe32(size, 4, 0)
        val start = box("ftyp", 16, ByteArray(8)) + box("mdat", 1, size + ByteArray(16))
        assertEquals(16L + (1L shl 32), MediaParser.moovAfterMediaData(start))
    }

    @Test
    fun noMoovPositionForOtherFiles() {
        assertNull(MediaParser.moovAfterMediaData("<html><body>not a video</body></html>".toByteArray()))
        assertNull(MediaParser.moovAfterMediaData(ByteArray(64)))
        assertNull(MediaParser.moovAfterMediaData(ByteArray(0)))
        // A size near the largest number must not overflow.
        val huge = box("free", 1, ByteArray(8) { if (it == 0) 0x7F else -1 }) + ByteArray(64)
        assertNull(MediaParser.moovAfterMediaData(huge))
    }

    @Test
    fun mp4WithLargeNumbersReadsVideoDimensions() {
        val payload = ByteArray(88 + 8)
        payload[0] = 1 // version 1: 64-bit times
        writeBe32(payload, 84, 0x40000000) // last value of the matrix
        writeBe32(payload, 88, 1280 shl 16)
        writeBe32(payload, 92, 720 shl 16)
        assertEquals(1280 to 720, MediaParser.parseTkhdDimensions(box("tkhd", 104, payload)))
    }

    @Test
    fun mvhdGivesTheLengthOfTheVideo() {
        val payload = ByteArray(24)
        writeBe32(payload, 12, 1000)
        writeBe32(payload, 16, 90_500)
        assertEquals(90.5, MediaParser.parseMvhdSeconds(box("mvhd", 32, payload))!!, 0.001)
        writeBe32(payload, 16, -1) // unknown
        assertNull(MediaParser.parseMvhdSeconds(box("mvhd", 32, payload)))
    }

    @Test
    fun webmTrackGivesTheResolution() {
        fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }
        val header = bytes(0x1A, 0x45, 0xDF, 0xA3, 0x9F, 0x42)
        val track = bytes(0xE0, 0x88, 0xB0, 0x82, 0x07, 0x80, 0xBA, 0x82, 0x04, 0x38)
        assertEquals(1920 to 1080, MediaParser.parseWebmDimensions(header + track))
        assertNull(MediaParser.parseWebmDimensions(track + header))
    }

    @Test
    fun onlyRealMediaLooksLikeMedia() {
        assertTrue(MediaParser.looksLikeMedia(box("ftyp", 24, ByteArray(16))))
        assertTrue(MediaParser.looksLikeMedia("ID3".toByteArray() + ByteArray(20)))
        assertTrue(!MediaParser.looksLikeMedia("<!doctype html><html>".toByteArray()))
        assertTrue(!MediaParser.looksLikeMedia("{\"error\":\"expired\"}".toByteArray()))
        assertTrue(!MediaParser.looksLikeMedia(ByteArray(3)))
    }

    @Test
    fun playlistDetailsTellLiveAndProtectedStreamsApart() {
        val live = "#EXTM3U\n#EXTINF:6.0,\na.ts\n#EXTINF:4.5,\nb.ts\n"
        assertEquals(MediaParser.HlsDetails(2, 10.5, isLive = true, isProtected = false), MediaParser.parseHlsDetails(live))
        assertTrue(!MediaParser.parseHlsDetails("$live#EXT-X-ENDLIST\n").isLive)
        val aes = "#EXT-X-KEY:METHOD=AES-128,URI=\"key.bin\"\n"
        val fairPlay = "#EXT-X-KEY:METHOD=SAMPLE-AES,URI=\"skd://1\",KEYFORMAT=\"com.apple.streamingkeydelivery\"\n"
        val widevine = "#EXT-X-KEY:METHOD=SAMPLE-AES-CTR,KEYFORMAT=\"urn:uuid:edef8ba9-79d6-4ace-a3c8-27dcd51d21ed\"\n"
        assertEquals(listOf(false, true, true), listOf(aes, fairPlay, widevine).map(MediaParser::isHlsProtected))
    }

    private val dashManifest =
        """
        <MPD type="static" mediaPresentationDuration="PT1H2M3.5S">
        <AdaptationSet contentType="video">
        <Representation id="0" width="640" height="360" bandwidth="800000"/>
        <Representation id="1" width="1280" height="720" bandwidth="2000000"/>
        <Representation id="2" width="1280" height="720" bandwidth="3000000"/>
        </AdaptationSet><AdaptationSet contentType="audio"><Representation id="3" bandwidth="128000"/></AdaptationSet>
        </MPD>
        """
            .trimIndent()

    @Test
    fun dashManifestIsListedOncePerQuality() {
        val offered = media("https://cdn.example.com/v/manifest.mpd")
        val items = with(MediaSniffer) { listOf(offered).withDash(offered, MediaParser.parseDash(dashManifest)) }
        assertEquals(listOf(720, 360), items.map { it.pickHeight })
        assertEquals(3_000_000L, items.first().bitrate)
        assertEquals("1:02:03", items.first().durationLabel)
        assertTrue(items.first().sizeIsEstimate)
        assertTrue(!items.first().isProtected)
        assertTrue(MediaParser.parseDash("$dashManifest<ContentProtection/>").isProtected)
    }

    @Test
    fun isoDurations() {
        assertEquals(90.0, MediaParser.parseIsoDuration("PT1M30S")!!, 0.0)
        assertEquals(86_400.0, MediaParser.parseIsoDuration("P1D")!!, 0.0)
        assertNull(MediaParser.parseIsoDuration("soon"))
    }

    @Test
    fun aSecondReportOnlyFillsWhatIsMissing() {
        val first = media("https://cdn.example.com/1.mp4").copy(height = 480)
        val merged = first.withDetailsOf(first.copy(height = 1080, width = 1920, durationSec = 12.0, pageTitle = ""))
        assertEquals(480, merged.height)
        assertEquals(1920, merged.width)
        assertEquals("Title", merged.pageTitle)
        assertEquals("0:12", merged.durationLabel)
    }

    @Test
    fun mediaMovesToThePageThatUsesItNow() {
        val first = media("https://cdn.example.com/1.mp4", pageUrl = "https://example.com/1").copy(sizeBytes = 5L)
        val second = first.copy(pageUrl = "https://example.com/2", referer = "https://example.com/", pageTitle = "", sizeBytes = null)
        val moved = first.withDetailsOf(second)
        assertEquals("https://example.com/2", moved.pageUrl)
        assertEquals("https://example.com/", moved.referer)
        assertEquals("", moved.pageTitle) // not the title of the first page
        assertEquals(5L, moved.sizeBytes)
    }

    @Test
    fun piecesOfStreamsAreNotListed() {
        fun isPiece(url: String) = MediaSniffer.isPieceOfStream(url, url.substringBefore('?').substringAfterLast('/'))
        listOf(
                "https://a.com/video-seg-12.mp4",
                "https://a.com/init.mp4",
                "https://a.com/chunk_3.m4a",
                "https://video.fbcdn.net/v/123.mp4?bytestart=0&byteend=999",
                "https://rr3.sn-x.googlevideo.com/videoplayback?id=1",
            )
            .forEach { assertTrue(it, isPiece(it)) }
        listOf(
                "https://a.com/movie.mp4",
                "https://a.com/Initial%20D.mp4",
                "https://a.com/segments-explained.mp4",
                "https://a.com/clip.mp4?token=init&range=all",
            )
            .forEach { assertTrue(it, !isPiece(it)) }
    }

    private fun writeBe32(b: ByteArray, at: Int, v: Int) {
        b[at] = (v shr 24).toByte()
        b[at + 1] = (v shr 16).toByte()
        b[at + 2] = (v shr 8).toByte()
        b[at + 3] = v.toByte()
    }
}
