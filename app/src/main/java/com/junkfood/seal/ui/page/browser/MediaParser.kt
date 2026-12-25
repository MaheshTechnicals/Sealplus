package com.junkfood.seal.ui.page.browser

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Reads playlists and the first bytes of media files. Nothing here uses the network. */
internal object MediaParser {

    // ---- HLS ------------------------------------------------------------------------------

    data class HlsVariant(
        val uri: String,
        val width: Int?,
        val height: Int?,
        val bitrate: Long?,
        /** GROUP-ID of the audio renditions this variant plays with. */
        val audioGroup: String? = null,
    )

    /** What to list for an HLS master playlist. All URLs are absolute and occur once. */
    data class HlsMaster(
        /** Variants that contain their own sound. Each can be downloaded by itself. */
        val playable: List<HlsVariant>,
        /**
         * Variants whose sound is a separate playlist, best first and one per height. They have to
         * be downloaded through the master, or they would be silent.
         */
        val withSeparateAudio: List<HlsVariant>,
        /** Playlists that hold only the video, only the sound or only subtitles. */
        val partialUrls: Set<String>,
    )

    /** What a playlist with the media segments says about the video. */
    data class HlsDetails(
        val segments: Int,
        val seconds: Double,
        val isLive: Boolean,
        val isProtected: Boolean,
    )

    fun isHlsMaster(body: String) = body.contains("#EXT-X-STREAM-INF")

    /** Reads a master playlist found at [url], or returns null when it lists no usable variant. */
    fun parseHlsMaster(url: String, body: String): HlsMaster? {
        val base = url.toHttpUrlOrNull() ?: return null
        val renditions = parseHlsRenditions(body)
        // A rendition without a URI means the sound is inside the variant itself.
        val separateGroups =
            renditions
                .filter { it.type == "AUDIO" }
                .groupBy({ it.group }, { it.uri })
                .filterValues { uris -> uris.all { it != null } }
        val variants =
            parseHlsVariants(body)
                .mapNotNull { v -> base.resolve(v.uri)?.let { v.copy(uri = it.toString()) } }
                // Masters repeat a video once per audio group, with the same URL.
                .distinctBy { it.uri }
        if (variants.isEmpty()) return null
        val (silent, playable) = variants.partition { it.audioGroup in separateGroups }
        val otherUrls =
            renditions
                .filter { it.group in separateGroups || it.type != "AUDIO" }
                .mapNotNull { rendition -> rendition.uri?.let { base.resolve(it)?.toString() } }
        return HlsMaster(
            playable = playable,
            withSeparateAudio =
                silent
                    .sortedWith(
                        compareByDescending<HlsVariant> { it.height ?: -1 }
                            .thenByDescending { it.bitrate ?: -1L }
                    )
                    .distinctBy { it.height },
            partialUrls = silent.map { it.uri }.toSet() + otherUrls,
        )
    }

    /** One entry per EXT-X-STREAM-INF line, with its resolution and BANDWIDTH when present. */
    fun parseHlsVariants(body: String): List<HlsVariant> {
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

    private class Rendition(val type: String, val group: String, val uri: String?)

    private fun parseHlsRenditions(body: String): List<Rendition> =
        body
            .lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("#EXT-X-MEDIA:") }
            .mapNotNull { line ->
                val type = Regex("[:,]TYPE=([A-Z-]+)").find(line)?.groupValues?.get(1)
                val group = hlsAttribute(line, "GROUP-ID")
                if (type == null || group == null) null
                else Rendition(type, group, hlsAttribute(line, "URI"))
            }
            .toList()

