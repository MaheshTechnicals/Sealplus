package com.junkfood.seal.download

import com.junkfood.seal.R
import com.junkfood.seal.util.SUBTITLE_REGEX
import kotlinx.serialization.Serializable

/** The numbers in one line of yt-dlp or aria2c. Sizes are in bytes, the speed is per second. */
@Serializable
data class DownloadProgress(
    val percent: Float,
    val total: Long? = null,
    val isTotalEstimate: Boolean = false,
    val speed: Long? = null,
    val secondsLeft: Int? = null,
    // Only for a live stream, which has no end yet.
    val recordedBytes: Long? = null,
    val recordedSeconds: Int? = null,
) {
    val done: Long?
        get() = recordedBytes ?: total?.let { (it * percent / 100).toLong() }

    private fun timeLeft(): Int? {
        val bytesLeft = (total ?: return null) - (done ?: return null)
        return speed?.takeIf { it > 0 }?.let { (bytesLeft / it).toInt() }
    }

    companion object {
        const val NO_PERCENT = -1f

        // [download]  45.3% of ~  10.00MiB at    2.50MiB/s ETA 00:03 (frag 3/259)
        private val ytDlpLine = Regex("""^\[download]\s+([\d.]+)%(?: of\s+(~?)\s*([\d.]+)([KMGT]?i?B))?""")
        private val nothingFinished = Regex("""\(frag 0/(?!1\))\d+\)""")
        private val ytDlpSpeed = Regex("""at\s+([\d.]+)([KMGT]?i?B)/s""")
        private val ytDlpTime = Regex("""ETA\s+(\d+(?::\d+)*)""")

        // [#2089b0 400.0KiB/33.2MiB(1%) CN:1 DL:115.7KiB ETA:4m51s]
        private val aria2Line = Regex("""^\[#\w+ [\d.]+[KMGT]?i?B/([\d.]+)([KMGT]?i?B)\((\d+)%\)""")
        private val aria2Speed = Regex("""DL:([\d.]+)([KMGT]?i?B)""")
        private val aria2Time = Regex("""ETA:(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?""")

        // [Merger] 42.3%, from assets/fast_ytdlp.py
        private val ffmpegLine = Regex("""^\[\w+] ([\d.]+)%$""")

        // [live] 12900352 35, from assets/fast_ytdlp.py
        private val liveLine = Regex("""^\[live] (\d+) (\d+)$""")

        // [subtitles] 42, from assets/fast_ytdlp.py
        internal val subtitleWait = Regex("""^\[subtitles] (\d+)$""")

        // [subtitles] 2/4, from assets/fast_ytdlp.py
        internal val subtitlePart = Regex("""^\[subtitles] (\d+)/(\d+)$""")

        /** Null for all other lines. */
        fun parse(line: String): DownloadProgress? =
            parseYtDlp(line)
                ?: parseAria2(line)
                ?: liveLine.find(line)?.destructured?.let { (bytes, seconds) ->
                    DownloadProgress(
                        percent = NO_PERCENT,
                        recordedBytes = bytes.toLong(),
                        recordedSeconds = seconds.toInt(),
                    )
                }
                ?: subtitleWait.find(line)?.let {
                    DownloadProgress(percent = NO_PERCENT, secondsLeft = it.groupValues[1].toInt())
                }
                ?: ffmpegLine.find(line)?.let { DownloadProgress(it.groupValues[1].toFloat()) }

        private fun parseYtDlp(line: String): DownloadProgress? {
            val (percent, estimate, size, unit) = ytDlpLine.find(line)?.destructured ?: return null
            // Until the first part is there, yt-dlp takes what it has for the whole: "100% of 1KiB".
            if (estimate.isNotEmpty() && nothingFinished.containsMatchIn(line)) {
                return DownloadProgress(percent = 0f)
            }
            val progress =
                DownloadProgress(
                    percent = percent.toFloatOrNull() ?: return null,
                    total = bytes(size, unit),
                    isTotalEstimate = estimate.isNotEmpty(),
                    speed = ytDlpSpeed.find(line)?.destructured?.let { (n, unit) -> bytes(n, unit) },
                    secondsLeft =
                        ytDlpTime.find(line)?.groupValues?.get(1)?.split(':')?.fold(0) { sum, part ->
                            sum * 60 + part.toInt()
                        },
                )
            return when {
                !line.contains("(frag ") -> progress
                // In the first second, the speed is that of the first kilobyte.
                progress.secondsLeft == null -> progress.copy(speed = null)
                // yt-dlp corrects its first guess so slowly that it says "12 hours" for a while.
                else -> progress.copy(secondsLeft = progress.timeLeft())
            }
        }

        private fun parseAria2(line: String): DownloadProgress? {
            val (size, unit, percent) = aria2Line.find(line)?.destructured ?: return null
            return DownloadProgress(
                percent = percent.toFloat(),
                total = bytes(size, unit),
                speed = aria2Speed.find(line)?.destructured?.let { (n, unit) -> bytes(n, unit) },
                secondsLeft =
                    aria2Time.find(line)?.destructured?.let { (h, m, s) ->
                        (h.toIntOrNull() ?: 0) * 3600 +
                            (m.toIntOrNull() ?: 0) * 60 +
                            (s.toIntOrNull() ?: 0)
                    },
            )
        }

        private fun bytes(number: String, unit: String): Long? {
            val power = " KMGT".indexOf(unit.first()).coerceAtLeast(0)
            var bytes = number.toDoubleOrNull() ?: return null
            repeat(power) { bytes *= 1024 }
            return bytes.toLong()
        }
    }
}

