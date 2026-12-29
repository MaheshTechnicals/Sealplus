package com.junkfood.seal.ui.page.home

import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.download.DownloadGroup
import com.junkfood.seal.download.DownloadProgress
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.Task.DownloadState
import com.junkfood.seal.download.Task.RestartableAction.Download
import com.junkfood.seal.download.withGroup
import com.junkfood.seal.util.DownloadUtil.DownloadPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueEntryTest {
    private val playlist = DownloadGroup.create(DownloadGroup.Kind.Playlist, "Songs")

    private fun task(n: Int, state: DownloadState, group: DownloadGroup? = playlist) =
        Task(url = "https://a.b/$n", preferences = DownloadPreferences.EMPTY, id = "$n", group = group) to
            Task.State(state, null, Task.ViewState(title = "Video $n"))

    private fun running(progress: Float, speed: Long? = null) =
        DownloadState.Running(
            taskId = "",
            progress = progress,
            detail = DownloadProgress(percent = progress * 100, speed = speed),
        )

    private fun file(n: Int, url: Int = n) =
        DownloadedVideoInfo().copy(id = n, videoTitle = "Video $n", videoUrl = "https://a.b/$url").withGroup(playlist)

    @Test
    fun aPlaylistIsOneRowUntilAllOfItIsDone() {
        val first = task(1, DownloadState.Idle)
        val second = task(2, running(0.5f))
        // As the queue sorts them: what is loading comes first.
        val entries =
            listOf(second, task(9, DownloadState.Idle, group = null), first)
                .toQueueEntries(mapOf(playlist.id to listOf(file(7), file(8))))
        assertEquals(2, entries.size)
        val group = entries[0] as QueueEntry.Group
        assertEquals(listOf("1", "2"), group.tasks.map { it.first.id })
        assertEquals("Video 2", group.current.viewState.title)
        assertEquals(1 + 2 + 2, group.partCount)
        assertEquals(QueueEntry.Part.Buttons, group.part(0))
        assertEquals("2", group.part(2).key)
        assertEquals("file 8", group.part(4).key)
        assertEquals("9", (entries[1] as QueueEntry.Single).task.id)
        // Different rows of a list need different keys.
        assertEquals(group.partCount, List(group.partCount) { group.part(it).key }.toSet().size)
    }

    @Test
    fun oneThatIsLeftOverIsNoGroup() {
        val entries = listOf(task(1, DownloadState.Idle)).toQueueEntries(emptyMap())
        assertTrue(entries.single() is QueueEntry.Single)
    }

    @Test
    fun theCardCountsAllDownloads() {
        val summary =
            GroupSummary(
                listOf(running(0.5f, speed = 3_000), running(-1f, speed = 1_000), DownloadState.Idle),
                // Two subtitles of one video.
                listOf(file(1), file(2, url = 1), file(3)),
            )
        assertEquals(2, summary.done)
        assertEquals(5, summary.total)
        assertEquals(3, summary.current)
        assertEquals(0.5f, summary.progress, 0.001f)
        assertEquals(4_000L, summary.speed)
        assertTrue(summary.isRunning && summary.isWaiting)
        assertFalse(summary.isPaused)
    }

    @Test
    fun theCardSaysWhatFailed() {
        val summary =
            GroupSummary(listOf(DownloadState.Error(action = Download), DownloadState.Canceled(Download)), listOf(file(1)))
        assertEquals(1, summary.failed)
        assertEquals(1, summary.canceled)
        assertEquals(3, summary.total)
        assertFalse(summary.isRunning || summary.isWaiting || summary.isPaused)
        assertNull(summary.speed)
        // All done: the number does not go beyond the last one.
        assertEquals(1, GroupSummary(listOf(DownloadState.Completed("/a"))).current)
    }
}
