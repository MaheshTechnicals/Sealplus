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
}
