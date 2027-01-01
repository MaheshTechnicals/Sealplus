package com.junkfood.seal.util

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** What a file is, as far as its name says it. */
enum class FileKind {
    Video,
    Audio,
    Subtitles,
    Image,
    Archive,
    App,
    Document,
    Other;

    /** Neither seen nor heard. Downloads lists them under "Files". */
    val isPlainFile: Boolean
        get() = this != Video && this != Audio && this != Subtitles

    companion object {
        private val endings =
            mapOf(
                    Video to
                        "mp4 mkv webm mov m4v 3gp 3g2 flv avi ts mts m2ts mpg mpeg wmv ogv f4v vob asf rm rmvb",
                    Audio to "mp3 aac opus m4a m4b flac wav ogg oga wma amr mka weba aiff aif ape mid midi",
                    Subtitles to "lrc vtt srt ass ssa json3 srv1 srv2 srv3 ttml",
                    Image to "jpg jpeg png webp gif avif heic heif bmp svg tif tiff ico psd",
                    Archive to "zip rar 7z tar gz tgz bz2 xz zst br lz4 cab iso img dmg",
                    App to "apk apks apkm xapk aab exe msi msix deb rpm appimage jar ipa pkg",
                    Document to
                        "pdf doc docx odt rtf txt md epub mobi azw3 djvu xls xlsx ods csv ppt pptx odp " +
                            "json xml html htm",
                )
                .flatMap { (kind, names) -> names.split(' ').map { it to kind } }
                .toMap()

        /** [name] can also be a path, or the link of a file on the SD card. */
        fun of(name: String): FileKind = endings[endingOf(name)] ?: Other
    }
}

/** "zip" for "Backup.ZIP", or "" when there is none. */
internal fun endingOf(name: String): String =
    name.substringAfterLast('.', "").lowercase().takeIf { it.matches(Regex("[a-z0-9]{1,8}")) }.orEmpty()

/** A page that makes the file. Its own name says nothing about it. */
private val pageEndings = setOf("php", "php5", "asp", "aspx", "ashx", "jsp", "jspx", "cgi", "pl", "do", "action", "html", "htm")

/** What servers say when they do not know what a file is. */
private val unknownTypes =
    setOf(
        "", "application/octet-stream", "binary/octet-stream", "application/binary", "application/download",
        "application/force-download", "application/x-force-download", "application/x-download", "application/unknown",
    )

/**
 * The name of the file at the end of [url], or null when the address has none. Android would turn
 * "System.zip" into "System.bin" if the server does not know what it is.
 */
internal fun fileNameIn(url: String, mimeType: String?): String? {
    val name = url.toHttpUrlOrNull()?.pathSegments?.lastOrNull { it.isNotBlank() } ?: return null
    val ending = endingOf(name)
    if (ending.none { it in 'a'..'z' } || ending in pageEndings) return null
    val isUnknownType = mimeType.orEmpty().substringBefore(';').trim().lowercase() in unknownTypes
    return name.takeIf { isUnknownType || FileKind.of(name) != FileKind.Other }
}

/** [name] as a file can be called, with the [ending] that it must keep. */
internal fun safeFileNameWith(name: String, ending: String): String {
    if (ending.isEmpty()) return FileUtil.safeFileName(name)
    val base = if (name.endsWith(".$ending", ignoreCase = true)) name.dropLast(ending.length + 1) else name
    return FileUtil.safeFileName(base) + ".$ending"
}
