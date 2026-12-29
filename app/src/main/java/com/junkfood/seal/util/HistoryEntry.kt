package com.junkfood.seal.util

import android.net.Uri
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.download.DownloadGroup
import com.junkfood.seal.download.group

/**
 * What one row in a list of downloads stands for: a file, or files that belong together.
 *
 * @property group null for a single file, and for the subtitles of one video, which are always
 *   together
 */
internal class HistoryEntry(val items: List<DownloadedVideoInfo>) {
    val isGroup: Boolean = items.size > 1
    val group: DownloadGroup? = if (isGroup) items.first().group else null
    val isSubtitles: Boolean = isGroup && group == null

    /** The files do not need a picture each. */
    val isSameVideo: Boolean =
        isSubtitles || group?.kind == DownloadGroup.Kind.Chapters || group?.kind == DownloadGroup.Kind.Clips

    /** Stays the same when the group gets more files. */
    val key: String =
        when {
            !isGroup -> "file ${items.first().id}"
            else -> group?.id ?: "subtitles ${items.first().subtitleGroup}"
        }

    /** Empty for a batch, which has no name. */
    val title: String
        get() =
            when {
                !isGroup -> items.first().videoTitle
                else -> group?.title ?: items.first().titleWithoutLanguage
            }

    /** The languages of the subtitles. */
    val names: List<String> by lazy { items.map { languageOfSubtitle(it.subtitleCode.orEmpty()) } }
}

/** Puts the files that belong together at the place of the first one. */
internal fun List<DownloadedVideoInfo>.toHistoryEntries(): List<HistoryEntry> =
    groupBy { it.group?.id ?: it.subtitleGroup ?: it.id }
        .values
        .map { items ->
            HistoryEntry(
                when {
                    items.size == 1 -> items
                    // In the order of the playlist.
                    items.first().group != null -> items.sortedBy { it.id }
                    else ->
                        items.sortedWith(
                            compareByDescending<DownloadedVideoInfo> { it.subtitleCode.orEmpty().isOriginalLanguage }
                                .thenBy { languageOfSubtitle(it.subtitleCode.orEmpty()) }
                        )
                }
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
