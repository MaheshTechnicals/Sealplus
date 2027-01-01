package com.junkfood.seal.ui.page.browser

import org.junit.Assert.assertFalse
import com.junkfood.seal.ui.common.chromeUserAgent
import com.junkfood.seal.ui.common.desktopUserAgent
import com.junkfood.seal.ui.page.settings.network.withoutSecondScheme
import java.io.File
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserPageHelpersTest {

    @Test
    fun toLoadableUrl_keepsFullUrls() {
        assertEquals("https://example.com/a?b=1", toLoadableUrl("https://example.com/a?b=1"))
        assertEquals("http://example.com", toLoadableUrl("http://example.com"))
    }

    @Test
    fun toLoadableUrl_addsSchemeToHosts() {
        assertEquals("https://example.com", toLoadableUrl("example.com"))
        assertEquals("https://example.com/path", toLoadableUrl("  example.com/path  "))
    }

    @Test
    fun toLoadableUrl_turnsTextIntoSearch() {
        assertEquals("https://www.google.com/search?q=hello+world", toLoadableUrl("hello world"))
    }

    @Test
    fun toLoadableUrl_blankGoesHome() {
        assertEquals("https://www.google.com", toLoadableUrl("   "))
    }

    @Test
    fun cleanBaseName_removesExtensionAndPathCharacters() {
        assertEquals("240P_1000K_41863125", cleanBaseName("240P_1000K_41863125.mp4"))
        assertEquals("a_b_c_", cleanBaseName("a/b:c?.mp4"))
    }

    @Test
    fun cleanBaseName_fallsBackToVideo() {
        assertEquals("video", cleanBaseName(""))
        assertEquals("video", cleanBaseName(".mp4"))
    }

    @Test
    fun cleanBaseName_keepsDotsInTitles() {
        assertEquals("Episode 1. The Start", cleanBaseName("Episode 1. The Start"))
        assertEquals("Mr. Robot S01E01 vs. fsociety", cleanBaseName("Mr. Robot S01E01 vs. fsociety"))
        assertEquals("hack__SIGN", cleanBaseName(".hack//SIGN"))
    }

    @Test
    fun cleanBaseName_fitsTheFileNameLimitInAnyScript() {
        val hindi = cleanBaseName("नमस्ते दुनिया ".repeat(40))
        assertTrue(hindi.toByteArray().size in 150..180)
        assertTrue("नमस्ते दुनिया ".repeat(40).startsWith(hindi))
        val emoji = cleanBaseName("😀".repeat(100))
        assertEquals("😀".repeat(45), emoji)
    }

    @Test
    fun toLoadableUrl_knowsLocalhost() {
        assertEquals("https://localhost:8080/a", toLoadableUrl("localhost:8080/a"))
        assertTrue(toLoadableUrl("localhost and more").startsWith("https://www.google.com/search"))
    }

    @Test
    fun refererFollowsTheBrowserRules() {
        val frame = "https://player.example.com/embed/1?a=b#t"
        assertEquals("https://player.example.com/embed/1?a=b", PageScript.refererFor(frame, "https://player.example.com/v.mp4"))
        assertEquals("https://player.example.com/", PageScript.refererFor(frame, "https://cdn.example.com/v.mp4"))
        assertEquals("", PageScript.refererFor(frame, "http://cdn.example.com/v.mp4"))
        assertEquals("", PageScript.refererFor("about:blank", "https://cdn.example.com/v.mp4"))
    }

    @Test
    fun aPageCannotSpeakForAnotherSite() {
        assertEquals("https://a.com/x", PageScript.trustedFrameUrl("https://a.com/x", "https://a.com"))
        assertEquals("https://a.com/", PageScript.trustedFrameUrl("about:srcdoc", "https://a.com"))
        assertEquals(null, PageScript.trustedFrameUrl("https://bank.com/", "https://a.com"))
        assertEquals(null, PageScript.trustedFrameUrl("http://a.com/", "https://a.com"))
        assertEquals(null, PageScript.trustedFrameUrl("about:blank", "null"))
    }

    @Test
    fun aWebsiteCannotReachTheLocalNetwork() {
        val page = "https://example.com/"
        listOf("http://192.168.1.1/x.m3u8", "http://10.0.0.5/", "http://172.20.1.1/", "http://127.0.0.1:8080/", "http://localhost/a", "http://[::1]/", "http://nas.local/v.mp4")
            .forEach { assertTrue(it, !BrowserHttp.mayPageRequest(it, page)) }
        listOf("https://cdn.example.com/v.mp4", "http://172.32.1.1/v.mp4", "http://100.1.2.3/v.mp4", "https://10tv.com/v.mp4")
            .forEach { assertTrue(it, BrowserHttp.mayPageRequest(it, page)) }
        // The user has opened the page of a media server at home.
        assertTrue(BrowserHttp.mayPageRequest("http://192.168.1.1:9000/v.mp4", "http://192.168.1.1/"))
    }

    @Test
    fun fileNameComesFromTheServer() {
        assertEquals("Report 2026 €.xlsx", nameFromDisposition("attachment; filename*=UTF-8''Report%202026%20%E2%82%AC.xlsx"))
        assertEquals("a+b.zip", nameFromDisposition("attachment; filename=\"x.zip\"; filename*=utf-8'en'a+b.zip"))
        assertEquals("My Movie.mp4", nameFromDisposition("attachment; filename=\"My Movie.mp4\""))
        assertEquals("plain.pdf", nameFromDisposition("attachment; filename=plain.pdf"))
        assertEquals("passwd", nameFromDisposition("attachment; filename=\"../../etc/passwd\""))
        assertEquals(null, nameFromDisposition("inline"))
    }

    @Test
    fun aFilmFromAStorageSiteStartsAtOnce() {
        val film = FileToDownload("https://a.org/get?id=1", "Film.2026.1080p.mkv", sizeBytes = 2_000_000_000)
        assertEquals(true, film.isWholeMedia)
        // For these, something has to be found out first, or they are no media.
        val others = listOf(film.copy(sizeBytes = null), film.copy(name = "Film.2026.1080p"), film.copy(name = "list.m3u8"), film.copy(name = "a.zip"))
        assertEquals(List(4) { false }, others.map { it.isWholeMedia })
    }

    @Test
    fun userAgentIsThatOfChrome() {
        val chrome = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/149.0.0.0 Mobile Safari/537.36"
        val reduced = "Mozilla/5.0 (Linux; Android 10; K; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/149.0.0.0 Mobile Safari/537.36"
        // Before Android 17, WebView names the phone and the exact version. Chrome does not.
        val full = "Mozilla/5.0 (Linux; Android 16; 23021RAA2Y Build/BP2A.250605.031.A3; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/149.0.7827.91 Mobile Safari/537.36"
        assertEquals(chrome, chromeUserAgent(reduced))
        assertEquals(chrome, chromeUserAgent(full))
        assertEquals(chrome, chromeUserAgent(chrome))
        assertEquals("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/149.0.0.0 Safari/537.36", desktopUserAgent(chrome))
    }

    @Test
    fun userAgentOfATabletAndOfOldWebViews() {
        assertEquals(
            "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/149.0.0.0 Safari/537.36",
            chromeUserAgent("Mozilla/5.0 (Linux; Android 15; SM-X710 Build/AP3A; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/149.0.7827.91 Safari/537.36"),
        )
        // Chrome 95 still named the phone, but never its build.
        assertEquals(
            "Mozilla/5.0 (Linux; Android 8.1.0; Moto G) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/95.0.4638.74 Mobile Safari/537.36",
            chromeUserAgent("Mozilla/5.0 (Linux; Android 8.1.0; Moto G Build/OPM1.171019.011; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/95.0.4638.74 Mobile Safari/537.36"),
        )
    }

    @Test
    fun anAddressPastedAfterTheSchemeIsUnderstood() {
        assertEquals("https://example.com", "https://https://example.com".withoutSecondScheme())
        assertEquals("http://example.com/a", "https://http://example.com/a ".withoutSecondScheme())
        assertEquals("https://example.com/?u=https://b.com", "https://example.com/?u=https://b.com".withoutSecondScheme())
    }

    @Test
    fun signInWindowsAreOpenedWithoutAQuestion() {
        assertTrue(isSignIn("https://accounts.google.com/o/oauth2/v2/auth?client_id=1"))
        assertTrue(!isSignIn("http://accounts.google.com/"))
        assertTrue(!isSignIn("https://accounts.google.com.evil.example/"))
        assertTrue(!isSignIn("https://example.com/?u=https://accounts.google.com/"))
    }

    @Test
    fun adHostsIncludeTheirSubdomainsOnly() {
        assertTrue(AdBlocker.isAdHost("ads.exoclick.com"))
        assertTrue(AdBlocker.isAdHost("DOUBLECLICK.net"))
        assertTrue(!AdBlocker.isAdHost("notexoclick.com"))
        assertTrue(!AdBlocker.isAdHost("example.com"))
        assertTrue(!AdBlocker.isAdHost(""))
    }

    @Test
    fun historyMovesAPageToTheTop() {
        val list = List(300) { SavedPage("https://a.com/$it", "Page $it") }
        val visited = list.withVisit(SavedPage("https://a.com/7", "New title"))
        assertEquals(SavedPage("https://a.com/7", "New title"), visited.first())
        assertEquals(300, visited.size)
        assertEquals(300, list.withVisit(SavedPage("https://b.com")).size)
    }

    @Test
    fun uniqueBaseName_addsNumberOnCollision() {
        val dir = createTempDirectory("browser-names").toFile()
        try {
            val dirs = listOf(dir)
            assertEquals("Movie", uniqueBaseName(dirs, "Movie"))
            File(dir, "Movie.mp4").createNewFile()
            assertEquals("Movie (2)", uniqueBaseName(dirs, "Movie"))
            File(dir, "Movie (2).mp4").createNewFile()
            assertEquals("Movie (3)", uniqueBaseName(dirs, "Movie"))
            assertEquals("movie (3)", uniqueBaseName(dirs, "movie"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun uniqueBaseName_checksEveryFolderAndQueuedNames() {
        val dir = createTempDirectory("browser-names").toFile()
        try {
            val sub = File(dir, "Generic").apply { mkdirs() }
            File(sub, "Movie.mp4").createNewFile()
            val dirs = listOf(dir, sub, File(dir, "missing"))
            assertEquals("Movie (2)", uniqueBaseName(dirs, "Movie"))
            assertEquals("Movie (3)", uniqueBaseName(dirs, "Movie", listOf("", "movie (2)")))
            assertEquals("Movie (2)", uniqueBaseName(emptyList(), "Movie", listOf("Movie")))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `the link of a video is not taken for its title`() {
        val url = "https://cdn.example.com/91/31/a-nice-video-720p.mp4?rs=269k&secure=t-s7=,17"
        assertTrue(isAddress("cdn.example.com/91/31/a-nice-video-720p.mp4?rs=269k&secure=t-s7=,17", url))
        assertTrue(isAddress(url, url))
        assertTrue(isAddress("cdn.example.com/91/31/a-nice-vid…", url))
        assertFalse(isAddress("A nice video", url))
        assertFalse(isAddress("AC/DC - Thunderstruck", url))
        assertFalse(isAddress("cdn.example.com", url))
    }
}
