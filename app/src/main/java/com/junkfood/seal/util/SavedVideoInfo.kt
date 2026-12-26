package com.junkfood.seal.util

import java.io.File

/**
 * Keeps what yt-dlp has found out about a video for the download that follows. Without it, yt-dlp
 * asks the site for everything a second time. For YouTube that takes up to 20 seconds.
 *
 * The files contain the cookies of the site, so [directory] must be private.
 */
internal class SavedVideoInfo(
    private val directory: File,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** [json] is the output of yt-dlp that [info] was read from. */
    fun save(info: VideoInfo, json: String) {
        deleteOldFiles()
        val file = fileOf(info) ?: return
        directory.mkdirs()
        file.writeText(json)
    }

    /** Null when there is nothing, or when its download links may have expired. */
    fun find(info: VideoInfo): File? {
        deleteOldFiles()
        return fileOf(info)?.takeIf { it.isFile }
    }

    private fun deleteOldFiles() {
        directory
            .listFiles()
            ?.filter { now() - it.lastModified() > MAX_AGE_MS }
            ?.forEach { it.delete() }
    }

    /** Null for a playlist, and for a live stream, whose links change all the time. */
    private fun fileOf(info: VideoInfo): File? {
        val url = info.originalUrl ?: return null
        val time = info.epoch ?: return null
        if (info.type == "playlist" || info.liveStatus in changingStreams) return null
        // The time makes sure that the formats are the ones the user has seen.
        return directory.resolve("${Integer.toHexString(url.hashCode())}-$time.json")
    }

    private companion object {
        const val MAX_AGE_MS = 30 * 60 * 1000L
        val changingStreams = listOf("is_live", "is_upcoming", "post_live")
    }
}
