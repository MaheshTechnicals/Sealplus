package com.junkfood.seal.util

import com.junkfood.seal.util.DownloadUtil.DownloadPreferences
import java.io.File
import kotlinx.serialization.Serializable

/** What a music player shows for a song, and what its file is called. */
@Serializable
data class SongDetails(
    val title: String,
    /** Empty if nobody knows it. */
    val artist: String = "",
    /** Empty for a single. */
    val album: String = "",
    val cover: Cover = Cover.Original,
    /** The picture for [Cover.Own], in the folder of the app. */
    val ownCover: String = "",
) {
    @Serializable
    enum class Cover {
        Original,
        Square,
        Own,
    }

    /** "Artist - Title" */
    val fileTitle: String
        get() = listOf(artist, title).filter { it.isNotBlank() }.joinToString(" - ")

    /** [Cover.Own] without its picture cannot be used. */
    val usableCover: Cover
        get() = if (cover == Cover.Own && !File(ownCover).isFile) Cover.Original else cover

    /**
     * The fields of yt-dlp that a file name made from [template] needs. The artist is a part of the
     * title, unless the template asks for the artist or the channel itself.
     */
    fun fieldsFor(template: String): Map<String, String> {
        val asked = templateField.findAll(template).flatMap { it.groupValues[1].split(',', '|', '&', '>') }.toSet()
        val people = if (artist.isBlank()) emptySet() else asked.intersect(artistFields)
        return buildMap {
            put("title", if (people.isEmpty()) fileTitle else title)
            people.forEach { put(it, artist) }
            if ("track" in asked) put("track", title)
            if ("album" in asked) put("album", album.ifBlank { title })
        }
    }

    companion object {
        private val templateField = Regex("""%\(([^)]*)\)""")
        private val artistFields = setOf("artist", "creator", "uploader", "channel")

        /** What the names of [info] say about the song, without everything else that is in them. */
        fun of(info: VideoInfo, cover: Cover = Cover.Original): SongDetails {
            val (title, artist) = SongNames.of(info.title, info.uploader ?: info.channel ?: "")
            return SongDetails(
                // Some sites know the song. Their names are right, those of the video are a guess.
                title = info.track?.trim().orEmpty().ifEmpty { title },
                artist = info.artist?.trim().orEmpty().ifEmpty { artist },
                album = info.album?.trim().orEmpty(),
                cover = cover,
            )
        }

        /** The names as the site has them. */
        fun asOnSite(info: VideoInfo, cover: Cover = Cover.Original): SongDetails =
            SongDetails(
                title = info.title,
                artist = info.artist ?: info.uploader ?: info.channel ?: "",
                album = info.album.orEmpty(),
                cover = cover,
            )
    }
}

/** The names for this sound file, or null if it keeps those of the site. */
internal fun DownloadPreferences.songOf(info: VideoInfo): SongDetails? =
    when {
        !extractAudio || info.type == "playlist" -> null
        song != null -> song
        cleanSongNames ->
            SongDetails.of(
                info = if (newTitle.isEmpty()) info else info.copy(title = newTitle),
                cover = if (cropArtwork) SongDetails.Cover.Square else SongDetails.Cover.Original,
            )
        else -> null
    }

/** With the names and the picture that the lists of the app show. */
internal fun VideoInfo.withSong(song: SongDetails?): VideoInfo =
    if (song == null) this
    else
        copy(
            title = song.title,
            uploader = song.artist.ifBlank { uploader ?: channel },
            thumbnail =
                if (song.usableCover == SongDetails.Cover.Own) "file://${song.ownCover}" else thumbnail,
        )

/** Finds the title and the artist in the name of a music video. */
internal object SongNames {
    /** Only the name of a video has these. */
    private val certain =
        setOf(
            "official", "officiel", "officielle", "oficial", "offizielles", "offizieller", "ufficiale", "resmi",
            "lyric", "lyrics", "lyrical", "letra", "letras", "paroles", "visualizer", "visualiser", "visualizador",
            "mv", "m/v", "videoclip", "videoclipe", "hd", "hq", "uhd", "4k", "8k", "1080p", "720p", "60fps", "shorts",
        )

    /** These say nothing either, but the name of a song can have them. */
    private val vague =
        setOf(
            "video", "vídeo", "audio", "áudio", "music", "musik", "musical", "clip", "full", "song", "songs",
            "with", "con", "and", "+", "&", "the", "in", "new", "version", "original", "explicit", "color",
            "coded", "eng", "sub", "subtitles", "remastered", "youtube", "channel",
        )

    /** Another recording of the song. This stays. */
    private val kept =
        setOf(
            "remix", "mix", "live", "acoustic", "cover", "version", "versión", "edit", "feat", "ft", "featuring",
            "instrumental", "karaoke", "demo", "session", "sessions", "unplugged", "slowed", "reverb", "sped",
            "nightcore", "extended", "remaster", "remastered", "part", "pt", "vol", "ver", "reprise", "orchestral", "piano",
            "performance",
        )

    private val brackets = Regex("""\(([^()]*)\)|\[([^\[\]]*)]|【([^【】]*)】|\{([^{}]*)\}""")
    private val credits = Regex("""\s*[(\[|,-]?\s*\bprod(uced)?\b\.?\s*(by\b)?[^)\]]*[)\]]?""", RegexOption.IGNORE_CASE)
    private val dash = Regex("""\s+[-–—]\s*|\s*[-–—]\s+""")
    private val bar = Regex("""\s*[|｜¦]\s*|\s+//\s+""")
    private val hashTags = Regex("""(\s+#[\p{L}\p{N}_]+)+\s*$""")
    private val quoted = Regex("""^(.+?)\s+["“'‘「『](.{2,}?)["”'’」』](\s+.*)?$""")
    private val inQuotes = Regex("""^["“'‘「『](.+)["”'’」』]$""")
    private val guest = Regex("""^(feat|ft|featuring)\b.*""", RegexOption.IGNORE_CASE)
    private val channelSuffix =
        Regex("""\s+-\s+Topic$|\s*\(?\bofficial\b\)?(\s+(youtube\s+)?channel)?$""", RegexOption.IGNORE_CASE)

