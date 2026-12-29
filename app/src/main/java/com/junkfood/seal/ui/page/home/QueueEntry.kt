package com.junkfood.seal.ui.page.home

import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.download.DownloadGroup
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.Task.DownloadState

/** What one row of the queue stands for. */
internal sealed interface QueueEntry {
    data class Single(val task: Task, val state: Task.State) : QueueEntry

    /**
     * A playlist or a batch of which not everything is done.
     *
     * @property files what is done. It is only here until the rest is done as well
     */
    data class Group(
        val group: DownloadGroup,
        val tasks: List<Pair<Task, Task.State>>,
        val files: List<DownloadedVideoInfo>,
    ) : QueueEntry {
        val summary = GroupSummary(tasks.map { (_, state) -> state.downloadState }, files)

        /** The buttons for all of them, then each one. */
        val partCount = 1 + tasks.size + files.size

        fun part(index: Int): Part =
            when {
                index == 0 -> Part.Buttons
                index <= tasks.size -> tasks[index - 1].let { (task, state) -> Part.Download(task, state) }
                else -> Part.File(files[index - 1 - tasks.size])
            }

        val firstTitle: String
            get() = files.firstOrNull()?.videoTitle ?: tasks.first().second.viewState.title

        /** The first one that is loading, or else the next one. */
        val current: Task.State =
            tasks.map { it.second }.run { find { it.downloadState is DownloadState.Running } ?: first() }

        val thumbnailUrl: String?
            get() =
                (listOf(current) + tasks.map { it.second })
                    .firstNotNullOfOrNull { it.viewState.thumbnailUrl?.takeIf(String::isNotBlank) }
                    ?: files.firstOrNull()?.thumbnailUrl
    }

    sealed interface Part {
        val key: String

        data object Buttons : Part {
            override val key = "buttons"
        }

        data class Download(val task: Task, val state: Task.State) : Part {
            override val key = task.id
        }

        data class File(val info: DownloadedVideoInfo) : Part {
            override val key = "file ${info.id}"
        }
    }
}

/** What all downloads of a group do together. */
internal class GroupSummary(states: List<DownloadState>, files: List<DownloadedVideoInfo> = emptyList()) {
    private val running = states.filterIsInstance<DownloadState.Running>()
    private val paused = states.filterIsInstance<DownloadState.Paused>()

    val isRunning = running.isNotEmpty() || states.any { it is DownloadState.FetchingInfo }
    val isWaiting = states.any { it == DownloadState.Idle || it == DownloadState.ReadyWithInfo }
    val isPaused = paused.isNotEmpty()
    val isPausedByNetwork = paused.any { it.reason == Task.PauseReason.Network }
    val failed = states.count { it is DownloadState.Error }
    val canceled = states.count { it is DownloadState.Canceled }

    /** One video can have several files, for example its subtitles. */
    val done = files.distinctBy { it.videoUrl }.size + states.count { it is DownloadState.Completed }
    val total = done + states.count { it !is DownloadState.Completed }

    /** The number of the one that is loading. */
    val current = (done + 1).coerceAtMost(total)

    val progress: Float =
        if (total == 0) 0f
        else
            (done +
                running.sumOf { it.progress.coerceIn(0f, 1f).toDouble() } +
                paused.sumOf { (it.progress ?: 0f).coerceIn(0f, 1f).toDouble() })
                .toFloat() / total

    val speed: Long? = running.mapNotNull { it.detail?.speed }.sum().takeIf { it > 0 }
}

/**
 * Puts the downloads that belong together at the place of the first one.
 *
 * @param files what is done, by the id of its group
 */
internal fun List<Pair<Task, Task.State>>.toQueueEntries(
    files: Map<String, List<DownloadedVideoInfo>>
): List<QueueEntry> =
    groupBy { (task, _) -> task.group?.id ?: task.id }
        .values
        .map { tasks ->
            val (task, state) = tasks.first()
            val group = task.group
            val done = group?.let { files[it.id] }.orEmpty()
            if (group == null || tasks.size + done.size < 2) QueueEntry.Single(task, state)
            // In the order in which they start. By their state, they would change places all the time.
            else QueueEntry.Group(group, tasks.sortedBy { it.first }, done)
        }
