package com.junkfood.seal.download

import com.junkfood.seal.database.objects.CommandTemplate
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.download.Task.RestartableAction.Download
import com.junkfood.seal.download.Task.RestartableAction.FetchInfo
import com.junkfood.seal.download.Task.TypeInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class QueuedStateTest {
    private val command = TypeInfo.CustomCommand(CommandTemplate(id = 1, name = "t", template = "-F"))

    @Test
    fun customCommandNeverWaitsForInfo() {
        // Retry after an error and Resume after a pause both restart at Download.
        assertEquals(Idle, queuedState(command, hasInfo = false, action = Download))
        assertEquals(Idle, queuedState(command, hasInfo = true, action = Download))
    }

    @Test
    fun downloadWithInfoSkipsFetching() {
        assertEquals(ReadyWithInfo, queuedState(TypeInfo.URL, hasInfo = true, action = Download))
        assertEquals(ReadyWithInfo, queuedState(TypeInfo.Playlist(2), hasInfo = true, action = Download))
    }

    @Test
    fun downloadWithoutInfoFetchesItAgain() {
        assertEquals(Idle, queuedState(TypeInfo.URL, hasInfo = false, action = Download))
        assertEquals(Idle, queuedState(TypeInfo.URL, hasInfo = true, action = FetchInfo))
    }
}