    private fun words(text: String) =
        text.lowercase().split(Regex("""[\s,;:!#"“”'‘’()\[\]._-]+""")).filter { it.isNotEmpty() }

    /** Whether [text] only says what kind of video it is */
    private fun isNoise(text: String): Boolean {
        val words = words(text)
        return words.all { it in certain || it in vague || it.all(Char::isDigit) } &&
            words.any { it in certain || it in media }
    }

    private val media = setOf("video", "vídeo", "audio", "áudio")

    /** "New Hindi Song 2026", next to the real name */
    private fun isAdvertising(text: String): Boolean {
        val words = words(text)
        return words.any { it == "song" || it == "songs" } && words.any { it == "new" || it == "latest" }
    }

    /**
     * "(Official Video)" -> "|", "(Official Live Video)" -> "(Live)", "(Remix)" -> "(Remix)". What comes
     * behind the first of these is not a part of the name any more.
     */
    private fun cleanBracket(all: String, inside: String): String {
        val words = words(inside)
        // "(Official Video from the album X)" as well
        val isAboutVideo = isNoise(inside) || words.any { it in certain }
        if (!isAboutVideo) return all
        if (words.none { it in kept && it !in vague }) return " | "
        val rest =
            inside.split(' ').filterNot { word ->
                words(word).let { it.isNotEmpty() && it.all { w -> w in certain || w in vague && w !in kept } }
            }
        return all.first() + rest.joinToString(" ").trim() + all.last()
    }

    /** Takes "Official Video" off the end, and "Full Song:" off the beginning. */
    private fun withoutEnds(text: String): String {
        val words = text.trim().split(Regex("""\s+""")).toMutableList()
        val start = text.indexOf(':')
        if (start > 0 && isNoise(text.substring(0, start)) && text.length > start + 2) {
            return withoutEnds(text.substring(start + 1))
        }
        // The longest end that is only about the video. "Video" alone can belong to the name.
        val end =
            (minOf(5, words.size - 1) downTo 1).firstOrNull { count ->
                val last = words.takeLast(count).joinToString(" ")
                val isCertain = isNoise(last) && words(last).any { it in certain }
                (isCertain || last.lowercase() in endings) && words(words[words.size - count]).isNotEmpty()
            } ?: 0
        return words.dropLast(end).joinToString(" ").trim(*separators)
    }

    private val endings = setOf("music video", "full video", "full audio", "full song", "audio song", "video song", "full video song")
    private val separators = charArrayOf(' ', '-', '–', '—', '|', ':', ',', '·', '_')

    private fun clean(name: String, channel: String): String {
        val text =
            name
                .replace(hashTags, "")
                .replace(brackets) { cleanBracket(it.value, it.value.drop(1).dropLast(1)) }
                .replace(credits, " ")
        val parts = text.split(bar).filter { it.isNotBlank() && !isNoise(it) }
        val names =
            parts
                .filterNot { isAdvertising(it) || isSame(it, channel) && !dash.containsMatchIn(it) }
                .ifEmpty { parts.take(1) }
        val (guests, others) = names.partition { guest.matches(it) }
        // "Song | Film | Actor | #Singer | Composer"
        val song =
            if (parts.size < 3) others.joinToString(" | ")
            else (others.firstOrNull { '#' !in it } ?: others.firstOrNull()).orEmpty()
        return withoutEnds((listOf(song) + guests).joinToString(" ").replace(Regex("""\s+"""), " "))
    }

    private fun cleanChannel(channel: String): String {
        val name = channel.replace(channelSuffix, "").trim()
        if (!name.endsWith("VEVO")) return name
        // "EdSheeranVEVO"
        return name.removeSuffix("VEVO").trim().replace(Regex("""(?<=\p{Ll})(?=\p{Lu})"""), " ")
    }

    private fun isSame(a: String, b: String): Boolean {
        val (x, y) = listOf(a, b).map { it.lowercase().filter(Char::isLetterOrDigit) }
        return x.isNotEmpty() && x == y || minOf(x.length, y.length) >= 4 && (x in y || y in x)
    }

    /** @return the title and the artist */
    fun of(name: String, channel: String): Pair<String, String> {
        val artist = cleanChannel(channel)
        val text = clean(name, artist).ifEmpty { name.trim() }
        // "Artist 'Song' Official MV (Performance Ver.)"
        quoted.find(text)?.takeIf { !dash.containsMatchIn(text) }?.let {
            val (_, singer, song, rest) = it.groupValues
            val (inBrackets, outside) = brackets.findAll(rest).joinToString(" ") { b -> b.value } to rest.replace(brackets, " ")
            if (outside.isBlank() || isNoise(outside)) return "$song $inBrackets".trim() to singer.trim()
        }
        val at = dash.find(text) ?: return text to artist
        val left = withoutEnds(text.substring(0, at.range.first))
        val right = withoutEnds(text.substring(at.range.last + 1)).let { inQuotes.find(it)?.groupValues?.get(1) ?: it }
        return when {
            left.isEmpty() || right.isEmpty() -> text to artist
            // "Song - Artist"
            isSame(right, artist) && !isSame(left, artist) -> left to right
            else -> right to left
        }
    }
}
