package com.junkfood.seal.download

import com.junkfood.seal.download.Task.DownloadState
import com.junkfood.seal.download.Task.RestartableAction
import com.junkfood.seal.util.DownloadUtil.DownloadPreferences
import com.junkfood.seal.util.VideoInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskBackupTest {
    private fun entry(n: Int, state: DownloadState) =
        Task(url = "https://example.com/$n", preferences = DownloadPreferences.EMPTY, id = "$n") to
            Task.State(state, VideoInfo(id = "$n"), Task.ViewState(title = "Video $n"))

    private val queue =
        mapOf(
            entry(1, DownloadState.Idle),
            entry(2, DownloadState.Paused(RestartableAction.Download, progress = 0.4f)),
            entry(3, DownloadState.Canceled(RestartableAction.FetchInfo)),
        )

    @Test
    fun queueSurvivesSaving() {
        val restored = decodeTaskList(encodeTaskList(queue))
        assertEquals(queue.keys.map { it.id }, restored.keys.map { it.id })
        assertEquals(queue.values.toList(), restored.values.toList())
    }

    @Test
    fun aFileGoesOnAfterTheAppWasClosed() {
        val type = Task.TypeInfo.File("ROM.zip", pageUrl = "https://a.org/rom", sizeBytes = 4_360_974_012)
        val task = Task(url = "https://a.org/ROM.zip", type = type, preferences = DownloadPreferences.EMPTY)
        val state =
            Task.State(DownloadState.Paused(RestartableAction.Download, 0.3f), null, Task.ViewState(title = type.name))
        val (restored, restoredState) = decodeTaskList(encodeTaskList(mapOf(task to state))).entries.single()
        assertEquals(type, restored.type)
        assertEquals(state, restoredState)
        // The folder with what is loaded so far has the name of the id, also with a new link.
        assertEquals(task.id, restored.copy(url = "https://b.org/ROM.zip").id)
    }

    @Test
    fun oneBrokenTaskDoesNotLoseTheOthers() {
        val text = encodeTaskList(queue).replace("\"progress\":0.4", "\"progress\":\"x\"")
        val restored = decodeTaskList(text)
        assertEquals(listOf("1", "3"), restored.keys.map { it.id })
    }

    @Test
    fun unreadableTextGivesAnEmptyQueue() {
        assertTrue(decodeTaskList("").isEmpty())
        assertTrue(decodeTaskList("{broken").isEmpty())
    }

    @Test
    fun temporaryErrorsAreRetried() {
        assertTrue(isTransientError("ERROR: [Errno 104] Connection reset by peer"))
        assertTrue(isTransientError("HTTP Error 503: Service Unavailable"))
        assertTrue(isTransientError("ERROR: [TikTok] 1: Unable to download webpage: HTTP Error 403: Forbidden"))
        // Trying again makes a rate limit worse, and the others never succeed.
        assertTrue(!isTransientError("ERROR: [Instagram] x: HTTP Error 429: Too Many Requests"))
        assertTrue(!isTransientError("ERROR: [youtube] x: Private video"))
        assertTrue(!isTransientError(null))
    }

    @Test
    fun aQueueFromAnOlderVersionCanBeRead() {
        // 3.2.0 saved the last line of yt-dlp with a running task, and no link kind of a playlist item.
        val running = mapOf(entry(1, DownloadState.Running(taskId = "1", progress = 0.5f)))
        val old =
            encodeTaskList(running)
                .replace("\"progress\":0.5", "\"progress\":0.5,\"progressText\":\"50% of 10MiB\"")
        assertTrue(old.contains("progressText"))
        val state = decodeTaskList(old).values.single().downloadState as DownloadState.Running
        assertEquals(0.5f, state.progress)
        assertEquals(Stage.Starting, state.stage)
    }

    @Test
    fun tasksKeepTheOrderInWhichTheyWereAdded() {
        val tasks = List(100) { Task(url = "https://example.com/$it", preferences = DownloadPreferences.EMPTY) }
        assertEquals(tasks, tasks.shuffled().sorted())
    }

    @Test
    fun refusedDownloadsAreRecognized() {
        assertTrue(isDownloadRefused("ERROR: unable to download video data: HTTP Error 403: Forbidden"))
        assertTrue(isDownloadRefused("ERROR: aria2c exited with code 22"))
        assertTrue(isDownloadRefused("Error opening input: Server returned 403 Forbidden (access denied)"))
        // The page itself is blocked. A new link does not help.
        assertTrue(!isDownloadRefused("ERROR: [generic] Unable to download webpage: HTTP Error 403: Forbidden"))
        assertTrue(!isDownloadRefused("ERROR: unable to download video data: HTTP Error 404: Not Found"))
        assertTrue(!isDownloadRefused(null))
    }
}
