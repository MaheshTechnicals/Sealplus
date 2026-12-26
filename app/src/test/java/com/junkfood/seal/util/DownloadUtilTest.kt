package com.junkfood.seal.util

import com.junkfood.seal.util.DownloadUtil.fitsInMp4
import com.junkfood.seal.util.DownloadUtil.withCopyNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadUtilTest {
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
}
