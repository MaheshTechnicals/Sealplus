package com.junkfood.seal.ui.page.browser

import android.net.Uri
import com.junkfood.seal.App
import com.junkfood.seal.util.PreferenceUtil
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.Request

/**
 * Collects the media that pages in the in-app browser load.
 *
 * There are two sources: the requests of the WebView, and the script in PageScript.kt, which also
 * sees playlists without a file extension and the players inside frames. Streams that a page puts
 * together in memory have no address of their own and are not listed.
 *
 * The list is always sorted from highest to lowest resolution.
 */
object MediaSniffer {
    private val videoExtensions = setOf("mp4", "webm", "mkv", "mov", "m4v", "3gp", "flv", "avi", "ogv")
    private val audioExtensions = setOf("mp3", "m4a", "aac", "ogg", "oga", "opus", "wav", "flac")
    private val streamExtensions = setOf("m3u8", "mpd")

    /** Enough for the first MP4 boxes, and for the video's size at the start of the 'moov' box. */
    private const val HEADER_PROBE_BYTES = 64 * 1024
    /** The playlist of a film of several hours can be larger than 1 MB. */
    private const val MANIFEST_MAX_BYTES = 6 * 1024 * 1024
    private const val MIN_MEDIA_BYTES = 10_000L
    private const val MAX_ITEMS = 300

    /**
     * URLs that must not be listed again: playlists with only the picture, the sound or subtitles
     * of a stream, and files that turned out not to be media.
     */
    private val hiddenUrls: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Addresses that [offerIfPlaylist] has looked at. */
    private val unclearUrls: MutableSet<String> = ConcurrentHashMap.newKeySet()

    private val _items = MutableStateFlow<List<SniffedMedia>>(emptyList())
    val items: StateFlow<List<SniffedMedia>> = _items.asStateFlow()

    /** A page can show many videos at once. More requests than this would slow the page down. */
    private val probeLimit = Semaphore(3)

    /**
     * Returns the media kind for a request of a page, or null when it is not a file to download.
     * [headers] are the request headers that the WebView knows.
     */
    fun classify(url: String, headers: Map<String, String> = emptyMap()): SniffedKind? {
        val uri = Uri.parse(url)
        if (uri.scheme != "http" && uri.scheme != "https") return null
        val name = uri.lastPathSegment.orEmpty()
        val extension = name.substringAfterLast('.', "").lowercase()
        val accept = headers["Accept"].orEmpty()
        return when {
            extension in streamExtensions -> SniffedKind.Stream
            isPieceOfStream(url, name) -> null
            extension in videoExtensions -> SniffedKind.Video
            extension in audioExtensions -> SniffedKind.Audio
            accept.startsWith("video/", ignoreCase = true) -> SniffedKind.Video
            accept.startsWith("audio/", ignoreCase = true) -> SniffedKind.Audio
            // Only <video> and <audio> elements ask like this. The probe finds out which it is.
            headers["Accept-Encoding"].orEmpty().startsWith("identity;q=1") -> SniffedKind.Video
            else -> null
        }
    }

    private val pieceNameRegex =
        Regex("(^|[-_.])(seg|segment|chunk|frag|fragment|init)([-_.]|\\d|$)", RegexOption.IGNORE_CASE)
    private val byteRangeRegex = Regex("[?&](bytestart|byteend|range|sq)=\\d", RegexOption.IGNORE_CASE)

    /**
     * True for the pieces that players of large sites (YouTube, Facebook, Vimeo) load one by one.
     * A piece is a few silent seconds. "Download this page" gets the whole video there.
     */
    internal fun isPieceOfStream(url: String, name: String): Boolean =
        pieceNameRegex.containsMatchIn(name.substringBeforeLast('.')) ||
            byteRangeRegex.containsMatchIn(url) ||
            url.contains(".googlevideo.com/")

    private val nameHeightRegex =
        Regex("""(?<!\d)(144|240|360|480|540|720|1080|1440|2160)[pP](?![a-zA-Z])""")

