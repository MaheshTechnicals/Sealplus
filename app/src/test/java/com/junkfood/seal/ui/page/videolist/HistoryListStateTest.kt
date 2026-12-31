package com.junkfood.seal.ui.page.videolist

import androidx.compose.ui.state.ToggleableState
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryListStateTest {
    private val files = (1..4).map { file(it) }

    @Test
    fun aLongPressStartsWithThatFile() {
        val state = HistoryListState()
        assertFalse(state.isSelecting)
        state.startSelecting(listOf(files[1]))
        assertTrue(state.isSelecting)
        assertEquals(listOf(files[1]), state.selectedOf(files))
        assertEquals(ToggleableState.Indeterminate, state.stateOf(files))
        // The next long press, on a playlist, adds its files.
        state.startSelecting(files.drop(2))
        assertEquals(files.drop(1), state.selectedOf(files))
    }

    @Test
    fun aTapChoosesAndAnotherOneTakesItBack() {
        val state = HistoryListState()
        state.toggle(listOf(files[0]))
        assertTrue(state.isSelected(files[0]))
        // Some of them are chosen: first all, then none.
        state.toggle(files)
        assertEquals(ToggleableState.On, state.stateOf(files))
        state.toggle(files)
        assertEquals(ToggleableState.Off, state.stateOf(files))
        assertEquals(ToggleableState.Off, state.stateOf(emptyList()))
    }

    @Test
    fun aFileThatLeftTheListIsNotDeleted() {
        val state = HistoryListState()
        state.startSelecting(files)
        state.keepOnly(files.take(2) + file(9))
        assertEquals(files.take(2), state.selectedOf(files))
        assertFalse(state.isSelected(file(9)))
        state.clearSelection()
        assertEquals(emptyList<DownloadedVideoInfo>(), state.selectedOf(files))
    }

    private fun file(id: Int) = DownloadedVideoInfo(id, "Title $id", "", "", "", "/a/$id.mp4", "")
}
