package com.junkfood.seal.ui.page.browser

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import com.junkfood.seal.App
import com.junkfood.seal.BuildConfig
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.common.ToastKind
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FileKind
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.endingOf
import com.junkfood.seal.util.fileNameIn
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.nextFreeFile
import com.junkfood.seal.util.safeFileNameWith
import java.io.File
import java.net.URLDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

/** A file that a page wants to save, for example a document behind a "Download" button. */
internal data class FileToDownload(
    val url: String,
    val name: String,
    val mimeType: String = "",
    val sizeBytes: Long? = null,
    val referer: String = "",
    val userAgent: String = "",
    /** The page that was shown. [referer] is often only its site. */
    val pageUrl: String = "",
) {
    /** As the file can be called on a phone. */
    val safeName: String
        get() = safeFileNameWith(name, endingOf(name))

    /** There is nothing to find out about it. So it starts at once, and stays as the site has made it. */
    val isWholeMedia: Boolean
        get() = FileKind.of(name).let { it == FileKind.Video || it == FileKind.Audio } && sizeBytes != null

    /** Videos and music can also be saved as audio. */
    fun asMedia(): SniffedMedia? {
        if (!url.startsWith("http")) return null
        val kind =
            when {
                mimeType.startsWith("video/") -> SniffedKind.Video
                mimeType.startsWith("audio/") -> SniffedKind.Audio
                mimeType.contains("mpegurl", ignoreCase = true) -> SniffedKind.Stream
                else -> MediaSniffer.classify("https://file/${Uri.encode(name)}")
            } ?: return null
        return SniffedMedia(
            url = url,
            pageUrl = referer,
            pageUserAgent = userAgent,
            kind = kind,
            pageTitle = cleanBaseName(name),
            sizeBytes = sizeBytes,
        )
    }
}

/** Reads the name from a Content-Disposition header, or makes one from the address. */
internal fun fileNameOf(url: String, disposition: String?, mimeType: String?): String =
    nameFromDisposition(disposition.orEmpty())
        ?: if (url.startsWith("data:")) {
            val type = url.removePrefix("data:").substringBefore(',').substringBefore(';')
            "file." + (MimeTypeMap.getSingleton().getExtensionFromMimeType(type) ?: "txt")
        } else fileNameIn(url, mimeType) ?: URLUtil.guessFileName(url, disposition, mimeType)

