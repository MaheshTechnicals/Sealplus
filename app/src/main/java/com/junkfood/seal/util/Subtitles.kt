package com.junkfood.seal.util

import com.junkfood.seal.util.DownloadUtil.DownloadPreferences
import java.util.Locale

/** YouTube lists the captions in the language of the video twice, as "en" and as "en-orig". */
private const val ORIGINAL = "-orig"

/** The language of the video, whatever it is. */
private const val ANY_ORIGINAL = ".*$ORIGINAL"

/** The settings for a download of this [type]. */
internal fun DownloadPreferences.forType(type: DownloadType?): DownloadPreferences =
    if (type == DownloadType.Subtitles)
        copy(subtitlesOnly = true, downloadSubtitle = true, extractAudio = false)
    else copy(extractAudio = type == DownloadType.Audio)

/**
 * The ones that [languages] stands for: regular expressions with commas between them. As in yt-dlp,
 * "all" means all of them, and one with a "-" before it is left out.
 */
internal fun Collection<String>.filterWithRegex(languages: String): Set<String> {
    val (unwanted, wanted) =
        languages.split(',').map { it.trim() }.filter { it.isNotEmpty() }.partition { it.startsWith("-") }
    fun List<String>.toRegexes() = mapNotNull {
        runCatching { Regex(if (it == "all") ".*" else it) }.getOrNull()
    }
    val included = wanted.toRegexes()
    val excluded = unwanted.map { it.drop(1) }.toRegexes()
    return filter { code -> included.any { it.matches(code) } && excluded.none { it.matches(code) } }
        .toSet()
}

/** The subtitles that the subtitle settings would download for this video. */
internal fun VideoInfo.subtitlesInLanguages(
    languages: String,
    includeAutoCaptions: Boolean,
): Set<String> =
    (if (includeAutoCaptions) subtitles.keys + automaticCaptions.keys else subtitles.keys)
        .minus(LIVE_CHAT)
        .filterWithRegex(languages)

/**
 * What to download when the user only wants subtitles. Most videos have none that a person wrote, so
 * the automatic captions are taken then, also when the settings leave them out for videos.
 */
internal fun VideoInfo.subtitlesToDownload(
    languages: String,
    includeAutoCaptions: Boolean,
): Set<String> {
    val wanted = languages.split(',').map { it.trim() }
    val isVideoLanguageWanted = ANY_ORIGINAL in wanted
    val written = subtitles.keys - LIVE_CHAT
    // Only automatic captions have a mark for the language of the video.
    val inVideoLanguage =
        if (isVideoLanguageWanted) written.filter { it.isSameLanguage(spokenLanguage) } else emptyList()
    val wantedWritten = subtitlesInLanguages(languages, includeAutoCaptions = false) + inVideoLanguage
    val found =
        if (wantedWritten.isNotEmpty() && !includeAutoCaptions) wantedWritten
        else wantedWritten + subtitlesInLanguages(languages, includeAutoCaptions = true)
    // Nobody knows what is spoken, but this is most likely it.
    if (found.isEmpty() && isVideoLanguageWanted && written.size == 1) return written
    return found
        .filterNot { it.endsWith(ORIGINAL) && it.removeSuffix(ORIGINAL) in found && it !in wanted }
        .toSet()
}

/** Null when the site does not say it. The original sound has the highest preference. */
private val VideoInfo.spokenLanguage: String?
    get() = formats.orEmpty().filter { it.language != null }.maxByOrNull { it.languagePreference ?: -1 }?.language

/** "en-GB" and "en-US" are the same one here. */
private fun String.isSameLanguage(other: String?): Boolean =
    other != null && substringBefore('-') == other.substringBefore('-')

/** Many sites only give the code of a language, for example TED. */
internal fun subtitleName(code: String, formats: List<SubtitleFormat>): String =
    formats.firstOrNull()?.name?.takeIf { it.isNotBlank() } ?: nameOfCode(code) ?: code

/** "pt-BR" -> "Portuguese (Brazil)", or null when it is no code of a language. */
private fun nameOfCode(code: String): String? =
    code
        .takeIf { it.matches(Regex("[a-z]{2,3}([-_][A-Za-z0-9]+)*")) }
        ?.let { Locale.forLanguageTag(it.replace('_', '-')).displayName }
        ?.takeIf { it.isNotEmpty() }

/** The names of the subtitles, without the many automatic translations: "English", "Hindi". */
internal fun VideoInfo.subtitleNames(): List<String> =
    (subtitles - LIVE_CHAT + automaticCaptions.filterKeys { it.endsWith(ORIGINAL) })
        .map { (code, formats) -> subtitleName(code, formats) }
        .distinct()

/**
 * The languages of the settings for people: "en.*,.*-orig" -> "English, language of the video".
 * [videoLanguage] is the text for the language of the video.
 */
internal fun languageNames(languages: String, videoLanguage: String): String =
    languages
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("-") }
        .joinToString { language ->
            val code = language.removeSuffix(".*")
            when {
                language == ANY_ORIGINAL -> videoLanguage
                else -> nameOfCode(code) ?: language
            }
        }
        .replaceFirstChar { it.uppercase() }

/** For yt-dlp, which reads each of these [codes] as a regular expression. */
internal fun subtitleOption(codes: Collection<String>): String =
    codes.joinToString(separator = ",") { code ->
        code.replace(Regex("""[.^$*+?()\[\]{}|\\]""")) { "\\" + it.value }
    }

/** The language in the name of a subtitle file: "Title.en-US.srt" -> "en-US". */
internal fun subtitleCodeOf(fileName: String): String =
    fileName.substringBeforeLast('.').substringAfterLast('.', "")
