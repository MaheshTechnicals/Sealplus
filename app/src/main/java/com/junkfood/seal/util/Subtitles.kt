package com.junkfood.seal.util

import com.junkfood.seal.util.DownloadUtil.DownloadPreferences
import java.util.Locale

/** YouTube lists the captions in the language of the video twice, as "en" and as "en-orig". */
private const val ORIGINAL = "-orig"

/** The language of the video, whatever it is. */
private const val ANY_ORIGINAL = ".*$ORIGINAL"

/** What yt-dlp says when a subtitle did not come. It then gives up the video as well. */
internal const val SUBTITLE_ERROR = "Unable to download video subtitles"

// Both are from assets/fast_ytdlp.py. The second one is for a run without any subtitle.
private val refusedLine =
    Regex("""^(?:\[subtitles] Refused: |ERROR: The site refused the subtitles )([^:\n]+)""", RegexOption.MULTILINE)

/** The codes of the subtitles that the site refused to send, from the [output] of yt-dlp. */
internal fun refusedSubtitles(output: String): Set<String> =
    refusedLine.findAll(output).flatMap { it.groupValues[1].trim().split(", ") }.toSet()

private val laterLine = Regex("""^\[subtitles] Later: (.+)$""", RegexOption.MULTILINE)

/**
 * The codes of the translations that YouTube does not send yet. The video is there without them, and
 * they need a download of their own.
 */
internal fun lateSubtitles(output: String): Set<String> =
    laterLine.findAll(output).flatMap { it.groupValues[1].trim().split(", ") }.toSet()

/** The names of the subtitles with these [codes]: "English, Hindi (Original)". */
internal fun VideoInfo.namesOfSubtitles(codes: Collection<String>): String =
    codes.joinToString { subtitleName(it, subtitles[it] ?: automaticCaptions[it].orEmpty()) }

/** YouTube translates captions by machine, and often refuses to send the result. */
internal fun VideoInfo.isTranslatedByMachine(code: String): Boolean =
    code !in subtitles && automaticCaptions[code].orEmpty().any { it.url.orEmpty().contains("tlang=") }

internal val VideoInfo.hasSubtitles: Boolean
    get() = (subtitles - LIVE_CHAT + automaticCaptions).isNotEmpty()

/**
 * Subtitles do not need the video, so yt-dlp only warns when it does not get that. If there are no
 * subtitles either, the warning in its [messages] is the real error, for example that the site wants
 * a login. Null when the video is there.
 */
internal fun whyThereIsNothing(messages: String): String? {
    val end = messages.indexOf("WARNING: No video formats found").takeIf { it >= 0 } ?: return null
    val start = messages.lastIndexOf("WARNING: [", end - 1).takeIf { end > 0 && it >= 0 }
    return "ERROR: " + if (start == null) "No video formats found" else messages.substring(start, end).removePrefix("WARNING: ").trim()
}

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
 *
 * Without [includeTranslations], those that YouTube translates by machine are only taken when there
 * is nothing else. It often refuses to send them.
 */
internal fun VideoInfo.subtitlesToDownload(
    languages: String,
    includeAutoCaptions: Boolean,
    includeTranslations: Boolean = false,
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
    val spoken = found.filterNot(::isTranslatedByMachine).toSet()
    val chosen = if (includeTranslations || spoken.isEmpty()) found else spoken
    return chosen
        .filterNot { it.endsWith(ORIGINAL) && it.removeSuffix(ORIGINAL) in chosen && it !in wanted }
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

internal val String.isOriginalLanguage: Boolean
    get() = endsWith(ORIGINAL)

private val copyNumber = Regex(""" \(\d+\)$""")

/** The name for the [code] of a saved file: "pt-BR" -> "Portuguese (Brazil)", "hi-orig" -> "Hindi (Original)". */
internal fun languageOfSubtitle(code: String): String {
    val language = code.replace(copyNumber, "").removeSuffix(ORIGINAL)
    val name = nameOfCode(language) ?: language
    return if (code.replace(copyNumber, "").isOriginalLanguage) "$name (Original)" else name
}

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