    /** "360P_360K_…mp4" -> 360. Used when the file itself does not say it. */
    internal fun heightFromName(name: String): Int? =
        nameHeightRegex.find(name)?.groupValues?.get(1)?.toIntOrNull()

    /** Adds [media] if it is new, then probes it in the background. Safe to call from any thread. */
    fun offer(media: SniffedMedia) {
        if (media.url in hiddenUrls) return
        var isNew = false
        _items.update { list ->
            isNew = list.none { it.url == media.url }
            val next =
                if (isNew) (listOf(media) + list).take(MAX_ITEMS)
                else list.map { if (it.url == media.url) it.withDetailsOf(media) else it }
            next.sorted()
        }
        if (!isNew || !BrowserHttp.mayPageRequest(media.url, media.pageUrl)) return
        App.applicationScope.launch(Dispatchers.IO) {
            probeLimit.withPermit {
                // The user may have removed it, or cleared the list, while it was waiting.
                if (_items.value.none { it.url == media.url }) return@withPermit
                // Reading a file's details can wait until its own download is allowed.
                if (media.kind != SniffedKind.Stream && !PreferenceUtil.isNetworkAvailableForDownload())
                    return@withPermit
                runCatching { probe(media) }
            }
        }
    }

    /** For an answer that does not say what it is. Only its first bytes are read, once. */
    fun offerIfPlaylist(media: SniffedMedia) {
        if (_items.value.any { it.url == media.url } || !unclearUrls.add(media.url)) return
        if (!BrowserHttp.mayPageRequest(media.url, media.pageUrl)) return
        App.applicationScope.launch(Dispatchers.IO) {
            val start = probeLimit.withPermit { fetch(media, media.url, firstByte = 0, maxBytes = 400) }
            val text = start?.takeIf { it.isSuccessful }?.let { String(it.body, Charsets.UTF_8) } ?: return@launch
            if (text.trimStart().startsWith("#EXTM3U") || text.contains("<MPD")) offer(media)
        }
    }

    /** Fills in the title or thumbnail of [pageUrl] when they become known after its media. */
    fun updatePage(pageUrl: String, title: String = "", thumbnail: String = "") {
        _items.update { list -> list.withPageInfo(pageUrl, title, thumbnail) }
    }

    internal fun List<SniffedMedia>.withPageInfo(
        pageUrl: String,
        title: String,
        thumbnail: String,
    ): List<SniffedMedia> = map {
        if (it.pageUrl != pageUrl) it
        else
            it.copy(
                pageTitle = title.ifBlank { it.pageTitle },
                pageThumbnail = thumbnail.ifBlank { it.pageThumbnail },
            )
    }

    /** The page changed its address without loading another page. */
    fun movePage(from: String, to: String) {
        _items.update { list -> list.map { if (it.pageUrl == from) it.copy(pageUrl = to) else it } }
    }

    fun remove(media: SniffedMedia) {
        _items.update { list -> list.filterNot { it.key == media.key } }
    }

    fun clear() {
        hiddenUrls.clear()
        unclearUrls.clear()
        _items.value = emptyList()
    }

    /** Removes [url] and keeps it out of the list. */
    private fun hide(url: String) {
        hiddenUrls += url
        _items.update { list -> list.filterNot { it.url == url } }
    }

    private fun change(url: String, transform: (SniffedMedia) -> SniffedMedia) {
        _items.update { list -> list.map { if (it.url == url) transform(it) else it }.sorted() }
    }

    /** Real videos first, then quality, then size. The list UI needs every key to be unique. */
    internal fun List<SniffedMedia>.sorted(): List<SniffedMedia> =
        distinctBy { it.key }
            .sortedWith(
                compareByDescending<SniffedMedia> { isMainMedia(it) }
                    .thenByDescending { it.height ?: -1 }
                    .thenByDescending { it.width ?: -1 }
                    .thenByDescending { it.bitrate ?: -1L }
                    .thenByDescending { it.sizeBytes ?: -1L }
            )

