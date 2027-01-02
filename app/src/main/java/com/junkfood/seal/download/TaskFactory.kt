package com.junkfood.seal.download

import androidx.annotation.CheckResult
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.util.DownloadType
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.DownloadUtil.DownloadPreferences
import com.junkfood.seal.util.Format
import com.junkfood.seal.util.MERGE_OUTPUT_MKV
import com.junkfood.seal.util.PlaylistResult
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.SongDetails
import com.junkfood.seal.util.VideoClip
import com.junkfood.seal.util.VideoInfo
import com.junkfood.seal.util.forType
import com.junkfood.seal.util.songOf
import com.junkfood.seal.util.withSong
import kotlin.math.roundToInt

object TaskFactory {
    /**
     * @return A [TaskWithState] with extra configurations made by user in the custom format
     *   selection page
     */
    @CheckResult
    fun createWithConfigurations(
        videoInfo: VideoInfo,
        formatList: List<Format>,
        videoClips: List<VideoClip>,
        splitByChapter: Boolean,
        newTitle: String,
        selectedSubtitles: List<String>,
        overridePreferences: DownloadPreferences? = null,
        isAudioOnlyDownload: Boolean? = null,
        song: SongDetails? = null,
    ): TaskWithState {
        val fileSize =
            formatList.fold(.0) { acc, format ->
                // kbit/s to bytes: 1000 / 8
                val fromBitrate = format.tbr?.times((videoInfo.duration ?: .0) * 125)
                acc + (format.fileSize ?: format.fileSizeApprox ?: fromBitrate ?: .0)
            }

        val info =
            videoInfo
                .run { if (fileSize != .0) copy(fileSize = fileSize) else this }
                .run { if (newTitle.isNotEmpty()) copy(title = newTitle) else this }

        val audioOnlyFormats = formatList.filter { it.isAudioOnly() }
        val videoFormats = formatList.filter { it.containsVideo() }
        val audioOnly = isAudioOnlyDownload ?: (audioOnlyFormats.isNotEmpty() && videoFormats.isEmpty())
        val mergeAudioStream = audioOnlyFormats.size > 1
        val settings = overridePreferences ?: DownloadPreferences.createFromPreferences()
        val preferences =
            settings
                .copy(
                    formatIdString = DownloadUtil.formatSelector(formatList),
                    videoClips = videoClips,
                    splitByChapter = splitByChapter,
                    newTitle = newTitle,
                    mergeAudioStream = mergeAudioStream,
                    extractAudio = audioOnly,
                    song = song,
                    // A title that was entered by hand stays as it is.
                    cleanSongNames = settings.cleanSongNames && newTitle.isEmpty(),
                )
                .withSubtitles(selectedSubtitles, videoInfo, MERGE_OUTPUT_MKV.getBoolean())

        val task = Task(url = info.originalUrl.toString(), preferences = preferences)
        val state =
            Task.State(
                downloadState = ReadyWithInfo,
                videoInfo = info,
                viewState =
                    Task.ViewState.fromVideoInfo(info = info.withSong(preferences.songOf(videoInfo)))
                        .copy(videoFormats = videoFormats, audioOnlyFormats = audioOnlyFormats),
            )

        return TaskWithState(task, state)
    }

    /** For a sound file with the names and the cover that the user has chosen. */
    @CheckResult
    fun createForSong(
        videoInfo: VideoInfo,
        song: SongDetails,
        preferences: DownloadPreferences,
    ): TaskWithState =
        TaskWithState(
            Task(
                url = videoInfo.originalUrl.toString(),
                preferences = preferences.forType(DownloadType.Audio).copy(song = song),
            ),
            Task.State(
                downloadState = ReadyWithInfo,
                videoInfo = videoInfo,
                viewState = Task.ViewState.fromVideoInfo(videoInfo.withSong(song)),
            ),
        )

    /** For the subtitles in these [languages] alone. */
    @CheckResult
    fun createForSubtitles(
        videoInfo: VideoInfo,
        languages: List<String>,
        newTitle: String = "",
        preferences: DownloadPreferences = DownloadPreferences.createFromPreferences(),
        group: DownloadGroup? = null,
    ): TaskWithState =
        TaskWithState(
            Task(
                url = videoInfo.originalUrl.toString(),
                group = group,
                preferences =
                    preferences
                        .copy(newTitle = newTitle)
                        .forType(DownloadType.Subtitles)
                        .withSubtitles(languages, videoInfo, alwaysRemuxToMkv = false),
            ),
            Task.State(
                downloadState = ReadyWithInfo,
                videoInfo = videoInfo,
                viewState =
                    Task.ViewState.fromVideoInfo(videoInfo).withoutMedia().run {
                        copy(title = newTitle.ifEmpty { title })
                    },
            ),
        )

