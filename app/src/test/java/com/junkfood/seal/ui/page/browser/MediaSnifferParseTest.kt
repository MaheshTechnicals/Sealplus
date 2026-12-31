package com.junkfood.seal.ui.page.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import kotlin.random.Random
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
        assertEquals(
            MediaParser.HlsDetails(2, 10.5, isLive = true, isProtected = false, pieces = listOf("a.ts", "b.ts")),
            MediaParser.parseHlsDetails(live),
        )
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
        // The sound belongs to it.
        assertEquals(3_128_000L, items.first().bitrate)
        assertEquals("1:02:03", items.first().durationLabel)
        assertTrue(items.first().sizeIsEstimate)
        assertTrue(!items.first().isProtected)
        assertTrue(MediaParser.parseDash("$dashManifest<ContentProtection/>").isProtected)
    }

    @Test
    fun whatAllDashQualitiesHaveInCommonIsReadFromTheirSet() {
        val body =
            """
            <MPD mediaPresentationDuration="PT10S"><AdaptationSet mimeType="video/mp4" width="1920" height="1080" frameRate="60000/1001">
            <Representation id="1" bandwidth="5000000"/></AdaptationSet>
            <AdaptationSet mimeType="audio/mp4"><Representation bandwidth="64000"/><Representation bandwidth="192000"/></AdaptationSet></MPD>
            """
        assertEquals(
            listOf(MediaParser.DashQuality(1920, 1080, 5_192_000, framesPerSecond = 60)),
            MediaParser.parseDash(body).qualities,
        )
    }

    private fun video(name: String, mb: Double? = null, seconds: Double? = null, width: Int? = null, height: Int? = null) =
        SniffedMedia(
            "https://cdn.example.com/$name.mp4", "https://example.com/watch", "UA", SniffedKind.Video,
            sizeBytes = mb?.let { (it * 1_000_000).toLong() }, durationSec = seconds, width = width, height = height,
        )

    private val List<SniffedMedia>.names
        get() = map { it.url.substringAfterLast('/').substringBefore('.') }

    private fun List<SniffedMedia>.order() = shuffled(Random(5)).inOrder().let { it.main + it.other }.names

    @Test
    fun theFilmComesBeforeAnAdvertisementInHigherQuality() {
        val list =
            listOf(
                video("film-480", 700.0, 7200.4, 854, 480),
                video("film-1080", 2100.0, 7200.0, 1920, 1080),
                video("film-720", 1200.0, 7201.0, 1280, 720),
                video("ad-1080", 14.0, 20.0, 1920, 1080),
                video("trailer-4k", 160.0, 120.0, 3840, 2160),
            )
        assertEquals(listOf("film-1080", "film-720", "film-480", "trailer-4k", "ad-1080"), list.order())
    }

    @Test
    fun anAdvertisementNextToALongVideoIsPutAside() {
        val film = listOf(video("1080", 1400.0, 2847.0, 1920, 1080), video("144", 62.0, 2847.0, 256, 144))
        val ad = video("ad", 7.5, 30.0, 1280, 720)
        val files = (film + ad).inOrder()
        assertEquals(listOf("1080", "144"), files.main.names)
        assertEquals(listOf("ad"), files.other.names)
        // A clip that the page links to is one that people can choose, and among short videos it is one of them.
        assertEquals(3, (film + ad.copy(isLinked = true)).inOrder().main.size)
        assertEquals(2, listOf(ad, video("clip", 9.0, 90.0, 1280, 720)).inOrder().main.size)
    }

    @Test
    fun aLargeFileWithoutAResolutionIsNotAtTheEnd() {
        val list = listOf(video("small-240", 5.0, 60.0, 426, 240), video("unknown", 2000.0), video("clip-720", 40.0, 90.0, 1280, 720))
        assertEquals(listOf("unknown", "clip-720", "small-240"), list.order())
    }

    @Test
    fun ofTheSameQualityTheLargerFileComesFirst() {
        val list =
            listOf(
                video("b", 900.0, 3600.0, 1920, 1080).copy(framesPerSecond = 24),
                video("a", 1500.0, 3600.0, 1920, 1080),
                video("silent-4k", 3000.0, 3600.0, 3840, 2160).copy(isSilent = true),
                video("sound", 50.0, 3600.0).copy(kind = SniffedKind.Audio),
                video("unknown-high", 1300.0, 3600.0),
                video("low", 200.0, 3600.0, 640, 360),
            )
        assertEquals(listOf("a", "b", "unknown-high", "low", "silent-4k", "sound"), list.order())
    }

    @Test
    fun smallPreviewsAndProtectedFilesAreLast() {
        val list =
            listOf(
                video("preview", 0.8, 6.0, 1280, 720),
                video("drm", 2000.0, 3600.0, 1920, 1080).copy(isProtected = true),
                video("free", 300.0, 3600.0, 854, 480),
                video("other", 30.0, 200.0, 1280, 720),
            )
        assertEquals(listOf("free", "drm", "other", "preview"), list.order())
    }

    @Test
    fun aGalleryShowsTheVideoOfThePageAndNotItsRecommendations() {
        fun clip(id: Int, quality: Int, isLoaded: Boolean = false) =
            video("$id-hd_${quality * 16 / 9}_${quality}_30fps", quality * id / 1000.0, 10.0, quality * 16 / 9, quality)
                .copy(isOnlyNamed = !isLoaded)
        val own = listOf(clip(35513, 720, isLoaded = true), clip(35513, 2160), clip(35513, 1080))
        val others = (90001..90006).flatMap { listOf(clip(it, 2160), clip(it, 1080)) }
        val files = (own + others).shuffled(Random(3)).inOrder()
        assertEquals(listOf("35513-hd_3840_2160_30fps", "35513-hd_1920_1080_30fps", "35513-hd_1280_720_30fps"), files.main.names)
        assertEquals(12, files.other.size)
        // Nobody knows yet what this is.
        val unknown = video("unknown").copy(isOnlyNamed = true)
        assertEquals(listOf("unknown"), listOf(own.first(), unknown).inOrder().other.names)
        assertEquals(listOf("unknown"), listOf(unknown.copy(isLinked = true)).inOrder().main.names)
        // The one film that a player has not loaded yet, because of an advertisement, is no gallery.
        val film = video("film", 900.0, 5400.0).copy(isOnlyNamed = true)
        assertEquals(listOf("film", "ad"), listOf(video("ad", 9.0, 15.0, 1920, 1080), film).order())
    }

    /** The files of a page of pexels.com, with their real names and sizes. The player loads the second one. */
    @Test
    fun aPageWithManyVideosShowsItsOwnFirst() {
        fun file(name: String, mb: Double, seconds: Double): SniffedMedia {
            val (width, height) = name.substringAfterLast('/').split('_').let { it[1].toInt() to it[2].toInt() }
            return video("video-files/$name", mb, seconds, width, height).copy(isOnlyNamed = !name.contains("15045810"))
        }
        val own =
            listOf(
                file("35513841/15045811_3840_2160_24fps", 291.6, 46.3),
                file("35513841/15045810_2560_1440_24fps", 167.6, 46.3),
                file("35513841/15045809_1920_1080_24fps", 113.6, 46.3),
                file("35513841/15045808_1280_720_24fps", 64.5, 46.3),
                file("35513841/15045807_960_540_24fps", 42.1, 46.3),
                file("35513841/15045806_640_360_24fps", 21.1, 46.3),
            )
        val others =
            listOf(
                file("34767801/14740253_3840_2160_30fps", 628.7, 100.0),
                file("34767801/14740252_2560_1440_30fps", 352.8, 100.0),
                file("34383101/14566028_3840_2160_34fps", 245.5, 46.3),
                file("29054201/12559107_3840_2160_60fps", 134.8, 20.0),
                file("34767701/14740177_3840_2160_30fps", 121.6, 25.0),
                file("40843701/17450032_1920_1080_25fps", 43.1, 30.0),
            )
        val files = (own + others).shuffled(Random(7)).inOrder()
        assertEquals(own, files.main)
        assertEquals("14740253_3840_2160_30fps", files.other.names.first())
        assertEquals(6, files.other.size)
    }

    @Test
    fun thePartsOfAStreamAreNotListedNextToIt() {
        fun stream(name: String, height: Int?, manifest: String?) =
            media("https://cdn.example.com/$name.m3u8").copy(height = height, durationSec = 183.0, manifestUrl = manifest, sizeBytes = 60_000_000)
        val files =
            listOf(
                    stream("sound", null, null).copy(kind = SniffedKind.Audio),
                    stream("silent", 540, null).copy(isSilent = true),
                    stream("720", 720, masterUrl),
                    stream("1080", 1080, masterUrl),
                    video("file-480", 40.0, 183.0, 854, 480),
                )
                .inOrder()
        assertEquals(listOf("1080", "720", "file-480"), files.main.names)
        assertEquals(setOf("sound", "silent"), files.other.names.toSet())
        // Without the playlist of all, it is the video.
        assertEquals(listOf("one"), listOf(stream("one", null, null)).inOrder().main.names)
    }

    @Test
    fun aFileWithoutSoundDoesNotHideTheStreamThatItBelongsTo() {
        val picture = video("picture", 505.0, null, 1920, 1080).copy(isSilent = true)
        val stream = video("stream", 500.0, 3600.0, 1920, 1080)
        assertEquals(listOf("stream", "picture"), listOf(picture, stream).order())
    }

    @Test
    fun theLengthOfAFileInFragmentsIsRead() {
        fun number(value: Int) = ByteArray(4).also { writeBe32(it, 0, value) }
        val head = ByteArray(4) + number(1) + number(1000) + ByteArray(8) + byteArrayOf(0, 0, 0, 2)
        val list = head + number(600) + number(4000) + ByteArray(4) + number(400) + number(2500) + ByteArray(4)
        val file = box("ftyp", 16, ByteArray(8)) + box("sidx", 8 + list.size, list)
        assertEquals(6.5, MediaParser.parseSidxSeconds(file, 1100)!!, 0.0)
        // Only the list of the first fragment.
        assertNull(MediaParser.parseSidxSeconds(file, 90_000))
    }

    @Test
    fun aLiveStreamIsALongVideo() {
        val live = video("live", null, 30.0, 1280, 720).copy(kind = SniffedKind.Stream, isLive = true)
        assertEquals(listOf("live", "clip"), listOf(video("clip", 400.0, 600.0, 1920, 1080), live).order())
    }

    @Test
    fun theQualityHasTheNameThatPeopleKnow() {
        fun name(width: Int?, height: Int?, fps: Int? = null) = video("v", width = width, height = height).copy(framesPerSecond = fps).qualityLabel
        assertEquals("1080p", name(1920, 1080))
        assertEquals("1080p", name(1920, 804)) // a film with a wide picture
        assertEquals("1080p", name(1080, 1920)) // held upright
        assertEquals("1080p", name(1920, 1088))
        assertEquals("480p", name(640, 480))
        assertEquals("480p", name(854, 480))
        assertEquals("720p60", name(1280, 720, 60))
        assertEquals("720p", name(null, 720, 30))
        assertEquals("4K", name(3840, 2160))
        assertEquals("4K", name(4000, 2250))
        assertEquals("4K", name(4096, 2160)) // cinema
        assertEquals("720p", name(1280, 536))
        assertEquals("396p", name(704, 396))
        assertEquals("4K 60", name(3840, 2160, 60))
        assertNull(name(null, null))
    }

    @Test
    fun aReloadedPageLeavesNoOldLinks() {
        fun stream(token: String, seconds: Double) =
            media("https://cdn.example.com/v/a.m3u8?t=$token").copy(durationSec = seconds, height = 720)
        val old = stream("1", 60.0)
        val new = stream("2", 60.0)
        val other = stream("3", 900.0)
        val file = media("https://cdn.example.com/v/a.mp4?t=1").copy(kind = SniffedKind.Video, durationSec = 60.0)
        val left = with(MediaSniffer) { listOf(old, new, other, file).withoutOlderLinks(new.url) }
        assertEquals(listOf(new, other, file), left)
    }

    @Test
    fun theSecondServerOfAStreamIsNotListed() {
        val body =
            "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=900000,RESOLUTION=640x360\nhttps://a.example.com/360.m3u8\n" +
                "#EXT-X-STREAM-INF:BANDWIDTH=900000,RESOLUTION=640x360\nhttps://b.example.com/360.m3u8\n" +
                "#EXT-X-STREAM-INF:BANDWIDTH=1500000,RESOLUTION=640x360\nhttps://a.example.com/360-better.m3u8\n"
        val master = MediaParser.parseHlsMaster(masterUrl, body)!!
        assertEquals(listOf("https://a.example.com/360.m3u8", "https://a.example.com/360-better.m3u8"), master.playable.map { it.uri })
        assertTrue("https://b.example.com/360.m3u8" in master.partialUrls)
    }

    @Test
    fun aPlaylistOfPartsOfOneFileSaysItsSize() {
        val body =
            "#EXTM3U\n#EXT-X-MAP:URI=\"all.mp4\",BYTERANGE=\"900@0\"\n#EXTINF:4,\n#EXT-X-BYTERANGE:1000@900\nall.mp4\n" +
                "#EXTINF:4,\n#EXT-X-BYTERANGE:500@1900\nall.mp4\n"
        val details = MediaParser.parseHlsDetails("$body#EXT-X-ENDLIST")
        assertEquals(1500L, details.totalBytes)
        assertEquals("all.mp4", details.initPiece)
        assertNull(MediaParser.parseHlsDetails("$body#EXTINF:4,\nother.mp4\n").totalBytes)
    }

    @Test
    fun theKeyOfAnEncryptedPlaylistIsRead() {
        val withIv = "#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI=\"k\",IV=0x000102030405060708090A0B0C0D0E0F\n#EXTINF:4,\na.ts\n"
        assertEquals(List(16) { it.toByte() }, MediaParser.parseHlsDetails(withIv).key!!.iv.toList())
        val withoutIv = "#EXTM3U\n#EXT-X-MEDIA-SEQUENCE:258\n#EXT-X-KEY:METHOD=AES-128,URI=\"k\"\n#EXTINF:4,\na.ts\n"
        assertEquals(List<Byte>(14) { 0 } + listOf<Byte>(1, 2), MediaParser.parseHlsDetails(withoutIv).key!!.iv.toList())
        assertNull(MediaParser.parseHlsDetails("#EXTM3U\n#EXT-X-KEY:METHOD=NONE\n#EXTINF:4,\na.ts\n").key)
    }

    @Test
    fun theUsualBitrateCountsNotTheHighest() {
        val body = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=9000000,AVERAGE-BANDWIDTH=5000000,RESOLUTION=1920x1080,FRAME-RATE=59.940\nhd.m3u8\n"
        val variant = MediaParser.parseHlsVariants(body).single()
        assertEquals(5_000_000L, variant.bitrate)
        assertEquals(60, variant.framesPerSecond)
    }

    @Test
    fun linksInAnAnswerAreFound() {
        val json =
            """{"files":[{"q":"1080p","url":"https:\/\/cdn.a.com\/v\/1080.mp4?a=1\u0026b=2"},{"url":"https://cdn.a.com/v/720.mp4"},
            {"poster":"https://cdn.a.com/v/720.mp4.jpg"}],"hls":"https://cdn.a.com/m.m3u8","again":"https://cdn.a.com/v/720.mp4"}"""
        assertEquals(
            listOf("https://cdn.a.com/v/1080.mp4?a=1&b=2", "https://cdn.a.com/v/720.mp4", "https://cdn.a.com/m.m3u8"),
            MediaParser.linksIn(json),
        )
        assertTrue(MediaParser.linksIn("""{"ok":true}""").isEmpty())
    }

    @Test
    fun piecesOfStreamsAreRecognisedByTheirContent() {
        val ts = ByteArray(1000).also { for (i in it.indices step 188) it[i] = 0x47 }
        assertTrue(MediaParser.looksLikeMedia(ts))
        assertTrue(MediaParser.isPieceOfStream(ts, 1_500_000))
        assertTrue(!MediaParser.isPieceOfStream(ts, 900_000_000)) // a whole recording
        assertEquals(24, MediaParser.transportStreamStart(ByteArray(24) + ts))
        fun file(type: String) = ByteArray(4) + type.toByteArray() + ByteArray(40)
        assertTrue(MediaParser.isPieceOfStream(file("moof"), 5_000_000))
        assertTrue(!MediaParser.isPieceOfStream(file("ftyp"), 5_000_000))
    }

    @Test
    fun aVideoWithoutSoundIsRecognised() {
        fun full(type: String, payload: ByteArray) = box(type, 8 + payload.size, payload)
        fun track(type: String) = full("trak", full("hdlr", ByteArray(8) + type.toByteArray() + ByteArray(12)))
        val header = full("mvhd", ByteArray(12) + byteArrayOf(0, 0, 0, 10, 0, 0, 0, 50) + ByteArray(80))
        fun details(vararg tracks: ByteArray) =
            MediaParser.parseFileDetails(full("ftyp", ByteArray(8)) + full("moov", tracks.fold(header) { all, it -> all + it }))!!
        assertEquals(false, details(track("vide")).hasSound)
        assertEquals(true, details(track("vide"), track("soun")).hasSound)
        assertEquals(false, details(track("soun")).hasPicture)
        // The rest of the box is missing, and the sound may be in it.
        val start = full("ftyp", ByteArray(8)) + full("moov", header + track("vide") + track("soun")).dropLast(20).toByteArray()
        assertNull(MediaParser.parseFileDetails(start)!!.hasSound)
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
