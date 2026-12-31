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
        assertNull(SiteAccess.needOf(null))
    }

    @Test
    fun anAccountOfTheBrowserHelps() {
        val hint =
            "Use --cookies-from-browser or --cookies for the authentication. See  " +
                "https://github.com/yt-dlp/yt-dlp/wiki/FAQ#how-do-i-pass-cookies-to-yt-dlp  for how to manually pass cookies"
        for (reason in
            listOf(
                "[twitter] 1: NSFW tweet requires authentication",
                "[Instagram] a: You need to log in to access this content",
                "[youtube] a: Sign in to confirm you’re not a bot",
            )) {
            val need = SiteAccess.needOf("WARNING: something\nERROR: $reason. $hint")
            assertEquals(reason, SiteAccess.Need.SignIn, need)
            assertTrue(need!!.isAboutSignIn)
        }
        // Only the error counts, not a warning before it.
        assertNull(SiteAccess.needOf("WARNING: [x] $hint\nERROR: [x] 1: Video unavailable"))
        // X says this about a post without a video as well.
        val hidden = SiteAccess.needOf("ERROR: [twitter] 1: No video could be found in this tweet")
        assertEquals(SiteAccess.Need.MaybeSignIn, hidden)
        assertTrue(hidden!!.isAboutSignIn)
        assertFalse(SiteAccess.Need.Login.isAboutSignIn)
    }

    @Test
    fun theSignInIsWhereTheAccountIs() {
        assertEquals("https://x.com/", SiteAccess.signInPageOf("https://twitter.com/a/status/1?s=20#b"))
        assertEquals("https://x.com/", SiteAccess.signInPageOf("https://mobile.twitter.com/a/status/1"))
        assertEquals("https://x.com/", SiteAccess.signInPageOf("https://x.com/i/status/1"))
        assertEquals("https://www.youtube.com/", SiteAccess.signInPageOf("https://youtu.be/abc?si=1"))
        assertEquals("https://www.instagram.com/", SiteAccess.signInPageOf("https://www.instagram.com/reel/a/"))
        assertNull(SiteAccess.signInPageOf("ytsearch3:big buck bunny"))
        for (link in listOf("https://nottwitter.com/a", "https://twitter.community/a", "https://a.example/?u=https://twitter.com/b"))
            assertEquals(link, SiteAccess.currentAddress(link))
        assertEquals("https://x.com", SiteAccess.currentAddress("twitter.com"))
    }

    @Test
    fun oneAccountIsForTheWholeSite() {
        assertTrue(SiteAccess.hasSameAccount("https://music.youtube.com/watch?v=a", "https://www.youtube.com/"))
        assertTrue(SiteAccess.hasSameAccount("https://youtu.be/a", "https://m.youtube.com/"))
        assertTrue(SiteAccess.hasSameAccount("https://twitter.com/a/status/1", "https://x.com/"))
        assertTrue(SiteAccess.hasSameAccount("https://www.instagram.com/p/a", "instagram.com"))
        assertFalse(SiteAccess.hasSameAccount("https://x.com/a", "https://www.youtube.com/"))
        assertFalse(SiteAccess.hasSameAccount("ytsearch:a b", "ytsearch:c d"))

        assertFalse(SiteAccess.isSignedIn("https://signed.example/1"))
        SiteAccess.setSignedIn("https://www.signed.example/")
        assertTrue(SiteAccess.isSignedIn("https://signed.example/1"))
        assertFalse(SiteAccess.isSignedIn("https://other.example/1"))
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

    @Test
    fun youTubeNeverGetsTheUserAgentOfThePhone() {
        val links =
            listOf(
                "https://m.youtube.com/playlist?list=PL1#menu", "https://www.youtube.com/@a/videos",
                "https://youtu.be/abc", "https://music.youtube.com/watch?v=1", "ytsearch3:cats",
            )
        links.forEach { assertFalse(it, SiteAccess.mayBePhone(it)) }
        assertTrue(SiteAccess.mayBePhone("https://www.instagram.com/p/1"))
    }

    @Test
    fun aSiteWithAnotherPageForPhonesIsRemembered() {
        assertTrue(SiteAccess.isUnknownPage("ERROR: [soundcloud] Unable to extract client id; please report"))
        assertTrue(SiteAccess.isUnknownPage("ERROR: [youtube:tab] PL1: Unable to recognize tab page"))
        assertFalse(SiteAccess.isUnknownPage("ERROR: [x] 1: HTTP Error 404: Not Found"))
        assertFalse(SiteAccess.isUnknownPage(null))
        assertTrue(SiteAccess.mayBePhone("https://phone.example/1"))
        assertTrue(SiteAccess.setDesktopOnly("https://www.phone.example/1"))
        assertFalse(SiteAccess.setDesktopOnly("https://m.phone.example/2"))
        assertFalse(SiteAccess.mayBePhone("https://phone.example/3"))
    }
}