/** Number [index] of [count] files that are loaded one after the other. */
data class Part(val index: Int, val count: Int) {
    /** How much of all files is done with this [progress] of the current one, as a percentage. */
    fun percentOfAll(progress: DownloadProgress?): Float =
        (index - 1 + (progress?.percent ?: 0f).coerceIn(0f, 100f) / 100) * 100 / count

    /** The size and the time are those of one file. For all of them, nobody knows them. */
    fun progressOfAll(progress: DownloadProgress): DownloadProgress =
        DownloadProgress(percent = percentOfAll(progress), speed = progress.speed)

    override fun toString(): String = "$index/$count"
}

/** "Downloading subtitles 2/4" or "Retrying… (1/2)". */
fun Task.DownloadState.Running.stageText(getString: (Int) -> String): String {
    val text = getString(stage.textId)
    return (if (part != null) text.trimEnd('…', '.') + " $part" else text) +
        attempt?.let { " ($it)" }.orEmpty()
}

/** What a running task does at the moment. */
@Serializable
enum class Stage(val textId: Int) {
    Starting(R.string.status_downloading),
    ReadingInfo(R.string.fetching_info),
    Video(R.string.status_downloading_video),
    Live(R.string.status_recording),
    Audio(R.string.status_downloading_audio),
    Subtitles(R.string.status_downloading_subtitles),
    File(R.string.status_downloading),
    WaitingForSubtitles(R.string.status_waiting_for_subtitles),
    Merging(R.string.status_merging),
    Processing(R.string.status_processing),
    Retrying(R.string.status_retrying),
    WaitingForNetwork(R.string.status_waiting_for_network),
}

/**
 * Follows the output of yt-dlp. It needs every line: the name of a file, for example, is printed
 * only once.
 */
class StageTracker(private val isAudioDownload: Boolean, private val isFile: Boolean = false) {
    /** Videos in high quality come as two files, first the picture: "Title.f137.mp4". */
    private var pictureFormat: String? = null
    private var isSoundPart = false
    private var isSubtitle = false

    var stage = Stage.Starting
        private set

    /** Null when there is only one file of this kind. */
    var part: Part? = null
        private set

    fun onLine(line: String) {
        DownloadProgress.subtitlePart.find(line)?.destructured?.let { (index, count) ->
            part = Part(index.toInt(), count.toInt())
            isSubtitle = true
            stage = Stage.Subtitles
            return
        }
        partName.find(line)?.groupValues?.get(1)?.let { format ->
            if (pictureFormat == null) pictureFormat = format
            isSoundPart = format != pictureFormat
        }
        destination.find(line)?.groupValues?.get(1)?.let { isSubtitle = it.contains(Regex(SUBTITLE_REGEX)) }
        stage =
            when {
                line.startsWith("[live] ") -> Stage.Live
                DownloadProgress.subtitleWait.matches(line) -> Stage.WaitingForSubtitles
                line.startsWith("[Merger]") -> Stage.Merging
                processors.any { line.startsWith(it) } -> Stage.Processing
                DownloadProgress.parse(line) != null ->
                    when {
                        isFile -> Stage.File
                        isSubtitle -> Stage.Subtitles
                        isAudioDownload || isSoundPart -> Stage.Audio
                        else -> Stage.Video
                    }
                // "[info] x: Downloading 1 format(s): 137+251": now it begins.
                line.startsWith("[info]") && line.contains("format(s)") -> Stage.Starting
                // "[youtube] x: Downloading webpage". Later on, such lines do not matter.
                stage == Stage.Starting && siteLine.containsMatchIn(line) -> Stage.ReadingInfo
                else -> stage
            }
        if (stage != Stage.Subtitles) part = null
    }

    private companion object {
        val partName =
            Regex("""^\[download] .+\.f([\w-]+)\.\w+(?: has already been downloaded)?\s*$""")
        val destination = Regex("""^\[download] Destination: (.+?)\s*$""")
        val siteLine =
            Regex("""^\[(?!download|info|hlsnative|dashsegments|debug|#)[\w:+.-]+] .*(Extracting|Downloading|Solving)""")
        val processors =
            listOf(
                "[ExtractAudio]", "[VideoRemuxer]", "[VideoConvertor]", "[Metadata]", "[Fixup",
                "[EmbedThumbnail]", "[ThumbnailsConvertor]", "[EmbedSubtitle]", "[SubtitlesConvertor]",
                "[ModifyChapters]", "[SplitChapters]", "[MoveFiles]", "[ffmpeg]",
            )
    }
}
