package com.junkfood.seal.ui.page.share

import org.junit.Assert.assertEquals
import org.junit.Test

class ShareLinkDialogTest {
    @Test
    fun theLinkIsShortButStillTellsWhichOneItIs() {
        assertEquals("youtu.be/abc", shortLink("https://youtu.be/abc?si=xyz"))
        assertEquals("youtube.com/watch?v=abc", shortLink("https://www.youtube.com/watch?v=abc"))
        assertEquals("m.youtube.com/playlist?list=PL1", shortLink("https://m.youtube.com/playlist?list=PL1#menu"))
        assertEquals("x.com/i/status/1", shortLink("https://x.com/i/status/1?s=46&t=abc"))
        assertEquals("example.com", shortLink("http://example.com/"))
    }
}
