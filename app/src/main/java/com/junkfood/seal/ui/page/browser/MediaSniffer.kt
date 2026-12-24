package com.junkfood.seal.ui.page.browser

import android.net.Uri
import com.junkfood.seal.App
import java.util.concurrent.ConcurrentHashMap
import com.junkfood.seal.util.PreferenceUtil
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

enum class SniffedKind {
    Video,
    Audio,
    /** HLS / DASH manifest. yt-dlp merges the segments, so the manifest is the download target. */
    Stream,
}

/**
 * A media file found while a page in the in-app browser was loading.
 *
 * [pageUrl] and [pageUserAgent] are sent back to yt-dlp as Referer and User-Agent, which many
 * sites require before they serve the file. No cookies are used.
 *
 * [width] and [height] are read from the file (MP4 header) or from the stream manifest. They are
 * null when the format does not expose them, and such items are listed last.
 */
data class SniffedMedia(
    val url: String,
    val pageUrl: String,
    val pageUserAgent: String,
    val kind: SniffedKind,
    /** Title and thumbnail of [pageUrl], kept here because the user may open other pages later. */
    val pageTitle: String = "",
    val pageThumbnail: String = "",
    val sizeBytes: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    /** Bits per second from the manifest's BANDWIDTH, used when the resolution is unknown. */
    val bitrate: Long? = null,
    /** Number of media segments (parts) in an HLS variant playlist. */
    val segments: Int? = null,
    /** Total playing time in seconds, from the variant playlist. */
    val durationSec: Double? = null,
    /** True when [sizeBytes] is estimated from bitrate × duration rather than read from the server. */
    val sizeIsEstimate: Boolean = false,
) {
    val fileName: String
        get() = Uri.parse(url).lastPathSegment?.takeIf { it.isNotBlank() } ?: url

    val host: String
        get() = Uri.parse(url).host.orEmpty()

    /** "1920×1080", or null when the resolution is unknown. */
    val resolutionLabel: String?
        get() =
            when {
                width != null && height != null -> "$width×$height"
                height != null -> "${height}p"
                else -> null
            }

    /** "1:02:03" or "4:05", or null when the duration is unknown. */
    val durationLabel: String?
        get() =
            durationSec?.let { seconds ->
                val total = seconds.toLong()
                val h = total / 3600
                val m = (total % 3600) / 60
                val sec = total % 60
                if (h > 0) String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, sec)
                else String.format(java.util.Locale.US, "%d:%02d", m, sec)
            }

    /** "2.5 Mbps", or null when the bitrate is unknown. */
    val bitrateLabel: String?
        get() = bitrate?.let { java.util.Locale.US.let { l -> String.format(l, "%.1f Mbps", it / 1_000_000.0) } }
}

/**
 * Collects media URLs seen by the browser's WebView.
 *
 * Detection works on request URLs and the Accept header, so it finds progressive files and
 * HLS/DASH manifests. Streams that the page assembles in memory (blob: URLs, MSE) cannot be
 * seen this way and are not listed.
 *
 * The list is always sorted from highest to lowest resolution.
 */
object MediaSniffer {
    private val videoExtensions = setOf("mp4", "webm", "mkv", "mov", "m4v", "3gp", "flv")
    private val audioExtensions = setOf("mp3", "m4a", "aac", "ogg", "oga", "opus", "wav", "flac")
    private val streamExtensions = setOf("m3u8", "mpd")

    /** Enough for the first MP4 boxes, and for the video's size at the start of the 'moov' box. */
    private const val HEADER_PROBE_BYTES = 64 * 1024
    private const val MANIFEST_MAX_BYTES = 512 * 1024
    private const val MAIN_VIDEO_MIN_BYTES = 1_000_000L
    private const val MIN_MEDIA_BYTES = 10_000L

    /**
     * Playlists of streams whose sound is in a separate playlist: the silent video qualities and the
     * audio tracks. The player loads them one by one, but only their master is a usable download.
     */
    private val partialStreams: MutableSet<String> = ConcurrentHashMap.newKeySet()

    private val _items = MutableStateFlow<List<SniffedMedia>>(emptyList())
    val items: StateFlow<List<SniffedMedia>> = _items.asStateFlow()

    /** A page can show many videos at once. More requests than this would slow the page down. */
    private val probeLimit = Semaphore(3)

