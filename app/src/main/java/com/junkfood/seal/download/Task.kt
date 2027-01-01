package com.junkfood.seal.download

import com.junkfood.seal.database.objects.CommandTemplate
import com.junkfood.seal.download.Task.TypeInfo
import com.junkfood.seal.download.Task.ViewState
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.Format
import com.junkfood.seal.util.VideoInfo
import com.junkfood.seal.util.toHttpsUrl
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Job
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlin.math.roundToInt

private val TypeInfo.id: String
    get() =
        when (this) {
            is TypeInfo.CustomCommand -> "${template.id}_${template.name}"
            is TypeInfo.Playlist -> "$index"
            is TypeInfo.File -> name
            TypeInfo.URL -> ""
        }

private fun makeId(url: String, type: TypeInfo, preferences: DownloadUtil.DownloadPreferences): String =
    "${url}_${type.id}_${preferences.hashCode()}_${System.currentTimeMillis()}"

private val lastTime = AtomicLong()

/** The current time, but never twice the same: many tasks can be added at once. */
private fun nextTime(): Long =
    lastTime.updateAndGet { last -> maxOf(last + 1, System.currentTimeMillis()) }

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Task(
    val url: String,
    val type: TypeInfo = TypeInfo.URL,
    val preferences: DownloadUtil.DownloadPreferences,
    // Always saved. In the first millisecond it is the same as its default, and would be left out.
    @EncodeDefault val id: String = makeId(url, type, preferences),
    val group: DownloadGroup? = null,
) : Comparable<Task> {

    val timeCreated: Long = nextTime()

    /** Oldest first. */
    override fun compareTo(other: Task): Int =
        compareValuesBy(
            this,
            other,
            { it.timeCreated },
            { (it.type as? TypeInfo.Playlist)?.index },
        )

    @Serializable
    enum class PauseReason {
        User,
        Network,
    }

    @Serializable
    sealed interface TypeInfo {

        /**
         * @property index position in the playlist, from 1
         * @property hasOwnLink the task has the link of the video, not the one of the playlist
         */
        @Serializable
        data class Playlist(
            val index: Int = 0,
            val hasOwnLink: Boolean = false,
            val playlistTitle: String? = null,
        ) : TypeInfo

        @Serializable data class CustomCommand(val template: CommandTemplate) : TypeInfo

        /**
         * Any other file, such as a document, an archive or an app. Nothing has to be read before.
         *
         * @property name with its ending
         * @property pageUrl where the user has found it
         * @property sizeBytes null when the site does not say it
         */
        @Serializable
        data class File(val name: String, val pageUrl: String = "", val sizeBytes: Long? = null) :
            TypeInfo

        @Serializable data object URL : TypeInfo
    }

    @Serializable
    data class State(
        val downloadState: DownloadState,
        val videoInfo: VideoInfo?,
        val viewState: ViewState,
    )

    @Serializable
    sealed interface DownloadState : Comparable<DownloadState> {

        interface Cancelable {
            val job: Job
            val taskId: String
            val action: RestartableAction
        }

        interface Restartable {
            val action: RestartableAction
        }

        @Serializable data object Idle : DownloadState

        @Serializable
        data class FetchingInfo(
            @Transient override val job: Job = Job(),
            override val taskId: String,
        ) : DownloadState, Cancelable {
            override val action: RestartableAction = RestartableAction.FetchInfo
        }

        @Serializable data object ReadyWithInfo : DownloadState

        @Serializable
        data class Running(
            @Transient override val job: Job = Job(),
            override val taskId: String,
            val progress: Float = PROGRESS_INDETERMINATE,
            val stage: Stage = Stage.Starting,
            val detail: DownloadProgress? = null,
            // The attempt while the task waits for the next one: "1/2".
            val attempt: String? = null,
            // Which one of several subtitles it is: "2/4".
            val part: String? = null,
        ) : DownloadState, Cancelable {
            override val action: RestartableAction = RestartableAction.Download
        }

        @Serializable
        data class Paused(
            override val action: RestartableAction,
            val progress: Float? = null,
            val reason: PauseReason = PauseReason.User,
        ) :
            DownloadState, Restartable

        @Serializable
        data class Canceled(override val action: RestartableAction, val progress: Float? = null) :
            DownloadState, Restartable

        @Serializable
        data class Error(
            @Transient val throwable: Throwable = Throwable(),
            override val action: RestartableAction,
        ) : DownloadState, Restartable

        @Serializable data class Completed(val filePath: String?) : DownloadState

        override fun compareTo(other: DownloadState): Int {
            return ordinal - other.ordinal
        }

        private val ordinal: Int
            get() =
                when (this) {
                    is Paused -> 4
                    is Canceled -> 5
                    is Error -> 6
                    is Completed -> 7
                    Idle -> 3
                    is FetchingInfo -> 2
                    ReadyWithInfo -> 1
                    is Running -> 0
                }
    }

    @Serializable
    sealed interface RestartableAction {
        @Serializable data object FetchInfo : RestartableAction

        @Serializable data object Download : RestartableAction
    }

    @Serializable
    data class ViewState(
        val url: String = "https://www.example.com",
        val title: String = "",
        val uploader: String = "",
        val extractorKey: String = "",
        val duration: Int = 0,
        val fileSizeApprox: Double = .0,
        val thumbnailUrl: String? = null,
        val videoFormats: List<Format>? = null,
        val audioOnlyFormats: List<Format>? = null,
    ) {
        /** For a download of the subtitles alone, which has nothing of the size of the video. */
        fun withoutMedia() =
            copy(fileSizeApprox = .0, videoFormats = emptyList(), audioOnlyFormats = emptyList())

        companion object {
            fun fromVideoInfo(info: VideoInfo): ViewState {
                val formats =
                    info.requestedFormats
                        ?: info.requestedDownloads?.map { it.toFormat() }
                        ?: emptyList()

                val videoFormats = formats.filter { it.containsVideo() }
                val audioOnlyFormats = formats.filter { it.isAudioOnly() }

                return ViewState(
                    url = info.originalUrl.toString(),
                    title = info.title,
                    uploader = info.uploader ?: info.channel ?: info.uploaderId.toString(),
                    extractorKey = info.extractorKey,
                    duration = info.duration?.roundToInt() ?: 0,
                    thumbnailUrl = info.thumbnail.toHttpsUrl(),
                    fileSizeApprox = info.fileSize ?: info.fileSizeApprox ?: .0,
                    videoFormats = videoFormats,
                    audioOnlyFormats = audioOnlyFormats,
                )
            }
        }
    }

    companion object {
        internal const val PROGRESS_INDETERMINATE = -1f
    }
}
