package com.junkfood.seal.util

import com.junkfood.seal.util.DownloadUtil.fitsInMp4
import com.junkfood.seal.util.DownloadUtil.withCopyNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadUtilTest {
    private fun sorterOf(change: DownloadUtil.DownloadPreferences.() -> DownloadUtil.DownloadPreferences) =
        with(DownloadUtil) { DownloadUtil.DownloadPreferences.EMPTY.change().toFormatSorter() }

    @Test
    fun videoPreset_resolutionComesBeforeTheCodec() {
        assertEquals("res,fps,proto,vcodec:vp9.2", sorterOf { copy(videoFormat = FORMAT_QUALITY) })
        assertEquals(
            "res:1080,fps,proto,vcodec:av01",
            sorterOf {
                copy(videoFormat = FORMAT_QUALITY, videoResolution = 3, supportAv1HardwareDecoding = true)
            },
        )
        assertEquals(
            "vcodec:h264,res:720,acodec:aac",
            sorterOf { copy(videoFormat = FORMAT_COMPATIBILITY, videoResolution = 4) },
        )
    }

    @Test
    fun audioPreset_originalLanguageComesBeforeTheBitrate() {
        assertEquals("lang", sorterOf { copy(extractAudio = true) })
        assertEquals(
            "lang,acodec:aac,abr~128",
            sorterOf {
                copy(
                    extractAudio = true,
                    useCustomAudioPreset = true,
                    audioFormat = M4A,
                    audioQuality = MEDIUM,
                )
            },
        )
        // The dialog hides format and quality while converting, so they must not count.
        assertEquals(
            "lang",
            sorterOf {
                copy(
                    extractAudio = true,
                    useCustomAudioPreset = true,
                    convertAudio = true,
                    audioConvertFormat = CONVERT_MP3,
                    audioQuality = LOW,
                )
            },
        )
    }

    @Test
    fun formatList_originalSoundIsFirst() {
        val dubbed = Format(formatId = "251-1", languagePreference = -1)
        val original = Format(formatId = "140-0", languagePreference = 10)
        val described = Format(formatId = "251-2", languagePreference = -10)
        assertEquals(
            listOf(original, dubbed, described),
            listOf(dubbed, described, original).originalSoundFirst(),
        )
        val single = listOf(Format(formatId = "251"), Format(formatId = "140"))
        assertEquals(single, single.originalSoundFirst())
    }

    @Test
    fun totalSize_isUnknownWhenOnePartIs() {
        val picture = Format(tbr = 800.0)
        assertEquals(10_000_000.0, listOf(picture).totalSize(100.0))
        assertEquals(12_000_000.0, listOf(picture, Format(fileSize = 2_000_000.0)).totalSize(100.0))
        assertEquals(null, listOf(picture, Format()).totalSize(100.0))
        assertEquals(null, listOf(picture).totalSize(0.0))
    }

    @Test
    fun playlistEntries_ofAChannelAreAllItsVideos() {
        val video = PlaylistEntry(type = "url", url = "https://youtu.be/a")
        val tab = PlaylistEntry(type = "playlist", entries = listOf(video, video.copy(url = "x:1")))
        assertEquals(listOf("https://youtu.be/a", null, "https://youtu.be/a"), listOf(tab, video).flattened().map { it.ownLink })
    }

    @Test
    fun averageSpeed_countsOnlyWhatThisRunHasDownloaded() {
        assertEquals(8_000_000, DownloadUtil.averageSpeed(560_000_000, 0, 70_000))
        assertEquals(1_000, DownloadUtil.averageSpeed(100_000, 90_000, 10_000))
        assertEquals(-1, DownloadUtil.averageSpeed(0, 0, 70_000))
        assertEquals(-1, DownloadUtil.averageSpeed(100_000, 0, 0))
    }

    @Test
    fun youtubeArguments_areOneTextBecauseYtDlpKeepsOnlyTheLast() {
        val plain = DownloadUtil.DownloadPreferences.EMPTY
        val captions = plain.copy(downloadSubtitle = true, autoSubtitle = true)
        with(DownloadUtil) {
            assertEquals(null, plain.youtubeArguments(avoidRefusedClient = false))
            assertEquals(
                "youtube:player_client=default,-visionos",
                plain.youtubeArguments(avoidRefusedClient = true),
            )
            assertEquals(
                "youtube:skip=translated_subs",
                captions.youtubeArguments(avoidRefusedClient = false),
            )
            assertEquals(
                "youtube:skip=translated_subs;player_client=default,-visionos",
                captions.youtubeArguments(avoidRefusedClient = true),
            )
        }
    }

    @Test
    fun cookieDomain_coversAllSubdomainsOfTheSite() {
        assertEquals(".youtube.com", DownloadUtil.cookieDomain("https://m.youtube.com/feed"))
        assertEquals(".facebook.com", DownloadUtil.cookieDomain("https://www.facebook.com"))
        assertEquals(".instagram.com", DownloadUtil.cookieDomain("instagram.com/accounts/login"))
        assertEquals(".bbc.co.uk", DownloadUtil.cookieDomain("https://account.bbc.co.uk/"))
        assertEquals("", DownloadUtil.cookieDomain("not a url"))
    }

    @Test
    fun netscapeCookies_keepHttpOnlyLoginCookies() {
        val text =
            "# Netscape HTTP Cookie File\n" +
                "#HttpOnly_.instagram.com\tTRUE\t/\tTRUE\t0\tsessionid\tsecret\n" +
                ".instagram.com\tTRUE\t/\tTRUE\t0\tcsrftoken\tabc\n" +
                "# a comment\twith a tab\n"
        val cookies = DownloadUtil.parseCookieContent("https://www.instagram.com", text)
        assertEquals(listOf("sessionid", "csrftoken"), cookies.map { it.name })
        assertEquals(".instagram.com", cookies.first().domain)
    }

    @Test
    fun oldWebCodecsAreNotForcedIntoMp4() {
        assertTrue(VideoInfo(vcodec = "vp09.00.51.08").fitsInMp4())
        assertTrue(VideoInfo(vcodec = null).fitsInMp4())
        assertFalse(VideoInfo(vcodec = "vp8").fitsInMp4())
        assertFalse(VideoInfo(requestedFormats = listOf(Format(vcodec = "vp8.0"))).fitsInMp4())
    }

    @Test
    fun aFileOfAnotherAppGetsANumberOnce() {
        val message = "ERROR: Postprocessing: Error opening input files: Permission denied"
        assertTrue(DownloadUtil.isUnreadableOldFile(message))
        assertFalse(DownloadUtil.isUnreadableOldFile("ERROR: [youtube] x: Private video"))

        val numbered = DownloadUtil.OUTPUT_TEMPLATE_ID.withCopyNumber()
        assertEquals("%(title).200B [%(id)s] (2).%(ext)s", numbered)
        assertEquals(numbered, numbered.withCopyNumber())
    }

    @Test
    fun urlsAreFoundWithTheirBrackets() {
        assertEquals(
            listOf("https://commons.wikimedia.org/wiki/File:Foo_(bar).webm"),
            findURLsFromString("Look: https://commons.wikimedia.org/wiki/File:Foo_(bar).webm!"),
        )
        assertEquals(listOf("Https://example.com/a"), findURLsFromString("(Https://example.com/a)"))
        assertEquals("1:00:00", 3600.toDurationText())
    }

    @Test
    fun liveChatIsOnlyDownloadedWhenAskedFor() {
        assertEquals("en.*,ja,-live_chat", DownloadUtil.withoutLiveChat("en.*,ja"))
        assertEquals("all,-live_chat", DownloadUtil.withoutLiveChat("all"))
        assertEquals("en,live_chat", DownloadUtil.withoutLiveChat("en,live_chat"))
    }

    @Test
    fun aRefusedFormatIsReplacedByAnotherOne() {
        val picture = Format(formatId = "229", ext = "mp4", height = 240.0, vcodec = "avc1")
        val sound = Format(formatId = "140-0", language = "en-US", vcodec = "none", acodec = "mp4a")
        val sounds = "ba[language=en-US]/ba[language_preference>=10]/ba[language_preference>=5]/ba"
        val pictures = "bv[height=240][ext=mp4]/bv[height=240]/bv[height<=240]"
        assertEquals(
            "229+140-0/($pictures)+140-0/(229/$pictures)+($sounds)/b[height<=240]/b",
            DownloadUtil.formatSelector(listOf(picture, sound)),
        )
        assertEquals("140-0/$sounds/b", DownloadUtil.formatSelector(listOf(sound)))
        assertEquals("", DownloadUtil.formatSelector(emptyList()))
    }

    @Test
    fun onlyMarkedFormatsAreTested() {
        val info =
            VideoInfo(
                formats = listOf(Format(formatId = "229", needsTesting = true), Format(formatId = "133"))
            )
        with(DownloadUtil) {
            assertTrue(info.isUntested("229+140/(229/bv)+ba"))
            assertFalse(info.isUntested("133+140/(229/bv)+ba"))
            assertFalse(info.isUntested(""))
        }
    }
}
