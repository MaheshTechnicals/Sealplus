package com.junkfood.seal.util

import org.junit.Assert.assertEquals
import org.junit.Test

class YtDlpProcessTest {
    @Test
    fun `parent is read behind any program name`() {
        assertEquals(15440 to 15379, YtDlpProcess.parseStat("15440 (libaria2c.so) S 15379 450 0 0"))
        assertEquals(7 to 1, YtDlpProcess.parseStat("7 (a (b) c) S 1 450 0 0\n"))
    }

    @Test
    fun `only the programs of this run are found`() {
        // app 1 -> yt-dlp 10 -> aria2c 11, shell 12 -> ffmpeg 13; another yt-dlp 20 -> aria2c 21
        val parents = mapOf(1 to 0, 10 to 1, 11 to 10, 12 to 10, 13 to 12, 20 to 1, 21 to 20)
        assertEquals(setOf(11, 12, 13), YtDlpProcess.descendantsOf(10, parents).toSet())
        assertEquals(emptyList<Int>(), YtDlpProcess.descendantsOf(13, parents))
    }
}