    /** @return List of [TaskWithState]s created from playlist items */
    @CheckResult
    fun createWithPlaylistResult(
        playlistUrl: String,
        indexList: List<Int>,
        playlistResult: PlaylistResult,
        preferences: DownloadPreferences,
    ): List<TaskWithState> {
        checkNotNull(playlistResult.entries)
        // Sorted, because items can be ticked in any order and tasks start in creation order.
        val indexEntryMap =
            indexList.sorted().associateWith { index -> playlistResult.entries[index - 1] }

        val repeatedTitles =
            indexEntryMap.values.groupingBy { it.title }.eachCount().filterValues { it > 1 }.keys

        val group =
            DownloadGroup.create(DownloadGroup.Kind.Playlist, playlistResult.title).takeIf { indexEntryMap.size > 1 }

        val taskList =
            indexEntryMap.map { (index, entry) ->
                val viewState =
                    Task.ViewState(
                        url = entry.url ?: "",
                        title =
                            entry.title
                                ?: listOfNotNull(playlistResult.title, index).joinToString(" - "),
                        duration = entry.duration?.roundToInt() ?: 0,
                        uploader = entry.uploader ?: entry.channel ?: playlistResult.channel ?: "",
                        thumbnailUrl = entry.thumbnailUrl,
                    )
                // By its own link, a video stays the same one when the playlist changes. yt-dlp also
                // does not have to read the whole playlist again for each of them.
                val link = entry.ownLink
                val task =
                    Task(
                        url = link ?: playlistUrl,
                        group = group,
                        preferences =
                            // Two files with the same name would replace each other.
                            (if (entry.title in repeatedTitles) preferences.withIdInFileName()
                                else preferences)
                                .withNumber(index, playlistResult.entries.size),
                        type =
                            Task.TypeInfo.Playlist(
                                index = index,
                                hasOwnLink = link != null,
                                playlistTitle = playlistResult.title,
                            ),
                    )
                val state =
                    Task.State(downloadState = Idle, videoInfo = null, viewState = viewState)
                TaskWithState(task, state)
            }

        return taskList
    }

    private fun DownloadPreferences.withIdInFileName() =
        if (outputTemplate.contains("%(id)")) this
        else copy(outputTemplate = DownloadUtil.OUTPUT_TEMPLATE_ID)

    /**
     * The number is a part of the task, so it stays the same when the download is tried again, and
     * does not depend on which videos were chosen.
     */
    private fun DownloadPreferences.withNumber(index: Int, count: Int) =
        if (numberPlaylistFiles) copy(outputTemplate = numberFile(outputTemplate, index, count)) else this

    data class TaskWithState(val task: Task, val state: Task.State)
}

/** "%(title)s.%(ext)s" -> "07 - %(title)s.%(ext)s", or "007 - …" in a playlist with [count] >= 100. */
internal fun numberFile(template: String, index: Int, count: Int): String {
    // The user has a number in it already.
    if ("playlist_index" in template || "playlist_autonumber" in template) return template
    val number = index.toString().padStart(maxOf(2, count.toString().length), '0')
    val nameStart = template.lastIndexOf('/') + 1
    return template.substring(0, nameStart) + "$number - " + template.substring(nameStart)
}

/**
 * Downloads exactly the subtitles with these [languages]. They were picked by hand, so they replace
 * the subtitle settings.
 */
internal fun DownloadPreferences.withSubtitles(
    languages: List<String>,
    videoInfo: VideoInfo,
    alwaysRemuxToMkv: Boolean,
): DownloadPreferences {
    val needsAutoCaptions = languages.any { it !in videoInfo.subtitles }
    return copy(
        downloadSubtitle = languages.isNotEmpty(),
        subtitleLanguage = languages.joinToString(separator = ","),
        autoSubtitle = needsAutoCaptions,
        // The picked caption can be a translation, and yt-dlp skips those by default here.
        autoTranslatedSubtitles = needsAutoCaptions,
        mergeToMkv = alwaysRemuxToMkv || (languages.isNotEmpty() && embedSubtitle),
    )
}
