package com.junkfood.seal.util

import java.io.File
import java.util.concurrent.CompletableFuture

/**
 * Reads a link while the user still chooses how to download it. The formats, or the download, are
 * there sooner then.
 *
 * Only the last link counts, and only for a few minutes, because download links expire.
 */
internal class InfoPrefetch(
    private val directory: File,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** @property choice the format options that it was read with */
    class Entry(
        val url: String,
        val options: List<String>,
        val choice: List<String>,
        val time: Long,
        val file: File,
    ) {
        internal val isRead = CompletableFuture<Boolean>()
    }

    private var entry: Entry? = null

    /**
     * Writes what [read] returns to a file. Does nothing if this link is already being read. [options]
     * are those of yt-dlp that change what the site is asked, [choice] only the suggested format.
     */
    fun start(url: String, options: List<String>, choice: List<String>, read: () -> String) {
        val new = Entry(url, options, choice, now(), directory.resolve("early-${now()}.json"))
        synchronized(this) {
            if (fits(entry, url, options)) return
            entry = new
        }
        val isRead =
            runCatching {
                    directory.mkdirs()
                    new.file.writeText(read())
                }
                .isSuccess
        // The next one asks the site itself, and tells the user what is wrong.
        if (!isRead) synchronized(this) { if (entry === new) entry = null }
        new.isRead.complete(isRead)
    }

    /** Waits if the link is still being read. Null if the site has to be asked. */
    fun find(url: String, options: List<String>): Entry? {
        val found = synchronized(this) { entry.takeIf { fits(it, url, options) } } ?: return null
        return found.takeIf { it.isRead.get() && it.file.isFile }
    }

    fun forget() = synchronized(this) { entry = null }

    private fun fits(entry: Entry?, url: String, options: List<String>) =
        entry != null &&
            entry.url == url &&
            entry.options == options &&
            now() - entry.time < MAX_AGE_MS

    private companion object {
        const val MAX_AGE_MS = 5 * 60 * 1000L
    }
}
