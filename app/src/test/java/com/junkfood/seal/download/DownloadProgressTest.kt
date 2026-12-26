package com.junkfood.seal.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadProgressTest {
    @Test
    fun readsYtDlp() {
        val progress = DownloadProgress.parse("[download]  45.3% of   10.00MiB at    2.50MiB/s ETA 01:03")!!
        assertEquals(45.3f, progress.percent)
        assertEquals(10L * 1024 * 1024, progress.total)
        assertEquals(false, progress.isTotalEstimate)
        assertEquals((2.5 * 1024 * 1024).toLong(), progress.speed)
        assertEquals(63, progress.secondsLeft)
    }

    @Test
    fun readsEstimatesAndMissingValues() {
        val fragments =
            DownloadProgress.parse("[download]   0.4% of ~ 754.00MiB at  Unknown B/s ETA Unknown (frag 1/259)")!!
        assertEquals(true, fragments.isTotalEstimate)
        assertEquals(754L * 1024 * 1024, fragments.total)
        assertNull(fragments.speed)
        assertNull(fragments.secondsLeft)
        assertEquals(100f, DownloadProgress.parse("[download] 100% of   10.00MiB in 00:00:04 at 2.44MiB/s")!!.percent)
    }

    @Test
    fun readsAria2c() {
        val progress = DownloadProgress.parse("[#2089b0 400.0KiB/33.2MiB(1%) CN:1 DL:115.7KiB ETA:4m51s]")!!
        assertEquals(1f, progress.percent)
        assertEquals((33.2 * 1024 * 1024).toLong(), progress.total)
        assertEquals((115.7 * 1024).toLong(), progress.speed)
        assertEquals(291, progress.secondsLeft)
        assertNull(DownloadProgress.parse("[#2089b0 1.2GiB/1.2GiB(99%) CN:1 DL:0B]")!!.secondsLeft)
    }

    @Test
    fun otherLinesHaveNoProgress() {
        for (line in listOf(
            "[download] Destination: /a/100% real.mp4",
            "[youtube] abc: Downloading webpage",
            " *** Download Progress Summary as of Sat Dec 26 05:12:20 2026 ***",
            "",
        )) assertNull(line, DownloadProgress.parse(line))
    }
}

class StageTrackerTest {
    private fun stageAfter(vararg lines: String, isAudio: Boolean = false) =
        StageTracker(isAudio).apply { lines.forEach(::onLine) }.stage

    private val folder = "/storage/emulated/0/Download/SealPlus/tmp/1"
    private val half = "[download]  50.0% of   10.00MiB at    2.50MiB/s ETA 00:03"

    @Test
    fun readsTheInfoFirst() {
        assertEquals(Stage.Starting, stageAfter())
        assertEquals(Stage.ReadingInfo, stageAfter("[youtube] abc: Downloading webpage"))
        assertEquals(
            Stage.Starting,
            stageAfter("[youtube] abc: Downloading webpage", "[info] abc: Downloading 1 format(s): 614+251"),
        )
        assertEquals(Stage.Starting, stageAfter("[hlsnative] Downloading m3u8 manifest"))
    }

    @Test
    fun theSecondFileOfAVideoIsItsSound() {
        val picture = "[download] Destination: $folder/A.f1 race [x].f614.mp4"
        val sound = "[download] Destination: $folder/A.f1 race [x].f251-drc.webm"
        assertEquals(Stage.Video, stageAfter(picture, half))
        assertEquals(Stage.Audio, stageAfter(picture, half, sound, half))
        // After "Resume", the finished picture is only mentioned.
        val finished = "[download] $folder/A.f614.mp4 has already been downloaded"
        assertEquals(Stage.Audio, stageAfter(finished, "[download] Destination: $folder/A.f251.webm", half))
    }

    @Test
    fun oneFileIsWhatTheUserHasChosen() {
        val file = "[download] Destination: $folder/A.webm"
        assertEquals(Stage.Video, stageAfter("[download] Destination: $folder/A.en.vtt", file, half))
        assertEquals(Stage.Audio, stageAfter(file, half, isAudio = true))
    }

    @Test
    fun theWorkAfterTheDownloadIsVisible() {
        assertEquals(Stage.Merging, stageAfter(half, "[Merger] Merging formats into \"$folder/A.mp4\""))
        assertEquals(Stage.Processing, stageAfter(half, "[ExtractAudio] Destination: $folder/A.opus"))
        assertEquals(Stage.Processing, stageAfter(half, "[ExtractAudio] x", "Deleting original file $folder/A.webm"))
    }
}
