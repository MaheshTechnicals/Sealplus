package com.junkfood.seal.util

import com.junkfood.seal.ui.page.videolist.TypeFilter
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FileKindTest {
    @Test
    fun theEndingSaysWhatAFileIs() {
        mapOf(
                "Movie.MP4" to FileKind.Video,
                "song.opus" to FileKind.Audio,
                "Movie.en.srt" to FileKind.Subtitles,
                "shot.PNG" to FileKind.Image,
                "Lunaris-AOSP-onyx-OFFICIAL-3.15-GMS-2026123118.zip" to FileKind.Archive,
                "backup.tar.gz" to FileKind.Archive,
                "disk.iso" to FileKind.Archive,
                "app-release.apk" to FileKind.App,
                "setup.exe" to FileKind.App,
                "Report 2026.pdf" to FileKind.Document,
                "firmware.bin" to FileKind.Other,
                "README" to FileKind.Other,
                "content://com.android.externalstorage.documents/tree/1-2%3AA/document/1-2%3AA%2From.zip" to
                    FileKind.Archive,
            )
            .forEach { (name, kind) -> assertEquals(name, kind, FileKind.of(name)) }
    }

    @Test
    fun eachFileHasOneFilter() {
        listOf("a.mp4" to TypeFilter.Video, "a.mp3" to TypeFilter.Audio, "a.zip" to TypeFilter.Files, "a.bin" to TypeFilter.Files)
            .forEach { (path, filter) ->
                assertEquals(path, listOf(filter), TypeFilter.entries.filter { it.matches(path) })
            }
        // They are shown with their video.
        assertTrue(TypeFilter.entries.none { it.matches("a.srt") })
    }

    @Test
    fun theNameInTheAddressIsKept() {
        val mirror = "https://excellmedia.dl.sourceforge.net/project/x/onyx/Lunaris-3.15-2026123118.zip?viasf=1&st=3M_g"
        assertEquals("Lunaris-3.15-2026123118.zip", fileNameIn(mirror, "application/octet-stream"))
        assertEquals("app.apk", fileNameIn("https://a.org/app.apk", "application/octet-stream"))
        assertEquals("app.apk", fileNameIn("https://a.org/app.apk", "application/zip"))
        assertEquals("My file.7z", fileNameIn("https://a.org/My%20file.7z/", ""))
        assertEquals("firmware.trx", fileNameIn("https://a.org/firmware.trx", "application/octet-stream; charset=x"))
    }

    @Test
    fun theNameOfAPageIsNoFileName() {
        assertNull(fileNameIn("https://a.org/download.php?id=5", "application/zip"))
        assertNull(fileNameIn("https://a.org/get/5", "application/zip"))
        assertNull(fileNameIn("https://a.org/v1.2", "application/octet-stream"))
        // The type says more than this ending.
        assertNull(fileNameIn("https://a.org/paper.final", "application/pdf"))
        assertNull(fileNameIn("blob:https://a.org/1-2", ""))
    }

    @Test
    fun theEndingStaysWhateverTheUserTypes() {
        assertEquals("My ROM.zip", safeFileNameWith("My ROM", "zip"))
        assertEquals("My ROM.zip", safeFileNameWith("My ROM.ZIP", "zip"))
        assertEquals("a_b.pdf", safeFileNameWith("a/b.pdf", "pdf"))
        assertEquals("backup.tar.gz", safeFileNameWith("backup.tar.gz", "gz"))
        assertEquals("README", safeFileNameWith("README", ""))
    }

    @Test
    fun ytDlpGetsALinkAndNoUnknownEnding() {
        val info = Json.parseToJsonElement(DownloadUtil.infoOfFile("https://a.org/a.zip?b=\"1\"", "ह \"a\".zip", 5_000_000_000)).jsonObject
        assertEquals("https://a.org/a.zip?b=\"1\"", info["url"]!!.jsonPrimitive.content)
        assertEquals("unknown_video", info["ext"]!!.jsonPrimitive.content)
        assertEquals("5000000000", info["known_size"]!!.jsonPrimitive.content)
        // Also with one connection, a page that comes instead of the file is an error.
        assertEquals("true", info["is_file"]!!.jsonPrimitive.content)
        assertFalse("known_size" in DownloadUtil.infoOfFile("https://a.org/a.zip", "a.zip", null))
        // With it, yt-dlp would look for a video on the page after an error.
        assertFalse("webpage_url" in info)
    }

    @Test
    fun anUnfinishedFileIsNotCountedAsComplete() {
        val folder = Files.createTempDirectory("parts").toFile()
        val mb = 1024 * 1024L
        RandomAccessFile(File(folder, "ROM.zip.part"), "rw").use { it.setLength(7 * mb) }
        File(folder, "ROM.zip.part-done").writeText("%020d\n".format(7 * mb) + "1010")
        File(folder, "info.txt").writeText("12345")
        with(DownloadUtil) { assertEquals(4 * mb + 5, folder.sizeOfAllFiles()) }
        // The last part is smaller than the others.
        File(folder, "ROM.zip.part-done").writeText("%020d\n".format(7 * mb) + "1111")
        with(DownloadUtil) { assertEquals(7 * mb + 5, folder.sizeOfAllFiles()) }
        folder.deleteRecursively()
    }

    @Test
    fun namesAreNoTemplates() {
        assertEquals("100%% of \$\$HOME.zip", DownloadUtil.templateOf("100% of \$HOME.zip"))
    }

    @Test
    fun aRefusedLinkIsNoConnectionProblem() {
        val error = "ERROR: unable to download video data: "
        assertTrue(DownloadUtil.isLinkRefused(error + "HTTP Error 403: Forbidden"))
        assertTrue(DownloadUtil.isLinkRefused(error + "HTTP Error 410: Gone"))
        assertTrue(DownloadUtil.isLinkRefused(error + "The site sent a page instead of the file: Link expired"))
        assertTrue(DownloadUtil.isLinkRefused("ERROR: aria2c exited with code 22"))
        // No space left
        assertFalse(DownloadUtil.isLinkRefused("ERROR: aria2c exited with code 9"))
        assertFalse(DownloadUtil.isLinkRefused(error + "HTTP Error 503: Service Unavailable"))
        assertFalse(DownloadUtil.isLinkRefused(error + "timed out"))
        assertFalse(DownloadUtil.isLinkRefused(null))
    }
}
