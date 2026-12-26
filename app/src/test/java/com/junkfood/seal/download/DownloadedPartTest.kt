package com.junkfood.seal.download

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadedPartTest {
    private fun isSoundAfter(vararg lines: String) =
        DownloadedPart().apply { lines.forEach(::onLine) }.isSound

    private val folder = "/storage/emulated/0/Download/SealPlus/tmp/1"

    @Test
    fun theSecondFileOfAVideoIsItsSound() {
        val picture = "[download] Destination: $folder/A.f1 race [x].f614.mp4"
        val sound = "[download] Destination: $folder/A.f1 race [x].f251-drc.webm"
        assertEquals(false, isSoundAfter(picture))
        assertEquals(false, isSoundAfter(picture, "[download]  50.0% of 10MiB", picture))
        assertEquals(true, isSoundAfter(picture, sound))
        assertEquals(true, isSoundAfter(picture, sound, "[download]  50.0% of 10MiB"))
    }

    @Test
    fun aFinishedPictureIsKnownAfterResume() {
        val picture = "[download] $folder/A.f614.mp4 has already been downloaded"
        assertEquals(true, isSoundAfter(picture, "[download] Destination: $folder/A.f251.webm"))
    }

    @Test
    fun otherFilesDoNotCount() {
        val subtitles = "[download] Destination: $folder/A.en.vtt"
        val picture = "[download] Destination: $folder/A.f614.mp4"
        assertEquals(false, isSoundAfter(subtitles, picture))
        assertEquals(false, isSoundAfter("[download] Destination: $folder/A.mp4"))
    }
}
