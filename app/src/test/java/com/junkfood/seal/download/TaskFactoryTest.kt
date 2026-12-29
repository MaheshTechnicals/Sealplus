package com.junkfood.seal.download

import com.junkfood.seal.util.DownloadUtil.DownloadPreferences
import com.junkfood.seal.util.Format
import com.junkfood.seal.util.PlaylistEntry
import com.junkfood.seal.util.PlaylistResult
import com.junkfood.seal.util.SubtitleFormat
import com.junkfood.seal.util.VideoInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskFactoryTest {
    private val info = VideoInfo(subtitles = mapOf("en" to listOf(SubtitleFormat(ext = "vtt"))))

    @Test
    fun pickedAutoCaptionsAreRequested() {
        val both = DownloadPreferences.EMPTY.withSubtitles(listOf("en", "hi"), info, false)
        assertTrue(both.downloadSubtitle)
        assertTrue(both.autoSubtitle)
        assertEquals("en,hi", both.subtitleLanguage)

        val manual = DownloadPreferences.EMPTY.withSubtitles(listOf("en"), info, false)
        assertFalse(manual.autoSubtitle)
    }

    @Test
    fun noPickedSubtitleMeansNone() {
        val settings = DownloadPreferences.EMPTY.copy(downloadSubtitle = true, autoSubtitle = true)
        val none = settings.withSubtitles(emptyList(), info, false)
        assertFalse(none.downloadSubtitle)
        assertFalse(none.autoSubtitle)
    }

    @Test
    fun suggestedFormatsAreTheOnesYtDlpPicked() {
        val video = Format(formatId = "136", height = 720.0)
        val audio = Format(formatId = "251")
        val best = Format(formatId = "137", height = 1080.0)
        val merged = VideoInfo(formats = listOf(audio, video, best), requestedFormats = listOf(video, audio))
        assertEquals(listOf("136", "251"), merged.suggestedFormats().map { it.formatId })

        val single = VideoInfo(formats = listOf(video, best), formatId = "136")
        assertEquals(listOf(video), single.suggestedFormats())
        assertTrue(VideoInfo().suggestedFormats().isEmpty())
    }

    @Test
    fun playlistTasksStartInPlaylistOrder() {
        val playlist =
            PlaylistResult(entries = List(12) { PlaylistEntry(title = "Video ${it + 1}") })
        val tasks =
            TaskFactory.createWithPlaylistResult(
                    playlistUrl = "https://example.com/list",
                    indexList = listOf(10, 2, 12, 1),
                    playlistResult = playlist,
                    preferences = DownloadPreferences.EMPTY,
                )
                .shuffled()
                .sortedBy { it.task }
        assertEquals(
            listOf("Video 1", "Video 2", "Video 10", "Video 12"),
            tasks.map { it.state.viewState.title },
        )
    }

    @Test
    fun theVideosOfAPlaylistAreAGroup() {
        val playlist = PlaylistResult(title = "Songs", entries = List(3) { PlaylistEntry(title = "Video $it") })
        fun groups(vararg indexes: Int) =
            TaskFactory.createWithPlaylistResult("https://a.b", indexes.toList(), playlist, DownloadPreferences.EMPTY)
                .map { it.task.group }
        val group = groups(1, 2, 3).toSet().single()
        assertEquals("Songs", group?.title)
        assertEquals(DownloadGroup.Kind.Playlist, group?.kind)
        // Only one of them is a download like all others.
        assertEquals(listOf(null), groups(2))
    }

    @Test
    fun theFilesOfAPlaylistCanHaveNumbers() {
        val template = "%(title)s.%(ext)s"
        assertEquals("07 - %(title)s.%(ext)s", numberFile(template, index = 7, count = 49))
        assertEquals("007 - %(title)s.%(ext)s", numberFile(template, index = 7, count = 120))
        assertEquals("%(uploader)s/12 - %(title)s.%(ext)s", numberFile("%(uploader)s/$template", 12, 12))
        val own = "%(playlist_index)s %(title)s.%(ext)s"
        assertEquals(own, numberFile(own, 1, 9))

        val playlist = PlaylistResult(entries = listOf("X", "A", "B", "A").map { PlaylistEntry(title = it) })
        val preferences = DownloadPreferences.EMPTY.copy(outputTemplate = template)
        fun names(preferences: DownloadPreferences) =
            TaskFactory.createWithPlaylistResult("https://a.b", listOf(4, 3, 2), playlist, preferences)
                .map { it.task.preferences.outputTemplate }
        // The place in the playlist, also when some are left out.
        val numbered = names(preferences.copy(numberPlaylistFiles = true))
        assertEquals("03 - $template", numbered[1])
        // Of two with the same title, each keeps its ID as well.
        assertTrue(numbered[0].startsWith("02 - ") && "%(id)" in numbered[0])
        assertTrue(numbered[2].startsWith("04 - ") && "%(id)" in numbered[2])
        assertEquals(template, names(preferences)[1])
    }
}