    // Probes are best effort, so keep the timeouts short and never block the browser.
    private val probeClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /** Returns the media kind for a request, or null when the request is not media. */
    fun classify(url: String, accept: String?): SniffedKind? {
        val uri = Uri.parse(url)
        if (uri.scheme != "http" && uri.scheme != "https") return null
        val ext = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase().orEmpty()
        return when {
            ext in streamExtensions -> SniffedKind.Stream
            ext in videoExtensions -> SniffedKind.Video
            ext in audioExtensions -> SniffedKind.Audio
            accept?.contains("video/", ignoreCase = true) == true -> SniffedKind.Video
            accept?.contains("audio/", ignoreCase = true) == true -> SniffedKind.Audio
            else -> null
        }
    }

    private val pageMediaRegex =
        Regex(
            """https?://[^"'\s<>\\]+?\.(?:mp4|m3u8|webm)(?:\?[^"'\s<>\\]*)?""",
            RegexOption.IGNORE_CASE,
        )

    private val nameHeightRegex = Regex("""(?<!\d)(144|240|360|480|540|720|1080|1440|2160)[pP](?![a-zA-Z])""")

    /** "360P_360K_…mp4" -> 360. Used when the file itself is not probed. */
    internal fun heightFromName(url: String): Int? =
        nameHeightRegex.find(Uri.parse(url).lastPathSegment.orEmpty())?.groupValues?.get(1)?.toIntOrNull()

    /**
     * Finds every media URL written in a page's HTML or scripts (for example the player's
     * mediaDefinitions list). This is how the qualities the player has not requested yet are found.
     */
    fun scanPageSource(
        source: String,
        pageUrl: String,
        pageUserAgent: String,
        pageTitle: String = "",
        pageThumbnail: String = "",
    ) {
        val text = source.replace("\\/", "/").replace("&amp;", "&")
        pageMediaRegex
            .findAll(text)
            .map { it.value }
            .distinct()
            .forEach { url ->
                val kind = if (url.contains(".m3u8", ignoreCase = true)) SniffedKind.Stream else SniffedKind.Video
                offer(url, pageUrl, pageUserAgent, kind, pageTitle, pageThumbnail)
            }
    }

    /** Adds [url] if it is new, then probes it in the background. Safe to call from any thread. */
    fun offer(
        url: String,
        pageUrl: String,
        pageUserAgent: String,
        kind: SniffedKind,
        pageTitle: String = "",
        pageThumbnail: String = "",
    ) {
        val media =
            SniffedMedia(
                url = url,
                pageUrl = pageUrl,
                pageUserAgent = pageUserAgent,
                kind = kind,
                pageTitle = pageTitle,
                pageThumbnail = pageThumbnail,
                height = heightFromName(url),
            )
        val added = mutate { list ->
            if (url in partialStreams || list.any { it.url == url }) null else list + media
        }
        if (!added) return
        App.applicationScope.launch(Dispatchers.IO) {
            probeLimit.withPermit {
                // The user may have removed it, or cleared the list, while it was waiting.
                if (_items.value.none { it.url == url }) return@withPermit
                when (kind) {
                    SniffedKind.Stream -> resolveManifest(media)
                    // Reading a file's details can wait until its own download is allowed.
                    else ->
                        if (PreferenceUtil.isNetworkAvailableForDownload()) {
                            probeFile(url, pageUrl, pageUserAgent)
                        }
                }
            }
        }
    }

