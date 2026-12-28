package com.junkfood.seal.util

import com.junkfood.seal.download.DownloadProgress
import com.junkfood.seal.download.Stage
import com.junkfood.seal.download.StageTracker
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.TaskFactory
import com.junkfood.seal.download.isTransientError
import com.junkfood.seal.download.stageText
import com.junkfood.seal.download.withoutLists
import com.junkfood.seal.util.DownloadUtil.DownloadPreferences
import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    /** A video in Hindi, as YouTube has it. */
    private fun hindiVideo() =
        VideoInfo(
            automaticCaptions =
                mapOf(
                    "en" to listOf(SubtitleFormat("vtt", "https://youtube.com/api/timedtext?lang=hi&tlang=en", "English")),
                    "hi-orig" to listOf(SubtitleFormat("vtt", "https://youtube.com/api/timedtext?lang=hi", "Hindi (Original)")),
                    "hi" to listOf(SubtitleFormat("vtt", "https://youtube.com/api/timedtext?lang=hi", "Hindi")),
                )
        )

    @Test
    fun translationsAreOnlyTakenWhenWantedOrAlone() {
        val video = hindiVideo()
        assertTrue(video.isTranslatedByMachine("en"))
        assertFalse(video.isTranslatedByMachine("hi"))
        assertEquals(setOf("hi-orig"), video.subtitlesToDownload("en.*,.*-orig", false))
        assertEquals(setOf("en", "hi-orig"), video.subtitlesToDownload("en.*,.*-orig", false, includeTranslations = true))
        assertEquals(setOf("en"), video.subtitlesToDownload("en", false))
    }

    @Test
    fun aRefusedVideoIsNotOneWithoutSubtitles() {
        val messages =
            """
            WARNING: [youtube] No title found in player responses
            WARNING: [youtube] Sign in to confirm you're not a bot. Use --cookies
            WARNING: No video formats found!
            WARNING: Requested format is not available
            """
                .trimIndent()
        assertEquals("ERROR: [youtube] Sign in to confirm you're not a bot. Use --cookies", whyThereIsNothing(messages))
        assertEquals("ERROR: No video formats found", whyThereIsNothing("WARNING: No video formats found!"))
        assertNull(whyThereIsNothing("WARNING: [youtube] No title found in player responses"))
        assertTrue(hindiVideo().hasSubtitles)
        assertFalse(VideoInfo().hasSubtitles)
    }

    @Test
    fun aSavedDownloadKeepsItsSubtitles() {
        val picked =
            DownloadPreferences.EMPTY.copy(subtitlesOnly = true, subtitleLanguage = "en", autoTranslatedSubtitles = true)
        val saved = hindiVideo().withoutLists(picked)
        assertEquals(setOf("en"), saved.automaticCaptions.keys)
        assertEquals(setOf("en"), saved.subtitlesToDownload("en", false, includeTranslations = true))
        assertTrue(hindiVideo().withoutLists(DownloadPreferences.EMPTY).automaticCaptions.isEmpty())
    }

    @Test
    fun refusedSubtitlesAreFound() {
        assertEquals(setOf("en", "pt-BR"), refusedSubtitles("[download] 100%\n[subtitles] Refused: en, pt-BR\n[Merger] x"))
        val error = "WARNING: x\nERROR: The site refused the subtitles en: HTTP Error 429: Too Many Requests"
        assertEquals(setOf("en"), refusedSubtitles(error))
        assertFalse(isTransientError(error))
        assertEquals(emptySet<String>(), refusedSubtitles("[info] Writing video subtitles to: Refused: en.vtt"))
        assertEquals("English, Hindi (Original)", hindiVideo().namesOfSubtitles(listOf("en", "hi-orig")))
    }

    @Test
    fun theCardSaysWhichSubtitleIsLoading() {
        val tracker = StageTracker(false).apply { onLine("[subtitles] 2/4") }
        assertEquals(Stage.Subtitles, tracker.stage)
        assertEquals("2/4", tracker.part.toString())
        // The bar goes on from one language to the next.
        val part = tracker.part!!
        assertEquals(25f, part.percentOfAll(null), 0.01f)
        val line = "[download]  50.0% of   20.00KiB at   10.00KiB/s ETA 00:01"
        val all = part.progressOfAll(DownloadProgress.parse(line)!!)
        assertEquals(37.5f, all.percent, 0.01f)
        assertNull(all.total)
        tracker.onLine(line)
        assertEquals("2/4", tracker.part.toString())
        val running = Task.DownloadState.Running(taskId = "1", stage = Stage.Subtitles, part = "2/4")
        assertEquals("Downloading subtitles 2/4", running.stageText { "Downloading subtitles…" })
        assertEquals("Retrying… (1/2)", running.copy(part = null, attempt = "1/2").stageText { "Retrying…" })
        // The video after it has no number.
        tracker.onLine("[download] Destination: /a/Title.mp4")
        tracker.onLine(line)
        assertEquals(Stage.Video, tracker.stage)
        assertNull(tracker.part)
    }

    @Test
    fun theCardCountsDownWhileItWaitsForSubtitles() {
        val tracker = StageTracker(false).apply { onLine("[subtitles] 42") }
        assertEquals(Stage.WaitingForSubtitles, tracker.stage)
        assertEquals(42, DownloadProgress.parse("[subtitles] 42")?.secondsLeft)
        assertNull(DownloadProgress.parse("[subtitles] Refused: en"))
        // The video is done without these, so it does not wait.
        assertEquals(Stage.Starting, StageTracker(false).apply { onLine("[subtitles] Later: en, fr") }.stage)
        assertEquals(setOf("en", "fr"), lateSubtitles("[download] x\n[subtitles] Later: en, fr\n[Metadata] y"))
        tracker.onLine("[EmbedSubtitle] Embedding subtitles")
        assertEquals(Stage.Processing, tracker.stage)
    }
}
