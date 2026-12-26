package com.junkfood.seal.download

import com.junkfood.seal.R
import kotlinx.serialization.Serializable

/** The numbers in one line of yt-dlp or aria2c. Sizes are in bytes, the speed is per second. */
@Serializable
data class DownloadProgress(
    val percent: Float,
    val total: Long? = null,
    val isTotalEstimate: Boolean = false,
    val speed: Long? = null,
    val secondsLeft: Int? = null,
) {
    val done: Long?
        get() = total?.let { (it * percent / 100).toLong() }

    companion object {
        // [download]  45.3% of ~  10.00MiB at    2.50MiB/s ETA 00:03 (frag 3/259)
        private val ytDlpLine = Regex("""^\[download]\s+([\d.]+)%(?: of\s+(~?)\s*([\d.]+)([KMGT]?i?B))?""")
        private val ytDlpSpeed = Regex("""at\s+([\d.]+)([KMGT]?i?B)/s""")
        private val ytDlpTime = Regex("""ETA\s+(\d+(?::\d+)*)""")

        // [#2089b0 400.0KiB/33.2MiB(1%) CN:1 DL:115.7KiB ETA:4m51s]
        private val aria2Line = Regex("""^\[#\w+ [\d.]+[KMGT]?i?B/([\d.]+)([KMGT]?i?B)\((\d+)%\)""")
        private val aria2Speed = Regex("""DL:([\d.]+)([KMGT]?i?B)""")
        private val aria2Time = Regex("""ETA:(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?""")

        /** Null for all other lines. */
        fun parse(line: String): DownloadProgress? = parseYtDlp(line) ?: parseAria2(line)

        private fun parseYtDlp(line: String): DownloadProgress? {
            val (percent, estimate, size, unit) = ytDlpLine.find(line)?.destructured ?: return null
            return DownloadProgress(
                percent = percent.toFloatOrNull() ?: return null,
                total = bytes(size, unit),
                isTotalEstimate = estimate.isNotEmpty(),
                speed = ytDlpSpeed.find(line)?.destructured?.let { (n, unit) -> bytes(n, unit) },
                secondsLeft =
                    ytDlpTime.find(line)?.groupValues?.get(1)?.split(':')?.fold(0) { sum, part ->
                        sum * 60 + part.toInt()
                    },
            )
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

/** What a running task does at the moment. */
@Serializable
enum class Stage(val textId: Int) {
    Starting(R.string.status_downloading),
    ReadingInfo(R.string.fetching_info),
    Video(R.string.status_downloading_video),
    Audio(R.string.status_downloading_audio),
    Merging(R.string.status_merging),
    Processing(R.string.status_processing),
    Retrying(R.string.status_retrying),
    WaitingForNetwork(R.string.status_waiting_for_network),
}

/**
 * Follows the output of yt-dlp. It needs every line: the name of a file, for example, is printed
 * only once.
 */
class StageTracker(private val isAudioDownload: Boolean) {
    /** Videos in high quality come as two files, first the picture: "Title.f137.mp4". */
    private var pictureFormat: String? = null
    private var isSoundPart = false

    var stage = Stage.Starting
        private set

    fun onLine(line: String) {
        partName.find(line)?.groupValues?.get(1)?.let { format ->
            if (pictureFormat == null) pictureFormat = format
            isSoundPart = format != pictureFormat
        }
        stage =
            when {
                DownloadProgress.parse(line) != null ->
                    if (isAudioDownload || isSoundPart) Stage.Audio else Stage.Video
                line.startsWith("[Merger]") -> Stage.Merging
                processors.any { line.startsWith(it) } -> Stage.Processing
                // "[info] x: Downloading 1 format(s): 137+251": now it begins.
                line.startsWith("[info]") && line.contains("format(s)") -> Stage.Starting
                // "[youtube] x: Downloading webpage". Later on, such lines do not matter.
                stage == Stage.Starting && siteLine.containsMatchIn(line) -> Stage.ReadingInfo
                else -> stage
            }
    }

    private companion object {
        val partName =
            Regex("""^\[download] .+\.f([\w-]+)\.\w+(?: has already been downloaded)?\s*$""")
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
