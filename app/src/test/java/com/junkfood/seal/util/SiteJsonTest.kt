package com.junkfood.seal.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteJsonTest {
    @Test
    fun aListOfPicturesIsNoProblem() {
        // Niconico
        val list =
            SiteJson.decode<PlaylistResult>(
                """{"_type":"playlist","title":"T","entries":[{"id":"sm1","url":"https://a.b/1",
                "thumbnail":["https://a.b/s.jpg","https://a.b/l.jpg"],"duration":12}, null]}"""
            )
        assertEquals("https://a.b/s.jpg", list.entries!!.single().thumbnail)
        assertEquals(12.0, list.entries!!.single().duration)
    }

    @Test
    fun valuesOfAnotherTypeAreConvertedOrLeftOut() {
        val info =
            SiteJson.decode<VideoInfo>(
                """{"id":123,"title":"T","comment_count":3.0,"view_count":"many","duration":"61.5",
                "tags":["a",null,5],"uploader":{"name":"x"},"chapters":"none","unknown":[{}],
                "formats":[{"format_id":1,"height":"720","url":"https://a.b/1"},"broken"]}"""
            )
        assertEquals("123", info.id)
        assertEquals(3, info.commentCount)
        assertNull(info.viewCount)
        assertEquals(61.5, info.duration)
        assertEquals(listOf("a", "5"), info.tags)
        assertNull(info.uploader)
        assertNull(info.chapters)
        assertEquals("1", info.formats!!.single().formatId)
        assertEquals(720.0, info.formats!!.single().height)
    }

    @Test
    fun textThatIsNoJsonStaysAnError() {
        assertThrows(Exception::class.java) { SiteJson.decode<VideoInfo>("ERROR: no video") }
    }

    @Test
    fun unknownCodecsAreNoSound() {
        val video = Format(formatId = "1", ext = "mp4", videoExt = "mp4", audioExt = "none")
        assertTrue(video.containsVideo() && video.containsAudio())
        assertFalse(video.isAudioOnly() || video.isVideoOnly())
        val radio = Format(formatId = "2", ext = "mp3", acodec = "mp3", videoExt = "mp3")
        assertTrue(radio.isAudioOnly())
        val sound = Format(formatId = "3", ext = "mp4", vcodec = "none", videoExt = "none")
        assertTrue(sound.isAudioOnly() && sound.containsAudio())
        val silent = Format(formatId = "4", ext = "mp4", vcodec = "avc1", acodec = "none")
        assertTrue(silent.isVideoOnly() && silent.containsVideo())
        // Another picture is taken if a site refuses this one, not just a sound.
        assertTrue(DownloadUtil.formatSelector(listOf(video)).startsWith("1/bv*+ba"))
    }
}
