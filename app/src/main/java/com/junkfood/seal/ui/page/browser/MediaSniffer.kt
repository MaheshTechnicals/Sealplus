package com.junkfood.seal.ui.page.browser

import android.net.Uri
import com.junkfood.seal.App
import com.junkfood.seal.util.PreferenceUtil
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request

/**
 * Collects the media that pages in the in-app browser load.
 *
 * There are two sources: the requests of the WebView, and the script in PageScript.kt, which also
 * sees playlists without a file extension, the players inside frames, and files that a page names
 * but has not loaded. Streams that a page puts together in memory have no address of their own and
 * are not listed.
 *
 * The list has no order of its own, see [inOrder].
 */
object MediaSniffer {
    private val videoExtensions =
        setOf(
            "mp4", "webm", "mkv", "mov", "m4v", "3gp", "3g2", "flv", "f4v", "avi", "ogv", "ogm", "wmv",
            "asf", "mpg", "mpeg", "m2ts", "mts", "vob",
        )
    private val audioExtensions =
        setOf("mp3", "m4a", "m4b", "aac", "ogg", "oga", "opus", "wav", "flac", "wma", "mka", "weba", "aiff", "ac3")
    /** Whole recordings end with "ts" as well, but so do the pieces of most streams. */
    internal val fileExtensions = videoExtensions + audioExtensions + "ts"
    private val pictureExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "avif", "svg", "ico", "bmp")
    private val streamExtensions = setOf("m3u8", "mpd")

    /** Enough for the first MP4 boxes, and for the video's size at the start of the 'moov' box. */
    private const val HEADER_PROBE_BYTES = 64 * 1024
    private const val NAMED_PROBE_BYTES = 8 * 1024
    /** The playlist of a film of several hours can be larger than 1 MB. */
    private const val MANIFEST_MAX_BYTES = 6 * 1024 * 1024
    private const val MIN_MEDIA_BYTES = 10_000L
    private const val MIN_SAME_FILE_BYTES = 100_000L
    private const val MAX_MEASURED_QUALITIES = 8
    /** Enough of a piece of a stream to find the first whole picture in it. */
    private const val PIECE_PROBE_BYTES = 256 * 1024
    private const val ANSWER_MAX_BYTES = 400_000
    /** An answer with more files is about many videos, and not about the one on the page. */
    private const val ANSWER_MAX_LINKS = 12
    private const val MAX_ITEMS = 300

    /**
     * URLs that must not be listed again: playlists with only the picture, the sound or subtitles
     * of a stream, and files that turned out not to be media.
     */
    private val hiddenUrls: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Addresses that the functions for unclear answers have looked at. */
    private val unclearUrls: MutableSet<String> = ConcurrentHashMap.newKeySet()

    private val _items = MutableStateFlow<List<SniffedMedia>>(emptyList())
    val items: StateFlow<List<SniffedMedia>> = _items.asStateFlow()

    /** The page that the user looks at. Its files are looked at before those of the pages before it. */
    @Volatile var shownPage: String = ""

    private class Probe(val media: SniffedMedia, val run: () -> Unit)

    private val waitingProbes = mutableListOf<Probe>()
    private var probeWorkers = 0

    /** A page can show many videos at once. More requests than this would slow the page down. */
    private const val MAX_PROBE_WORKERS = 4

    private fun probeLater(media: SniffedMedia, run: () -> Unit) {
        synchronized(waitingProbes) {
            waitingProbes += Probe(media, run)
            if (probeWorkers >= MAX_PROBE_WORKERS) return
            probeWorkers++
        }
        App.applicationScope.launch(Dispatchers.IO) {
            while (true) {
                val next =
                    synchronized(waitingProbes) {
                        val best =
                            waitingProbes.minWithOrNull(
                                compareByDescending<Probe> { it.media.pageUrl == shownPage }
                                    .thenBy { it.media.isOnlyNamed }
                            )
                        if (best == null) probeWorkers-- else waitingProbes -= best
                        best
                    } ?: break
                runCatching { next.run() }
            }
        }
    }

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
            // Some pages put a picture where a video belongs.
            extension in pictureExtensions || isPieceOfStream(url, name) -> null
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
            // The list UI needs every key to be unique.
            next.distinctBy { it.key }
        }
        if (!isNew || !BrowserHttp.mayPageRequest(media.url, media.pageUrl)) return
        probeLater(media) {
            // The user may have removed it, or cleared the list, while it was waiting.
            val isThere = _items.value.any { it.url == media.url }
            // Reading a file's details can wait until its own download is allowed.
            if (isThere && (media.kind == SniffedKind.Stream || PreferenceUtil.isNetworkAvailableForDownload())) probe(media)
        }
    }

    /** For an answer that does not say what it is. Only its first bytes are read, once. */
    fun offerIfPlaylist(media: SniffedMedia) =
        look(media, maxBytes = 400) { answer ->
            val text = String(answer.body, Charsets.UTF_8)
            if (text.trimStart().startsWith("#EXTM3U") || text.contains("<MPD")) offer(media)
        }

    /** For a file that a script has loaded. It can also be a piece of something larger. */
    fun offerIfFile(media: SniffedMedia) =
        look(media, maxBytes = 1024) { answer ->
            val isWhole = !MediaParser.isPieceOfStream(answer.body, answer.totalBytes)
            if (MediaParser.looksLikeMedia(answer.body) && isWhole) offer(media)
        }

    /** For an answer that may name the files of the video on the page, for example in all qualities. */
    fun offerLinksIn(answerMedia: SniffedMedia) =
        look(answerMedia, maxBytes = ANSWER_MAX_BYTES) { answer ->
            val links = MediaParser.linksIn(String(answer.body, Charsets.UTF_8))
            if (links.size > ANSWER_MAX_LINKS) return@look
            links.forEach { link ->
                val name = Uri.parse(link).lastPathSegment.orEmpty()
                val kind = classify(link)
                if (kind != null && !isPieceOfStream(link, name)) offer(answerMedia.copy(url = link, kind = kind, isOnlyNamed = true))
            }
        }

    /** Loads the start of an answer once more, because the page's own copy cannot be read. */
    private fun look(media: SniffedMedia, maxBytes: Int, then: (Fetched) -> Unit) {
        if (_items.value.any { it.url == media.url } || !unclearUrls.add(media.url)) return
        if (!BrowserHttp.mayPageRequest(media.url, media.pageUrl) || AdBlocker.isAdHost(media.host)) return
        probeLater(media) {
            fetch(media, media.url, firstByte = 0L.takeIf { maxBytes < ANSWER_MAX_BYTES }, maxBytes = maxBytes)
                ?.takeIf { it.isSuccessful }
                ?.let(then)
        }
    }

    /** What a player on [pageUrl] shows, whose video comes from the memory of the page. */
    fun describePlaying(pageUrl: String, width: Int, height: Int, seconds: Double?) {
        _items.update { list ->
            val unknown =
                list.filter {
                    it.pageUrl == pageUrl && it.kind == SniffedKind.Stream && it.height == null &&
                        (seconds == null || it.durationSec == null || abs(it.durationSec - seconds) < 2)
                }
            // With two of them, nobody knows which one is playing.
            val playing = unknown.singleOrNull() ?: return@update list
            // Its qualities are in the list already, so this is a part of it.
            if (list.any { it.height != null && it.isSameVideoAs(playing) }) return@update list
            list.map { if (it.key == playing.key) it.copy(width = width, height = height) else it }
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
        synchronized(waitingProbes) { waitingProbes.clear() }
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
        _items.update { list -> list.map { if (it.url == url) transform(it) else it } }
    }

    private fun probe(media: SniffedMedia) {
        if (media.kind == SniffedKind.Stream) {
            val answer = fetch(media, media.url, maxBytes = MANIFEST_MAX_BYTES)
            if (answer?.isSuccessful == true) listManifest(media, String(answer.body, Charsets.UTF_8))
            else removeIfOnlyNamed(media.url)
        } else {
            probeFile(media)
        }
    }

    /** What the page could load itself stays in the list, without details. */
    private fun removeIfOnlyNamed(url: String) =
        _items.update { list -> list.filterNot { it.url == url && it.isOnlyNamed } }

    /**
     * Reads the size, type and resolution from the first bytes of a file. A GET and not a HEAD
     * request, which signed links refuse.
     */
    private fun probeFile(media: SniffedMedia) {
        // A gallery names many files that nobody will ask for.
        val length = if (media.isOnlyNamed && !media.isLinked) NAMED_PROBE_BYTES else HEADER_PROBE_BYTES
        val start = fetch(media, media.url, firstByte = 0, maxBytes = length)
        if (start?.isSuccessful != true) return removeIfOnlyNamed(media.url)

        val text = String(start.body, 0, minOf(start.body.size, 200), Charsets.ISO_8859_1).trimStart()
        if (text.startsWith("#EXTM3U")) {
            val stream = media.copy(kind = SniffedKind.Stream)
            change(media.url) { it.copy(kind = SniffedKind.Stream) }
            probe(stream)
            return
        }
        val looksLikeMedia = MediaParser.looksLikeMedia(start.body)
        val isMedia =
            looksLikeMedia || start.contentType.startsWith("video/") || start.contentType.startsWith("audio/")
        // A page does not link to the pieces of a stream, so what it links to is a whole recording.
        val isPiece =
            looksLikeMedia && !media.isOnlyNamed && MediaParser.isPieceOfStream(start.body, start.totalBytes)
        // An error page, a JSON reply or a tracking pixel
        if (!isMedia || isPiece || (start.totalBytes ?: MIN_MEDIA_BYTES) < MIN_MEDIA_BYTES) {
            hide(media.url)
            return
        }

        val quickDetails =
            MediaParser.parseFileDetails(start.body, start.totalBytes)
                // The 'moov' box is often after the media data (not "fast start").
                ?: MediaParser.moovAfterMediaData(start.body)
                    ?.takeIf { it < (start.totalBytes ?: Long.MAX_VALUE) }
                    ?.let { fetch(media, media.url, firstByte = it, maxBytes = HEADER_PROBE_BYTES) }
                    ?.let { MediaParser.parseFileDetails(it.body) }
        val isUnclear = media.kind == SniffedKind.Video && quickDetails?.width == null && quickDetails?.hasPicture != false
        val details =
            if (isUnclear && start.isPart && start.totalBytes != null)
                MediaReader.read(
                    RemoteSource(
                        size = start.totalBytes,
                        start = start.body,
                        load = { at, length ->
                            fetch(media, media.url, firstByte = at, maxBytes = length)?.takeIf { it.isPart }?.body
                        },
                    )
                ) ?: quickDetails
            else quickDetails
        if (start.totalBytes != null) {
            // The same file again. What the page has loaded surely works, and of two signed links the
            // newer one.
            val isNamedTwice =
                media.isOnlyNamed &&
                    _items.value.any { it.isSameFileAs(media, start.totalBytes) && !it.isOnlyNamed }
            if (isNamedTwice) return hide(media.url)
            _items.update { list -> list.filterNot { it.isSameFileAs(media, start.totalBytes) } }
        }
        change(media.url) {
            it.copy(
                kind =
                    if (start.contentType.startsWith("audio/") || details?.hasPicture == false) SniffedKind.Audio
                    else it.kind,
                sizeBytes = start.totalBytes,
                width = details?.width ?: it.width,
                height = details?.height ?: it.height,
                durationSec =
                    details?.seconds?.takeIf { seconds ->
                        start.totalBytes == null || MediaParser.isPossibleLength(seconds, start.totalBytes)
                    } ?: it.durationSec,
                isSilent = details?.hasPicture == true && details.hasSound == false,
            )
        }
    }

    /** Two different videos of a page do not have the same size, down to the last byte. */
    private fun SniffedMedia.isSameFileAs(media: SniffedMedia, itsBytes: Long): Boolean =
        url != media.url && pageUrl == media.pageUrl && kind != SniffedKind.Stream && !sizeIsEstimate &&
            sizeBytes == itsBytes && itsBytes > MIN_SAME_FILE_BYTES

    /** Lists the qualities of the HLS or DASH manifest [body] found at the address of [media]. */
    private fun listManifest(media: SniffedMedia, body: String) {
        when {
            MediaParser.isHlsMaster(body) -> {
                val master = MediaParser.parseHlsMaster(media.url, body) ?: return
                hiddenUrls += master.partialUrls
                _items.update { list -> list.withHlsMaster(media, master).distinctBy { it.key } }
                // All qualities have the same length, so one of their playlists is enough.
                val qualities = master.playable + master.withSeparateAudio
                val details = qualities.firstOrNull()?.let { readPlaylist(media, it.uri) }
                val isProtected = MediaParser.isHlsProtected(body)
                (master.playable.map { it.uri } + media.url).forEach { url ->
                    change(url) { item -> item.withHlsDetails(details, isProtected) }
                }
                forgetOlderLinks(media)
                measureQualities(media, qualities, details)
                // Few playlists say nothing about their qualities. The videos themselves do.
                qualities
                    .filter { it.height == null }
                    .take(4)
                    .forEach { quality ->
                        val its =
                            (if (quality == qualities.first()) details else readPlaylist(media, quality.uri))
                                ?: return@forEach
                        val key = if (quality in master.playable) quality.uri else media.url
                        describeStream(media, key, quality.uri, its)
                    }
            }
            body.trimStart().startsWith("#EXTM3U") -> {
                val details = MediaParser.parseHlsDetails(body)
                change(media.url) { it.withHlsDetails(details, false) }
                forgetOlderLinks(media)
                describeStream(media, media.url, media.url, details)
            }
            MediaParser.isDash(body) -> {
                val dash = MediaParser.parseDash(body)
                _items.update { list -> list.withDash(media, dash).distinctBy { it.key } }
                forgetOlderLinks(media)
            }
            // An error page
            else -> hide(media.url)
        }
    }

    private fun readPlaylist(media: SniffedMedia, url: String): MediaParser.HlsDetails? =
        fetch(media, url, maxBytes = MANIFEST_MAX_BYTES)
            ?.takeIf { it.isSuccessful }
            ?.let { MediaParser.parseHlsDetails(String(it.body, Charsets.UTF_8)) }

    /** A reloaded page gets the same stream under a newly signed link. Only that one is sure to work. */
    private fun forgetOlderLinks(media: SniffedMedia) =
        _items.update { list -> list.withoutOlderLinks(media.url) }

    internal fun List<SniffedMedia>.withoutOlderLinks(url: String): List<SniffedMedia> {
        val current = firstOrNull { (it.manifestUrl ?: it.url) == url } ?: return this
        return filterNot { other ->
            val itsUrl = other.manifestUrl ?: other.url
            itsUrl != url && itsUrl.contains('?') && other.kind == SniffedKind.Stream &&
                itsUrl.substringBefore('?') == url.substringBefore('?') && other.isSameVideoAs(current)
        }
    }

    /**
     * Finds out the resolution and the size of a stream whose playlist says neither. The entry has
     * the address [url], and its pieces are listed in the playlist [playlistUrl].
     */
    private fun describeStream(
        media: SniffedMedia,
        url: String,
        playlistUrl: String,
        details: MediaParser.HlsDetails,
    ) {
        if (details.isProtected || details.pieces.isEmpty()) return
        val base = playlistUrl.toHttpUrlOrNull() ?: return
        val entry = _items.value.firstOrNull { it.url == url } ?: return
        if (entry.sizeBytes == null && !details.isLive) {
            measure(media, base, details)?.let { bytes ->
                change(url) { if (it.sizeBytes != null) it else it.copy(sizeBytes = bytes, sizeIsEstimate = true) }
            }
        }
        if (entry.height != null) return
        val file =
            details.initPiece
                ?.let(base::resolve)
                ?.let { fetch(media, it.toString(), firstByte = 0, maxBytes = HEADER_PROBE_BYTES) }
                ?.let { MediaParser.parseFileDetails(it.body) }
                ?: readFirstPiece(media, base, details)
                ?: return
        change(url) {
            if (it.height != null) it
            else
                it.copy(
                    kind = if (file.hasPicture == false) SniffedKind.Audio else it.kind,
                    width = file.width,
                    height = file.height,
                    // yt-dlp adds the sound of a stream that has it in another playlist.
                    isSilent = url != it.manifestUrl && file.hasPicture == true && file.hasSound == false,
                )
        }
    }

    /** The size of a stream, from that of a few of its pieces. */
    private fun measure(media: SniffedMedia, playlistUrl: HttpUrl, details: MediaParser.HlsDetails): Long? {
        val pieces = details.pieces
        val sizes =
            listOf(pieces.size / 4, pieces.size / 2, pieces.size * 3 / 4)
                .distinct()
                .mapNotNull { playlistUrl.resolve(pieces[it]) }
                .mapNotNull { fetch(media, it.toString(), firstByte = 0, maxBytes = 1)?.totalBytes }
        return if (sizes.isEmpty()) null else (sizes.average() * pieces.size).toLong()
    }

    /**
     * Many playlists only say how much data the fullest moment of the video has. The real size can
     * be half of that, and is another share of it for each quality. [first] is the playlist of the
     * first one, which has been read already.
     */
    private fun measureQualities(
        media: SniffedMedia,
        qualities: List<MediaParser.HlsVariant>,
        first: MediaParser.HlsDetails?,
    ) {
        if (first == null || first.isLive || first.isProtected) return
        qualities
            .filter { it.isPeakBitrate && it.bitrate != null }
            .take(MAX_MEASURED_QUALITIES)
            .forEach { quality ->
                val details = (if (quality == qualities.first()) first else readPlaylist(media, quality.uri)) ?: return@forEach
                if (details.pieces.isEmpty() || details.seconds <= 0) return@forEach
                val playlistUrl = quality.uri.toHttpUrlOrNull() ?: return@forEach
                val bytes = details.totalBytes ?: measure(media, playlistUrl, details) ?: return@forEach
                // Some servers answer with something else than the size of the piece.
                if (bytes / (quality.bitrate!! / 8.0 * details.seconds) !in 0.1..1.5) return@forEach
                _items.update { list ->
                    list.map {
                        val isThisOne =
                            it.manifestUrl == media.url &&
                                (it.url == quality.uri || it.url == media.url && it.pickHeight == quality.height)
                        if (isThisOne) it.copy(sizeBytes = bytes, sizeIsEstimate = true) else it
                    }
                }
            }
    }

    private fun readFirstPiece(
        media: SniffedMedia,
        base: HttpUrl,
        details: MediaParser.HlsDetails,
    ): MediaParser.FileDetails? {
        val piece = base.resolve(details.pieces.first()) ?: return null
        val answer = fetch(media, piece.toString(), firstByte = 0, maxBytes = PIECE_PROBE_BYTES) ?: return null
        if (!answer.isSuccessful) return null
        val key = details.key
        val bytes =
            if (key == null) answer.body
            else {
                val secret = base.resolve(key.uri)?.let { fetch(media, it.toString(), maxBytes = 64) }?.body
                if (secret?.size != 16) return null
                val cipher = Cipher.getInstance("AES/CBC/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(secret, "AES"), IvParameterSpec(key.iv))
                cipher.doFinal(answer.body, 0, answer.body.size / 16 * 16)
            }
        // Some sites put a small picture in front of each piece, so that it looks like one.
        val start = MediaParser.transportStreamStart(bytes)
        return MediaReader.read(BytesSource(if (start > 0) bytes.copyOfRange(start, bytes.size) else bytes))
    }

    private fun SniffedMedia.withHlsDetails(
        details: MediaParser.HlsDetails?,
        masterIsProtected: Boolean,
    ): SniffedMedia {
        val isProtected = masterIsProtected || details?.isProtected == true
        if (details == null || details.segments == 0) return copy(isProtected = isProtected)
        // Only the playlist of one quality was read, so its exact size is not that of the others.
        val exact = details.totalBytes?.takeIf { manifestUrl == null }
        val estimate =
            exact ?: bitrate?.takeUnless { details.isLive }?.let { (it / 8.0 * details.seconds).toLong() }
        return copy(
            segments = details.segments.takeUnless { details.isLive },
            durationSec = details.seconds,
            sizeBytes = estimate ?: sizeBytes,
            sizeIsEstimate = exact == null && estimate != null,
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
                framesPerSecond = framesPerSecond,
                manifestUrl = offered.url,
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
                    framesPerSecond = quality.framesPerSecond,
                    manifestUrl = offered.url,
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
        /** Whether the server has sent just the part that it was asked for. */
        val isPart: Boolean,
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
                        isPart = response.code == 206,
                        body = out.toByteArray(),
                    )
                }
            }
            .getOrNull()
}