    private fun probe(media: SniffedMedia) {
        if (media.kind == SniffedKind.Stream) {
            fetch(media, media.url, maxBytes = MANIFEST_MAX_BYTES)
                ?.takeIf { it.isSuccessful }
                ?.let { listManifest(media, String(it.body, Charsets.UTF_8)) }
        } else {
            probeFile(media)
        }
    }

    /**
     * Reads the size, type and resolution from the first bytes of a file. A GET and not a HEAD
     * request, which signed links refuse.
     */
    private fun probeFile(media: SniffedMedia) {
        val start = fetch(media, media.url, firstByte = 0, maxBytes = HEADER_PROBE_BYTES) ?: return
        // The page itself could load it, so it stays in the list without details.
        if (!start.isSuccessful) return

        val text = String(start.body, 0, minOf(start.body.size, 200), Charsets.ISO_8859_1).trimStart()
        if (text.startsWith("#EXTM3U")) {
            val stream = media.copy(kind = SniffedKind.Stream)
            change(media.url) { it.copy(kind = SniffedKind.Stream) }
            probe(stream)
            return
        }
        val isMedia =
            start.contentType.startsWith("video/") || start.contentType.startsWith("audio/") ||
                MediaParser.looksLikeMedia(start.body)
        // An error page, a JSON reply or a tracking pixel
        if (!isMedia || (start.totalBytes ?: MIN_MEDIA_BYTES) < MIN_MEDIA_BYTES) {
            hide(media.url)
            return
        }

        val details =
            MediaParser.parseFileDetails(start.body)
                // The 'moov' box is often after the media data (not "fast start").
                ?: MediaParser.moovAfterMediaData(start.body)
                    ?.takeIf { it < (start.totalBytes ?: Long.MAX_VALUE) }
                    ?.let { fetch(media, media.url, firstByte = it, maxBytes = HEADER_PROBE_BYTES) }
                    ?.let { MediaParser.parseFileDetails(it.body) }
        // The same file again under a newly signed link: only the new link is sure to work.
        _items.update { list ->
            list.filterNot { other ->
                other.url != media.url && other.pageUrl == media.pageUrl &&
                    start.totalBytes != null && other.sizeBytes == start.totalBytes &&
                    other.url.substringBefore('?') == media.url.substringBefore('?') &&
                    media.url.contains('?')
            }
        }
        change(media.url) {
            it.copy(
                kind = if (start.contentType.startsWith("audio/")) SniffedKind.Audio else it.kind,
                sizeBytes = start.totalBytes,
                width = details?.width ?: it.width,
                height = details?.height ?: it.height,
                durationSec = details?.seconds ?: it.durationSec,
            )
        }
    }

    /** Lists the qualities of the HLS or DASH manifest [body] found at the address of [media]. */
    private fun listManifest(media: SniffedMedia, body: String) {
        when {
            MediaParser.isHlsMaster(body) -> {
                val master = MediaParser.parseHlsMaster(media.url, body) ?: return
                hiddenUrls += master.partialUrls
                _items.update { list -> list.withHlsMaster(media, master).sorted() }
                // All qualities have the same length, so one of their playlists is enough.
                val first = (master.playable + master.withSeparateAudio).firstOrNull() ?: return
                val playlist = fetch(media, first.uri, maxBytes = MANIFEST_MAX_BYTES)
                val details =
                    playlist?.takeIf { it.isSuccessful }
                        ?.let { MediaParser.parseHlsDetails(String(it.body, Charsets.UTF_8)) }
                val isProtected = MediaParser.isHlsProtected(body)
                (master.playable.map { it.uri } + media.url).forEach { url ->
                    change(url) { item -> item.withHlsDetails(details, isProtected) }
                }
            }
            body.trimStart().startsWith("#EXTM3U") ->
                change(media.url) { it.withHlsDetails(MediaParser.parseHlsDetails(body), false) }
            MediaParser.isDash(body) -> {
                val dash = MediaParser.parseDash(body)
                _items.update { list -> list.withDash(media, dash).sorted() }
            }
            // An error page
            else -> hide(media.url)
        }
    }

