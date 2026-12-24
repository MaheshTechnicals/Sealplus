package com.junkfood.seal.ui.page

import com.junkfood.seal.ui.page.tools.appendNewUrls
import com.junkfood.seal.ui.page.tools.getBatchAudioFormat
import com.junkfood.seal.util.CONVERT_MP3
import com.junkfood.seal.util.DownloadUtil.DownloadPreferences
import com.junkfood.seal.util.M4A
import com.junkfood.seal.util.ThumbnailUtil
import com.junkfood.seal.util.nextFreeFile
import java.io.File
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolsHelpersTest {
    @Test
    fun pastingAddsNewLinksAndKeepsTheOldOnes() {
        val first = appendNewUrls("", listOf("https://e.com/1"))
        val both = appendNewUrls("$first\n", listOf("https://e.com/2", "https://e.com/1"))
        assertEquals("https://e.com/1\nhttps://e.com/2", both)
    }

    @Test
    fun batchSummaryMatchesTheDownload() {
        val best = DownloadPreferences.EMPTY.copy(audioFormat = M4A, useCustomAudioPreset = false)
        assertNull(getBatchAudioFormat(best))
        val custom = best.copy(useCustomAudioPreset = true)
        assertEquals("M4A", getBatchAudioFormat(custom))
        val converted = custom.copy(convertAudio = true, audioConvertFormat = CONVERT_MP3)
        assertEquals("MP3", getBatchAudioFormat(converted))
    }

    @Test
    fun exportsNeverOverwriteEachOther() {
        val dir = createTempDirectory("exports").toFile()
        try {
            assertEquals("Title.txt", nextFreeFile(dir, "Title", "txt").name)
            File(dir, "Title.txt").createNewFile()
            File(dir, "Title (1).txt").createNewFile()
            assertEquals("Title (2).txt", nextFreeFile(dir, "Title", "txt").name)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun onlyRealJpegDataCountsAsJpeg() {
        assertTrue(ThumbnailUtil.isJpeg(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())))
        assertFalse(ThumbnailUtil.isJpeg("RIFF....WEBP".toByteArray()))
        assertFalse(ThumbnailUtil.isJpeg(ByteArray(0)))
    }
}
