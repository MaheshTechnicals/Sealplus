package com.junkfood.seal.download

/**
 * Tells which part of a video yt-dlp downloads at the moment. Videos in high quality come as two
 * files, first the picture and then the sound: "Title.f137.mp4" and "Title.f251.webm".
 */
internal class DownloadedPart {
    private var pictureFormat: String? = null

    var isSound = false
        private set

    /** Needs every line of the output: the name of a file is printed only once. */
    fun onLine(line: String) {
        val format = fileName.find(line)?.groupValues?.get(1) ?: return
        if (pictureFormat == null) pictureFormat = format
        isSound = format != pictureFormat
    }

    private companion object {
        val fileName =
            Regex("""^\[download] .+\.f([\w-]+)\.\w+(?: has already been downloaded)?\s*$""")
    }
}
