package com.junkfood.seal.util

import android.net.Uri
import com.junkfood.seal.database.objects.DownloadedVideoInfo

/** What one row in a list of downloads stands for: a file, or all subtitles of one video. */
internal class HistoryEntry(val items: List<DownloadedVideoInfo>) {
    val isGroup: Boolean = items.size > 1

    /** Stays the same when the group gets more languages. */
    val key: Any = if (isGroup) "subtitles ${items.first().subtitleGroup}" else items.first().id

    val title: String
        get() = items.first().run { if (isGroup) titleWithoutLanguage else videoTitle }

    /** The languages of [items]. */
    val names: List<String> by lazy { items.map { languageOfSubtitle(it.subtitleCode.orEmpty()) } }
}

/** Puts the subtitles of each video together, at the place of the first one. */
internal fun List<DownloadedVideoInfo>.toHistoryEntries(): List<HistoryEntry> =
    groupBy { it.subtitleGroup ?: it.id }
        .values
        .map { items ->
            HistoryEntry(
                if (items.size == 1) items
                else
                    items.sortedWith(
                        compareByDescending<DownloadedVideoInfo> { it.subtitleCode.orEmpty().isOriginalLanguage }
                            .thenBy { languageOfSubtitle(it.subtitleCode.orEmpty()) }
                    )
            )
        }

private val subtitleRegex = Regex(SUBTITLE_REGEX)

/** "en" for "Title.en.srt". Null for all files that are no subtitles. */
private val DownloadedVideoInfo.subtitleCode: String?
    get() {
        if (!videoPath.contains(subtitleRegex)) return null
        // On the SD card, the path is a link.
        val path = if (videoPath.startsWith("content://")) Uri.decode(videoPath) else videoPath
        return subtitleCodeOf(path.substringAfterLast('/'))
    }

/** "Title (en)", or "Title.en" for the videos of a playlist. */
private val DownloadedVideoInfo.titleWithoutLanguage: String
    get() = videoTitle.removeSuffix(" ($subtitleCode)").removeSuffix(".$subtitleCode")

/** All subtitles of one video have the same. A playlist has the same link for all of its videos. */
private val DownloadedVideoInfo.subtitleGroup: String?
    get() = if (subtitleCode == null || videoUrl.isBlank()) null else "$videoUrl $titleWithoutLanguage"