/** URLUtil only knows filename="…" and not filename*=UTF-8''…, the form for other scripts. */
internal fun nameFromDisposition(disposition: String): String? {
    val encoded =
        Regex("filename\\*\\s*=\\s*([\\w-]+)'[^']*'([^;\\s]+)", RegexOption.IGNORE_CASE).find(disposition)
    if (encoded != null) {
        val (charset, value) = encoded.destructured
        runCatching { URLDecoder.decode(value.replace("+", "%2B"), charset) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?.let {
                return it.substringAfterLast('/')
            }
    }
    val plain = Regex("filename\\s*=\\s*(?:\"([^\"]*)\"|([^;]+))", RegexOption.IGNORE_CASE).find(disposition)
    return plain
        ?.groupValues
        ?.drop(1)
        ?.firstOrNull { it.isNotBlank() }
        ?.trim()
        ?.substringAfterLast('/')
        ?.takeIf { it.isNotBlank() }
}

/** Shows why a download may not start now. Returns true when it may. */
internal fun checkNetworkForDownload(context: Context): Boolean {
    if (PreferenceUtil.isNetworkAvailableForDownload()) return true
    context.makeToast(PreferenceUtil.getNetworkErrorMessage())
    return false
}

/**
 * A file of a site, as it is. Videos and music go to their own folders, and everything else to
 * Download/SealPlus/Files. Home shows how far it is, and it can be paused.
 */
internal fun enqueueFile(downloader: DownloaderV2, file: FileToDownload, name: String) {
    val type =
        Task.TypeInfo.File(
            name = safeFileNameWith(name, endingOf(file.name)),
            pageUrl = file.pageUrl,
            sizeBytes = file.sizeBytes,
        )
    val preferences =
        DownloadUtil.DownloadPreferences.createFromPreferences()
            .copy(
                cookies = false,
                browserCookies = true,
                referer = file.referer,
                pageUserAgent = file.userAgent,
                // As for videos from the browser.
                privateMode = false,
            )
    val unfinished =
        downloader.getTaskStateMap().entries.firstOrNull { (task, state) ->
            type.sizeBytes != null &&
                task.type is Task.TypeInfo.File &&
                task.type.name == type.name &&
                task.type.sizeBytes == type.sizeBytes &&
                state.downloadState is Task.DownloadState.Restartable
        }
    if (unfinished != null) {
        downloader.continueWith(unfinished.key, file.url, preferences)
        return
    }
    downloader.enqueue(
        Task(url = file.url, type = type, preferences = preferences),
        Task.State(
            downloadState = Task.DownloadState.Idle,
            videoInfo = null,
            viewState =
                Task.ViewState(
                    url = file.pageUrl.ifEmpty { file.url },
                    title = type.name,
                    uploader = Uri.parse(file.pageUrl.ifEmpty { file.url }).host.orEmpty(),
                    fileSizeApprox = file.sizeBytes?.toDouble() ?: .0,
                ),
        ),
    )
}

/** Saves a file that the page holds in the address itself: "data:text/plain,hello". */
internal fun saveDataUrl(context: Context, file: FileToDownload, name: String) =
    saveContent(context, file, name) { it.writeBytes(decodeDataUrl(file.url)) }

/** Saves a file that needs no download to Download/SealPlus/Files. [write] fills it. */
internal fun saveContent(
    context: Context,
    file: FileToDownload,
    name: String,
    write: (File) -> Unit,
) {
    val fileName = safeFileNameWith(name, endingOf(file.name).ifEmpty { "txt" })
    App.applicationScope.launch(Dispatchers.IO) {
        val result = runCatching {
            val folder = File(FileUtil.getExternalDownloadDirectory(), "Files").apply { mkdirs() }
            val saved = nextFreeFile(folder, fileName.substringBeforeLast('.'), fileName.substringAfterLast('.'))
            runCatching { write(saved) }.onFailure { saved.delete() }.getOrThrow()
            DownloadUtil.addFilesToHistory(FileUtil.scanSavedFiles(listOf(saved)), file.pageUrl)
        }
        withContext(Dispatchers.Main) {
            context.makeToast(
                if (result.isSuccess) R.string.browser_file_saved else R.string.browser_download_failed
            )
        }
    }
}

/** The content of "data:text/plain;base64,aGVsbG8=". */
private fun decodeDataUrl(url: String): ByteArray {
    val (header, content) = url.removePrefix("data:").split(',', limit = 2)
    val text = URLDecoder.decode(content.replace("+", "%2B"), "ISO-8859-1")
    return if (header.endsWith(";base64")) Base64.decode(text, Base64.DEFAULT)
    else text.toByteArray(Charsets.ISO_8859_1)
}

/** Saves one image to Download/SealPlus/Images, sending the page's Referer and User-Agent. */
internal fun downloadImage(context: Context, url: String, pageUrl: String, userAgent: String) {
    App.applicationScope.launch(Dispatchers.IO) {
        val saved = runCatching {
            val (type, bytes) =
                if (url.startsWith("data:")) url.substringBefore(',') to decodeDataUrl(url)
                else {
                    val request =
                        Request.Builder()
                            .url(url)
                            .asPage(PageScript.refererFor(pageUrl, url), origin = "", userAgent)
                            .build()
                    BrowserHttp.client.newCall(request).execute().use { response ->
                        check(response.isSuccessful) { "HTTP ${response.code}" }
                        response.header("Content-Type").orEmpty() to response.body!!.bytes()
                    }
                }
            val extension =
                listOf("png", "webp", "gif", "avif", "svg").firstOrNull { type.contains(it) } ?: "jpg"
            val folder = File(FileUtil.getExternalDownloadDirectory(), "Images").apply { mkdirs() }
            val file = File(folder, "Image_${System.currentTimeMillis()}.$extension")
            file.writeBytes(bytes)
            FileUtil.scanSavedFiles(listOf(file))
            file.absolutePath
        }
        withContext(Dispatchers.Main) {
            saved
                .onSuccess { context.makeToast(context.getString(R.string.browser_image_saved, it), ToastKind.Success) }
                .onFailure { context.makeToast(R.string.browser_download_failed) }
        }
    }
}

/** Some sites show a page to browsers, and give the file at once to everything else. */
private const val APP_USER_AGENT = "SealPlus/${BuildConfig.VERSION_NAME}"

/**
 * Asks the server what is behind a link. Returns null for a web page, which yt-dlp looks into.
 *
 * @param userAgent of the browser when the link comes from there
 */
internal suspend fun findFileBehind(link: String, pageUrl: String, userAgent: String): FileToDownload? =
    withContext(Dispatchers.IO) {
        runCatching {
                val referer = PageScript.refererFor(pageUrl, link)
                val request =
                    Request.Builder()
                        .url(link)
                        .asPage(referer, origin = "", userAgent.ifEmpty { APP_USER_AGENT })
                        .header("Range", "bytes=0-0")
                        .build()
                BrowserHttp.client.newCall(request).execute().use { response ->
                    val type = response.header("Content-Type").orEmpty().substringBefore(';').trim()
                    if (!response.isSuccessful || type.contains("html") || type.isEmpty()) null
                    else
                        FileToDownload(
                            // The address after all redirects, so it gets its own cookies.
                            url = response.request.url.toString(),
                            name = fileNameOf(response.request.url.toString(), response.header("Content-Disposition"), type),
                            mimeType = type,
                            sizeBytes =
                                (response.header("Content-Range")?.substringAfterLast('/')
                                        ?: response.header("Content-Length"))
                                    ?.toLongOrNull(),
                            referer = referer,
                            userAgent = userAgent,
                            pageUrl = pageUrl.ifEmpty { link },
                        )
                }
            }
            .getOrNull()
    }

/** Sends a web page through the normal downloader (yt-dlp), keeping the page's Referer. */
internal fun startLinkDownload(downloader: DownloaderV2, target: LongPressTarget, link: String) {
    val preferences =
        DownloadUtil.DownloadPreferences.createFromPreferences().copy(
            cookies = false,
            browserCookies = true,
            downloadPlaylist = false,
            referer = target.pageUrl,
            pageUserAgent = target.userAgent,
        )
    downloader.enqueue(Task(url = link, preferences = preferences))
}

/** The name that is suggested for [media]: the title of its page, as in 1DM. */
internal fun suggestedName(media: SniffedMedia): String {
    val hasTitle = media.pageTitle.isNotBlank() && !isAddress(media.pageTitle, media.url)
    // One of several files on a page has a name of its own.
    val ownName = media.name.removeSuffix("." + media.fileName.substringAfterLast('.', "")).takeIf { it.isNotBlank() }
    return cleanBaseName(ownName ?: if (hasTitle) media.pageTitle else media.fileName.substringBeforeLast('.'))
}

/** A video that is opened by its own link has no page. Its title is then the link. */
internal fun isAddress(title: String, url: String): Boolean {
    val text = title.trim().substringAfter("://").trimEnd('/', '…')
    return '/' in text && url.substringAfter("://").startsWith(text)
}

/**
 * Starts a download for a sniffed file with the saved preferences. The Referer, Origin, User-Agent
 * and cookies of the page are sent too, so sites that check them still serve the file.
 */
internal fun enqueueSniffed(
    downloader: DownloaderV2,
    media: SniffedMedia,
    name: String,
    audioOnly: Boolean,
) {
    val saved = DownloadUtil.DownloadPreferences.createFromPreferences()
    // Names that will be used but are not on disk yet
    val reserved =
        downloader
            .getTaskStateMap()
            .filterValues { it.downloadState !is Task.DownloadState.Completed }
            .keys
            .map { it.preferences.newTitle }
    // Same title again: add " (2)", " (3)"... so the new file does not collide with the old one.
    val baseName =
        uniqueBaseName(browserDownloadDirs(saved, audioOnly), cleanBaseName(name), reserved)
    val preferences =
        saved.copy(
            extractAudio = audioOnly,
            cookies = false,
            browserCookies = true,
            downloadPlaylist = false,
            referer = media.referer,
            origin = media.origin,
            pageUserAgent = media.pageUserAgent,
            formatIdString = media.pickHeight.takeUnless { audioOnly }?.let(::formatForHeight).orEmpty(),
            // Use a clean name: the signed URL's query string must not end up in the file name.
            outputTemplate = DownloadUtil.templateOf(baseName) + ".%(ext)s",
            // The same name is used to find the finished file for Downloads history.
            newTitle = baseName,
            // Browser downloads always go to Downloads history, so they show in the list and in
            // "Recent downloads" even when the global Incognito setting is on.
            privateMode = false,
        )
    // Start the card with the real name too, so it never shows the URL while downloading.
    downloader.enqueue(
        Task(url = media.url, preferences = preferences),
        Task.State(
            downloadState = Task.DownloadState.Idle,
            videoInfo = null,
            viewState =
                Task.ViewState(
                    url = media.url,
                    title = baseName,
                    thumbnailUrl = media.pageThumbnail.takeIf { it.isNotBlank() },
                ),
        ),
    )
}

/** yt-dlp format for one quality of a stream, with sound. Falls back to the next lower one. */
internal fun formatForHeight(height: Int): String =
    "bv*[height=$height]+ba/b[height=$height]/bv*[height<=$height]+ba/b[height<=$height]/b"

/**
 * Folders a browser download can be saved in, as chosen in DownloadUtil.downloadVideo.
 *
 * Empty for SD card downloads, because Android renames a file there when its name is taken.
 */
private fun browserDownloadDirs(
    preferences: DownloadUtil.DownloadPreferences,
    isAudio: Boolean,
): List<File> {
    if (preferences.sdcard) return emptyList()
    val dir =
        File(
            when {
                preferences.privateDirectory -> App.privateDownloadDir
                isAudio -> App.audioDownloadDir
                else -> App.videoDownloadDir
            }
        )
    // yt-dlp's generic extractor handles direct media links, and names the site subfolder.
    return if (preferences.subdirectoryExtractor) listOf(dir, dir.resolve("Generic")) else listOf(dir)
}

/**
 * Returns [base] if no file in [dirs] starts with "base." and [reserved] does not contain it,
 * otherwise "base (2)", "base (3)"... Case is ignored, as it is on Android's shared storage.
 */
internal fun uniqueBaseName(
    dirs: List<File>,
    base: String,
    reserved: Collection<String> = emptyList(),
): String {
    val names = dirs.flatMap { it.list()?.toList().orEmpty() }
    fun taken(candidate: String) =
        reserved.any { it.equals(candidate, ignoreCase = true) } ||
            names.any {
                it.equals(candidate, ignoreCase = true) ||
                    it.startsWith("$candidate.", ignoreCase = true)
            }
    if (!taken(base)) return base
    var n = 2
    while (taken("$base ($n)")) n++
    return "$base ($n)"
}

private val mediaExtensionRegex =
    Regex(
        "\\.(mp4|webm|mkv|mov|m4v|3gp|flv|avi|mp3|m4a|aac|ogg|oga|opus|wav|flac|m3u8|mpd)$",
        RegexOption.IGNORE_CASE,
    )

/**
 * Turns a page title or file name into a safe file name without an extension. Only a media
 * extension is removed, so "Episode 1. The Start" stays whole.
 */
internal fun cleanBaseName(name: String): String =
    FileUtil.safeFileName(name.trim().replace(mediaExtensionRegex, ""))