    /** Fills in the title or thumbnail of [pageUrl] when they become known after its media. */
    fun updatePage(pageUrl: String, title: String = "", thumbnail: String = "") {
        mutate { list -> list.withPageInfo(pageUrl, title, thumbnail) }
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

    fun remove(url: String) = mutate { list -> list.filterNot { it.url == url } }

    fun clear() {
        partialStreams.clear()
        mutate { emptyList() }
    }

    /** Applies [transform] atomically, sorts the result by quality and returns true if it changed. */
    private fun mutate(transform: (List<SniffedMedia>) -> List<SniffedMedia>?): Boolean {
        var changed = false
        _items.update { current ->
            val next = transform(current)
            changed = next != null
            // The list UI uses the URL as its key and crashes on a repeated one.
            (next ?: current).distinctBy { it.url }.sortedWith(QUALITY_ORDER)
        }
        return changed
    }

    /**
     * Real videos (over 1 MB) come first, then quality, then size. Small previews, tracking clips
     * and ad creatives (a few hundred kB or less) go below the real videos, whatever their size.
     */
    private val QUALITY_ORDER =
        compareByDescending<SniffedMedia> { (it.sizeBytes ?: 0L) >= MAIN_VIDEO_MIN_BYTES }
            .thenByDescending { (it.height ?: -1) }
            .thenByDescending { it.width ?: -1 }
            .thenByDescending { it.bitrate ?: -1L }
            .thenByDescending { it.sizeBytes ?: -1L }

    private fun headers(pageUrl: String, pageUserAgent: String) =
        mapOf("Referer" to pageUrl, "User-Agent" to pageUserAgent.ifBlank { "Mozilla/5.0" })

    /** Size from HEAD, then width and height from the MP4 header when the file is an MP4. */
    private fun probeFile(url: String, pageUrl: String, pageUserAgent: String) {
        val headers = headers(pageUrl, pageUserAgent)
        val length =
            runCatching {
                    val request = Request.Builder().url(url).head().apply {
                        headers.forEach { (k, v) -> header(k, v) }
                    }.build()
                    probeClient.newCall(request).execute().use { it.header("Content-Length")?.toLongOrNull() }
                }
                .getOrNull()
                ?.takeIf { it > 0 }

        // A few hundred bytes is an error or JSON reply, not media, so drop it from the list.
        if (length != null && length < MIN_MEDIA_BYTES) {
            mutate { list -> list.filterNot { it.url == url } }
            return
        }

        val dims = probeMp4Dimensions(url, headers, length)
        mutate { list ->
            list.map {
                if (it.url != url) it
                else
                    it.copy(
                        sizeBytes = length ?: it.sizeBytes,
                        width = dims?.first ?: it.width,
                        height = dims?.second ?: it.height,
                    )
            }
        }
    }

    /** Reads width and height from the first video track ('tkhd' box) of an MP4 file. */
    private fun probeMp4Dimensions(url: String, headers: Map<String, String>, length: Long?): Pair<Int, Int>? {
        val start = fetchRange(url, headers, 0, HEADER_PROBE_BYTES - 1L) ?: return null
        parseTkhdDimensions(start)?.let { return it }
        // The 'moov' box is often after the media data (not "fast start").
        val moov = moovAfterMediaData(start) ?: return null
        if (length != null && moov >= length) return null
        return fetchRange(url, headers, moov, moov + HEADER_PROBE_BYTES - 1)?.let { parseTkhdDimensions(it) }
    }

    /** Position right after the 'mdat' box, or null when [bytes] is not the start of such a file. */
    internal fun moovAfterMediaData(bytes: ByteArray): Long? {
        var at = 0L
        while (at + 16 <= bytes.size) {
            val i = at.toInt()
            val type = String(bytes, i + 4, 4, Charsets.US_ASCII)
            var size = be32(bytes, i).toLong() and 0xFFFFFFFFL
            // 1 means that the real size follows as a 64-bit number.
            if (size == 1L) {
                size = (be32(bytes, i + 8).toLong() shl 32) or (be32(bytes, i + 12).toLong() and 0xFFFFFFFFL)
            }
            if (size < 8 || size > Long.MAX_VALUE - bytes.size) return null
            at += size
            if (type == "mdat") return at
        }
        return null
    }

    private fun fetchRange(url: String, headers: Map<String, String>, from: Long, to: Long): ByteArray? =
        runCatching {
                val request = Request.Builder().url(url).header("Range", "bytes=$from-$to").apply {
                    headers.forEach { (k, v) -> header(k, v) }
                }.build()
                probeClient.newCall(request).execute().use { response ->
                    val stream = response.body?.byteStream() ?: return@use null
                    // Servers that ignore Range would send the whole file, so read at most the limit.
                    val limit = (to - from + 1).coerceAtMost(HEADER_PROBE_BYTES.toLong()).toInt()
                    val buffer = ByteArray(limit)
                    var read = 0
                    while (read < limit) {
                        val n = stream.read(buffer, read, limit - read)
                        if (n <= 0) break
                        read += n
                    }
                    buffer.copyOf(read)
                }
            }
            .getOrNull()

    /**
     * Finds 'tkhd' boxes and returns the first one with a non-zero size. Audio tracks have a zero
     * width, so the first non-zero box is the video track.
     */
    internal fun parseTkhdDimensions(bytes: ByteArray): Pair<Int, Int>? {
        val tag = "tkhd".toByteArray(Charsets.US_ASCII)
        for (i in 0..bytes.size - 4) {
            if (bytes[i] != tag[0] || bytes[i + 1] != tag[1] || bytes[i + 2] != tag[2] || bytes[i + 3] != tag[3]) continue
            val payload = i + 4
            if (payload >= bytes.size) break
            val version = bytes[payload].toInt()
            val widthAt = payload + if (version == 1) 80 else 76
            if (widthAt + 8 > bytes.size) continue
            // width and height are 16.16 fixed point numbers
            val width = be32(bytes, widthAt) ushr 16
            val height = be32(bytes, widthAt + 4) ushr 16
            if (width > 0 && height > 0) return width to height
        }
        return null
    }

    private fun be32(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0xFF) shl 24) or
            ((b[at + 1].toInt() and 0xFF) shl 16) or
            ((b[at + 2].toInt() and 0xFF) shl 8) or
            (b[at + 3].toInt() and 0xFF)