    /** Value of a quoted attribute such as AUDIO="aac" in an HLS tag. */
    private fun hlsAttribute(line: String, name: String): String? =
        Regex("[:,]$name=\"([^\"]*)\"").find(line)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }

    /** Counts the segments and adds up their durations. */
    fun parseHlsDetails(body: String): HlsDetails {
        var count = 0
        var total = 0.0
        for (raw in body.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("#EXTINF:")) {
                count++
                total += line.removePrefix("#EXTINF:").substringBefore(',').toDoubleOrNull() ?: 0.0
            }
        }
        return HlsDetails(
            segments = count,
            seconds = total,
            isLive =
                count > 0 && !body.contains("#EXT-X-ENDLIST") &&
                    !body.contains("#EXT-X-PLAYLIST-TYPE:VOD"),
            isProtected = isHlsProtected(body),
        )
    }

    /** AES-128 is fine, yt-dlp decrypts it. Everything else belongs to a DRM system. */
    fun isHlsProtected(body: String): Boolean =
        body.lineSequence().any { line ->
            (line.startsWith("#EXT-X-KEY") || line.startsWith("#EXT-X-SESSION-KEY")) &&
                (line.contains("METHOD=SAMPLE-AES") ||
                    hlsAttribute(line, "KEYFORMAT").let { it != null && it != "identity" })
        }

    // ---- DASH -----------------------------------------------------------------------------

    data class DashQuality(val width: Int?, val height: Int, val bitrate: Long?)

    data class DashDetails(
        /** Best first, one per height. */
        val qualities: List<DashQuality>,
        val seconds: Double?,
        val isLive: Boolean,
        val isProtected: Boolean,
    )

    fun isDash(body: String) = body.contains("<MPD")

    fun parseDash(body: String): DashDetails {
        fun attribute(tag: String, name: String) =
            Regex("\\s$name=\"([^\"]*)\"").find(tag)?.groupValues?.get(1)
        val qualities =
            Regex("<Representation[^>]*>")
                .findAll(body)
                .mapNotNull { match ->
                    val height = attribute(match.value, "height")?.toIntOrNull()
                    height?.let {
                        DashQuality(
                            width = attribute(match.value, "width")?.toIntOrNull(),
                            height = it,
                            bitrate = attribute(match.value, "bandwidth")?.toLongOrNull(),
                        )
                    }
                }
                .sortedWith(
                    compareByDescending<DashQuality> { it.height }
                        .thenByDescending { it.bitrate ?: -1L }
                )
                .distinctBy { it.height }
                .toList()
        val mpd = Regex("<MPD[^>]*>").find(body)?.value.orEmpty()
        return DashDetails(
            qualities = qualities,
            seconds = attribute(mpd, "mediaPresentationDuration")?.let(::parseIsoDuration),
            isLive = attribute(mpd, "type") == "dynamic",
            isProtected = body.contains("<ContentProtection"),
        )
    }

    /** "PT1H2M3.5S" to seconds. */
    fun parseIsoDuration(text: String): Double? {
        val match =
            Regex("P(?:(\\d+)D)?T?(?:(\\d+)H)?(?:(\\d+)M)?(?:([\\d.]+)S)?").matchEntire(text)
                ?: return null
        val (days, hours, minutes, seconds) = match.destructured
        fun String.number() = toDoubleOrNull() ?: 0.0
        return (days.number() * 24 + hours.number()) * 3600 + minutes.number() * 60 + seconds.number()
    }

    // ---- Media files ----------------------------------------------------------------------

    data class FileDetails(val width: Int?, val height: Int?, val seconds: Double?)

    /** True for the first bytes of an MP4, WebM, MP3, Ogg, FLAC, WAV or FLV file. */
    fun looksLikeMedia(start: ByteArray): Boolean {
        if (start.size < 12) return false
        fun text(at: Int, length: Int) = String(start, at, length, Charsets.ISO_8859_1)
        return text(4, 4) in setOf("ftyp", "styp", "moov", "mdat", "free", "skip", "wide") ||
            be32(start, 0) == EBML ||
            text(0, 3) in setOf("ID3", "FLV") ||
            text(0, 4) in setOf("OggS", "fLaC", "RIFF") ||
            // MPEG audio frame without an ID3 tag
            (start[0] == 0xFF.toByte() && (start[1].toInt() and 0xE0) == 0xE0)
    }

    /** Resolution and length from the 'moov' box or the WebM track, when [bytes] contains them. */
    fun parseFileDetails(bytes: ByteArray): FileDetails? {
        val size = parseTkhdDimensions(bytes) ?: parseWebmDimensions(bytes)
        val seconds = parseMvhdSeconds(bytes)
        return if (size == null && seconds == null) null
        else FileDetails(size?.first, size?.second, seconds)
    }

    /**
     * Finds 'tkhd' boxes and returns the first one with a non-zero size. Audio tracks have a zero
     * width, so the first non-zero box is the video track.
     */
    fun parseTkhdDimensions(bytes: ByteArray): Pair<Int, Int>? {
        for (payload in payloadsOf("tkhd", bytes)) {
            val widthAt = payload + if (bytes[payload].toInt() == 1) 88 else 76
            if (widthAt + 8 > bytes.size) continue
            // width and height are 16.16 fixed point numbers
            val width = be32(bytes, widthAt) ushr 16
            val height = be32(bytes, widthAt + 4) ushr 16
            if (width > 0 && height > 0) return width to height
        }
        return null
    }

    /** Length of the whole video from the 'mvhd' box. */
    fun parseMvhdSeconds(bytes: ByteArray): Double? {
        for (payload in payloadsOf("mvhd", bytes)) {
            val is64Bit = bytes[payload].toInt() == 1
            val scaleAt = payload + if (is64Bit) 20 else 12
            if (scaleAt + 12 > bytes.size) continue
            val scale = be32(bytes, scaleAt).toLong() and 0xFFFFFFFFL
            val duration =
                if (is64Bit) be64(bytes, scaleAt + 4)
                else be32(bytes, scaleAt + 4).toLong() and 0xFFFFFFFFL
            // All bits set means unknown, and fragmented files say 0.
            if (scale > 0 && duration in 1 until 0xFFFFFFFFL) return duration.toDouble() / scale
        }
        return null
    }

    /** PixelWidth (0xB0) directly followed by PixelHeight (0xBA) in a WebM or MKV video track. */
    fun parseWebmDimensions(bytes: ByteArray): Pair<Int, Int>? {
        if (bytes.size < 4 || be32(bytes, 0) != EBML) return null
        fun number(at: Int, id: Int): Pair<Int, Int>? {
            if (at + 2 > bytes.size || bytes[at] != id.toByte()) return null
            val length = (bytes[at + 1].toInt() and 0xFF) - 0x80
            if (length !in 1..2 || at + 2 + length > bytes.size) return null
            val value =
                (0 until length).fold(0) { sum, i -> (sum shl 8) or (bytes[at + 2 + i].toInt() and 0xFF) }
            return value to at + 2 + length
        }
        for (i in bytes.indices) {
            val (width, next) = number(i, 0xB0) ?: continue
            val (height, _) = number(next, 0xBA) ?: continue
            if (width > 0 && height > 0) return width to height
        }
        return null
    }

    /** Position right after the 'mdat' box, or null when [bytes] is not the start of such a file. */
    fun moovAfterMediaData(bytes: ByteArray): Long? {
        var at = 0L
        while (at + 16 <= bytes.size) {
            val i = at.toInt()
            val type = String(bytes, i + 4, 4, Charsets.US_ASCII)
            var size = be32(bytes, i).toLong() and 0xFFFFFFFFL
            // 1 means that the real size follows as a 64-bit number.
            if (size == 1L) size = be64(bytes, i + 8)
            if (size < 8 || size > Long.MAX_VALUE - bytes.size) return null
            at += size
            if (type == "mdat") return at
        }
        return null
    }

    private fun payloadsOf(type: String, bytes: ByteArray): Sequence<Int> {
        val tag = type.toByteArray(Charsets.US_ASCII)
        return (0 until bytes.size - 4)
            .asSequence()
            .filter { i -> tag.indices.all { bytes[i + it] == tag[it] } }
            .map { it + 4 }
    }

    private const val EBML = 0x1A45DFA3

    private fun be32(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0xFF) shl 24) or
            ((b[at + 1].toInt() and 0xFF) shl 16) or
            ((b[at + 2].toInt() and 0xFF) shl 8) or
            (b[at + 3].toInt() and 0xFF)

    private fun be64(b: ByteArray, at: Int): Long =
        (be32(b, at).toLong() shl 32) or (be32(b, at + 4).toLong() and 0xFFFFFFFFL)
}
