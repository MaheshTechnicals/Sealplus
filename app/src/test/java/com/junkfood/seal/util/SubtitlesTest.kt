package com.junkfood.seal.util

import com.junkfood.seal.download.Stage
import com.junkfood.seal.download.StageTracker
import com.junkfood.seal.download.TaskFactory
import com.junkfood.seal.download.isTransientError
import com.junkfood.seal.util.DownloadUtil.DownloadPreferences
import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SubtitlesTest {
    @get:Rule val folder = TemporaryFolder()

    private val standard = "en.*,.*-orig"

    private fun video(written: List<String>, captions: List<String> = emptyList()): VideoInfo {
        fun list(codes: List<String>) = codes.associateWith { listOf(SubtitleFormat(ext = "vtt", name = "Name $it")) }
        return VideoInfo(subtitles = list(written), automaticCaptions = list(captions))
    }

    @Test
    fun captionsAreOnlyTakenWhenNobodyWroteSubtitles() {
        val both = video(listOf("en", "hi"), listOf("en-orig", "en", "fr"))
        assertEquals(setOf("en"), both.subtitlesToDownload(standard, includeAutoCaptions = false))
        val onlyCaptions = video(emptyList(), listOf("hi-orig", "hi", "en", "fr"))
        assertEquals(setOf("hi-orig", "en"), onlyCaptions.subtitlesToDownload(standard, false))
        val other = video(listOf("ta", "te"))
        assertEquals(emptySet<String>(), other.subtitlesToDownload(standard, false))
        assertEquals(listOf("Name ta", "Name te"), other.subtitleNames())
    }

    @Test
    fun theLanguageOfTheVideoIsFound() {
        fun sound(language: String, preference: Int) =
            Format(language = language, languagePreference = preference)
        val hindi =
            video(listOf("en", "hi", "fr"), listOf("hi-orig"))
                .copy(formats = listOf(sound("en-US", -1), sound("hi", 10), Format()))
        assertEquals(setOf("en", "hi"), hindi.subtitlesToDownload(standard, false))
        assertEquals(setOf("en", "hi"), hindi.subtitlesToDownload(standard, true))
        assertEquals(setOf("fr"), hindi.subtitlesToDownload("fr", false))
        // There is only one, so it is most likely the right one.
        assertEquals(setOf("ta"), video(listOf("ta", LIVE_CHAT)).subtitlesToDownload(standard, false))
        assertEquals(emptySet<String>(), video(listOf("ta")).subtitlesToDownload("en.*", false))
    }

    @Test
    fun theSameCaptionsAreNotDownloadedTwice() {
        val english = video(emptyList(), listOf("en-orig", "en", "fr"))
        assertEquals(setOf("en"), english.subtitlesToDownload(standard, false))
        // Unless they were picked.
        assertEquals(setOf("en-orig", "en"), english.subtitlesToDownload("en-orig,en", true))
    }

    @Test
    fun languagesAreReadLikeYtDlpDoes() {
        val codes = listOf("en", "en-US", "hi", "zh-Hans", LIVE_CHAT)
        assertEquals(setOf("en", "hi"), codes.filterWithRegex("en, hi"))
        assertEquals(setOf("en", "en-US"), codes.filterWithRegex("en.*"))
        assertEquals(setOf("en", "hi", "zh-Hans"), codes.filterWithRegex("all,-en-.*,-live_chat"))
        assertEquals(setOf("hi"), codes.filterWithRegex("hi,(broken"))
        assertEquals("""en,zh-Hans,a\.b""", subtitleOption(listOf("en", "zh-Hans", "a.b")))
    }

    @Test
    fun languagesAreShownWithTheirNames() {
        Locale.setDefault(Locale.ENGLISH)
        assertEquals("English, the video's", languageNames(standard, "the video's"))
        assertEquals("The video's, Hindi, Portuguese (Brazil), (a|b)", languageNames(".*-orig, hi,pt-BR,(a|b),-fr", "the video's"))
    }

    @Test
    fun codesWithoutANameGetOne() {
        Locale.setDefault(Locale.ENGLISH)
        fun nameOf(code: String, name: String? = null) = subtitleName(code, listOf(SubtitleFormat("vtt", name = name)))
        assertEquals("Hindi", nameOf("hi"))
        assertEquals("Portuguese (Brazil)", nameOf("pt_BR"))
        assertEquals("English (auto)", nameOf("en", "English (auto)"))
        assertEquals("Track 1", nameOf("Track 1"))
    }

    @Test
    fun theLanguageIsInTheFileName() {
        assertEquals("en-US", subtitleCodeOf("Mr. Bean 2.0.en-US.srt"))
        assertEquals("", subtitleCodeOf("Title.srt"))
    }

    @Test
    fun settingsOfTheTypes() {
        val settings = DownloadPreferences.EMPTY.copy(extractAudio = true)
        val subtitles = settings.forType(DownloadType.Subtitles)
        assertTrue(subtitles.subtitlesOnly && subtitles.downloadSubtitle && !subtitles.extractAudio)
        assertTrue(settings.forType(DownloadType.Audio).extractAudio)
        assertFalse(settings.forType(DownloadType.Video).run { extractAudio || subtitlesOnly })
    }

    @Test
    fun aTaskForPickedLanguages() {
        val info =
            video(listOf("en"), listOf("hi")).copy(originalUrl = "https://a.b/c", title = "T", fileSize = 5.0)
        val (task, state) =
            TaskFactory.createForSubtitles(info, listOf("en", "hi"), "Mine", DownloadPreferences.EMPTY)
        assertEquals("en,hi", task.preferences.subtitleLanguage)
        assertTrue(task.preferences.subtitlesOnly && task.preferences.autoSubtitle)
        assertEquals(setOf("en", "hi"), task.preferences.run { info.subtitlesToDownload(subtitleLanguage, autoSubtitle) })
        assertEquals("Mine", state.viewState.title)
        // The size of the video says nothing about its subtitles.
        assertEquals(.0, state.viewState.fileSizeApprox, .0)
    }

    @Test
    fun filesKeepTheirFoldersAndReplaceNothing() {
        val source = folder.newFolder("tmp")
        val target = folder.newFolder("saved")
        File(source, "List").mkdirs()
        File(source, "List/A.en.srt").writeText("one")
        File(source, "B.en.srt").writeText("new")
        File(target, "B.en.srt").writeText("mine")
        val saved = FileUtil.moveKeepingFolders(source, target).map { File(it).relativeTo(target).path }
        assertEquals(setOf("List/A.en.srt", "B.en (1).srt"), saved.toSet())
        assertEquals("mine", File(target, "B.en.srt").readText())
        assertFalse(source.exists())

        // The same subtitles once more.
        File(folder.newFolder("tmp2"), "B.en.srt").writeText("mine")
        val again = FileUtil.moveKeepingFolders(File(folder.root, "tmp2"), target)
        assertEquals(listOf(File(target, "B.en.srt").absolutePath), again)
    }

    @Test
    fun theCardSaysWhatIsLoading() {
        fun stageAfter(vararg lines: String) = StageTracker(false).apply { lines.forEach(::onLine) }.stage
        val line = "[download] 100% of   20.00KiB in 00:00:00 at 90.00KiB/s"
        val subtitle = "[download] Destination: /a/Title.en.vtt"
        assertEquals(Stage.Subtitles, stageAfter(subtitle, line))
        assertEquals(Stage.Video, stageAfter(subtitle, line, "[download] Destination: /a/Title.f137.mp4", line))
        assertTrue(isTransientError("ERROR: Unable to download video subtitles for 'en': HTTP Error 429: Too Many Requests"))
    }
}
