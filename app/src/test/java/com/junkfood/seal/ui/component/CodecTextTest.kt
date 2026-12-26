package com.junkfood.seal.ui.component

import org.junit.Assert.assertEquals
import org.junit.Test

class CodecTextTest {
    @Test
    fun aMissingPartIsLeftOut() {
        assertEquals("(opus)", codecText(vcodec = "none", acodec = "opus"))
        assertEquals("(vp9)", codecText(vcodec = "vp9", acodec = "none"))
        assertEquals("", codecText(vcodec = "none", acodec = null))
    }

    @Test
    fun codecsHaveTheirUsualNames() {
        assertEquals("(H264 AAC)", codecText(vcodec = "avc1.42001E", acodec = "mp4a.40.2"))
        assertEquals("(VP9)", codecText(vcodec = "vp09.00.40.08", acodec = "none"))
        assertEquals("(AV1 opus)", codecText(vcodec = "av01.0.08M.08", acodec = "opus"))
    }

    @Test
    fun soundTitleFitsOnACard() {
        assertEquals("English (US) original, medium", soundTitle("English (US) original (default), medium"))
        assertEquals("Spanish, low", soundTitle("Spanish, low"))
        assertEquals(null, soundTitle(null))
    }
}
