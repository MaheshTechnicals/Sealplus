package com.junkfood.seal.util

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SavedVideoInfoTest {
    @get:Rule val folder = TemporaryFolder()

    private var time = System.currentTimeMillis()
    private val saved by lazy { SavedVideoInfo(File(folder.root, "video-info")) { time } }
    private val video = VideoInfo(originalUrl = "https://youtu.be/a", epoch = 100, type = "video")

    @Test
    fun aDownloadGetsExactlyWhatTheUserHasSeen() {
        assertNull(saved.find(video))
        saved.save(video, "{first}")
        saved.save(video.copy(epoch = 200), "{second}")
        assertEquals("{first}", saved.find(video)?.readText())
        assertNull(saved.find(video.copy(epoch = 300)))
        assertNull(saved.find(video.copy(originalUrl = "https://youtu.be/b")))
    }

    @Test
    fun oldLinksAreNotUsedAndNotKept() {
        saved.save(video, "{}")
        time += 31 * 60 * 1000L
        assertNull(saved.find(video))
        assertEquals(0, File(folder.root, "video-info").list()!!.size)
    }

    @Test
    fun playlistsAndLiveStreamsAreNotSaved() {
        for (info in listOf(
            video.copy(type = "playlist"),
            video.copy(liveStatus = "is_live"),
            video.copy(originalUrl = null),
            video.copy(epoch = null),
        )) {
            saved.save(info, "{}")
            assertNull(saved.find(info))
        }
    }
}