    /**
     * HLS master playlists list each quality. Every variant with its own sound becomes an item, so
     * the user can pick a resolution. When the sound is a separate playlist, the variants alone
     * would download without it, so the master stays listed and yt-dlp merges video and audio.
     * A media playlist (no variants) keeps the original entry.
     */
    private fun resolveManifest(offered: SniffedMedia) {
        val url = offered.url
        val pageUrl = offered.pageUrl
        val pageUserAgent = offered.pageUserAgent
        val headers = headers(pageUrl, pageUserAgent)
        val body = fetchText(url, headers) ?: return
        if (body.contains("#EXTM3U") && body.contains("#EXT-X-STREAM-INF")) {
            val master = parseHlsMaster(url, body) ?: return
            partialStreams += master.partialUrls
            mutate { list -> list.withHlsMaster(offered, master) }
            master.playable.forEach { v ->
                probeVariantPlaylist(v.uri, v.bitrate, pageUrl, pageUserAgent)
            }
            master.bestWithSeparateAudio?.let { v ->
                probeVariantPlaylist(v.uri, v.bitrate, pageUrl, pageUserAgent, itemUrl = url)
            }
        } else if (body.contains("<MPD")) {
            val size = parseDashMaxDimensions(body) ?: return
            mutate { list ->
                list.map { if (it.url == url) it.copy(width = size.first, height = size.second) else it }
            }
        }
    }

    /** What to list for an HLS master playlist. All URLs are absolute and occur once. */
    internal data class HlsMaster(
        /** Variants that contain their own sound. Each can be downloaded by itself. */
        val playable: List<HlsVariant>,
        /** Highest variant whose sound is a separate playlist, or null when there is none. */
        val bestWithSeparateAudio: HlsVariant?,
        /** Playlists that hold only the video or only the sound. */
        val partialUrls: Set<String>,
    )

    /** Reads a master playlist found at [url], or returns null when it lists no usable variant. */
    internal fun parseHlsMaster(url: String, body: String): HlsMaster? {
        val base = url.toHttpUrlOrNull() ?: return null
        val audioGroups = parseHlsAudioGroups(body)
        // A rendition without a URI means the sound is inside the variant itself.
        val separateGroups = audioGroups.filterValues { uris -> uris.all { it != null } }
        val variants =
            parseHlsVariants(body)
                .mapNotNull { v -> base.resolve(v.uri)?.let { v.copy(uri = it.toString()) } }
                // Masters repeat a video once per audio group, with the same URL.
                .distinctBy { it.uri }
        if (variants.isEmpty()) return null
        val (silent, playable) = variants.partition { it.audioGroup in separateGroups }
        val audioUrls =
            separateGroups.values.flatten().mapNotNull { uri -> uri?.let { base.resolve(it)?.toString() } }
        return HlsMaster(
            playable = playable,
            bestWithSeparateAudio =
                silent.maxWithOrNull(compareBy({ it.height ?: -1 }, { it.bitrate ?: -1L })),
            partialUrls = silent.map { it.uri }.toSet() + audioUrls,
        )
    }

    /** Replaces the entry of [offered] with what [master] says can be downloaded with sound. */
    internal fun List<SniffedMedia>.withHlsMaster(
        offered: SniffedMedia,
        master: HlsMaster,
    ): List<SniffedMedia> {
        // The entry may have received its page title after it was offered.
        val entry = firstOrNull { it.url == offered.url } ?: offered
        val others = filterNot { it.url == offered.url || it.url in master.partialUrls }
        fun HlsVariant.toMedia(url: String) =
            entry.copy(url = url, width = width, height = height, bitrate = bitrate)
        val added =
            master.playable
                .filter { v -> others.none { it.url == v.uri } }
                .map { it.toMedia(it.uri) }
        return others + added + listOfNotNull(master.bestWithSeparateAudio?.toMedia(offered.url))
    }

