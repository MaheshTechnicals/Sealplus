package com.junkfood.seal.util

import com.junkfood.seal.util.FileUtil.takeUtf8Bytes
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FileUtilTempDirTest {
    private val root = createTempDirectory("sealplus").toFile()

    @After
    fun cleanUp() {
        root.deleteRecursively()
    }

    @Test
    fun safeFileName_replacesWhatAFileNameCannotHold() {
        assertEquals("a_b_c_ d.e", FileUtil.safeFileName("a/b:c? d.e"))
        assertEquals("_ideos", FileUtil.safeFileName("../\u0000ideos".removePrefix("../")))
        assertEquals("hidden", FileUtil.safeFileName(" ..hidden "))
        assertEquals("video", FileUtil.safeFileName(".."))
        assertEquals("video", FileUtil.safeFileName(" "))
    }

    @Test
    fun safeFileName_fitsTheLimitInAnyScript() {
        val name = FileUtil.safeFileName("क".repeat(300))
        assertEquals("क".repeat(60), name)
    }

    @Test
    fun takeUtf8Bytes_doesNotCutCharacters() {
        assertEquals("abc", "abc".takeUtf8Bytes(10))
        assertEquals("ab", "abc".takeUtf8Bytes(2))
        assertEquals("क", "कख".takeUtf8Bytes(5))
        assertEquals("a", "a😀".takeUtf8Bytes(4))
        assertEquals("a😀", "a😀b".takeUtf8Bytes(5))
    }

    @Test
    fun copyAllThenDelete_deletesSourceWhenEveryCopySucceeds() {
        val source = File(root, "id").apply { mkdirs() }
        File(source, "a.mp4").writeText("a")
        File(source, "b.srt").writeText("b")

        val result = FileUtil.copyAllThenDelete(source, copy = { it.name }, undo = {})

        assertEquals(setOf("a.mp4", "b.srt"), result.getOrThrow().toSet())
        assertFalse(source.exists())
    }

    @Test
    fun copyAllThenDelete_keepsSourceAndUndoesCopiesWhenOneFails() {
        val source = File(root, "id").apply { mkdirs() }
        listOf("a.mp4", "b.mp4", "c.mp4").forEach { File(source, it).writeText(it) }
        val copied = mutableSetOf<String>()

        val result =
            FileUtil.copyAllThenDelete(
                source,
                copy = {
                    if (copied.size == 2) throw IOException("card full")
                    it.name.also { name -> copied += name }
                },
                undo = { copied -= it },
            )

        assertEquals("card full", result.exceptionOrNull()?.message)
        assertEquals(emptySet<String>(), copied)
        assertEquals(setOf("a.mp4", "b.mp4", "c.mp4"), source.list()?.toSet())
    }

    @Test
    fun rescueBlockedFile_savesTheFinishedDownloadUnderAFreeName() {
        val temp = File(root, "tmp").apply { mkdirs() }
        val target = File(root, "Audio/Λόγος [id].opus").apply { parentFile!!.mkdirs() }
        target.writeText("old")
        File(target.parentFile, "Λόγος [id] (1).opus").writeText("old too")
        File(temp, target.name).writeText("new")
        // The text from GitHub issue #50.
        val message =
            "WARNING: Replacing existing file \"${target.path}\"\n" +
                "ERROR: [Errno 2] No such file or directory: '${target.path}'"

        val saved = DownloadUtil.rescueBlockedFiles(message, temp).single()

        assertEquals("Λόγος [id] (2).opus", saved.name)
        assertEquals("new", saved.readText())
        assertEquals("old", target.readText())
    }

    @Test
    fun rescueBlockedFiles_savesTheVideoWhenItsThumbnailWasBlocked() {
        val temp = File(root, "tmp").apply { mkdirs() }
        val oldThumbnail = File(root, "Movie.png").apply { writeText("old") }
        listOf("Movie.png", "Movie.en.srt", "Movie.mp4").forEach { File(temp, it).writeText(it) }
        val message =
            "WARNING: Replacing existing file \"${oldThumbnail.path}\"\n" +
                "ERROR: [Errno 2] No such file or directory: '${oldThumbnail.path}'"

        val saved = DownloadUtil.rescueBlockedFiles(message, temp)

        assertEquals(listOf("Movie.mp4"), saved.map { it.name })
        assertEquals("Movie.mp4", File(root, "Movie.mp4").readText())
        assertEquals("Movie.png", File(root, "Movie (1).png").readText())
        assertTrue(File(root, "Movie.en.srt").exists())
        assertEquals("old", oldThumbnail.readText())
    }

    @Test
    fun rescueBlockedFiles_leavesAnUnfinishedDownloadAlone() {
        val temp = File(root, "tmp").apply { mkdirs() }
        File(temp, "a.png").writeText("x")
        File(temp, "a.mp4.part").writeText("half")
        val message = "Replacing existing file \"${root.path}/a.png\"\nERROR: [Errno 2] No such file"
        assertTrue(DownloadUtil.rescueBlockedFiles(message, temp).isEmpty())
        assertTrue(File(temp, "a.png").exists())
    }

    @Test
    fun rescueBlockedFile_ignoresOtherErrors() {
        val temp = File(root, "tmp").apply { mkdirs() }
        File(temp, "a.mp4.part").writeText("half")
        assertTrue(DownloadUtil.rescueBlockedFiles("ERROR: HTTP Error 403: Forbidden", temp).isEmpty())
        assertTrue(File(temp, "a.mp4.part").exists())
    }

    @Test
    fun anIdThatIsTooLongForAFileName_doesNotStopTheApp() {
        // GitHub issue #55: the app crashed at every start.
        assertNull(FileUtil.findOldTempDir(root, "a1b2c3d4".repeat(60)))
        assertNull(FileUtil.findOldTempDir(root, "a\u0000b"))
        for (id in listOf("", " ", ".", "..", "../x", "a/b", "/", "missing")) {
            assertNull(id, FileUtil.findOldTempDir(root, id))
        }
        File(root, "abc").mkdirs()
        File(root, "file").writeText("x")
        assertEquals(File(root, "abc"), FileUtil.findOldTempDir(root, "abc"))
        assertNull(FileUtil.findOldTempDir(root, "file"))
    }

    @Test
    fun aLongIdIsCutInTheFileName() {
        with(DownloadUtil) {
            val template = "%(title).200B [%(id)s].%(ext)s"
            assertEquals(template, template.withShortId("dQw4w9WgXcQ"))
            assertEquals("%(title).200B [%(id).24B].%(ext)s", template.withShortId("x".repeat(300)))
            assertEquals("%(title)s.%(ext)s", "%(title)s.%(ext)s".withShortId("x".repeat(300)))
        }
    }
}
