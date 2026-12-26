package com.junkfood.seal.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteAccessTest {
    @Test
    fun yt_dlpSaysWhatIsMissing() {
        val video =
            "ERROR: [vimeo] 1: This video is protected by a password, use the --video-password option"
        assertEquals(SiteAccess.Need.VideoPassword, SiteAccess.needOf(video))
        val login =
            "ERROR: [x] 1: This video is only available for registered users. " +
                "Use --username and --password, --netrc-cmd, or --netrc (x) to provide account credentials"
        assertEquals(SiteAccess.Need.Login, SiteAccess.needOf(login))
        assertNull(SiteAccess.needOf("ERROR: [x] 1: Use --cookies for the authentication"))
        assertNull(SiteAccess.needOf(null))
    }

    @Test
    fun anAccountIsForTheSiteAndAPasswordForTheVideo() {
        SiteAccess.setLogin("https://www.site.example/video/1?a=b c", "me", "secret")
        SiteAccess.setVideoPassword("https://vimeo.example/1", "open")
        val login = listOf("--username" to "me", "--password" to "secret")
        assertEquals(login, SiteAccess.optionsFor("https://site.example/other"))
        assertEquals(login, SiteAccess.optionsFor("https://m.site.example/3"))
        assertEquals(emptyList<Any>(), SiteAccess.optionsFor("https://site.example.org/1"))
        assertEquals(
            listOf("--video-password" to "open"),
            SiteAccess.optionsFor("https://vimeo.example/1"),
        )
        assertEquals(emptyList<Any>(), SiteAccess.optionsFor("https://vimeo.example/2"))
    }

    @Test
    fun aSearchIsNoLink() {
        for (text in listOf("ytsearch3:big buck bunny", "", "kaltura:1:2", "http://", "[x]")) {
            assertEquals(emptyList<Any>(), SiteAccess.optionsFor(text))
            assertFalse(SiteAccess.isBrowserOnly(text))
        }
    }

    @Test
    fun aSiteForBrowsersIsRemembered() {
        assertFalse(SiteAccess.isBrowserOnly("https://browser.example/1"))
        assertTrue(SiteAccess.setBrowserOnly("https://www.browser.example/1"))
        assertFalse(SiteAccess.setBrowserOnly("https://browser.example/2"))
        assertTrue(SiteAccess.isBrowserOnly("https://browser.example/3?a=b"))
    }

    @Test
    fun secretsAreNotInTheLog() {
        val command = listOf("--username", "me", "--password", "secret", "-f", "ba", "https://a.b/")
        assertEquals(
            listOf("--username", "***", "--password", "***", "-f", "ba", "https://a.b/"),
            SiteAccess.withoutSecrets(command),
        )
    }
}