    /**
     * Reads a variant's media playlist to count its parts and total duration, and stores them on
     * the item [itemUrl]. When the manifest gives a bitrate, the file size is estimated as
     * bitrate × duration.
     */
    private fun probeVariantPlaylist(
        url: String,
        bitrate: Long?,
        pageUrl: String,
        pageUserAgent: String,
        itemUrl: String = url,
    ) {
        val body = fetchText(url, headers(pageUrl, pageUserAgent)) ?: return
        val (count, seconds) = parseMediaPlaylist(body)
        if (count == 0) return
        val estimate = bitrate?.let { (it / 8.0 * seconds).toLong() }
        mutate { list ->
            list.map {
                if (it.url != itemUrl) it
                else
                    it.copy(
                        segments = count,
                        durationSec = seconds,
                        sizeBytes = estimate ?: it.sizeBytes,
                        sizeIsEstimate = estimate != null,
                    )
            }
        }
    }

    /** Counts #EXTINF segments and adds up their durations. */
    internal fun parseMediaPlaylist(body: String): Pair<Int, Double> {
        var count = 0
        var total = 0.0
        for (raw in body.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("#EXTINF:")) {
                count++
                total += line.removePrefix("#EXTINF:").substringBefore(',').toDoubleOrNull() ?: 0.0
            }
        }
        return count to total
    }

    internal data class HlsVariant(
        val uri: String,
        val width: Int?,
        val height: Int?,
        val bitrate: Long?,
        /** GROUP-ID of the audio renditions this variant plays with. */
        val audioGroup: String? = null,
    )

    /** GROUP-ID of each EXT-X-MEDIA audio group with the URI of its renditions (null if none). */
    internal fun parseHlsAudioGroups(body: String): Map<String, List<String?>> =
        body
            .lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("#EXT-X-MEDIA:") && Regex("[:,]TYPE=AUDIO(?=,|$)").containsMatchIn(it) }
            .mapNotNull { line -> hlsAttribute(line, "GROUP-ID")?.let { it to hlsAttribute(line, "URI") } }
            .groupBy({ it.first }, { it.second })

    /** Value of a quoted attribute such as AUDIO="aac" in an HLS tag. */
    private fun hlsAttribute(line: String, name: String): String? =
        Regex("[:,]$name=\"([^\"]*)\"").find(line)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }

    /** One entry per EXT-X-STREAM-INF line, with its resolution and BANDWIDTH when present. */
    internal fun parseHlsVariants(body: String): List<HlsVariant> {
        val result = mutableListOf<HlsVariant>()
        var pending: HlsVariant? = null
        for (raw in body.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXT-X-STREAM-INF") -> {
                    val res = Regex("RESOLUTION=(\\d+)x(\\d+)").find(line)
                    val bw = Regex("[:,]BANDWIDTH=(\\d+)").find(line)
                    pending =
                        HlsVariant(
                            uri = "",
                            width = res?.groupValues?.get(1)?.toIntOrNull(),
                            height = res?.groupValues?.get(2)?.toIntOrNull(),
                            bitrate = bw?.groupValues?.get(1)?.toLongOrNull(),
                            audioGroup = hlsAttribute(line, "AUDIO"),
                        )
                }
                line.isNotEmpty() && !line.startsWith("#") && pending != null -> {
                    result += pending.copy(uri = line)
                    pending = null
                }
            }
        }
        return result
    }

    /** Largest Representation width and height in a DASH manifest. */
    internal fun parseDashMaxDimensions(body: String): Pair<Int, Int>? {
        val pairs =
            Regex("<Representation[^>]*>").findAll(body).mapNotNull { tag ->
                val w = Regex("width=\"(\\d+)\"").find(tag.value)?.groupValues?.get(1)?.toIntOrNull()
                val h = Regex("height=\"(\\d+)\"").find(tag.value)?.groupValues?.get(1)?.toIntOrNull()
                if (w != null && h != null) w to h else null
            }
        return pairs.maxByOrNull { it.second }
    }

    private fun fetchText(url: String, headers: Map<String, String>): String? =
        runCatching {
                val request = Request.Builder().url(url).apply {
                    headers.forEach { (k, v) -> header(k, v) }
                }.build()
                probeClient.newCall(request).execute().use { response ->
                    response.body?.byteStream()?.use { stream ->
                        val bytes = stream.readNBytesCompat(MANIFEST_MAX_BYTES)
                        String(bytes, Charsets.UTF_8)
                    }
                }
            }
            .getOrNull()

    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (out.size() < limit) {
            val n = read(buffer, 0, minOf(buffer.size, limit - out.size()))
            if (n <= 0) break
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }
}
