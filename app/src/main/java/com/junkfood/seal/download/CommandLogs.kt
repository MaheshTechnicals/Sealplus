package com.junkfood.seal.download

import androidx.compose.runtime.mutableStateMapOf

/**
 * What yt-dlp has written for each custom command of the queue, by the id of its task. It is not
 * saved, so it is gone when the app ends.
 */
object CommandLogs {
    /** Some commands write a line for each of thousands of files. The end is what matters. */
    internal const val MAX_LENGTH = 200_000

    private val logs = mutableStateMapOf<String, String>()

    operator fun get(taskId: String): String = logs[taskId].orEmpty()

    fun clear(taskId: String) {
        logs.remove(taskId)
    }

    fun add(taskId: String, text: String) {
        if (text.isBlank()) return
        logs[taskId] = (get(taskId) + text.trimEnd() + "\n").takeLast(MAX_LENGTH)
    }

    /** The whole output of a finished command, which has more than the lines before. */
    fun finish(taskId: String, text: String) {
        if (text.isNotBlank()) logs[taskId] = text.takeLast(MAX_LENGTH)
    }
}
