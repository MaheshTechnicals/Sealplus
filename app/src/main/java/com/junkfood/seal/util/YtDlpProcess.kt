package com.junkfood.seal.util

import android.os.Process
import android.system.OsConstants
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File

/** Stops yt-dlp together with the programs that it has started. */
object YtDlpProcess {

    /**
     * Ends the run of yt-dlp with this [id]. Returns false when there is none.
     *
     * youtubedl-android looks for the other programs with "pstree", which Android does not have.
     * Without this, aria2c goes on downloading after "Pause" or "Cancel", and after "Resume" two
     * of them write to the same file.
     */
    fun stop(id: String): Boolean {
        val children = runCatching { descendantsOf(pidOf(id), runningProcesses()) }.getOrDefault(emptyList())
        val wasRunning = YoutubeDL.destroyProcessById(id)
        // After yt-dlp, which would try again when aria2c ends. aria2c saves its progress first.
        children.forEach { Process.sendSignal(it, OsConstants.SIGTERM) }
        return wasRunning
    }

    /**
     * Ends the recording of a live stream with this [id]. yt-dlp then finishes the file as usual,
     * so this is only for a run that is recording.
     */
    fun finish(id: String): Boolean =
        runCatching { Process.sendSignal(pidOf(id), OsConstants.SIGINT) }.isSuccess

    /** The library keeps the processes to itself. Their text is "Process[pid=1234, …]". */
    private fun pidOf(id: String): Int {
        val field = YoutubeDL::class.java.getDeclaredField("idProcessMap").apply { isAccessible = true }
        val process = (field.get(YoutubeDL) as Map<*, *>)[id]
        return Regex("pid=(\\d+)").find(process.toString())!!.groupValues[1].toInt()
    }

    /** Process id and parent id of everything this app runs. Android hides all other processes. */
    private fun runningProcesses(): Map<Int, Int> =
        File("/proc")
            .listFiles { file -> file.name.all(Char::isDigit) }
            .orEmpty()
            .mapNotNull { runCatching { parseStat(it.resolve("stat").readText()) }.getOrNull() }
            .toMap()

    /** Reads "1234 (name) S 1000 …". The name can contain spaces and brackets. */
    internal fun parseStat(stat: String): Pair<Int, Int> {
        val pid = stat.substringBefore(' ').toInt()
        val parent = stat.substringAfterLast(')').trim().split(' ')[1].toInt()
        return pid to parent
    }

    internal fun descendantsOf(pid: Int, parents: Map<Int, Int>): List<Int> {
        val children = parents.filterValues { it == pid }.keys
        return children.flatMap { listOf(it) + descendantsOf(it, parents - pid) }
    }
}