    private fun SniffedMedia.withHlsDetails(
        details: MediaParser.HlsDetails?,
        masterIsProtected: Boolean,
    ): SniffedMedia {
        val isProtected = masterIsProtected || details?.isProtected == true
        if (details == null || details.segments == 0) return copy(isProtected = isProtected)
        val estimate =
            bitrate?.takeUnless { details.isLive }?.let { (it / 8.0 * details.seconds).toLong() }
        return copy(
            segments = details.segments.takeUnless { details.isLive },
            durationSec = details.seconds,
            sizeBytes = estimate ?: sizeBytes,
            sizeIsEstimate = estimate != null,
            isLive = details.isLive,
            isProtected = isProtected,
        )
    }

    /**
     * Replaces the entry of [offered] with one entry per quality. Qualities with their own sound
     * are downloaded directly, the others through the master, where yt-dlp adds the sound.
     */
    internal fun List<SniffedMedia>.withHlsMaster(
        offered: SniffedMedia,
        master: MediaParser.HlsMaster,
    ): List<SniffedMedia> {
        // The entry may have received its page title after it was offered.
        val entry = firstOrNull { it.url == offered.url } ?: offered
        val replaced = master.partialUrls + master.playable.map { it.uri } + offered.url
        val others = filterNot { it.url in replaced }
        fun MediaParser.HlsVariant.toMedia(url: String, pickHeight: Int?) =
            entry.copy(
                url = url,
                width = width,
                height = height,
                bitrate = bitrate,
                pickHeight = pickHeight,
            )
        return others +
            master.playable.map { it.toMedia(it.uri, pickHeight = null) } +
            master.withSeparateAudio.map { it.toMedia(offered.url, it.height) }
    }

    internal fun List<SniffedMedia>.withDash(
        offered: SniffedMedia,
        dash: MediaParser.DashDetails,
    ): List<SniffedMedia> {
        val entry =
            (firstOrNull { it.url == offered.url } ?: offered).copy(
                durationSec = dash.seconds,
                isLive = dash.isLive,
                isProtected = dash.isProtected,
            )
        if (dash.qualities.isEmpty()) return map { if (it.url == offered.url) entry else it }
        return filterNot { it.url == offered.url } +
            dash.qualities.map { quality ->
                val size = dash.seconds?.let { s -> quality.bitrate?.let { (it / 8.0 * s).toLong() } }
                entry.copy(
                    width = quality.width,
                    height = quality.height,
                    bitrate = quality.bitrate,
                    pickHeight = quality.height,
                    sizeBytes = size,
                    sizeIsEstimate = size != null,
                )
            }
    }

    private class Fetched(
        val isSuccessful: Boolean,
        val contentType: String,
        /** Size of the whole file, or null when the server does not say it. */
        val totalBytes: Long?,
        val body: ByteArray,
    )

    /** Loads up to [maxBytes] of [url], as the player on the page would. */
    private fun fetch(
        media: SniffedMedia,
        url: String,
        firstByte: Long? = null,
        maxBytes: Int,
    ): Fetched? =
        runCatching {
                val request =
                    Request.Builder().url(url).asPage(media.referer, media.origin, media.pageUserAgent)
                if (firstByte != null)
                    request.header("Range", "bytes=$firstByte-${firstByte + maxBytes - 1}")
                BrowserHttp.clientFor(media.referer).newCall(request.build()).execute().use { response ->
                    val stream = response.body?.byteStream()
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(16 * 1024)
                    // Servers that ignore Range would send the whole file, so read at most the limit.
                    while (stream != null && out.size() < maxBytes) {
                        val n = stream.read(buffer, 0, minOf(buffer.size, maxBytes - out.size()))
                        if (n <= 0) break
                        out.write(buffer, 0, n)
                    }
                    val total =
                        if (response.code == 206)
                            response.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
                        else response.header("Content-Length")?.toLongOrNull()
                    Fetched(
                        isSuccessful = response.isSuccessful,
                        contentType = response.header("Content-Type").orEmpty().lowercase(),
                        totalBytes = total?.takeIf { it > 0 },
                        body = out.toByteArray(),
                    )
                }
            }
            .getOrNull()
}
