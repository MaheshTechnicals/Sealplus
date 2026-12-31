package com.junkfood.seal.ui.page.browser

import java.nio.ByteBuffer
import kotlin.math.roundToInt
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
        val framesPerSecond: Int? = null,
        /** [bitrate] is the one of the fullest moment, which can be twice the usual one. */
        val isPeakBitrate: Boolean = false,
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
        /** The size of the video, when all pieces are parts of one file. */
        val totalBytes: Long? = null,
        /** The addresses of the pieces, as they are in the playlist. */
        val pieces: List<String> = emptyList(),
        /** What a player reads before the first piece. It describes the video. */
        val initPiece: String? = null,
        val key: HlsKey? = null,
    )

    /** How the first piece is encrypted, without a DRM system. */
    data class HlsKey(val uri: String, val iv: ByteArray)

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
        val all =
            parseHlsVariants(body)
                .mapNotNull { v -> base.resolve(v.uri)?.let { v.copy(uri = it.toString()) } }
                // Masters repeat a video once per audio group, with the same URL.
                .distinctBy { it.uri }
        if (all.isEmpty()) return null
        // The same quality again on another server, for when the first one fails.
        val variants =
            all.distinctBy { if (it.bitrate == null) it.uri else listOf(it.width, it.height, it.bitrate, it.framesPerSecond, it.audioGroup) }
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
            partialUrls = silent.map { it.uri }.toSet() + otherUrls + (all - variants.toSet()).map { it.uri },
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
                    val average = Regex("[:,]AVERAGE-BANDWIDTH=(\\d+)").find(line)
                    val bw = average ?: Regex("[:,]BANDWIDTH=(\\d+)").find(line)
                    val fps = Regex("[:,]FRAME-RATE=([\\d.]+)").find(line)
                    pending =
                        HlsVariant(
                            uri = "",
                            width = res?.groupValues?.get(1)?.toIntOrNull(),
                            height = res?.groupValues?.get(2)?.toIntOrNull(),
                            bitrate = bw?.groupValues?.get(1)?.toLongOrNull(),
                            audioGroup = hlsAttribute(line, "AUDIO"),
                            framesPerSecond = fps?.groupValues?.get(1)?.toDoubleOrNull()?.roundToInt(),
                            isPeakBitrate = average == null,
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
        var seconds = 0.0
        var sequence = 0L
        var bytes = 0L
        var isAllInOneFile = true
        var hasLength = false
        var key: HlsKey? = null
        var initPiece: String? = null
        val pieces = mutableListOf<String>()
        for (raw in body.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF:") -> {
                    hasLength = false
                    seconds += line.removePrefix("#EXTINF:").substringBefore(',').toDoubleOrNull() ?: 0.0
                }
                line.startsWith("#EXT-X-BYTERANGE:") -> {
                    val length = line.removePrefix("#EXT-X-BYTERANGE:").substringBefore('@').toLongOrNull()
                    hasLength = length != null
                    bytes += length ?: 0
                }
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") ->
                    sequence = line.substringAfter(':').trim().toLongOrNull() ?: 0
                line.startsWith("#EXT-X-MAP:") && initPiece == null -> initPiece = hlsAttribute(line, "URI")
                line.startsWith("#EXT-X-KEY:") && line.contains("METHOD=AES-128") && pieces.isEmpty() -> {
                    val iv = Regex("[:,]IV=0[xX]([0-9a-fA-F]{32})").find(line)?.groupValues?.get(1)
                    key =
                        hlsAttribute(line, "URI")?.let { uri ->
                            HlsKey(
                                uri = uri,
                                // Without one, it is the number of the piece.
                                iv =
                                    iv?.chunked(2)?.map { it.toInt(16).toByte() }?.toByteArray()
                                        ?: ByteArray(8) + ByteBuffer.allocate(8).putLong(sequence).array(),
                            )
                        }
                }
                line.isNotEmpty() && !line.startsWith("#") -> {
                    pieces += line
                    isAllInOneFile = isAllInOneFile && hasLength
                }
            }
        }
        return HlsDetails(
            segments = pieces.size,
            seconds = seconds,
            isLive =
                pieces.isNotEmpty() && !body.contains("#EXT-X-ENDLIST") &&
                    !body.contains("#EXT-X-PLAYLIST-TYPE:VOD"),
            isProtected = isHlsProtected(body),
            totalBytes = bytes.takeIf { isAllInOneFile && it > 0 },
            pieces = pieces,
            initPiece = initPiece,
            key = key,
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

    data class DashQuality(
        val width: Int?,
        val height: Int,
        /** With the sound that belongs to it. */
        val bitrate: Long?,
        val framesPerSecond: Int? = null,
    )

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
        val pictures = mutableListOf<DashQuality>()
        var sound = 0L
        var set = ""
        // What all representations of a set have in common is only said once, in the set.
        for (match in Regex("<(AdaptationSet|Representation)\\s[^>]*>").findAll(body)) {
            val tag = match.value
            if (match.groupValues[1] == "AdaptationSet") {
                set = tag
                continue
            }
            fun inherited(name: String) = attribute(tag, name) ?: attribute(set, name)
            val bitrate = attribute(tag, "bandwidth")?.toLongOrNull()
            val height = inherited("height")?.toIntOrNull()
            if (height != null) {
                pictures +=
                    DashQuality(inherited("width")?.toIntOrNull(), height, bitrate, inherited("frameRate")?.let(::parseFrameRate))
            } else if ((inherited("mimeType") ?: inherited("contentType")).orEmpty().startsWith("audio"))
                sound = maxOf(sound, bitrate ?: 0)
        }
        val qualities =
            pictures
                .sortedWith(
                    compareByDescending<DashQuality> { it.height }
                        .thenByDescending { it.bitrate ?: -1L }
                )
                .distinctBy { it.height }
                .map { quality -> quality.copy(bitrate = quality.bitrate?.plus(sound)) }
        val mpd = Regex("<MPD[^>]*>").find(body)?.value.orEmpty()
        return DashDetails(
            qualities = qualities,
            seconds = attribute(mpd, "mediaPresentationDuration")?.let(::parseIsoDuration),
            isLive = attribute(mpd, "type") == "dynamic",
            isProtected = body.contains("<ContentProtection"),
        )
    }

    /** "50" or "60000/1001" */
    private fun parseFrameRate(text: String): Int? {
        val (number, divisor) = "$text/1".split('/').map { it.toDoubleOrNull() }
        return if (number == null || divisor == null || divisor <= 0) null else (number / divisor).roundToInt()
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

    /** [hasPicture] and [hasSound] are null when the bytes do not tell. */
    data class FileDetails(
        val width: Int?,
        val height: Int?,
        val seconds: Double?,
        val hasPicture: Boolean? = null,
        val hasSound: Boolean? = null,
    )

    /** True for the first bytes of a video or a song in one of the usual formats. */
    fun looksLikeMedia(start: ByteArray): Boolean {
        if (start.size < 12) return false
        fun text(at: Int, length: Int) = String(start, at, length, Charsets.ISO_8859_1)
        return text(4, 4) in setOf("ftyp", "styp", "moov", "mdat", "free", "skip", "wide") ||
            be32(start, 0) in setOf(EBML, WINDOWS_MEDIA, MPEG_PROGRAM) ||
            isTransportStream(start) ||
            text(0, 3) in setOf("ID3", "FLV") ||
            text(0, 4) in setOf("OggS", "fLaC", "RIFF") ||
            // MPEG audio frame without an ID3 tag
            (start[0] == 0xFF.toByte() && (start[1].toInt() and 0xE0) == 0xE0)
    }

    /** MPEG-TS: every 188 bytes begin with the same one. */
    fun isTransportStream(start: ByteArray): Boolean =
        start.size > 376 && start[0] == TS_SYNC && start[188] == TS_SYNC && start[376] == TS_SYNC

    /** Where an MPEG-TS begins that has something else in front of it. 0 if there is none. */
    fun transportStreamStart(bytes: ByteArray): Int =
        (0 until minOf(bytes.size - 376, 8192))
            .firstOrNull { bytes[it] == TS_SYNC && bytes[it + 188] == TS_SYNC && bytes[it + 376] == TS_SYNC } ?: 0

    /** True for a file that cannot be played alone, because it is one of the many parts of a stream. */
    fun isPieceOfStream(start: ByteArray, totalBytes: Long?): Boolean {
        if (start.size < 12) return true
        if (isTransportStream(start)) return (totalBytes ?: 0) < WHOLE_TS_MIN_BYTES
        return String(start, 4, 4, Charsets.ISO_8859_1) in setOf("styp", "moof", "sidx", "emsg", "prft")
    }

    /** Resolution, length and tracks, as far as the start of the file, [bytes], contains them. */
    fun parseFileDetails(bytes: ByteArray, totalBytes: Long? = null): FileDetails? {
        if (bytes.size < 12) return null
        val type = String(bytes, 0, 4, Charsets.ISO_8859_1)
        if (type == "RIFF") return parseAvi(bytes)
        if (type == "OggS") return parseTheora(bytes)
        if (type.startsWith("FLV")) return parseFlv(bytes)
        if (be32(bytes, 0) == EBML) return parseWebm(bytes)
        val size = parseTkhdDimensions(bytes)
        val seconds = parseMvhdSeconds(bytes) ?: parseSidxSeconds(bytes, totalBytes)
        if (size == null && seconds == null) return null
        val tracks = parseTrackTypes(bytes)
        return FileDetails(
            width = size?.first,
            height = size?.second,
            seconds = seconds,
            hasPicture = tracks?.contains("vide"),
            hasSound = tracks?.contains("soun"),
        )
    }

    /** "vide" and "soun", or null when the end of the 'moov' box is not in [bytes]: more may follow. */
    private fun parseTrackTypes(bytes: ByteArray): Set<String>? {
        val moov = payloadsOf("moov", bytes).firstOrNull() ?: return null
        val end = moov - 8L + (be32(bytes, moov - 8).toLong() and 0xFFFFFFFFL)
        if (end > bytes.size) return null
        return payloadsOf("hdlr", bytes)
            .filter { it + 12 <= bytes.size }
            .map { String(bytes, it + 8, 4, Charsets.ISO_8859_1) }
            .toSet()
            .takeIf { "vide" in it || "soun" in it }
    }

    private fun parseWebm(bytes: ByteArray): FileDetails {
        val size = parseWebmDimensions(bytes)
        // The numbers say how long the following value is.
        val scale = findAfter(bytes, 0x2A, 0xD7, 0xB1, 0x83)?.let { be32(bytes, it - 1) and 0xFFFFFF } ?: 1_000_000
        val duration =
            findAfter(bytes, 0x44, 0x89, 0x88)?.takeIf { it + 8 <= bytes.size }?.let { Double.fromBits(be64(bytes, it)) }
                ?: findAfter(bytes, 0x44, 0x89, 0x84)?.takeIf { it + 4 <= bytes.size }?.let { Float.fromBits(be32(bytes, it)).toDouble() }
        val hasSound = findAfter(bytes, 0x83, 0x81, 0x02) != null
        // The pictures begin after all tracks were named.
        val isComplete = findAfter(bytes, 0x1F, 0x43, 0xB6, 0x75) != null
        return FileDetails(
            width = size?.first,
            height = size?.second,
            seconds = duration?.let { it * scale / 1e9 }?.takeIf { it > 0 && it.isFinite() },
            hasPicture = if (size != null) true else false.takeIf { isComplete },
            hasSound = if (hasSound) true else false.takeIf { isComplete },
        )
    }

    private fun parseAvi(bytes: ByteArray): FileDetails? {
        val at = payloadsOf("avih", bytes).firstOrNull()?.plus(4) ?: return null
        if (at + 40 > bytes.size) return null
        fun number(position: Int) = Integer.reverseBytes(be32(bytes, position))
        // The header of the file only counts the pictures of its first gigabyte. That of the video counts all.
        val stream = payloadsOf("vids", bytes).firstOrNull()?.takeIf { it + 32 <= bytes.size }
        val seconds =
            stream?.let {
                val rate = number(it + 20)
                if (rate <= 0) null else number(it + 28).toDouble() * number(it + 16) / rate
            }
        return FileDetails(
            width = number(at + 32).takeIf { it > 0 },
            height = number(at + 36).takeIf { it > 0 },
            seconds = seconds?.takeIf { it > 0 },
        )
    }

    /** The size of the picture in an OGV file. */
    private fun parseTheora(bytes: ByteArray): FileDetails? {
        val at = findAfter(bytes, 0x80, 't'.code, 'h'.code, 'e'.code, 'o'.code, 'r'.code, 'a'.code) ?: return null
        if (at + 14 > bytes.size) return null
        // Numbers of three bytes each
        return FileDetails(be32(bytes, at + 6) and 0xFFFFFF, be32(bytes, at + 9) and 0xFFFFFF, null, hasPicture = true)
    }

    /** The start of an FLV file is a list of names, each with a number after it. */
    private fun parseFlv(bytes: ByteArray): FileDetails {
        fun number(name: String): Double? =
            findAfter(bytes, *(name.map { it.code } + 0).toIntArray())
                ?.takeIf { it + 8 <= bytes.size }
                ?.let { Double.fromBits(be64(bytes, it)) }
                ?.takeIf { it > 0 && it.isFinite() }
        return FileDetails(number("width")?.toInt(), number("height")?.toInt(), number("duration"))
    }

    /** Whether a video of [seconds] can have so many bytes. Some files say a wrong length. */
    fun isPossibleLength(seconds: Double, totalBytes: Long): Boolean = totalBytes * 8 / seconds < 400_000_000

    /** The position after the first place with these [values]. */
    private fun findAfter(bytes: ByteArray, vararg values: Int): Int? =
        (0..bytes.size - values.size)
            .firstOrNull { i -> values.indices.all { bytes[i + it] == values[it].toByte() } }
            ?.plus(values.size)

    /**
     * Links to media in a text that a site made for its own scripts, such as JSON. The text writes
     * "/" as "\/" and "&" as "\u0026".
     */
    fun linksIn(text: String): List<String> {
        val plain =
            text.replace("\\u002f", "/", ignoreCase = true).replace("\\u0026", "&").replace("\\/", "/").replace("&amp;", "&")
        return linkRegex.findAll(plain).map { it.value }.filterNot { imageRegex.containsMatchIn(it) }.distinct().toList()
    }

    private val linkRegex =
        Regex("https?://[^\"'\\s<>\\\\]+?\\.(m3u8|mpd|mp4|webm|mkv|mov|m4v|mp3|m4a)(?![a-z0-9])[^\"'\\s<>\\\\]*", RegexOption.IGNORE_CASE)
    private val imageRegex = Regex("\\.(jpe?g|png|webp|gif|avif|vtt|srt)([?#]|$)", RegexOption.IGNORE_CASE)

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

    /** The length of a file in fragments, from its list of all of them. */
    fun parseSidxSeconds(bytes: ByteArray, totalBytes: Long?): Double? {
        val payload = payloadsOf("sidx", bytes).firstOrNull() ?: return null
        val countAt = payload + if (bytes[payload].toInt() == 1) 30 else 22
        if (countAt + 2 > bytes.size) return null
        val scale = be32(bytes, payload + 8).toLong() and 0xFFFFFFFFL
        val count = be32(bytes, countAt - 2) and 0xFFFF
        if (scale == 0L || countAt + 2 + count * 12 > bytes.size) return null
        val entries = List(count) { countAt + 2 + it * 12 }
        val size = entries.sumOf { be32(bytes, it).toLong() and 0x7FFFFFFFL }
        // Each fragment can have such a list of its own, which says nothing about the others.
        if (totalBytes != null && size < totalBytes * 0.8) return null
        return entries.sumOf { be32(bytes, it + 4).toLong() and 0xFFFFFFFFL }.toDouble() / scale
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
    private const val WINDOWS_MEDIA = 0x3026B275
    private const val MPEG_PROGRAM = 0x000001BA
    private const val TS_SYNC: Byte = 0x47
    private const val WHOLE_TS_MIN_BYTES = 30_000_000L

    private fun be32(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0xFF) shl 24) or
            ((b[at + 1].toInt() and 0xFF) shl 16) or
            ((b[at + 2].toInt() and 0xFF) shl 8) or
            (b[at + 3].toInt() and 0xFF)

    private fun be64(b: ByteArray, at: Int): Long =
        (be32(b, at).toLong() shl 32) or (be32(b, at + 4).toLong() and 0xFFFFFFFFL)
}
